package com.kitesol.app;

import android.content.Context;
import android.content.res.AssetManager;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.LongBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;

/**
 * 端侧 RVC 朗读音色引擎（免 root、免特殊权限）。
 *
 * 流程：任意 TTS 音频 → 16 kHz 单声道 → HuBERT（768 维特征，50 Hz）
 *      → FCPE（音高 f0，100 Hz）→ 特征 2 倍上采样并按音高转 token
 *      → 玩家导入的流式 RVC ONNX 音色（MicMask 同格式）→ 48 kHz WAV。
 *
 * 基础模型与音色模型全部是普通文件，算力全部在本机 CPU 上，不联网、不录音。
 */
public final class RvcEngine {
    private static final String TAG = "KiteRvc";
    private static final int T = 100;          // 流式合成器固定窗口帧数（1.0 s）
    private static final int SR16 = 16000;
    private static final int SR_OUT = 48000;
    private static final int HOP = 480;        // 48 kHz 下每帧 10 ms
    private static final int XFADE_FRAMES = 5; // 块间 50 ms 交叉淡化
    private static final int MAX_SEG_SEC = 6;  // 长句分段，控制内存与单次耗时（1.9.6：8 → 6，首遍成功率更高）

    private static final Object BASE_LOCK = new Object();
    private static boolean baseReady = false;
    private static OrtEnvironment env;
    private static OrtSession hubert;
    private static OrtSession fcpe;
    private static final ConcurrentHashMap<String, Integer> outFramesMap = new ConcurrentHashMap<>();
    /** 只保留当前正在用的一个音色会话，频繁切音色 / 20 个模型也不会把内存吃爆。 */
    private static OrtSession voiceSession;
    private static String voiceSessionId = "";
    /** 同一时间只跑一个转换，避免共享 ONNX 会话并发调用导致随机失败。 */
    private static final Object CONVERT_LOCK = new Object();
    /** 最近一次转换失败的可读原因（界面回退提示里展示，方便定位）。 */
    private static volatile String lastError = "";

    private RvcEngine() {}

    public static String lastError() { return lastError == null ? "" : lastError; }

    private static void rememberError(String msg) {
        lastError = msg == null ? "" : msg;
    }

    private static String brief(Throwable t) {
        if (t == null) return "未知错误";
        String m = t.getMessage();
        String n = t.getClass().getSimpleName();
        if (m == null || m.trim().isEmpty()) return n;
        int nl = m.indexOf('\n');
        if (nl > 0) m = m.substring(0, nl);
        m = m.trim();
        if (m.length() > 72) m = m.substring(0, 72) + "…";
        return n + ": " + m;
    }

    public static boolean hasVoice(Context c, String rvcId) {
        if (rvcId == null || rvcId.isEmpty()) return false;
        File f = new File(voiceDir(c, rvcId), "model.onnx");
        return f.isFile() && f.length() > 500_000L;
    }

    private static File baseDir(Context c) { return new File(c.getFilesDir(), "rvc_base"); }
    private static File voiceDir(Context c, String id) { return new File(new File(c.getFilesDir(), "rvc_voices"), id); }

