package com.kitesol.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 导入 RVC 音色：
 *  - 单个 .onnx：直接用文件名当音色名；
 *  - 单个音色包 .zip：根目录或一层子目录里有 *_stream_qdq.onnx + info.json；
 *  - 合集 .zip：多组「子目录/info.json + 子目录/*.onnx」，一次全部导入。
 * 不申请存储权限，走系统文件选择器（SAF）。
 */
public final class RvcImporter {
    public static final int REQ = 4712;
    private static Runnable pending;
    private static ImportListener pendingImport;

    /** 导入完成后的回调（主线程）：导入后的模板，或失败原因。 */
    public interface ImportListener {
        void onImported(List<VoiceBank.Template> imported, String error);
    }

    private RvcImporter() {}

    public static void pick(Activity a, Runnable onFinished) {
        pick(a, onFinished, null);
    }

    public static void pick(Activity a, Runnable onFinished, ImportListener onImported) {
        pending = onFinished;
        pendingImport = onImported;
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                    "application/zip", "application/x-zip-compressed",
                    "application/octet-stream"
            });
            i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, false);
            a.startActivityForResult(i, REQ);
        } catch (Throwable t) {
            pending = null;
            pendingImport = null;
            Tip.show(a, "没有可用的文件选择器");
        }
    }

    public static boolean handle(Activity a, int req, int res, Intent data) {
        if (req != REQ) return false;
        Runnable cb = pending;
        pending = null;
        ImportListener impCb = pendingImport;
        pendingImport = null;
        if (res != Activity.RESULT_OK || data == null || data.getData() == null) return true;
        final Uri uri = data.getData();
        final Handler ui = new Handler(Looper.getMainLooper());
        final Context ctx = a.getApplicationContext();
        new Thread(() -> {
            List<VoiceBank.Template> got = null;
            String err = null;
            try {
                got = importAll(ctx, uri);
            } catch (Throwable e) {
                err = e.getMessage() == null ? "导入失败" : e.getMessage();
            }
            final List<VoiceBank.Template> fg = got;
            final String fe = err;
            ui.post(() -> {
                if (fg == null || fg.isEmpty()) {
                    Tip.show(a, fe == null ? "导入失败：没认出音色包" : "导入失败：" + fe);
                } else if (fg.size() == 1) {
                    Tip.show(a, "已导入 RVC 音色：" + fg.get(0).name);
                } else {
                    StringBuilder names = new StringBuilder();
                    for (int i = 0; i < fg.size() && i < 4; i++) {
                        if (i > 0) names.append("、");
                        names.append(fg.get(i).name);
                    }
                    if (fg.size() > 4) names.append(" 等");
                    Tip.show(a, "已导入 " + fg.size() + " 个 RVC 音色：" + names);
                }
                if (cb != null) cb.run();
                if (impCb != null) impCb.onImported(fg, fe);
            });
        }).start();
        return true;
    }

    /** 兼容旧调用：只取导入结果里的第一个音色。 */
    public static VoiceBank.Template importUri(Context c, Uri uri) throws Exception {
        List<VoiceBank.Template> list = importAll(c, uri);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 导入单个或合集音色包，返回所有成功导入的模板。 */
    public static List<VoiceBank.Template> importAll(Context c, Uri uri) throws Exception {
        if (c == null || uri == null) throw new IllegalArgumentException("没有选择文件");
        File tmp = copyUriToTmp(c, uri);
        try {
            if (!isZip(tmp)) {
                return Collections.singletonList(importSingleOnnx(c, tmp, uri));
            }
            LinkedHashMap<String, Group> groups = scanZipGroups(tmp);
            int ready = 0;
            for (Group g : groups.values()) if (g.modelEntry != null) ready++;
            if (ready == 0) throw new IllegalStateException("压缩包里没有 .onnx 音色模型");
            if (ready == 1) {
                for (Group g : groups.values()) if (g.modelEntry != null) {
                    VoiceBank.Template t = importSingleZipGroup(c, tmp, g);
                    return Collections.singletonList(t);
                }
            }
            return importBundle(c, tmp, groups);
        } finally {
            try { tmp.delete(); } catch (Exception ignored) {}
        }
    }

    /** 1.9.4：RVC 音色包大小上限，防止误选超大文件把缓存写满。 */
    private static final long MAX_IMPORT_BYTES = 1024L * 1024 * 1024;

    private static File copyUriToTmp(Context c, Uri uri) throws Exception {
        File tmp = new File(c.getCacheDir(), "rvc_import_" + System.nanoTime() + ".tmp");
        InputStream in = new BufferedInputStream(c.getContentResolver().openInputStream(uri), 1 << 16);
        OutputStream out = new BufferedOutputStream(new FileOutputStream(tmp), 1 << 16);
        byte[] buf = new byte[1 << 16];
        int r;
        long total = 0;
        boolean ok = false;
        try {
            while ((r = in.read(buf)) > 0) {
                total += r;
                if (total > MAX_IMPORT_BYTES) throw new java.io.IOException("音色包超过 1GB 上限，已取消导入");
                out.write(buf, 0, r);
            }
            out.flush();
            ok = true;
        } finally {
            try { in.close(); } catch (Exception ignored) {}
            try { out.close(); } catch (Exception ignored) {}
            if (!ok) { try { tmp.delete(); } catch (Exception ignored) {} }
        }
        return tmp;
    }

    private static boolean isZip(File f) {
        try {
            FileInputStream in = new FileInputStream(f);
            byte[] h = new byte[4];
            int r = in.read(h);
            in.close();
            return r == 4 && h[0] == 'P' && h[1] == 'K' && (h[2] == 3 || h[2] == 5 || h[2] == 7);
        } catch (Exception e) {
            return false;
        }
    }

    /** 第一遍扫 zip：按所在目录分组，只记录文件名，不展开大模型。 */
    private static LinkedHashMap<String, Group> scanZipGroups(File zip) throws Exception {
        LinkedHashMap<String, Group> groups = new LinkedHashMap<>();
        ZipInputStream z = new ZipInputStream(new BufferedInputStream(new FileInputStream(zip), 1 << 16));
        try {
            ZipEntry e;
            while ((e = z.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                String en = norm(e.getName());
                String low = en.toLowerCase(Locale.ROOT);
                String parent = parentOf(en);
                if (low.endsWith("info.json")) {
                    Group g = groups.get(parent);
                    if (g == null) { g = new Group(parent); groups.put(parent, g); }
                    g.infoEntry = en;
                } else if (low.endsWith(".onnx")) {
                    Group g = groups.get(parent);
                    if (g == null) { g = new Group(parent); groups.put(parent, g); }
                    boolean b50 = low.contains("b50");
                    // 同一目录同时有标准档和 b50 档时优先标准档。
                    if (g.modelEntry == null || (g.b50 && !b50)) {
                        g.modelEntry = en;
                        g.b50 = b50;
                    }
                }
                z.closeEntry();
            }
        } finally {
            try { z.close(); } catch (Exception ignored) {}
        }
        return groups;
    }

    private static VoiceBank.Template importSingleOnnx(Context c, File tmp, Uri uri) throws Exception {
        String name = displayNameFromUri(uri);
        File dir = newVoiceDir(c, "rvc_" + Long.toHexString(System.currentTimeMillis()));
        copyFile(tmp, new File(dir, "model.onnx"));
        if (new File(dir, "model.onnx").length() < 500_000L) {
            deleteRec(dir);
            throw new IllegalStateException("这个文件不是有效的 ONNX 音色模型");
        }
        VoiceBank.Template saved = finishImport(c, dir, name, "", 35, name);
        if (saved == null) {
            deleteRec(dir);
            throw new IllegalStateException("模板库保存失败");
        }
        return saved;
    }

    private static VoiceBank.Template importSingleZipGroup(Context c, File zip, Group g) throws Exception {
        File dir = newVoiceDir(c, "rvc_" + Long.toHexString(System.currentTimeMillis()));
        String json = null;
        ZipInputStream z = new ZipInputStream(new BufferedInputStream(new FileInputStream(zip), 1 << 16));
        try {
            ZipEntry e;
            while ((e = z.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                String en = norm(e.getName());
                if (en.equals(g.infoEntry)) {
                    json = readAll(z, 65536);
                } else if (en.equals(g.modelEntry)) {
                    writeEntry(z, new File(dir, "model.onnx"));
                }
                z.closeEntry();
            }
        } finally {
            try { z.close(); } catch (Exception ignored) {}
        }
        File model = new File(dir, "model.onnx");
        if (!model.isFile() || model.length() < 500_000L) {
            deleteRec(dir);
            throw new IllegalStateException("压缩包里没有 .onnx 音色模型");
        }
        Meta m = parseMeta(json, g);
        String fallback = g.dir.isEmpty() ? "RVC 音色" : lastSegment(g.dir);
        VoiceBank.Template saved;
        try {
            saved = finishImport(c, dir, m.name, m.note, m.outFrames, fallback);
        } catch (IllegalStateException ex) {
            deleteRec(dir);
            throw ex;
        }
        if (saved == null) {
            deleteRec(dir);
            throw new IllegalStateException("模板库保存失败");
        }
        return saved;
    }

    /** 合集：一个 zip 中有多组「子目录/info.json + 子目录/*.onnx」。逐个导入，坏包跳过。 */
    private static List<VoiceBank.Template> importBundle(Context c, File zip, LinkedHashMap<String, Group> groups) throws Exception {
        // 先按 entry 名反查分组，一遍流式读完。
        LinkedHashMap<String, Group> byEntry = new LinkedHashMap<>();
        for (Group g : groups.values()) {
            if (g.modelEntry != null) byEntry.put(g.modelEntry, g);
            if (g.infoEntry != null) byEntry.put(g.infoEntry, g);
        }
        long stamp = System.currentTimeMillis();
        int seq = 0;
        ZipInputStream z = new ZipInputStream(new BufferedInputStream(new FileInputStream(zip), 1 << 16));
        try {
            ZipEntry e;
            while ((e = z.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                String en = norm(e.getName());
                Group g = byEntry.get(en);
                if (g == null) { z.closeEntry(); continue; }
                if (en.equals(g.infoEntry)) {
                    g.json = readAll(z, 65536);
                } else if (en.equals(g.modelEntry)) {
                    File dir = newVoiceDir(c, "rvc_" + Long.toHexString(stamp) + "_" + (seq++));
                    try {
                        File model = new File(dir, "model.onnx");
                        writeEntry(z, model);
                        if (model.length() >= 500_000L) {
                            g.dirFile = dir;
                        } else {
                            deleteRec(dir);
                            g.dirFile = null;
                        }
                    } catch (Exception ex) {
                        deleteRec(dir);
                        g.dirFile = null;
                    }
                }
                z.closeEntry();
            }
        } finally {
            try { z.close(); } catch (Exception ignored) {}
        }

        List<VoiceBank.Template> out = new ArrayList<>();
        for (Group g : groups.values()) {
            if (g.dirFile == null) continue;
            try {
                Meta m = parseMeta(g.json, g);
                String fallback = g.dir.isEmpty() ? "RVC 音色" : lastSegment(g.dir);
                VoiceBank.Template saved = finishImport(c, g.dirFile, m.name, m.note, m.outFrames, fallback);
                if (saved != null) out.add(saved);
                else deleteRec(g.dirFile);
            } catch (Throwable ex) {
                deleteRec(g.dirFile);
            }
        }
        if (out.isEmpty()) throw new IllegalStateException("合集里的音色包都没有导入成功");
        return out;
    }

    private static VoiceBank.Template finishImport(Context c, File dir, String name, String note,
                                                  int outFrames, String fallbackName) throws Exception {
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IllegalStateException("无法写入音色目录");
        if (name == null || name.trim().isEmpty()) name = fallbackName;
        if (name == null || name.trim().isEmpty()) name = "RVC 音色";
        name = name.trim();
        if (name.length() > 24) name = name.substring(0, 24);

        JSONObject meta = new JSONObject();
        meta.put("name", name);
        meta.put("note", note == null ? "" : note);
        meta.put("outFrames", outFrames);
        meta.put("embChannels", 768);
        meta.put("version", "v2");
        meta.put("format", "micmask-stream");
        OutputStream jo = new FileOutputStream(new File(dir, "info.json"));
        try { jo.write(meta.toString().getBytes("UTF-8")); } finally { jo.close(); }

        VoiceBank.Template tpl = new VoiceBank.Template("", name, new VoiceBank.Tone(), dir.getName());
        tpl.rvcNote = note == null ? "" : note;
        return VoiceBank.Library.save(c, tpl);
    }

    private static final class Meta {
        String name = "";
        String note = "";
        int outFrames = 35;
    }

    private static Meta parseMeta(String json, Group g) {
        Meta m = new Meta();
        m.outFrames = g.b50 ? 55 : 35;
        if (json == null) return m;
        try {
            JSONObject o = new JSONObject(extractJson(json));
            m.name = o.optString("name", "");
            String author = o.optString("author", "");
            String desc = o.optString("desc", "");
            m.note = (desc + (author.isEmpty() ? "" : " · " + author)).trim();
            if (o.has("outFrames")) {
                int of = o.optInt("outFrames", m.outFrames);
                // 1.9.5：RVC v2 实际只使用 35（f0=50Hz）或 55（f0=60Hz），其他值按默认/b50 推导
                if (of == 35 || of == 55) m.outFrames = of;
            }
            int emb = o.optInt("embChannels", 768);
            if (emb != 768) throw new IllegalStateException("暂只支持 RVC v2（768 维）音色");
            if (g.b50) m.outFrames = 55;
        } catch (org.json.JSONException ignored) {}
        return m;
    }

    private static File newVoiceDir(Context c, String id) throws Exception {
        File dir = new File(new File(c.getFilesDir(), "rvc_voices"), id);
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("无法写入音色目录");
        return dir;
    }

    private static String displayNameFromUri(Uri uri) {
        String dn = uri == null ? null : uri.getLastPathSegment();
        if (dn != null) {
            int slash = dn.lastIndexOf('/');
            if (slash >= 0) dn = dn.substring(slash + 1);
            dn = dn.replaceAll("(?i)\\.(zip|onnx)$", "");
        }
        return dn == null ? "" : dn.trim();
    }

    private static String norm(String s) {
        return s == null ? "" : s.replace('\\', '/');
    }

    private static String parentOf(String path) {
        int i = path.lastIndexOf('/');
        return i < 0 ? "" : path.substring(0, i);
    }

    private static String lastSegment(String path) {
        int i = path.lastIndexOf('/');
        return i < 0 ? path : path.substring(i + 1);
    }

    private static void writeEntry(ZipInputStream z, File dst) throws Exception {
        OutputStream mo = new BufferedOutputStream(new FileOutputStream(dst), 1 << 16);
        byte[] mb = new byte[1 << 16];
        int mr;
        try {
            while ((mr = z.read(mb)) > 0) mo.write(mb, 0, mr);
            mo.flush();
        } finally { mo.close(); }
    }

    public static void deleteVoice(Context c, String rvcId) {
        if (rvcId == null || rvcId.isEmpty()) return;
        try { deleteRec(new File(new File(c.getFilesDir(), "rvc_voices"), rvcId)); } catch (Exception ignored) {}
    }

    private static void deleteRec(File f) {
        if (f == null || !f.exists()) return;
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteRec(k);
        f.delete();
    }

    private static void copyFile(File src, File dst) throws Exception {
        InputStream in = new BufferedInputStream(new FileInputStream(src), 1 << 16);
        OutputStream out = new BufferedOutputStream(new FileOutputStream(dst), 1 << 16);
        byte[] b = new byte[1 << 16];
        int r;
        try {
            while ((r = in.read(b)) > 0) out.write(b, 0, r);
            out.flush();
        } finally {
            try { in.close(); } catch (Exception ignored) {}
            try { out.close(); } catch (Exception ignored) {}
        }
    }

    private static String readAll(InputStream in, int max) throws Exception {
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        byte[] b = new byte[4096];
        int r, total = 0;
        while ((r = in.read(b)) > 0) {
            total += r;
            if (total > max) throw new IllegalStateException("info.json 太大");
            bo.write(b, 0, r);
        }
        return new String(bo.toByteArray(), "UTF-8");
    }

    /** 有些 info.json 带 BOM 或注释，截取第一个 { 到最后一个 }。 */
    private static String extractJson(String s) {
        int a = s.indexOf('{');
        int b = s.lastIndexOf('}');
        return a >= 0 && b > a ? s.substring(a, b + 1) : s;
    }

    private static final class Group {
        final String dir;
        String infoEntry;
        String modelEntry;
        boolean b50;
        String json;
        File dirFile;
        Group(String d) { dir = d; }
    }
}