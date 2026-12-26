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

    private static byte[] seal(byte[] plain) throws Exception {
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
                }
            }

            Store.Chat chat = store.create(title, p);
            List<Store.Msg> msgs = new ArrayList<>();
            JSONArray arr = payload.optJSONArray("messages");
            if (arr != null && arr.length() > MAX_MESSAGES) throw new Exception("对话包过大：消息过多");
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

            // 1.9.4：旧对话包里的 apiUrl / model 一律忽略——接口地址与模型只能在本机设置里手动修改，
            // 防止被伪造的对话包静默把请求（连同 API Key）改发到第三方地址。旧包仍可正常导入。
            return chat.id;
        } finally {
            deleteTree(tmp);
        }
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
