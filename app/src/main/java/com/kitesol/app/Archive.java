package com.kitesol.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * One conversation in a zip: an AES-encrypted payload plus the picture and video files it
 * points at. No API key is ever written into the archive.
 */
public final class Archive {
    private static final String MAGIC = "KITESOL-ARCHIVE-1";
    private static final String PAYLOAD = "payload.enc";

    // 1.9.4 安全加固：限制条目数 / 负载 / 附件大小，防止 zip 炸弹与路径穿越
    private static final int MAX_ENTRIES = 1000;
    private static final int MAX_PAYLOAD = 8 * 1024 * 1024;
    private static final long MAX_ASSET = 64L * 1024 * 1024;
    private static final long MAX_TOTAL_ASSET = 512L * 1024 * 1024;
    private static final int MAX_MESSAGES = 20000;

    private static SecretKeySpec key() throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] raw = md.digest("kite-sol-archive-2026".getBytes("UTF-8"));
        return new SecretKeySpec(raw, "AES");
    }

    static byte[] seal(byte[] plain) throws Exception {
        byte[] iv = new byte[12];
        new java.security.SecureRandom().nextBytes(iv);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(128, iv));
        byte[] body = c.doFinal(plain);
        byte[] out = new byte[iv.length + body.length];
        System.arraycopy(iv, 0, out, 0, iv.length);
        System.arraycopy(body, 0, out, iv.length, body.length);
        return out;
    }

    private static byte[] open(byte[] blob) throws Exception {
        if (blob.length < 20) throw new Exception("文件不完整");
        byte[] iv = new byte[12];
        System.arraycopy(blob, 0, iv, 0, 12);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv));
        return c.doFinal(blob, 12, blob.length - 12);
    }

    /** Writes the archive and returns how many attachment files went in. */
    public static int exportTo(OutputStream out, Store.Chat chat, List<Store.Msg> msgs,
                               JSONObject memory, String model, String apiUrl, String version)
            throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("magic", MAGIC);
        payload.put("version", 1);
        payload.put("app", version);
        payload.put("exportedAt", System.currentTimeMillis());
        payload.put("title", chat.title);
        // 1.9.4：导出不再携带接口地址与模型名，避免分享对话包时顺带泄露你的中转站 / 网关地址
        payload.put("persona", chat.persona.toJson());
        if (memory != null) payload.put("memory", memory);

        JSONObject assets = new JSONObject();
        JSONArray arr = new JSONArray();
        int idx = 0;
        for (Store.Msg m : msgs) {
            JSONObject o = new JSONObject();
            o.put("u", m.user).put("t", m.text).put("k", m.think);
            if (m.image != null && !m.image.isEmpty() && new File(m.image).exists()) {
                String name = "img_" + (idx++) + ext(m.image);
                assets.put(name, m.image);
                o.put("img", name);
            }
            arr.put(o);
        }
        payload.put("messages", arr);

        if (chat.persona.avatar != null && !chat.persona.avatar.isEmpty()
                && new File(chat.persona.avatar).exists()) {
            String name = "avatar" + ext(chat.persona.avatar);
            assets.put(name, chat.persona.avatar);
            payload.put("avatarAsset", name);
        }
        if (chat.persona.bgPath != null && !chat.persona.bgPath.isEmpty()
                && new File(chat.persona.bgPath).exists()) {
            String name = "bg" + ext(chat.persona.bgPath);
            assets.put(name, chat.persona.bgPath);
            payload.put("bgAsset", name);
        }

        ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(out));
        zos.putNextEntry(new ZipEntry(PAYLOAD));
        zos.write(seal(payload.toString().getBytes("UTF-8")));
        zos.closeEntry();
        java.util.Iterator<String> names = assets.keys();
        List<String> ordered = new ArrayList<>();
        while (names.hasNext()) ordered.add(names.next());
        for (String name : ordered) {
            File f = new File(assets.getString(name));
            zos.putNextEntry(new ZipEntry("assets/" + name));
            copy(new FileInputStream(f), zos, false);
            zos.closeEntry();
        }
        zos.finish();
        zos.flush();
        return assets.length();
    }

    /** Restores the archive as a brand new chat and returns its id. */
    public static String importFrom(Context c, Store store, InputStream in, String version)
            throws Exception {
        File tmp = new File(c.getCacheDir(), "import_" + System.currentTimeMillis());
        if (!tmp.exists() && !tmp.mkdirs()) throw new Exception("无法写入临时目录");
        JSONObject payload = null;
        try {
            ZipInputStream zis = new ZipInputStream(in);
            ZipEntry e;
            byte[] buf = new byte[8192];
            final String canonicalTmp = tmp.getCanonicalPath();
            int entryCount = 0;
            long assetTotal = 0;
            while ((e = zis.getNextEntry()) != null) {
                if (++entryCount > MAX_ENTRIES) throw new Exception("对话包过大：条目过多");
                String name = e.getName();
                if (name.equals(PAYLOAD)) {
                    if (payload != null) throw new Exception("不是风筝的对话包");
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    int n;
                    long got = 0;
                    while ((n = zis.read(buf)) > 0) {
                        got += n;
                        if (got > MAX_PAYLOAD) throw new Exception("对话包过大：内容超过上限");
                        bo.write(buf, 0, n);
                    }
                    payload = new JSONObject(new String(open(bo.toByteArray()), "UTF-8"));
                } else if (name.startsWith("assets/") && name.length() > 7) {
                    // Zip Slip 防护：规范化后必须仍位于临时目录内
                    File f = new File(tmp, name.substring(7)).getCanonicalFile();
                    if (!f.getPath().startsWith(canonicalTmp + File.separator)) {
                        throw new Exception("非法的包内路径");
                    }
                    if (f.isDirectory()) throw new Exception("非法的包内路径");
                    File parent = f.getParentFile();
                    if (parent != null && !parent.exists() && !parent.mkdirs()) {
                        throw new Exception("无法写入临时目录");
                    }
                    FileOutputStream fo = new FileOutputStream(f);
                    int n;
                    long fileGot = 0;
                    try {
                        while ((n = zis.read(buf)) > 0) {
                            fileGot += n;
                            assetTotal += n;
                            if (fileGot > MAX_ASSET || assetTotal > MAX_TOTAL_ASSET) {
                                throw new Exception("对话包过大：附件超过上限");
                            }
                            fo.write(buf, 0, n);
                        }
                    } finally {
                        fo.close();
                    }
                }
                zis.closeEntry();
            }
            zis.close();
            if (payload == null) throw new Exception("不是风筝的对话包");
            if (!MAGIC.equals(payload.optString("magic"))) throw new Exception("文件格式或密码不对");

            JSONObject pj = payload.optJSONObject("persona");
            if (pj == null) throw new Exception("包里没有人设");
            Persona p = Persona.fromJson(pj);
            // 1.9.5：包里的 avatar / bgPath / bgType 来自不可信的字符串（可能是本机任意路径），一律清空；
            // 只有下面从包内资产拷贝出来的文件才会写回这几个字段。
            p.avatar = "";
            p.bgPath = "";
            p.bgType = "";
            String title = payload.optString("title", p.name);
            if (title.trim().isEmpty()) title = "导入的对话";

            File avatarDir = new File(c.getFilesDir(), "avatars");
            File bgDir = new File(c.getFilesDir(), "bg");
            if (!avatarDir.exists()) avatarDir.mkdirs();
            if (!bgDir.exists()) bgDir.mkdirs();

            String avatarAsset = payload.optString("avatarAsset", "");
            if (!avatarAsset.isEmpty()) {
                File src = assetOf(tmp, avatarAsset);
                if (src != null) {
                    File dst = new File(avatarDir, "av_" + System.currentTimeMillis() + ext(src.getName()));
                    copy(new FileInputStream(src), new FileOutputStream(dst), true);
                    p.avatar = dst.getAbsolutePath();
                }
            }
            String bgAsset = payload.optString("bgAsset", "");
            if (!bgAsset.isEmpty()) {
                File src = assetOf(tmp, bgAsset);
                if (src != null) {
                    File dst = new File(bgDir, "bg_" + System.currentTimeMillis() + ext(src.getName()));
                    copy(new FileInputStream(src), new FileOutputStream(dst), true);
                    p.bgPath = dst.getAbsolutePath();
                    p.bgType = bgTypeOf(src.getName());
                }
            }

            JSONArray arr = payload.optJSONArray("messages");
            // 1.9.5：先把消息数校验完再建对话，超限的包不会在列表里留下一条空对话
            if (arr != null && arr.length() > MAX_MESSAGES) throw new Exception("对话包过大：消息过多");
            Store.Chat chat = store.create(title, p);
            try {
                List<Store.Msg> msgs = new ArrayList<>();
                if (arr != null) {
                    File imgDir = new File(c.getFilesDir(), "chat_img");
                    if (!imgDir.exists()) imgDir.mkdirs();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        String img = "";
                        String asset = o.optString("img", "");
                        if (!asset.isEmpty()) {
                            File src = assetOf(tmp, asset);
                            if (src != null) {
                                File dst = new File(imgDir, "img_" + System.currentTimeMillis() + "_" + i + ext(src.getName()));
                                copy(new FileInputStream(src), new FileOutputStream(dst), true);
                                img = dst.getAbsolutePath();
                            }
                        }
                        msgs.add(new Store.Msg(o.optBoolean("u", false), o.optString("t", ""),
                                o.optString("k", ""), img));
                    }
                }
                store.saveMessages(chat.id, msgs);
                JSONObject mem = payload.optJSONObject("memory");
                if (mem != null) store.saveMemory(chat.id, mem);
                store.savePersona(chat.id, p);
            } catch (Exception half) {
                // 1.9.5：导入中途失败时把半成品对话删掉，不留垃圾
                try { store.delete(chat.id); } catch (Exception ignored) {}
                throw half;
            }

            // 1.9.4：旧对话包里的 apiUrl / model 一律忽略——接口地址与模型只能在本机设置里手动修改，
            // 防止被伪造的对话包静默把请求（连同 API Key）改发到第三方地址。旧包仍可正常导入。
            return chat.id;
        } finally {
            deleteTree(tmp);
        }
    }

    /** 1.9.5：导入前预览对话包基本信息（只读 payload.enc，不落盘、不建对话）。 */
    public static JSONObject preview(InputStream in) throws Exception {
        JSONObject out = new JSONObject();
        JSONObject payload = null;
        ZipInputStream zis = new ZipInputStream(in);
        ZipEntry e;
        byte[] buf = new byte[8192];
        int entries = 0;
        try {
            while ((e = zis.getNextEntry()) != null) {
                if (++entries > MAX_ENTRIES) throw new Exception("对话包过大：条目过多");
                if (PAYLOAD.equals(e.getName())) {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    int n;
                    long got = 0;
                    while ((n = zis.read(buf)) > 0) {
                        got += n;
                        if (got > MAX_PAYLOAD) throw new Exception("对话包过大：内容超过上限");
                        bo.write(buf, 0, n);
                    }
                    payload = new JSONObject(new String(open(bo.toByteArray()), "UTF-8"));
                    break;
                }
                zis.closeEntry();
            }
        } finally {
            try { zis.close(); } catch (Exception ignored) {}
        }
        if (payload == null) throw new Exception("不是风筝的对话包");
        if (!MAGIC.equals(payload.optString("magic"))) throw new Exception("文件格式或密码不对");
        JSONObject pj = payload.optJSONObject("persona");
        String name = pj == null ? "" : pj.optString("name", "");
        String title = payload.optString("title", "");
        if (title.trim().isEmpty()) title = name.isEmpty() ? "导入的对话" : name;
        JSONArray arr = payload.optJSONArray("messages");
        JSONObject mem = payload.optJSONObject("memory");
        out.put("title", title);
        out.put("name", name);
        out.put("count", arr == null ? 0 : arr.length());
        out.put("hasMemory", mem != null && mem.length() > 0);
        out.put("hasAvatar", !payload.optString("avatarAsset", "").isEmpty());
        out.put("hasBg", !payload.optString("bgAsset", "").isEmpty());
        return out;
    }

    /** 根据背景文件名推断是图片还是视频（应用自己导出的包是 .vid / .img）。 */
    private static String bgTypeOf(String name) {
        String n = name == null ? "" : name.toLowerCase(java.util.Locale.US);
        if (n.endsWith(".vid") || n.endsWith(".mp4") || n.endsWith(".webm")
                || n.endsWith(".mkv") || n.endsWith(".mov") || n.endsWith(".3gp")) return "video";
        if (n.endsWith(".img") || n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png")
                || n.endsWith(".webp") || n.endsWith(".gif")) return "image";
        return "";
    }

    /** 资产名只允许纯文件名（字母数字下划线点横线），且规范化后必须仍在临时目录内。 */
    private static File assetOf(File tmp, String name) {
        if (name == null || name.isEmpty()) return null;
        if (!name.matches("^[A-Za-z0-9_.-]+$") || name.contains("..")) return null;
        try {
            File root = tmp.getCanonicalFile();
            File f = new File(tmp, name).getCanonicalFile();
            if (!f.getPath().startsWith(root.getPath() + File.separator)) return null;
            if (!f.isFile()) return null;
            return f;
        } catch (Exception e) {
            return null;
        }
    }

    private static String ext(String path) {
        int i = path.lastIndexOf('.');
        if (i < 0 || i < path.length() - 6) return ".bin";
        return path.substring(i).toLowerCase(java.util.Locale.US);
    }

    private static void copy(InputStream in, OutputStream out, boolean closeOut) throws Exception {
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        if (closeOut) out.close();
    }

    private static void deleteTree(File f) {
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteTree(k);
        f.delete();
    }
}
