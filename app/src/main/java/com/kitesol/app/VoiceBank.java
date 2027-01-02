package com.kitesol.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.audiofx.Equalizer;
import android.media.audiofx.PresetReverb;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.text.TextUtils;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * 声音系统。应用本身不带任何可调音色预设：所有音色都由玩家自己捏，
 * 或通过 KITE-VOICE 模板分享码导入。参数模型参考 MicMask 普通变声的
 * 音高 + 一组音色旋钮，再映射到朗读链路的语速 / 音量 / 5 段均衡 / 混响。
 */
public final class VoiceBank {

    public static final String CODE_PREFIX = "KITE-VOICE:";
    static final String PREF_KEY = "voice_templates";
    static final String PREF_LAST = "voice_last_template";

    private VoiceBank() {}

    /**
     * 1.9.6：记住最近一次「使用 / 应用」的音色模板。
     * 回到对话页、新建对话时都默认用这个模板；选回「原声」时清掉。
     */
    public static void markLastUsed(Context c, Mix m) {
        if (c == null) return;
        String id = (m != null && m.enabled && !m.neutral && m.hasRvc() && m.rvcId != null && !m.rvcId.isEmpty())
                || (m != null && m.enabled && !m.neutral && m.templateId != null && !m.templateId.isEmpty())
                ? (m.templateId == null ? "" : m.templateId) : "";
        try {
            c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).edit()
                    .putString(PREF_LAST, id).apply();
        } catch (Throwable ignored) {}
    }

    /** 新建角色 / 新对话的默认声音：最近一次使用过的模板（模型还在的话），否则原声。 */
    public static Mix defaultMix(Context c) {
        Mix out = new Mix();
        if (c == null) return out;
        try {
            String id = c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).getString(PREF_LAST, "");
            if (id == null || id.isEmpty()) return out;
            Template t = Library.find(c, id);
            if (t == null) return out;
            if (t.isRvc() && !RvcEngine.hasVoice(c, t.rvcId)) return out;
            out.apply(t);
        } catch (Throwable ignored) {}
        return out;
    }

    /** 一条手搓音色的全部可调参数。 */
    public static final class Tone {
        public int pitch = 100;       // 50..150 %
        public int rate = 100;        // 50..150 %
        public int volume = 100;      // 40..100 %
        public int depth = 0;         // 厚度（低频） -6..6 dB
        public int clarity = 0;       // 清晰度（中频） -6..6 dB
        public int brightness = 0;    // 明亮度（高频） -6..6 dB
        public int deMuffle = 0;      // 去闷（低切） 0..100
        public int husky = 0;         // 沙哑（毛边激励） 0..100
        public int space = 0;         // 空间感（混响） 0..100

        public Tone copy() {
            Tone t = new Tone();
            t.pitch = pitch; t.rate = rate; t.volume = volume;
            t.depth = depth; t.clarity = clarity; t.brightness = brightness;
            t.deMuffle = deMuffle; t.husky = husky; t.space = space;
            return t;
        }

        public Tone clamped() {
            Tone t = copy();
            t.pitch = clampInt(t.pitch, 50, 150);
            t.rate = clampInt(t.rate, 50, 150);
            t.volume = clampInt(t.volume, 40, 100);
            t.depth = clampInt(t.depth, -6, 6);
            t.clarity = clampInt(t.clarity, -6, 6);
            t.brightness = clampInt(t.brightness, -6, 6);
            t.deMuffle = clampInt(t.deMuffle, 0, 100);
            t.husky = clampInt(t.husky, 0, 100);
            t.space = clampInt(t.space, 0, 100);
            return t;
        }

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("pitch", pitch).put("rate", rate).put("volume", volume)
                        .put("depth", depth).put("clarity", clarity).put("brightness", brightness)
                        .put("deMuffle", deMuffle).put("husky", husky).put("space", space);
            } catch (Exception ignored) {}
            return o;
        }

        public static Tone fromJson(JSONObject o) {
            Tone t = new Tone();
            if (o == null) return t;
            t.pitch = o.optInt("pitch", 100);
            t.rate = o.optInt("rate", 100);
            t.volume = o.optInt("volume", 100);
            t.depth = o.optInt("depth", 0);
            t.clarity = o.optInt("clarity", 0);
            t.brightness = o.optInt("brightness", 0);
            t.deMuffle = o.optInt("deMuffle", 0);
            t.husky = o.optInt("husky", 0);
            t.space = o.optInt("space", 0);
            return t.clamped();
        }

        /** 五个锚点（约 200 / 500 / 1200 / 2500 / 5000 Hz）上的 dB 增益。 */
        public float[] eqCurve() {
            float d = depth;
            float c = clarity;
            float b = brightness;
            float cut = deMuffle / 100f * 6f;
            float h = husky / 100f;
            float[] y = new float[5];
            y[0] = d - cut;
            y[1] = d * 0.35f + c * 0.55f - cut * 0.5f - h * 1.8f;
            y[2] = c + h * 3.2f;
            y[3] = b * 0.55f + c * 0.2f + h * 2.4f;
            y[4] = b - h * 0.3f;
            for (int i = 0; i < 5; i++) y[i] = Math.max(-12f, Math.min(12f, y[i]));
            return y;
        }

        public boolean isFlat() {
            for (float v : eqCurve()) if (Math.abs(v) > 0.02f) return false;
            return space <= 0;
        }

        public short reverbPreset() {
            if (space <= 0) return PresetReverb.PRESET_NONE;
            if (space <= 25) return PresetReverb.PRESET_SMALLROOM;
            if (space <= 50) return PresetReverb.PRESET_MEDIUMROOM;
            if (space <= 75) return PresetReverb.PRESET_MEDIUMHALL;
            return PresetReverb.PRESET_LARGEHALL;
        }

        public String summary() {
            return "音高 " + pitch + "% · 语速 " + rate + "% · 音量 " + volume + "%"
                    + " · 厚 " + signed(depth) + " · 清 " + signed(clarity) + " · 亮 " + signed(brightness)
                    + " · 闷 " + deMuffle + " · 沙 " + husky + " · 空 " + space;
        }

        private static String signed(int v) { return (v > 0 ? "+" : "") + v; }
    }

    /** 玩家保存的音色模板，可导出成一段分享码。 */
    public static final class Template {
        public String id;
        public String name;
        public Tone tone;
        /** 非空表示这是导入进来的 RVC 神经音色（模型文件在 rvc_voices/<id>/model.onnx）。 */
        public String rvcId = "";
        public String rvcNote = "";
        /** RVC 调试参数：变调半音（-12..+12），跟着模板一起保存。 */
        public int rvcPitch = 0;

        public Template(String id, String name, Tone tone) {
            this(id, name, tone, "");
        }

        public Template(String id, String name, Tone tone, String rvcId) {
            this.id = id == null ? "" : id;
            this.name = name == null ? "" : name.trim();
            this.tone = tone == null ? new Tone() : tone.clamped();
            this.rvcId = rvcId == null ? "" : rvcId;
        }

        public boolean isRvc() { return rvcId != null && !rvcId.isEmpty(); }

        public Template copy() {
            Template t = new Template(id, name, tone.copy(), rvcId);
            t.rvcNote = rvcNote;
            t.rvcPitch = clampInt(rvcPitch, -12, 12);
            return t;
        }

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("v", 1).put("id", id).put("name", name).put("tone", tone.toJson());
                if (isRvc()) o.put("rvc", rvcId).put("rvcNote", rvcNote == null ? "" : rvcNote)
                        .put("rvcPitch", clampInt(rvcPitch, -12, 12));
            } catch (Exception ignored) {}
            return o;
        }

        public String shareCode() {
            byte[] bytes = toJson().toString().getBytes(StandardCharsets.UTF_8);
            return CODE_PREFIX + Base64.encodeToString(bytes, Base64.NO_WRAP | Base64.URL_SAFE);
        }
    }

    /** 模板库：只保存玩家手搓 / 导入的模板，初始为空。 */
    public static final class Library {
        private Library() {}

        public static List<Template> all(Context c) {
            List<Template> out = new ArrayList<>();
            SharedPreferences sp = c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE);
            String raw = sp.getString(PREF_KEY, "[]");
            try {
                JSONArray a = new JSONArray(raw);
                for (int i = 0; i < a.length(); i++) {
                    Template t = fromJson(a.optJSONObject(i));
                    if (t != null) out.add(t);
                }
            } catch (Exception ignored) {}
            return out;
        }

        public static void write(Context c, List<Template> list) {
            JSONArray a = new JSONArray();
            for (Template t : list) a.put(t.toJson());
            c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).edit()
                    .putString(PREF_KEY, a.toString()).apply();
        }

        /** 保存新建或更新的模板；重名自动加 (2)(3)，返回带最终 id 与名字的模板。 */
        public static Template save(Context c, Template t) {
            if (t == null) return null;
            List<Template> list = all(c);
            if (TextUtils.isEmpty(t.id)) t.id = newId();
            t.name = safeName(t.name);
            t.tone = t.tone.clamped();
            boolean found = false;
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).id.equals(t.id)) {
                    t.name = uniqueName(list, t.name, t.id);
                    list.set(i, t);
                    found = true;
                    break;
                }
            }
            if (!found) {
                t.name = uniqueName(list, t.name, null);
                list.add(t);
            }
            write(c, list);
            return t;
        }

        public static void delete(Context c, String id) {
            List<Template> list = all(c);
            for (int i = list.size() - 1; i >= 0; i--) {
                if (list.get(i).id.equals(id)) {
                    Template gone = list.remove(i);
                    if (gone != null && gone.isRvc()) {
                        // 只删不再被任何模板引用的模型文件
                        boolean stillUsed = false;
                        for (Template t : list) if (gone.rvcId.equals(t.rvcId)) { stillUsed = true; break; }
                        if (!stillUsed) RvcImporter.deleteVoice(c, gone.rvcId);
                    }
                }
            }
            write(c, list);
        }

        public static Template find(Context c, String id) {
            if (TextUtils.isEmpty(id)) return null;
            for (Template t : all(c)) if (t.id.equals(id)) return t;
            return null;
        }

        public static String uniqueName(Context c, String base) {
            return uniqueName(all(c), base, null);
        }

        private static String uniqueName(List<Template> list, String base, String excludeId) {
            String n = safeName(base);
            boolean clash = false;
            for (Template t : list) {
                if (excludeId != null && t.id.equals(excludeId)) continue;
                if (t.name.equals(n)) { clash = true; break; }
            }
            if (!clash) return n;
            for (int k = 2; k < 1000; k++) {
                String candidate = n + "(" + k + ")";
                clash = false;
                for (Template t : list) {
                    if (excludeId != null && t.id.equals(excludeId)) continue;
                    if (t.name.equals(candidate)) { clash = true; break; }
                }
                if (!clash) return candidate;
            }
            return n + "(" + System.currentTimeMillis() % 1000 + ")";
        }

        /** 解析分享码并直接加入模板库；不合法或没有分享码时返回 null。 */
        public static Template importCode(Context c, String text) {
            Template t = parseShareCode(text);
            if (t == null) return null;
            t.id = newId();
            t.name = uniqueName(all(c), t.name, null);
            List<Template> list = all(c);
            list.add(t);
            write(c, list);
            return t;
        }

        private static String safeName(String s) {
            String n = s == null ? "" : s.trim();
            if (n.isEmpty()) n = "我的音色";
            if (n.length() > 24) n = n.substring(0, 24);
            return n;
        }

        private static String newId() {
            return "v" + Long.toString(System.currentTimeMillis(), 36)
                    + Integer.toString((int) (Math.random() * 46656), 36);
        }
    }

    private static Template fromJson(JSONObject o) {
        if (o == null) return null;
        String name = o.optString("name", "").trim();
        if (name.isEmpty()) return null;
        if (name.length() > 24) name = name.substring(0, 24);
        String id = o.optString("id", "");
        Tone tone = Tone.fromJson(o.optJSONObject("tone"));
        Template t = new Template(id, name, tone, o.optString("rvc", ""));
        t.rvcNote = o.optString("rvcNote", "");
        t.rvcPitch = clampInt(o.optInt("rvcPitch", 0), -12, 12);
        return t;
    }

    /** 支持完整分享文本、只有分享码、或直接贴 JSON。解析失败返回 null。 */
    public static Template parseShareCode(String text) {
        if (text == null) return null;
        String s = text.trim();
        if (s.isEmpty()) return null;
        int at = s.indexOf(CODE_PREFIX);
        if (at >= 0) {
            String body = s.substring(at + CODE_PREFIX.length()).trim();
            int end = 0;
            while (end < body.length() && !Character.isWhitespace(body.charAt(end))) end++;
            body = body.substring(0, end).replaceAll("\\s+", "");
            if (body.isEmpty()) return null;
            byte[] decoded = null;
            try {
                decoded = Base64.decode(body, Base64.URL_SAFE | Base64.NO_WRAP);
            } catch (Exception e1) {
                try {
                    decoded = Base64.decode(body, Base64.DEFAULT);
                } catch (Exception e2) { return null; }
            }
            try {
                return fromJson(new JSONObject(new String(decoded, StandardCharsets.UTF_8)));
            } catch (Exception e) {
                return null;
            }
        }
        if (s.startsWith("{")) {
            try { return fromJson(new JSONObject(s)); } catch (Exception ignored) { return null; }
        }
        return null;
    }

    /** 某个智能体 / 对话当前选用的声音快照。 */
    public static final class Mix {
        public boolean enabled;
        /** 原声直出：不套任何模板、不调音高语速、均衡平直、不加混响。 */
        public boolean neutral;
        public String templateId = "";
        public String templateName = "";
        public String rvcId = "";
        public String rvcNote = "";
        public int rvcPitch = 0;
        public Tone tone = new Tone();

        public Mix copy() {
            Mix m = new Mix();
            m.enabled = enabled; m.neutral = neutral;
            m.templateId = templateId == null ? "" : templateId;
            m.templateName = templateName == null ? "" : templateName;
            m.rvcId = rvcId == null ? "" : rvcId;
            m.rvcNote = rvcNote == null ? "" : rvcNote;
            m.rvcPitch = clampInt(rvcPitch, -12, 12);
            m.tone = tone == null ? new Tone() : tone.copy();
            return m;
        }

        public void apply(Template t) {
            if (t == null) return;
            enabled = true; neutral = false;
            templateId = t.id; templateName = t.name;
            rvcId = t.rvcId == null ? "" : t.rvcId;
            rvcNote = t.rvcNote == null ? "" : t.rvcNote;
            rvcPitch = t.isRvc() ? clampInt(t.rvcPitch, -12, 12) : 0;
            tone = t.tone.copy();
        }

        public void clear() {
            enabled = false; neutral = false;
            templateId = ""; templateName = ""; rvcId = ""; rvcNote = ""; rvcPitch = 0;
            tone = new Tone();
        }

        public boolean hasTemplate() { return !TextUtils.isEmpty(templateName); }

        public boolean hasRvc() { return active() && !TextUtils.isEmpty(rvcId); }

        private boolean active() { return enabled && !neutral; }

        public float outPitch() {
            // RVC 音色的音高由「变调（半音）」控制，TTS 这边保持原调，避免双重变调。
            if (hasRvc()) return 1f;
            return active() ? clamp(tone.pitch / 100f, 0.5f, 1.8f) : 1f;
        }

        public float outRate() {
            return active() ? clamp(tone.rate / 100f, 0.5f, 1.8f) : 1f;
        }

        public float outVolume() {
            return active() ? clamp(tone.volume / 100f, 0.35f, 1f) : 1f;
        }

        public int huskyAmount() { return active() ? tone.husky : 0; }

        public float[] eqCurve() {
            if (!active()) return new float[5];
            return tone.eqCurve();
        }

        public short reverbPreset() {
            if (!active()) return PresetReverb.PRESET_NONE;
            return tone.reverbPreset();
        }

        public String describe() {
            if (!enabled) return "未启用";
            if (neutral) return "原声";
            if (hasRvc()) return templateName;
            if (!hasTemplate()) return "自定义音色";
            return templateName;
        }

        public String detail() {
            if (!enabled) return "未启用 · 点这里自己捏一个音色";
            if (neutral) return "原声直出 · 不修饰，直接听引擎本色";
            if (hasRvc()) return templateName + " · RVC 神经音色" + (rvcPitch == 0 ? "" : " · 变调 " + (rvcPitch > 0 ? "+" : "") + rvcPitch + " 半音");
            return (hasTemplate() ? templateName : "自定义音色") + " · " + tone.summary();
        }

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("on", enabled).put("n", neutral)
                        .put("tid", templateId == null ? "" : templateId)
                        .put("tname", templateName == null ? "" : templateName)
                        .put("rvc", rvcId == null ? "" : rvcId)
                        .put("rvcNote", rvcNote == null ? "" : rvcNote)
                        .put("rvcPitch", clampInt(rvcPitch, -12, 12))
                        .put("tone", tone.toJson());
            } catch (Exception ignored) {}
            return o;
        }

        /**
         * 兼容旧存档：旧版 ids / w 指向的内置音色已经全部删除，
         * 因此只保留“原声”状态，旧预设一律不迁移、不复活。
         */
        public static Mix fromJson(JSONObject o) {
            Mix m = new Mix();
            if (o == null) return m;
            boolean on = o.optBoolean("on", false);
            boolean neutral = o.optBoolean("n", false);
            JSONObject tone = o.optJSONObject("tone");
            if (tone != null) {
                m.tone = Tone.fromJson(tone);
                m.templateId = o.optString("tid", "");
                m.templateName = o.optString("tname", "");
                m.rvcId = o.optString("rvc", "");
                m.rvcNote = o.optString("rvcNote", "");
                m.rvcPitch = clampInt(o.optInt("rvcPitch", 0), -12, 12);
                m.neutral = neutral;
                m.enabled = on;
            } else {
                m.neutral = neutral;
                m.enabled = on && neutral;
            }
            return m;
        }
    }

    /** 创建角色 / 设置里「可选声音」显示的名字：原声，或模板名字（如：纳西达）。 */
    public static String pickerName(Mix m) {
        if (m == null || !m.enabled || m.neutral) return "原声";
        return m.describe();
    }

    /** 给声音选择器用的一行副标题。 */
    public static String pickerNote(Template t) {
        if (t == null) return "";
        if (t.isRvc()) {
            StringBuilder sb = new StringBuilder("RVC 神经音色");
            if (t.rvcPitch != 0) sb.append(" · 变调 ").append(t.rvcPitch > 0 ? "+" : "").append(t.rvcPitch).append(" 半音");
            return sb.toString();
        }
        VoiceBank.Tone tn = t.tone;
        return "手搓模板 · 音高 " + tn.pitch + "% · 语速 " + tn.rate + "%";
    }

    // ---- engine / voice preferences ---------------------------------------
    public static String currentEngine(Context c) {
        return c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE)
                .getString("tts_engine", "");
    }

    public static String currentVoice(Context c) {
        return c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE)
                .getString("tts_voice", "");
    }

    public static void setVoice(Context c, String name) {
        c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).edit()
                .putString("tts_voice", name == null ? "" : name).apply();
    }

    public static void setEngine(Context c, String name) {
        c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).edit()
                .putString("tts_engine", name == null ? "" : name).apply();
    }

    // ---- preview / reading playback ---------------------------------------
    public interface OnProgress {
        /** 合成阶段：fraction 0..1，stage 为当前阶段说明。 */
        void onSynth(float fraction, String stage);
        /** 开始出声播放。 */
        void onPlay();
        /** 播放进度（毫秒），多句拼接时是整段的总进度。 */
        void onPlayPos(long posMs, long durMs);
        /** 全部播放完成。 */
        void onDone();
        /** 本次试听失败（网络 / 合成失败等）。 */
        void onFail(String message);
        /** 附加提示，比如 RVC 失败回退原声。 */
        default void onNotice(String message) {}
    }

    public static final class Preview {
        private final Context ctx;
        private final Handler ui = new Handler(Looper.getMainLooper());
        private TextToSpeech tts;
        private boolean ready;
        private MediaPlayer mp;
        private Equalizer eq;
        private PresetReverb reverb;
        private final java.util.HashMap<Integer, java.io.File> files = new java.util.HashMap<>();
        private final List<String> chunks = new ArrayList<>();
        private Mix mix;
        private int generation;
        private int total;
        private boolean speaking;
        private String pendingText;
        private Mix pendingMix;
        private Runnable onFinish;
        private volatile OnProgress progress;
        private boolean playerStarted;
        private boolean notifiedPlay;
        private boolean playbackLoop;
        private long basePlayedMs;
        private long curDurMs;
        private int tickGen = -1;
        private boolean failureNotified;
        private final java.util.HashSet<Integer> dropped = new java.util.HashSet<>();
        /** 1.9.6：防止同一个 TTS 片段的 onDone / onError 重复回调导致“又合成一次”。 */
        private final java.util.HashSet<String> handledIds = new java.util.HashSet<>();
        /** 1.9.6：整段朗读的纯文本（用于写入 / 命中 RVC 缓存）。 */
        private String lastClean = "";
        /** 1.9.6：播放出错标记。 */
        private boolean playFailed;

        private final Runnable playTicker = new Runnable() {
            @Override public void run() {
                if (!playbackLoop) return;
                long pos = basePlayedMs, dur = basePlayedMs;
                MediaPlayer p = mp;
                if (p != null) {
                    try {
                        int cp = p.getCurrentPosition();
                        int d = p.getDuration();
                        if (d > 0) curDurMs = d;
                        pos = basePlayedMs + Math.max(0, cp);
                        dur = basePlayedMs + Math.max(0, curDurMs);
                    } catch (Exception ignored) {}
                }
                OnProgress l = progress;
                if (tickGen == generation && l != null) l.onPlayPos(pos, dur);
                ui.postDelayed(this, 70);
            }
        };

        public Preview(Context c, Runnable onReady) {
            ctx = c.getApplicationContext();
            String engine = currentEngine(ctx);
            if (OnlineTts.ENGINE.equals(engine) || SherpaTts.ENGINE.equals(engine)) engine = "";
            android.speech.tts.TextToSpeech.OnInitListener init = status -> {
                ready = status == TextToSpeech.SUCCESS;
                if (ready) {
                    tts.setLanguage(Locale.CHINA);
                    applySavedVoice();
                    tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                        @Override public void onStart(String id) {}

                        @Override public void onDone(String id) {
                            final String done = id;
                            ui.post(() -> onChunkDone(done));
                        }

                        @Override public void onError(String id) {
                            final String done = id;
                            ui.post(() -> onChunkDone(done));
                        }
                    });
                    if (pendingText != null) {
                        String t = pendingText;
                        Mix m = pendingMix;
                        pendingText = null;
                        speak(t, m);
                    }
                }
                if (onReady != null) onReady.run();
            };
            tts = engine.isEmpty() ? new TextToSpeech(ctx, init) : new TextToSpeech(ctx, init, engine);
        }

        private void applySavedVoice() {
            String want = currentVoice(ctx);
            if (want.isEmpty() || tts == null) return;
            try {
                for (Voice v : tts.getVoices()) {
                    if (v != null && want.equals(v.getName())) { tts.setVoice(v); return; }
                }
            } catch (Exception ignored) {}
        }

        /** Chinese voices of the active engine, offline ones first. {label, name, offline}. */
        public List<String[]> voiceList() {
            List<String[]> out = new ArrayList<>();
            try {
                if (tts == null) return out;
                for (Voice v : tts.getVoices()) {
                    if (v == null || v.getLocale() == null) continue;
                    String lang = v.getLocale().getLanguage();
                    if (!"zh".equals(lang) && !"cmn".equals(lang)) continue;
                    String label = v.getName();
                    int dash = label.lastIndexOf('-');
                    if (dash > 0) label = label.substring(0, dash) + " · " + v.getLocale().getCountry();
                    out.add(new String[]{label, v.getName(), v.isNetworkConnectionRequired() ? "0" : "1"});
                }
            } catch (Exception ignored) {}
            Collections.sort(out, (a, b) -> b[2].compareTo(a[2]));
            return out;
        }

        public int voiceCount() { return 1; }

        /** Installed synthesisers, system default first. {label, package}. */
        public List<String[]> engineList() {
            List<String[]> out = new ArrayList<>();
            out.add(new String[]{"系统默认", ""});
            try {
                if (tts != null) {
                    for (TextToSpeech.EngineInfo info : tts.getEngines()) {
                        if (info == null || info.name == null) continue;
                        out.add(new String[]{info.label == null ? info.name : info.label, info.name});
                    }
                }
            } catch (Exception ignored) {}
            return out;
        }

        public void onFinish(Runnable r) { onFinish = r; }

        /** 绑定界面的进度条回调；传 null 取消。 */
        public void setOnProgress(OnProgress l) { progress = l; }

        private void notifySynth(int gen, final float frac, final String stage) {
            final OnProgress l = progress;
            if (l == null) return;
            ui.post(() -> { if (gen == generation) l.onSynth(Math.max(0f, Math.min(1f, frac)), stage); });
        }

        private void notifyNotice(int gen, final String msg) {
            final OnProgress l = progress;
            if (l == null) return;
            ui.post(() -> { if (gen == generation) l.onNotice(msg); });
        }

        private void notifyFail(int gen, final String msg) {
            final OnProgress l = progress;
            if (gen == generation) failureNotified = true;
            if (l == null) return;
            ui.post(() -> { if (gen == generation) l.onFail(msg); });
        }

        private void startPlaybackTicker(int gen) {
            tickGen = gen;
            playbackLoop = true;
            ui.removeCallbacks(playTicker);
            ui.postDelayed(playTicker, 60);
            if (!notifiedPlay) {
                notifiedPlay = true;
                final OnProgress l = progress;
                ui.post(() -> { if (gen == generation && l != null) l.onPlay(); });
            }
        }

        public boolean isPlaying() { return speaking; }

        public void stop() {
            generation++;
            speaking = false;
            playbackLoop = false;
            notifiedPlay = false;
            playerStarted = false;
            failureNotified = false;
            playFailed = false;
            handledIds.clear();
            basePlayedMs = 0;
            curDurMs = 0;
            ui.removeCallbacksAndMessages(null);
            ui.removeCallbacks(playTicker);
            if (tts != null) { try { tts.stop(); } catch (Exception ignored) {} }
            releasePlayer();
        }

        public static boolean isOnline(Context c) {
            return OnlineTts.ENGINE.equals(currentEngine(c));
        }

        public static boolean isOfflineNeural(Context c) {
            return SherpaTts.ENGINE.equals(currentEngine(c));
        }

        public void speak(String text, Mix m) {
            // 1.9.6：不管当前是哪个朗读引擎，只要这段文字 + 这个 RVC 音色已经合成过，
            // 就直接播放缓存文件，不再重新跑一遍 TTS + RVC（重复试听更快、也不容易失败）。
            String sysClean = text == null ? "" : text.replaceAll("[（(][^）)]*[）)]", "").trim();
            if (m != null && m.hasRvc() && !sysClean.isEmpty()) {
                java.io.File hit = rvcCacheFile(ctx, m, sysClean, m.outRate());
                if (hit.isFile() && hit.length() > 2000) {
                    stop();
                    final int hitGen = generation;
                    mix = m;
                    lastClean = sysClean;
                    speaking = true;
                    failureNotified = false;
                    playerStarted = false;
                    notifiedPlay = false;
                    playbackLoop = false;
                    notifySynth(hitGen, 0.97f, "读取本机缓存音色…");
                    playOnline(hit, m, hitGen);
                    return;
                }
            }
            if (isOnline(ctx) || isOfflineNeural(ctx)) {
                speakOnline(text, m);
                return;
            }
            if (!ready) { pendingText = text; pendingMix = m; return; }
            stop();
            mix = m == null ? new Mix() : m;
            String clean = sysClean;
            lastClean = clean;
            chunks.clear();
            chunks.addAll(split(clean));
            files.clear();
            dropped.clear();
            playerStarted = false;
            notifiedPlay = false;
            playbackLoop = false;
            basePlayedMs = 0;
            curDurMs = 0;
            total = chunks.size();
            speaking = total > 0;
            if (total == 0) { notifyFail(generation, "没有可朗读的文字"); return; }
            notifySynth(generation, 0.03f, "准备合成语音…");
            synth(0, generation);
        }

        /** Cloud / neural voice: one request per reply, played back with pitch trim and template FX. */
        private void speakOnline(final String text, final Mix m) {
            stop();
            final int gen = generation;
            handledIds.clear();
            failureNotified = false;
            playFailed = false;
            files.clear();
            dropped.clear();
            playerStarted = false;
            notifiedPlay = false;
            playbackLoop = false;
            basePlayedMs = 0;
            curDurMs = 0;
            final String clean = text == null ? "" : text
                    .replaceAll("[（(][^）)]*[）)]", "").replaceAll("[*#>`_]", "").trim();
            lastClean = clean;
            if (clean.isEmpty()) { speaking = false; notifyFail(gen, "没有可朗读的文字"); return; }
            speaking = true;
            notifySynth(gen, 0.03f, "准备合成语音…");
            final float rate = m == null ? 1f : m.outRate();
            final boolean hasRvc = m != null && m.hasRvc();

            // 同一句文本 + 同一个音色 / 变调，直接命中本机缓存，基本零延迟。
            final java.io.File cached = hasRvc ? rvcCacheFile(ctx, m, clean, rate) : null;
            if (cached != null && cached.isFile() && cached.length() > 2000) {
                mix = m;
                notifySynth(gen, 0.97f, "读取本机缓存音色…");
                ui.post(() -> { if (gen == generation && speaking) playOnline(cached, m, gen); });
                return;
            }

            new Thread(() -> {
                boolean neural = isOfflineNeural(ctx);
                java.io.File f = new java.io.File(ctx.getCacheDir(),
                        (neural ? "offline_" + gen + ".wav" : "online_" + gen + ".mp3"));
                String vv = currentVoice(ctx).isEmpty()
                        ? (neural ? "xiaoya" : "std") : currentVoice(ctx);
                notifySynth(gen, 0.06f, neural ? "离线语音合成中…" : "在线语音合成中…");
                boolean ok = synthOnlineOnce(neural, vv, clean, rate, f, gen);
                if (!ok && gen == generation) {
                    // 失败重试一次：网络抖动 / 离线引擎首次初始化都可能一次不成功。
                    try { Thread.sleep(140); } catch (InterruptedException ignored) {}
                    notifySynth(gen, 0.08f, "重试语音合成…");
                    ok = synthOnlineOnce(neural, vv, clean, rate, f, gen);
                }
                final boolean synthOk = ok;
                java.io.File playFile = f;
                boolean rvcFailed = false;
                String rvcError = "";
                if (synthOk && hasRvc) {
                    notifySynth(gen, 0.12f, "本机合成音色…");
                    java.io.File conv = new java.io.File(ctx.getCacheDir(), "rvc_" + gen + ".wav");
                    RvcEngine.Progress rp = new RvcEngine.Progress() {
                        @Override public void onProgress(float frac, String stage) {
                            notifySynth(gen, 0.12f + 0.82f * Math.max(0f, Math.min(1f, frac)),
                                    stage == null || stage.isEmpty() ? "本机合成音色…" : stage);
                        }
                        @Override public boolean isCancelled() { return gen != generation; }
                    };
                    boolean rvcOk = RvcEngine.convert(ctx, f, conv, m.rvcId, m.rvcPitch, rp);
                    if (rvcOk && gen == generation) {
                        if (cached != null) saveRvcCache(conv, cached);
                        playFile = conv;
                    } else if (gen == generation) {
                        rvcFailed = true;
                        String why = RvcEngine.lastError();
                        rvcError = why.isEmpty()
                                ? "RVC 音色合成失败，已回退原声播放"
                                : "RVC 合成失败（" + why + "），已回退原声播放";
                        android.util.Log.w("KiteVoice", "RVC failed: " + why);
                    }
                }
                final boolean rvcFail = rvcFailed;
                final String failMsg = rvcError;
                final java.io.File outFile = playFile;
                ui.post(() -> {
                    if (gen != generation || !speaking) return;
                    if (!synthOk) {
                        fallbackToSystem(text, m, gen);
                        return;
                    }
                    if (rvcFail) {
                        notifyNotice(gen, failMsg);
                        if (progress == null) android.widget.Toast.makeText(ctx, failMsg,
                                android.widget.Toast.LENGTH_SHORT).show();
                    } else {
                        notifySynth(gen, 0.97f, "准备播放…");
                    }
                    playOnline(outFile, m, gen);
                });
            }, "kite-tts").start();
        }

        private boolean synthOnlineOnce(boolean neural, String vv, String clean, float rate, java.io.File f, int gen) {
            if (gen != generation) return false;
            try {
                boolean ok = neural
                        ? SherpaTts.synth(ctx, vv, clean, rate, f)
                        : OnlineTts.fetch(clean, rate, f);
                return ok && f.isFile() && f.length() > 500;
            } catch (Throwable t) {
                return false;
            }
        }

        private static java.io.File rvcCacheFile(Context c, Mix m, String clean, float rate) {
            String key = currentEngine(c) + "|" + currentVoice(c) + "|" + m.rvcId + "|"
                    + m.rvcPitch + "|" + Math.round(rate * 100f) + "|" + clean;
            java.io.File dir = new java.io.File(c.getCacheDir(), "rvc_cache");
            if (!dir.isDirectory()) dir.mkdirs();
            return new java.io.File(dir, "v_" + Integer.toHexString(key.hashCode()) + ".wav");
        }

        private static void saveRvcCache(java.io.File from, java.io.File to) {
            try {
                if (from == null || to == null || !from.isFile()) return;
                java.io.File dir = to.getParentFile();
                if (dir != null && dir.isDirectory()) {
                    java.io.File[] all = dir.listFiles();
                    if (all != null && all.length > 20) {
                        java.util.Arrays.sort(all, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
                        for (int i = 0; i < all.length - 16; i++) {
                            if (!all[i].equals(to)) all[i].delete();
                        }
                    }
                }
                try (java.io.FileInputStream in = new java.io.FileInputStream(from);
                     java.io.FileOutputStream out = new java.io.FileOutputStream(to)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
            } catch (Throwable ignored) {}
        }

        private void playOnline(java.io.File f, Mix m, final int gen) {
            try {
                releasePlayer();
                playFailed = false;
                mp = new MediaPlayer();
                mp.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
                mp.setDataSource(f.getAbsolutePath());
                mp.prepare();
                if (android.os.Build.VERSION.SDK_INT >= 23) {
                    // 1.9.6：部分机型对 setPlaybackParams 的调用顺序很挑（在 Prepared 状态调用个别 ROM 会抛异常），
                    // 单独兜住，失败就按原速播，不再整段回退系统语音。
                    try {
                        android.media.PlaybackParams pp = new android.media.PlaybackParams();
                        pp.setPitch(Math.max(0.72f, Math.min(1.35f, m == null ? 1f : m.outPitch())));
                        pp.setSpeed(1f);
                        mp.setPlaybackParams(pp);
                    } catch (Throwable ignored) {}
                }
                int session = mp.getAudioSessionId();
                applyEq(session, m);
                applySpace(session, m);
                mp.setOnCompletionListener(d -> { if (gen == generation) finish(); });
                mp.setOnErrorListener((mpx, what, extra) -> {
                    if (gen != generation) return true;
                    playFailed = true;
                    finish();
                    return true;
                });
                float vol = m == null ? 1f : m.outVolume();
                mp.setVolume(vol, vol);
                basePlayedMs = 0;
                curDurMs = 0;
                mp.start();
                startPlaybackTicker(gen);
            } catch (Exception e) {
                fallbackToSystem("", m, gen);
            }
        }

        private void fallbackToSystem(String text, Mix m, int gen) {
            if (gen != generation) return;
            notifyNotice(gen, "神经语音合成失败，回退系统语音");
            speaking = false;
            playbackLoop = false;
            playerStarted = false;
            notifiedPlay = false;
            basePlayedMs = 0;
            curDurMs = 0;
            ui.removeCallbacks(playTicker);
            releasePlayer();
            if (text == null || text.isEmpty() || !ready) {
                notifyFail(gen, "语音合成失败，请检查网络或语音引擎");
                finish();
                return;
            }
            mix = m == null ? new Mix() : m;
            chunks.clear();
            chunks.addAll(split(text.replaceAll("[（(][^）)]*[）)]", "").trim()));
            files.clear();
            dropped.clear();
            total = chunks.size();
            speaking = total > 0;
            if (total == 0) { finish(); return; }
            notifySynth(gen, 0.05f, "回退系统语音合成…");
            synth(0, gen);
        }

        private static List<String> split(String text) {
            List<String> out = new ArrayList<>();
            if (text.isEmpty()) return out;
            StringBuilder cur = new StringBuilder();
            char[] cs = text.toCharArray();
            for (int i = 0; i < cs.length; i++) {
                char c = cs[i];
                cur.append(c);
                boolean stop = c == '。' || c == '！' || c == '？' || c == '!' || c == '?'
                        || c == '；' || c == ';' || c == '…' || c == '\n';
                if (!stop) continue;
                if (i + 1 < cs.length && (cs[i + 1] == '…' || cs[i + 1] == '。' || cs[i + 1] == '！')) continue;
                String s = cur.toString().trim();
                if (!s.isEmpty()) out.add(s);
                cur.setLength(0);
            }
            String tail = cur.toString().trim();
            if (!tail.isEmpty()) out.add(tail);
            List<String> fine = new ArrayList<>();
            for (String s : out) {
                if (s.length() <= 26) { fine.add(s); continue; }
                StringBuilder b = new StringBuilder();
                for (char c : s.toCharArray()) {
                    b.append(c);
                    if (b.length() >= 16 && (c == '，' || c == ',' || c == '、')) {
                        fine.add(b.toString());
                        b.setLength(0);
                    }
                }
                if (b.length() > 0) fine.add(b.toString());
            }
            return fine;
        }

        /** Pitch and speed are baked into the synthesiser; template FX are applied on playback. */
        private void synth(final int index, final int gen) {
            if (gen != generation) return;
            if (index >= chunks.size()) return;
            notifySynth(gen, 0.03f + 0.87f * (index / (float) Math.max(1, total)),
                    "合成语音 " + (index + 1) + "/" + total + "…");
            java.io.File f = new java.io.File(ctx.getCacheDir(), "kite_s" + index + ".wav");
            if (f.exists()) f.delete();
            float p = mix == null ? 1f : mix.outPitch();
            float r = mix == null ? 1f : mix.outRate();
            float jitter = 1f;
            float rateJ = 1f;
            // 只有玩家把「沙哑」拉高时才加一点自然抖动；原声保持完全干净。
            if (mix != null && mix.huskyAmount() > 0) {
                jitter = index % 3 == 0 ? 0.985f : index % 3 == 1 ? 1.012f : 1.0f;
                rateJ = index % 2 == 0 ? 1.0f : 0.975f;
            }
            try {
                tts.setPitch(clamp(p * jitter, 0.72f, 1.32f));
                tts.setSpeechRate(clamp(r * rateJ, 0.68f, 1.34f));
            } catch (Exception ignored) {}
            int res = tts.synthesizeToFile(chunks.get(index), new Bundle(), f, "kite_" + gen + "_" + index);
            if (res != TextToSpeech.SUCCESS) {
                ui.post(() -> onChunkDone("kite_" + gen + "_" + index));
            }
        }

        private void onChunkDone(String id) {
            if (id == null || !id.startsWith("kite_")) return;
            String[] parts = id.split("_");
            if (parts.length < 3) return;
            int gen, index;
            try {
                gen = Integer.parseInt(parts[1]);
                index = Integer.parseInt(parts[2]);
            } catch (Exception e) { return; }
            if (gen != generation) return;
            // 1.9.6：同一个 TTS 片段的 onDone / onError 可能被系统引擎回调两次，
            // 以前会为此启动第二条 RVC 线程：播完后进度条又重跑一遍并卡在“合成完成 93%”。
            // 这里按片段 id 去重，且同一句已有结果时直接忽略。
            if (!handledIds.add(id)) return;
            if (files.containsKey(index) || dropped.contains(index)) return;
            final java.io.File f = new java.io.File(ctx.getCacheDir(), "kite_s" + index + ".wav");
            final boolean hasFile = f.exists() && f.length() > 300;
            final Mix cur = mix;
            // 立刻开始合成下一句，后面的句子不用等这一句的 RVC 转换，首句延迟明显变小。
            synth(index + 1, gen);
            if (!hasFile) {
                // 这一句没合成出来：标记丢弃，跳过去播下一句，避免卡死在等文件。
                dropped.add(index);
                ui.post(() -> { if (gen == generation) maybeStartPlayback(gen); });
                return;
            }
            if (cur != null && cur.hasRvc()) {
                final int fi = index, fgen = gen;
                if (progress == null && fi == 0) {
                    ui.post(() -> android.widget.Toast.makeText(ctx, "正在用 RVC 音色本机合成…",
                            android.widget.Toast.LENGTH_SHORT).show());
                }
                new Thread(() -> {
                    java.io.File out = new java.io.File(ctx.getCacheDir(), "kite_rvc_" + fgen + "_" + fi + ".wav");
                    RvcEngine.Progress rp = new RvcEngine.Progress() {
                        @Override public void onProgress(float frac, String stage) {
                            float base = 0.05f + 0.88f * (fi / (float) Math.max(1, total));
                            float span = 0.88f / Math.max(1, total);
                            notifySynth(fgen, base + span * Math.max(0f, Math.min(1f, frac)),
                                    stage == null || stage.isEmpty() ? "本机合成音色…" : stage);
                        }
                        @Override public boolean isCancelled() { return fgen != generation; }
                    };
                    boolean ok = RvcEngine.convert(ctx, f, out, cur.rvcId, cur.rvcPitch, rp);
                    if (!ok && fgen == generation) {
                        String why = RvcEngine.lastError();
                        final String msg = why.isEmpty() ? "RVC 音色合成失败，这一段用原声播放"
                                : "RVC 合成失败（" + why + "），这一段用原声播放";
                        notifyNotice(fgen, msg);
                        if (progress == null) {
                            ui.post(() -> android.widget.Toast.makeText(ctx, msg,
                                    android.widget.Toast.LENGTH_SHORT).show());
                        }
                    }
                    final boolean convOk = ok;
                    final String cacheText = lastClean;
                    final float cacheRate = cur.outRate();
                    ui.post(() -> {
                        if (fgen != generation) return;
                        if (files.containsKey(fi) || dropped.contains(fi)) return;
                        if (convOk) {
                            files.put(fi, out);
                            // 1.9.6：单句整段合成成功时写入 RVC 缓存，下次同一句话直接秒播。
                            if (total == 1 && cacheText != null && !cacheText.isEmpty()) {
                                saveRvcCache(out, rvcCacheFile(ctx, cur, cacheText, cacheRate));
                            }
                        } else { dropped.add(fi); files.put(fi, f); }
                        maybeStartPlayback(fgen);
                    });
                }, "kite-rvc").start();
                return;
            }
            files.put(index, f);
            maybeStartPlayback(gen);
        }

        private void maybeStartPlayback(int gen) {
            if (gen != generation || playerStarted || !speaking) return;
            if (!files.containsKey(0) && !dropped.contains(0)) return;
            playerStarted = true;
            play(0, gen);
        }

        private void play(final int index, final int gen) {
            if (gen != generation || !speaking) return;
            if (index >= total) { finish(); return; }
            if (dropped.contains(index)) { play(index + 1, gen); return; }
            java.io.File f = files.get(index);
            if (f == null) {
                // 这一句还在合成（或合成失败），等下一句就绪；轮询间隔很短，不阻塞主线程。
                ui.postDelayed(() -> {
                    if (gen != generation) return;
                    if (index >= total) { finish(); return; }
                    if (files.containsKey(index) || dropped.contains(index)) play(index, gen);
                    else if (index == total - 1) finish();
                    else play(index + 1, gen);
                }, 45);
                return;
            }
            releasePlayer();
            try {
                mp = new MediaPlayer();
                mp.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
                mp.setDataSource(f.getAbsolutePath());
                mp.prepare();
                int session = mp.getAudioSessionId();
                applyEq(session, mix);
                applySpace(session, mix);
                final int fi = index, fgen = gen;
                mp.setOnCompletionListener(d -> ui.post(() -> {
                    if (fgen != generation) return;
                    basePlayedMs += Math.max(curDurMs, 0);
                    curDurMs = 0;
                    releasePlayer();
                    ui.postDelayed(() -> {
                        if (fgen == generation) play(fi + 1, fgen);
                    }, gapFor(fi));
                }));
                float vol = mix == null ? 1f : mix.outVolume();
                mp.setVolume(vol, vol);
                mp.start();
                startPlaybackTicker(gen);
            } catch (Exception e) {
                releasePlayer();
                ui.postDelayed(() -> {
                    if (gen == generation) play(index + 1, gen);
                }, 30);
            }
        }

        private int gapFor(int index) {
            String c = index >= 0 && index < chunks.size() ? chunks.get(index) : "";
            boolean comma = c.endsWith("，") || c.endsWith("、") || c.endsWith(",");
            return comma ? 130 : 230;
        }

        private void finish() {
            speaking = false;
            playbackLoop = false;
            playerStarted = false;
            ui.removeCallbacks(playTicker);
            releasePlayer();
            final int gen = generation;
            final boolean played = notifiedPlay;
            final boolean failed = playFailed;
            playFailed = false;
            notifiedPlay = false;
            final OnProgress l = progress;
            if (l != null) {
                if (failed) {
                    failureNotified = true;
                    ui.post(() -> { if (gen == generation) l.onFail("音频播放失败，再点一次「试听当前声音」试试"); });
                } else if (played) {
                    ui.post(() -> { if (gen == generation) l.onDone(); });
                } else if (!failureNotified && total > 0) {
                    failureNotified = true;
                    ui.post(() -> { if (gen == generation) l.onFail("语音合成失败，请检查语音引擎或网络"); });
                }
            }
            if (onFinish != null) onFinish.run();
        }

        private void applySpace(int session, Mix m) {
            try {
                short preset = m == null ? PresetReverb.PRESET_NONE : m.reverbPreset();
                if (preset == PresetReverb.PRESET_NONE) return;
                reverb = new PresetReverb(0, session);
                reverb.setPreset(preset);
                reverb.setEnabled(true);
            } catch (Exception ignored) {}
        }

        private void applyEq(int session, Mix m) {
            try {
                float[] curve = m == null ? new float[5] : m.eqCurve();
                if (isFlat(curve)) return;
                eq = new Equalizer(0, session);
                eq.setEnabled(true);
                short bands = eq.getNumberOfBands();
                short[] range = eq.getBandLevelRange();
                float[] anchors = {200f, 500f, 1200f, 2500f, 5000f};
                for (short b = 0; b < bands; b++) {
                    int hz = eq.getCenterFreq(b) / 1000;
                    float gain = interp(anchors, curve, hz);
                    short level = (short) (gain * 100f);
                    level = (short) Math.max(range[0], Math.min(range[1], level));
                    eq.setBandLevel(b, level);
                }
            } catch (Exception ignored) {}
        }

        private static boolean isFlat(float[] curve) {
            for (float v : curve) if (Math.abs(v) > 0.02f) return false;
            return true;
        }

        private static float interp(float[] xs, float[] y, float x) {
            if (x <= xs[0]) return y[0];
            if (x >= xs[4]) return y[4];
            for (int i = 0; i < 4; i++) {
                if (x <= xs[i + 1]) {
                    float t = (x - xs[i]) / (xs[i + 1] - xs[i]);
                    return y[i] + (y[i + 1] - y[i]) * t;
                }
            }
            return y[4];
        }

        private static float clamp(float v, float lo, float hi) {
            return Math.max(lo, Math.min(hi, v));
        }

        private void releasePlayer() {
            if (reverb != null) { try { reverb.release(); } catch (Exception ignored) {} reverb = null; }
            if (eq != null) { try { eq.release(); } catch (Exception ignored) {} eq = null; }
            if (mp != null) {
                try { mp.stop(); } catch (Exception ignored) {}
                try { mp.release(); } catch (Exception ignored) {}
                mp = null;
            }
        }

        public void release() {
            stop();
            if (tts != null) { try { tts.stop(); } catch (Exception ignored) {} tts.shutdown(); tts = null; }
        }
    }

    private static int clampInt(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    private static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }
}