    /** 把 APK 里打包的 HuBERT / FCPE 释放到私有目录，再加载会话。第一次会慢几秒。 */
    private static void ensureBase(Context c) throws Exception {
        synchronized (BASE_LOCK) {
            if (baseReady) return;
            File dir = baseDir(c);
            if (!dir.exists()) dir.mkdirs();
            File h = new File(dir, "hubert.onnx");
            File f = new File(dir, "fcpe.onnx");
            copyAssetIfNeeded(c, "rvc/hubert.onnx", h, 100_000_000L);
            copyAssetIfNeeded(c, "rvc/fcpe.onnx", f, 30_000_000L);
            OrtEnvironment e = OrtEnvironment.getEnvironment();
            OrtSession.SessionOptions so = new OrtSession.SessionOptions();
            try {
                so.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT);
                int n = Runtime.getRuntime().availableProcessors();
                so.setIntraOpNumThreads(Math.max(2, Math.min(6, n - 1)));
            } catch (Throwable ignored) {}
            hubert = e.createSession(h.getAbsolutePath(), so);
            fcpe = e.createSession(f.getAbsolutePath(), so);
            env = e;
            baseReady = true;
        }
    }

    private static void copyAssetIfNeeded(Context c, String asset, File dst, long minSize) throws Exception {
        if (dst.isFile() && dst.length() >= minSize) return;
        AssetManager am = c.getAssets();
        File tmp = new File(dst.getParentFile(), dst.getName() + ".part");
        InputStream in = new BufferedInputStream(am.open(asset), 1 << 16);
        BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(tmp), 1 << 16);
        byte[] buf = new byte[1 << 16];
        int r;
        try {
            while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
            out.flush();
        } finally {
            try { in.close(); } catch (Exception ignored) {}
            try { out.close(); } catch (Exception ignored) {}
        }
        if (tmp.length() < minSize) {
            tmp.delete();
            throw new IllegalStateException("RVC 基础模型不完整：" + asset);
        }
        if (dst.exists()) dst.delete();
        if (!tmp.renameTo(dst)) {
            // 少数文件系统 rename 失败时退回复制
            copyFile(tmp, dst);
            tmp.delete();
        }
    }

    private static void copyFile(File src, File dst) throws Exception {
        InputStream in = new BufferedInputStream(new FileInputStream(src), 1 << 16);
        BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(dst), 1 << 16);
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

    private static OrtSession openVoice(Context c, String rvcId) throws Exception {
        if (voiceSession != null && rvcId.equals(voiceSessionId)) return voiceSession;
        File model = new File(voiceDir(c, rvcId), "model.onnx");
        if (!model.isFile() || model.length() < 500_000L) throw new IllegalStateException("音色模型不存在");
        OrtSession.SessionOptions so = new OrtSession.SessionOptions();
        try {
            so.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT);
            int n = Runtime.getRuntime().availableProcessors();
            so.setIntraOpNumThreads(Math.max(2, Math.min(6, n - 1)));
        } catch (Throwable ignored) {}
        OrtSession s = env.createSession(model.getAbsolutePath(), so);
        closeVoiceSession();
        voiceSession = s;
        voiceSessionId = rvcId;
        return s;
    }

    private static void closeVoiceSession() {
        if (voiceSession != null) {
            try { voiceSession.close(); } catch (Throwable ignored) {}
        }
        voiceSession = null;
        voiceSessionId = "";
    }

    /** 进度回调：fraction 0..1；stage 给界面显示当前阶段。 */
    public interface Progress {
        void onProgress(float fraction, String stage);
        default boolean isCancelled() { return false; }
    }

    /**
     * 提前把基础模型和指定音色会话加载好，真正点试听时就不用再等模型初始化。
     * 异步执行，失败也不影响主流程。
     */
    public static void prewarm(Context c, String rvcId) {
        if (c == null) return;
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            synchronized (CONVERT_LOCK) {
                try {
                    ensureBase(app);
                    if (rvcId != null && !rvcId.isEmpty() && hasVoice(app, rvcId)) openVoice(app, rvcId);
                } catch (Throwable ignored) {}
            }
        }, "kite-rvc-warm").start();
    }

    private static int outFramesOf(Context c, String rvcId) {
        Integer v = outFramesMap.get(rvcId);
        if (v != null) return v;
        int out = 35;
        try {
            File info = new File(voiceDir(c, rvcId), "info.json");
            if (info.isFile()) {
                String s = readText(info);
                int i = s.indexOf("\"outFrames\"");
                if (i >= 0) {
                    int colon = s.indexOf(':', i);
                    int j = colon + 1;
                    while (j < s.length() && (s.charAt(j) == ' ' || s.charAt(j) == '\t')) j++;
                    int k = j;
                    while (k < s.length() && Character.isDigit(s.charAt(k))) k++;
                    if (k > j) out = Integer.parseInt(s.substring(j, k));
                }
            }
        } catch (Throwable ignored) {}
        if (out != 35 && out != 55) out = 35;
        outFramesMap.put(rvcId, out);
        return out;
    }

    private static String readText(File f) {
        try {
            RandomAccessFile raf = new RandomAccessFile(f, "r");
            byte[] b = new byte[(int) Math.min(raf.length(), 16384)];
            raf.readFully(b);
            raf.close();
            return new String(b, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * 把一段合成好的语音（wav / mp3 都行）转换成玩家选择的 RVC 音色。
     * 同步阻塞方法，必须在工作线程调用。
     */
    public static boolean convert(Context ctx, File in, File out, String rvcId, float semitones) {
        return convert(ctx, in, out, rvcId, semitones, null);
    }

    /**
     * 带进度和取消的版本。失败会自动清掉音色会话再重试一次（第二遍改用更短分段），
     * 两种情况都覆盖：偶发 ONNX 推理异常、长句边界异常。
     */
    public static boolean convert(Context ctx, File in, File out, String rvcId, float semitones, Progress progress) {
        if (ctx == null || in == null || out == null || rvcId == null || rvcId.isEmpty()) {
            rememberError("参数无效");
            return false;
        }
        if (progress != null) progress.onProgress(0.01f, "加载音色模型");
        synchronized (CONVERT_LOCK) {
            if (cancelled(progress)) return false;
            rememberError("");
            boolean ok = false;
            String firstErr = "";
            String err = "";
            try {
                ok = convertOnce(ctx, in, out, rvcId, semitones, progress, MAX_SEG_SEC);
            } catch (Throwable t) {
                err = brief(t);
                firstErr = err;
                android.util.Log.w(TAG, "RVC convert failed: " + t);
            }
            if (!ok && !cancelled(progress)) {
                // 第一次失败：清掉可能状态异常的音色会话，缩短分段再试一次（1.9.6：6s 段 → 3s 段）。
                try { closeVoiceSession(); } catch (Throwable ignored) {}
                try { System.gc(); } catch (Throwable ignored) {}
                if (progress != null) progress.onProgress(0.02f, "重新加载音色，重试合成…");
                try {
                    ok = convertOnce(ctx, in, out, rvcId, semitones, progress, 3);
                } catch (Throwable t) {
                    String e2 = brief(t);
                    err = firstErr.isEmpty() ? e2 : (firstErr + " → " + e2);
                    android.util.Log.w(TAG, "RVC convert retry failed: " + t);
                }
            }
            if (ok) {
                rememberError("");
                if (progress != null) progress.onProgress(1f, "合成完成");
            } else if (!cancelled(progress)) {
                if (err.isEmpty()) err = firstErr.isEmpty() ? "未知错误" : firstErr;
                rememberError(err);
            }
            return ok;
        }
    }

    private static boolean cancelled(Progress p) {
        return p != null && p.isCancelled();
    }

    private static boolean convertOnce(Context ctx, File in, File out, String rvcId, float semitones,
                                       Progress progress, int maxSegSec) throws Exception {
        File tmp = new File(out.getAbsolutePath() + ".part.wav");
        try {
            if (cancelled(progress)) return false;
            ensureBase(ctx);
            if (progress != null) progress.onProgress(0.04f, "加载音色模型");
            OrtSession voice = openVoice(ctx, rvcId);
            int L = outFramesOf(ctx, rvcId);

            float[] raw;
            int srIn;
            if (isWav(in)) {
                Wav w = readWav(in);
                raw = w.samples;
                srIn = w.sampleRate;
            } else {
                Pcm p = decodeMedia(in);
                raw = p.samples;
                srIn = p.sampleRate;
            }
            if (raw == null || raw.length < 400 || srIn <= 0) throw new IllegalStateException("音频解码为空（" + (raw == null ? 0 : raw.length) + "）");
            if (cancelled(progress)) return false;
            if (progress != null) progress.onProgress(0.08f, "分析音高");

            float[] x16 = resample(raw, srIn, SR16);
            if (x16.length < 400) throw new IllegalStateException("音频太短");
            // 1.9.6：合成速度优化——先切掉 TTS 开头 / 结尾的静音，RVC 的窗口数（= 推理次数）会明显减少。
            x16 = trimSilence(x16, SR16);

            // 先切段，知道总段数才能给出真实进度。
            java.util.ArrayList<float[]> segs = new java.util.ArrayList<>();
            int maxSeg = maxSegSec * SR16;
            int pos = 0;
            while (pos < x16.length) {
                int end = Math.min(x16.length, pos + maxSeg);
                if (end < x16.length) end = findQuietSplit(x16, pos + Math.min(maxSeg, (int) (maxSegSec * 0.8f * SR16)), end);
                if (end <= pos + 400) end = Math.min(x16.length, pos + maxSeg);
                float[] seg = new float[end - pos];
                System.arraycopy(x16, pos, seg, 0, seg.length);
                segs.add(seg);
                pos = end;
            }
            if (segs.isEmpty()) throw new IllegalStateException("音频切段失败");

            FloatList all = new FloatList(Math.max(1024, x16.length * 3));
            int produced = 0;
            int skipped = 0;
            for (int i = 0; i < segs.size(); i++) {
                if (cancelled(progress)) return false;
                float base = 0.12f + 0.80f * (i / (float) segs.size());
                float span = 0.80f / segs.size();
                String stage = "本机合成音色 · " + (i + 1) + "/" + segs.size();
                float[] conv = convertSegment(voice, segs.get(i), semitones, L, progress, base, span, stage);
                if (conv == null) {
                    if (cancelled(progress)) return false;
                    // 1.9.6：某一段是纯静音 / 没有有效语音时只跳过这一段，不再整段重来。
                    skipped++;
                    continue;
                }
                all.addAll(conv);
                produced++;
            }
            if (cancelled(progress)) return false;
            if (produced == 0) throw new IllegalStateException("没有合成出有效语音（" + segs.size() + " 段全部为空）");
            float[] y = all.toArray();
            if (y.length < 480) throw new IllegalStateException("合成结果过短");
            if (progress != null) progress.onProgress(0.95f, "生成音频");
            if (tmp.exists()) tmp.delete();
            writeWav(tmp, y, SR_OUT);
            if (out.exists()) out.delete();
            if (tmp.renameTo(out)) return true;
            copyFile(tmp, out);
            tmp.delete();
            return out.isFile() && out.length() > 480;
        } catch (Throwable t) {
            try { if (tmp.exists()) tmp.delete(); } catch (Throwable ignored) {}
            throw t;
        }
    }

    private static float[] convertSegment(OrtSession voice, float[] x16, float semitones, int L) throws Exception {
        return convertSegment(voice, x16, semitones, L, null, 0f, 1f, "");
    }

    private static float[] convertSegment(OrtSession voice, float[] x16, float semitones, int L,
                                          Progress cb, float pBase, float pSpan, String stage) throws Exception {
        if (cancelled(cb)) return null;
        int n = x16.length;
        long[] fShape = new long[]{1, n};
        long[] cShape = new long[]{1, n, 1};
        OnnxTensor hIn = OnnxTensor.createTensor(env, FloatBuffer.wrap(x16), fShape);
        OnnxTensor fIn = OnnxTensor.createTensor(env, FloatBuffer.wrap(x16), cShape);
        float[][] feat;
        float[] f0;
        try {
            if (cb != null) cb.onProgress(pBase + pSpan * 0.05f, stage + " · 提取语音特征");
            OrtSession.Result hr = hubert.run(java.util.Collections.singletonMap("input_values", hIn));
            try {
                OnnxTensor ht = (OnnxTensor) hr.get(0);
                long[] sh = ht.getInfo().getShape();
                int t50 = (int) sh[1];
                int dim = (int) sh[2];
                FloatBuffer fb = ht.getFloatBuffer();
                feat = new float[t50][dim];
                for (int i = 0; i < t50; i++) fb.get(feat[i]);
            } finally {
                hr.close();
            }
            if (cancelled(cb)) return null;
            if (cb != null) cb.onProgress(pBase + pSpan * 0.10f, stage + " · 分析音高");
            OrtSession.Result fr = fcpe.run(java.util.Collections.singletonMap("audio", fIn));
            try {
                OnnxTensor ft = (OnnxTensor) fr.get(0);
                long[] sh = ft.getInfo().getShape();
                int tf = (int) sh[1];
                FloatBuffer fb = ft.getFloatBuffer();
                f0 = new float[tf];
                for (int i = 0; i < tf; i++) {
                    float v = fb.get();
                    if (Float.isNaN(v) || Float.isInfinite(v) || v < 0f) v = 0f;
                    if (v > 1200f) v = 1200f;
                    f0[i] = v;
                }
            } finally {
                fr.close();
            }
        } finally {
            hIn.close();
            fIn.close();
        }

        int t100 = f0.length;
        if (t100 < 4 || feat.length == 0) return null;
        int dim = feat[0].length;
        if (dim != 768) throw new IllegalStateException("仅支持 RVC v2（768 维 HuBERT）音色");
        float[][] up = new float[t100][dim];
        for (int i = 0; i < t100; i++) {
            int src = Math.min(feat.length - 1, i >> 1);
            System.arraycopy(feat[src], 0, up[i], 0, dim);
        }

        long[] pitch = new long[T];
        float[] pitchf = new float[T];
        float[] phone = new float[T * dim];
        double logA = Math.log(1.0714285714285714d) * 1127.0d;
        double logB = Math.log(2.571428571428571d) * 1127.0d;
        float pow = (float) Math.pow(2.0d, semitones / 12.0d);

        int outStart = 0;
        int step = Math.max(1, L - XFADE_FRAMES);
        int fade = XFADE_FRAMES * HOP;
        float[] acc = new float[t100 * HOP];
        float[] wsum = new float[t100 * HOP];

        while (outStart < t100) {
            if (cancelled(cb)) return null;
            if (cb != null) {
                float done = Math.min(1f, outStart / (float) Math.max(1, t100));
                cb.onProgress(pBase + pSpan * (0.12f + 0.88f * done), stage);
            }
            int winStart = outStart - (T - L);
            for (int i = 0; i < T; i++) {
                int fi = Math.max(0, Math.min(t100 - 1, winStart + i));
                System.arraycopy(up[fi], 0, phone, i * dim, dim);
                float hz = f0[fi] * pow;
                float pf = hz;
                float pitchVal;
                if (hz > 0f) {
                    double lg = Math.log((hz / 700f) + 1.0d) * 1127.0d;
                    double v = ((lg - logA) * 254.0d) / (logB - logA) + 1.0d;
                    pitchVal = (float) Math.max(1.0d, Math.min(255.0d, v));
                } else {
                    pitchVal = 1f;
                    pf = 0f;
                }
                pitch[i] = Math.round(pitchVal);
                if (pitch[i] < 1) pitch[i] = 1;
                if (pitch[i] > 255) pitch[i] = 255;
                pitchf[i] = pf;
            }

            OnnxTensor tp = OnnxTensor.createTensor(env, FloatBuffer.wrap(phone), new long[]{1, T, dim});
            OnnxTensor tpi = OnnxTensor.createTensor(env, LongBuffer.wrap(pitch), new long[]{1, T});
            OnnxTensor tpf = OnnxTensor.createTensor(env, FloatBuffer.wrap(pitchf), new long[]{1, T});
            float[] wa;
            try {
                Map<String, OnnxTensor> feed = new HashMap<>();
                feed.put("phone", tp);
                feed.put("pitch", tpi);
                feed.put("pitchf", tpf);
                // 1.9.6：单窗口偶发推理异常时先在本窗口重试一次，不用整段重来。
                OrtSession.Result rr = null;
                Throwable last = null;
                for (int attempt = 0; attempt < 2 && rr == null; attempt++) {
                    try {
                        rr = voice.run(feed);
                    } catch (Throwable t) {
                        last = t;
                        if (attempt == 0) { try { Thread.sleep(25); } catch (InterruptedException ignored) {} }
                    }
                }
                if (rr == null) {
                    if (last instanceof Exception) throw (Exception) last;
                    throw new RuntimeException(last);
                }
                try {
                    OnnxTensor ot = (OnnxTensor) rr.get(0);
                    FloatBuffer fb = ot.getFloatBuffer();
                    wa = new float[fb.remaining()];
                    fb.get(wa);
                } finally {
                    rr.close();
                }
            } finally {
                tp.close();
                tpi.close();
                tpf.close();
            }
            if (wa.length == 0) return null;

            int oa = outStart * HOP;
            int count = Math.min(wa.length, acc.length - oa);
            for (int i = 0; i < count; i++) {
                float w = 1f;
                if (outStart > 0 && i < fade) w = i / (float) fade;
                if (outStart + L < t100 && i >= count - fade) {
                    float w2 = (count - 1 - i) / (float) fade;
                    if (w2 < w) w = w2;
                }
                if (w < 0f) w = 0f;
                acc[oa + i] += wa[i] * w;
                wsum[oa + i] += w;
            }
            outStart += step;
        }

        float peak = 0f;
        for (int i = 0; i < acc.length; i++) {
            if (wsum[i] > 1e-4f) {
                acc[i] /= wsum[i];
                float a = Math.abs(acc[i]);
                if (a > peak) peak = a;
            } else {
                acc[i] = 0f;
            }
        }
        if (peak > 1e-5f) {
            float g = 0.92f / peak;
            for (int i = 0; i < acc.length; i++) acc[i] *= g;
        }
        // 去掉首尾 8 ms 可能的边缘杂音
        int edge = Math.min(acc.length / 4, (int) (0.008f * SR_OUT));
        for (int i = 0; i < edge; i++) {
            float w = i / (float) edge;
            acc[i] *= w;
            acc[acc.length - 1 - i] *= w;
        }
        return acc;
    }

    /** 1.9.6：切掉首尾静音（保留 60~100 ms 余量），减少后面无意义的 RVC 窗口推理次数。 */
    private static float[] trimSilence(float[] x, int sr) {
        if (x == null || x.length < 1600) return x;
        int win = Math.max(80, sr / 50); // 20 ms 一帧
        int frames = x.length / win;
        if (frames < 4) return x;
        float peak = 0f;
        float[] rms = new float[frames];
        for (int f = 0; f < frames; f++) {
            double e = 0;
            int off = f * win;
            for (int i = 0; i < win; i++) { float v = x[off + i]; e += v * v; }
            rms[f] = (float) Math.sqrt(e / win);
            if (rms[f] > peak) peak = rms[f];
        }
        if (peak < 1e-4f) return x;
        float th = Math.max(0.0035f, peak * 0.035f);
        int first = -1, last = -1;
        for (int f = 0; f < frames; f++) {
            if (rms[f] >= th) { if (first < 0) first = f; last = f; }
        }
        if (first < 0 || last < 0) return x;
        int start = Math.max(0, first * win - (int) (0.06f * sr));
        int end = Math.min(x.length, (last + 1) * win + (int) (0.10f * sr));
        if (end - start < 1600) return x;
        return java.util.Arrays.copyOfRange(x, start, end);
    }

    private static int findQuietSplit(float[] x, int from, int to) {
        from = Math.max(0, from);
        to = Math.min(x.length, to);
        if (to - from < 1600) return to;
        int win = 320; // 20 ms
        int best = to - win;
        double bestE = Double.MAX_VALUE;
        for (int i = from; i + win <= to; i += 160) {
            double e = 0;
            for (int j = 0; j < win; j++) e += x[i + j] * x[i + j];
            if (e < bestE) { bestE = e; best = i + win / 2; }
        }
        return Math.max(from + 800, Math.min(to, best));
    }

    /** 线性重采样，足够 TTS 16 kHz 预处理使用；输出/输入相同则原样返回。 */
    static float[] resample(float[] in, int srIn, int srOut) {
        if (srIn == srOut) return in;
        int outLen = (int) Math.max(1, Math.round(in.length * (double) srOut / srIn));
        float[] out = new float[outLen];
        double step = srIn / (double) srOut;
        for (int i = 0; i < outLen; i++) {
            double p = i * step;
            int a = (int) p;
            double f = p - a;
            float v0 = in[Math.min(in.length - 1, a)];
            float v1 = in[Math.min(in.length - 1, a + 1)];
            out[i] = (float) (v0 + (v1 - v0) * f);
        }
        return out;
    }

    // ---- WAV / MP3 decode -------------------------------------------------

    private static boolean isWav(File f) {
        try {
            RandomAccessFile raf = new RandomAccessFile(f, "r");
            byte[] b = new byte[12];
            int r = raf.read(b);
            raf.close();
            return r == 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                    && b[8] == 'W' && b[9] == 'A' && b[10] == 'V' && b[11] == 'E';
        } catch (Exception e) { return false; }
    }

    private static final class Wav {
        float[] samples;
        int sampleRate;
    }

    private static Wav readWav(File f) throws Exception {
        RandomAccessFile raf = new RandomAccessFile(f, "r");
        try {
            byte[] head = new byte[12];
            raf.readFully(head);
            int fmt = 1, ch = 1, sr = 16000, bits = 16;
            byte[] data = null;
            byte[] ch4 = new byte[4];
            while (raf.getFilePointer() + 8 <= raf.length()) {
                raf.readFully(ch4);
                String id = new String(ch4, "US-ASCII");
                raf.readFully(ch4);
                int size = (ch4[0] & 0xFF) | ((ch4[1] & 0xFF) << 8) | ((ch4[2] & 0xFF) << 16) | ((ch4[3] & 0xFF) << 24);
                if (size < 0) break;
                long next = raf.getFilePointer() + size + (size & 1);
                if ("fmt ".equals(id)) {
                    byte[] b = new byte[Math.min(size, 40)];
                    raf.readFully(b);
                    ByteBuffer bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);
                    fmt = bb.getShort() & 0xFFFF;
                    ch = Math.max(1, bb.getShort() & 0xFFFF);
                    sr = bb.getInt();
                    bb.getInt();
                    bb.getShort();
                    bits = bb.getShort() & 0xFFFF;
                } else if ("data".equals(id)) {
                    int len = (int) Math.min(size, raf.length() - raf.getFilePointer());
                    data = new byte[len];
                    raf.readFully(data);
                    break;
                }
                raf.seek(Math.min(next, raf.length()));
            }
            if (data == null) throw new IllegalStateException("WAV 无音频数据");
            int bytesPer = bits / 8;
            if (bytesPer <= 0 || ch <= 0) throw new IllegalStateException("WAV 格式不支持");
            int frames = data.length / (bytesPer * ch);
            float[] out = new float[frames];
            ByteBuffer bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
            for (int i = 0; i < frames; i++) {
                float sum = 0;
                for (int c = 0; c < ch; c++) {
                    float v;
                    if (fmt == 3 && bits == 32) {
                        v = bb.getFloat();
                    } else if (bits == 16) {
                        v = bb.getShort() / 32768f;
                    } else if (bits == 24) {
                        int b0 = bb.get() & 0xFF, b1 = bb.get() & 0xFF, b2 = bb.get();
                        int s = (b2 << 16) | (b1 << 8) | b0;
                        v = s / 8388608f;
                    } else if (bits == 8) {
                        v = ((bb.get() & 0xFF) - 128) / 128f;
                    } else if (bits == 32) {
                        v = bb.getInt() / 2147483648f;
                    } else {
                        throw new IllegalStateException("WAV 位深不支持：" + bits);
                    }
                    sum += v;
                }
                out[i] = sum / ch;
            }
            Wav w = new Wav();
            w.samples = out;
            w.sampleRate = sr;
            return w;
        } finally {
            raf.close();
        }
    }

    private static final class Pcm {
        float[] samples;
        int sampleRate;
    }

    /** 用系统 MediaCodec 把 mp3 / m4a / ogg 解成单声道 PCM float。 */
    private static Pcm decodeMedia(File f) throws Exception {
        MediaExtractor ex = new MediaExtractor();
        MediaCodec codec = null;
        try {
            ex.setDataSource(f.getAbsolutePath());
            int track = -1;
            MediaFormat fmt = null;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat mf = ex.getTrackFormat(i);
                String mime = mf.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    track = i;
                    fmt = mf;
                    break;
                }
            }
            if (track < 0 || fmt == null) throw new IllegalStateException("无音轨");
            ex.selectTrack(track);
            String mime = fmt.getString(MediaFormat.KEY_MIME);
            codec = MediaCodec.createDecoderByType(mime);
            codec.configure(fmt, null, null, 0);
            codec.start();

            int sr = fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE) ? fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) : 44100;
            int ch = fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT) ? fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : 2;
            FloatList out = new FloatList(1 << 16);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inputDone = false, outputDone = false;
            boolean pcmFloat = false;
            try { pcmFloat = fmt.getInteger("pcm-encoding") == 4; } catch (Throwable ignored) {}
            long safety = System.currentTimeMillis() + 60000;
            while (!outputDone) {
                if (System.currentTimeMillis() > safety) throw new IllegalStateException("解码超时");
                if (!inputDone) {
                    int inIdx = codec.dequeueInputBuffer(10000);
                    if (inIdx >= 0) {
                        ByteBuffer ib = codec.getInputBuffer(inIdx);
                        int size = ex.readSampleData(ib, 0);
                        if (size < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            long ts = ex.getSampleTime();
                            codec.queueInputBuffer(inIdx, 0, size, ts, 0);
                            ex.advance();
                        }
                    }
                }
                int outIdx = codec.dequeueOutputBuffer(info, 10000);
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat of = codec.getOutputFormat();
                    if (of.containsKey(MediaFormat.KEY_SAMPLE_RATE)) sr = of.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    if (of.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) ch = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    try { pcmFloat = of.getInteger("pcm-encoding") == 4; } catch (Throwable ignored) {}
                    continue;
                }
                if (outIdx >= 0) {
                    ByteBuffer ob = codec.getOutputBuffer(outIdx);
                    if (ob != null && info.size > 0) {
                        int sampleBytes = pcmFloat ? 4 : 2;
                        int chn = Math.max(1, ch);
                        int frames = info.size / (sampleBytes * chn);
                        if (frames > 0 && info.offset >= 0 && info.offset + frames * sampleBytes * chn <= ob.capacity()) {
                            ob.order(ByteOrder.LITTLE_ENDIAN);
                            ob.position(info.offset);
                            ob.limit(info.offset + frames * sampleBytes * chn);
                            for (int i = 0; i < frames; i++) {
                                float s = 0;
                                for (int c = 0; c < chn; c++) {
                                    s += pcmFloat ? ob.getFloat() : ob.getShort() / 32768f;
                                }
                                out.add(s / chn);
                            }
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true;
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
                    // wait for EOS
                    Thread.sleep(5);
                }
            }
            Pcm p = new Pcm();
            p.samples = out.toArray();
            p.sampleRate = sr;
            return p;
        } finally {
            try { ex.release(); } catch (Exception ignored) {}
            if (codec != null) {
                try { codec.stop(); } catch (Exception ignored) {}
                try { codec.release(); } catch (Exception ignored) {}
            }
        }
    }

    private static void writeWav(File f, float[] samples, int sr) throws Exception {
        int dataLen = samples.length * 2;
        BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(f), 1 << 16);
        try {
            out.write(new byte[]{'R', 'I', 'F', 'F'});
            writeLe32(out, 36 + dataLen);
            out.write(new byte[]{'W', 'A', 'V', 'E', 'f', 'm', 't', ' '});
            writeLe32(out, 16);
            writeLe16(out, 1);
            writeLe16(out, 1);
            writeLe32(out, sr);
            writeLe32(out, sr * 2);
            writeLe16(out, 2);
            writeLe16(out, 16);
            out.write(new byte[]{'d', 'a', 't', 'a'});
            writeLe32(out, dataLen);
            byte[] buf = new byte[1 << 16];
            int p = 0;
            while (p < samples.length) {
                int n = Math.min(buf.length / 2, samples.length - p);
                for (int i = 0; i < n; i++) {
                    float v = Math.max(-1f, Math.min(1f, samples[p + i]));
                    int s = (int) (v * 32767f);
                    buf[i * 2] = (byte) (s & 0xFF);
                    buf[i * 2 + 1] = (byte) ((s >> 8) & 0xFF);
                }
                out.write(buf, 0, n * 2);
                p += n;
            }
            out.flush();
        } finally {
            try { out.close(); } catch (Exception ignored) {}
        }
    }

    private static void writeLe16(BufferedOutputStream o, int v) throws Exception {
        o.write(v & 0xFF); o.write((v >> 8) & 0xFF);
    }

    private static void writeLe32(BufferedOutputStream o, int v) throws Exception {
        o.write(v & 0xFF); o.write((v >> 8) & 0xFF); o.write((v >> 16) & 0xFF); o.write((v >> 24) & 0xFF);
    }

    private static final class FloatList {
        private float[] a;
        private int n;
        FloatList(int cap) { a = new float[Math.max(16, cap)]; }
        void add(float v) {
            if (n == a.length) {
                float[] b = new float[a.length * 2];
                System.arraycopy(a, 0, b, 0, n);
                a = b;
            }
            a[n++] = v;
        }
        void addAll(float[] v) {
            if (n + v.length > a.length) {
                float[] b = new float[Math.max(a.length * 2, n + v.length)];
                System.arraycopy(a, 0, b, 0, n);
                a = b;
            }
            System.arraycopy(v, 0, a, n, v.length);
            n += v.length;
        }
        float[] toArray() {
            float[] b = new float[n];
            System.arraycopy(a, 0, b, 0, n);
            return b;
        }
    }
}