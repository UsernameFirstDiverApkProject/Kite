package com.kitesol.app;

import android.content.Context;
import android.content.res.AssetManager;

import com.k2fsa.sherpa.onnx.GeneratedAudio;
import com.k2fsa.sherpa.onnx.OfflineTts;
import com.k2fsa.sherpa.onnx.OfflineTtsConfig;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.util.HashMap;
import java.util.Map;

/**
 * Fully offline neural voices (Piper VITS exported to ONNX, run by sherpa-onnx).
 * Models ship inside the APK; the first use unpacks them to the app's private directory.
 */
public final class SherpaTts {

    public static final String ENGINE = "sherpa";

    public static final String[][] VOICES = {
            {"晓雅 · 女声", "xiaoya"},
            {"朝闻 · 男声", "chaowen"},
    };

    private static final Map<String, OfflineTts> CACHE = new HashMap<>();
    private static final Object LOCK = new Object();

    private static String onnx(String v) {
        return "xiaoya".equals(v) ? "zh_CN-xiao_ya-medium.onnx" : "zh_CN-chaowen-medium.onnx";
    }

    private static File dir(Context c, String v) {
        return new File(new File(c.getFilesDir(), "tts"), v);
    }

    private static void copyAsset(AssetManager am, String from, File to) throws Exception {
        if (to.exists() && to.length() > 0) return;
        InputStream in = am.open(from);
        File tmp = new File(to.getAbsolutePath() + ".part");
        OutputStream os = new FileOutputStream(tmp);
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
        os.close();
        in.close();
        if (!tmp.renameTo(to)) { tmp.delete(); throw new Exception("unpack failed"); }
    }

    private static void ensureFiles(Context c, String v) throws Exception {
        File root = dir(c, v);
        if (!root.exists()) root.mkdirs();
        File model = new File(root, onnx(v));
        if (model.exists() && model.length() > 1000000) return;
        AssetManager am = c.getAssets();
        String base = "tts/" + v;
        for (String f : am.list(base)) {
            if (f.endsWith(".onnx")) {
                // large file: stream straight to its final name
                InputStream in = am.open(base + "/" + f);
                File tmp = new File(root, f + ".part");
                OutputStream os = new FileOutputStream(tmp);
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                os.close();
                in.close();
                if (!tmp.renameTo(new File(root, f))) { tmp.delete(); throw new Exception("unpack failed"); }
            } else {
                copyAsset(am, base + "/" + f, new File(root, f));
            }
        }
    }

    private static OfflineTts get(Context c, String v) throws Exception {
        synchronized (LOCK) {
            OfflineTts cached = CACHE.get(v);
            if (cached != null) return cached;
            ensureFiles(c, v);
            File root = dir(c, v);
            OfflineTtsConfig cfg = new OfflineTtsConfig();
            cfg.getModel().getVits().setModel(new File(root, onnx(v)).getAbsolutePath());
            cfg.getModel().getVits().setTokens(new File(root, "tokens.txt").getAbsolutePath());
            cfg.getModel().getVits().setLexicon(new File(root, "lexicon.txt").getAbsolutePath());
            cfg.getModel().getVits().setDataDir("");
            cfg.getModel().getVits().setDictDir("");
            cfg.setRuleFsts(new File(root, "phone.fst").getAbsolutePath() + ","
                    + new File(root, "date.fst").getAbsolutePath() + ","
                    + new File(root, "number.fst").getAbsolutePath());
            cfg.getModel().setNumThreads(2);
            cfg.getModel().setProvider("cpu");
            cfg.setMaxNumSentences(1);
            OfflineTts tts = new OfflineTts(null, cfg);
            CACHE.put(v, tts);
            return tts;
        }
    }

    /** Blocking synthesis straight to a 16-bit wav; returns false on any trouble. */
    public static boolean synth(Context c, String voice, String text, float speed, File out) {
        try {
            String t = text == null ? "" : text.trim();
            if (t.isEmpty()) return false;
            if (t.length() > 600) t = t.substring(0, 600);
            OfflineTts tts = get(c, voice);
            GeneratedAudio au = tts.generate(t, 0, Math.max(0.6f, Math.min(1.6f, speed)));
            float[] s = au.getSamples();
            if (s == null || s.length < 800) return false;
            writeWav(out, s, tts.sampleRate());
            return out.length() > 2000;
        } catch (Throwable e) {
            return false;
        }
    }

    private static void writeWav(File out, float[] samples, int rate) throws Exception {
        RandomAccessFile f = new RandomAccessFile(out, "rw");
        f.setLength(0);
        int dataLen = samples.length * 2;
        byte[] h = new byte[44];
        h[0] = 'R'; h[1] = 'I'; h[2] = 'F'; h[3] = 'F';
        int fileLen = 36 + dataLen;
        h[4] = (byte) fileLen; h[5] = (byte) (fileLen >> 8);
        h[6] = (byte) (fileLen >> 16); h[7] = (byte) (fileLen >> 24);
        h[8] = 'W'; h[9] = 'A'; h[10] = 'V'; h[11] = 'E';
        h[12] = 'f'; h[13] = 'm'; h[14] = 't'; h[15] = ' ';
        h[16] = 16; h[20] = 1; h[22] = 1;
        h[24] = (byte) rate; h[25] = (byte) (rate >> 8);
        h[26] = (byte) (rate >> 16); h[27] = (byte) (rate >> 24);
        int byteRate = rate * 2;
        h[28] = (byte) byteRate; h[29] = (byte) (byteRate >> 8);
        h[30] = (byte) (byteRate >> 16); h[31] = (byte) (byteRate >> 24);
        h[32] = 2; h[34] = 16;
        h[36] = 'd'; h[37] = 'a'; h[38] = 't'; h[39] = 'a';
        h[40] = (byte) dataLen; h[41] = (byte) (dataLen >> 8);
        h[42] = (byte) (dataLen >> 16); h[43] = (byte) (dataLen >> 24);
        f.write(h);
        byte[] buf = new byte[8192];
        int i = 0, k = 0;
        while (i < samples.length) {
            float v = Math.max(-1f, Math.min(1f, samples[i++]));
            short p = (short) (v * 32767);
            buf[k++] = (byte) p;
            buf[k++] = (byte) (p >> 8);
            if (k == buf.length) { f.write(buf); k = 0; }
        }
        if (k > 0) f.write(buf, 0, k);
        f.close();
    }
}
