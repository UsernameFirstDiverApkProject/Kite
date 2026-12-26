package com.kitesol.app;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/**
 * Cloud voice with no key and no account: Baidu's public read-aloud endpoint, the same one its
 * translation page uses. It sounds like a person rather than a formant synthesiser, but it needs
 * a network and we do not control it, so every failure falls back to the phone's own engine.
 */
public final class OnlineTts {

    public static final String ENGINE = "baidu";

    public static final String[][] VOICES = {
            {"标准女声 · 自然", "std"},
    };

    /** Blocking download of a short mp3; returns false on any trouble. */
    public static boolean fetch(String text, float rate, File out) {
        HttpURLConnection c = null;
        InputStream in = null;
        FileOutputStream fos = null;
        try {
            String t = text == null ? "" : text.trim();
            if (t.isEmpty()) return false;
            if (t.length() > 500) t = t.substring(0, 500);
            int spd = Math.max(1, Math.min(9, Math.round(5f * rate)));
            String url = "https://fanyi.baidu.com/gettts?lan=zh&spd=" + spd
                    + "&source=web&text=" + URLEncoder.encode(t, "UTF-8");
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(12000);
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36"
                    + " (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36");
            c.setRequestProperty("Referer", "https://fanyi.baidu.com/");
            c.setRequestProperty("Accept", "*/*");
            if (c.getResponseCode() != 200) return false;
            String type = c.getContentType();
            if (type != null && type.contains("json")) return false;
            in = c.getInputStream();
            fos = new FileOutputStream(out);
            byte[] buf = new byte[8192];
            int n;
            long total = 0;
            while ((n = in.read(buf)) > 0) {
                fos.write(buf, 0, n);
                total += n;
                if (total > 8 * 1024 * 1024) break;
            }
            fos.close();
            fos = null;
            return out.length() > 2000;
        } catch (Exception e) {
            return false;
        } finally {
            try { if (in != null) in.close(); } catch (Exception ignored) {}
            try { if (fos != null) fos.close(); } catch (Exception ignored) {}
            if (c != null) c.disconnect();
        }
    }
}
