package com.kitesol.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * 记忆健康字符（寿命探针）。
 *
 * 每积累 700 个字符，就在这段记忆里埋一个系统随机生成的五位数字。
 * 字符只存在于系统的账本里，从不进入发给模型的提示词，AI 永远读不到。
 * 记忆被压缩、淡忘、截断时，字符会跟着消失；诊断就是数还剩几个字符。
 * 所有数据按 chatId 隔离。
 */
public final class Health {
    public static final int SPAN = 700;

    private Health() {}

    public static final class Mark {
        public String code;
        public long born;
        public int pos;
        public boolean lost;
        public String why = "";

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("c", code).put("t", born).put("p", pos).put("lost", lost ? 1 : 0).put("why", why);
            } catch (Exception ignored) {}
            return o;
        }

        public static Mark fromJson(JSONObject o) {
            Mark m = new Mark();
            m.code = o.optString("c");
            m.born = o.optLong("t");
            m.pos = o.optInt("p");
            m.lost = o.optInt("lost", 0) == 1;
            m.why = o.optString("why", "");
            return m;
        }
    }

    public static final class Result {
        public int total;
        public int alive;
        public int percent;
        public int charsTotal;
        public int remainingChars;
        public final List<Mark> marks = new ArrayList<>();
    }

    public static final class Record {
        public long time;
        public String chatTitle = "";
        public String personaName = "";
        public String mode = "";
        public int percent;
        public int alive;
        public int total;
        public String missing = "";
        public String detail = "";

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("time", time).put("chat", chatTitle).put("persona", personaName).put("mode", mode)
                        .put("percent", percent).put("alive", alive).put("total", total)
                        .put("missing", missing).put("detail", detail);
            } catch (Exception ignored) {}
            return o;
        }

        public static Record fromJson(JSONObject o) {
            Record r = new Record();
            r.time = o.optLong("time");
            r.chatTitle = o.optString("chat", "");
            r.personaName = o.optString("persona", "");
            r.mode = o.optString("mode", "");
            r.percent = o.optInt("percent", 0);
            r.alive = o.optInt("alive", 0);
            r.total = o.optInt("total", 0);
            r.missing = o.optString("missing", "");
            r.detail = o.optString("detail", "");
            return r;
        }
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE);
    }

    private static JSONObject load(Context c, String chatId) {
        try { return new JSONObject(sp(c).getString("health_" + chatId, "{}")); }
        catch (Exception e) { return new JSONObject(); }
    }

    private static void save(Context c, String chatId, JSONObject o) {
        sp(c).edit().putString("health_" + chatId, o.toString()).apply();
    }

    private static String newCode() {
        return String.format(Locale.US, "%05d", new Random().nextInt(100000));
    }

    public static int chars(Store s, String chatId) {
        int n = 0;
        for (Store.Msg m : s.messages(chatId)) n += m.text == null ? 0 : m.text.length();
        return n;
    }

    /** 重启对话 / 新智能体第一句话：在记忆最前端生成第一个字符。 */
    public static void start(Store s, String chatId) {
        JSONObject o = new JSONObject();
        JSONArray a = new JSONArray();
        Mark m = new Mark();
        m.code = newCode();
        m.born = System.currentTimeMillis();
        m.pos = 0;
        a.put(m.toJson());
        try { o.put("started", m.born).put("marks", a).put("lastTotal", 0); }
        catch (Exception ignored) {}
        save(s.context(), chatId, o);
    }

    public static void reset(Store s, String chatId) { start(s, chatId); }

    /** 每增长 700 字，就在当前记忆位置埋一个新字符。 */
    public static void grow(Store s, String chatId) {
        Context c = s.context();
        JSONObject o = load(c, chatId);
        JSONArray marks = o.optJSONArray("marks");
        if (marks == null) { start(s, chatId); o = load(c, chatId); marks = o.optJSONArray("marks"); }
        int total = chars(s, chatId);
        int last = o.optInt("lastTotal", 0);
        if (total <= last) {
            try { o.put("lastTotal", Math.max(last, total)); } catch (Exception ignored) {}
            save(c, chatId, o);
            return;
        }
        for (int boundary = (last / SPAN + 1) * SPAN; boundary <= total; boundary += SPAN) {
            boolean dup = false;
            for (int i = 0; i < marks.length(); i++) {
                JSONObject mo = marks.optJSONObject(i);
                if (mo != null && mo.optInt("p") == boundary) { dup = true; break; }
            }
            if (dup) continue;
            Mark m = new Mark();
            m.code = newCode();
            m.born = System.currentTimeMillis();
            m.pos = boundary;
            marks.put(m.toJson());
        }
        try { o.put("marks", marks).put("lastTotal", total); } catch (Exception ignored) {}
        save(c, chatId, o);
    }

    private static void lose(Context c, String chatId, String why, int minPos, int maxPos, long bornBefore) {
        JSONObject o = load(c, chatId);
        JSONArray marks = o.optJSONArray("marks");
        if (marks == null) return;
        for (int i = 0; i < marks.length(); i++) {
            JSONObject mo = marks.optJSONObject(i);
            if (mo == null || mo.optInt("lost", 0) == 1) continue;
            int p = mo.optInt("p");
            long born = mo.optLong("t");
            boolean inRange = minPos >= 0 && p >= minPos && p < maxPos;
            boolean old = bornBefore > 0 && born < bornBefore;
            if (inRange || old) {
                try { mo.put("lost", 1).put("why", why); } catch (Exception ignored) {}
            }
        }
        try { o.put("marks", marks); } catch (Exception ignored) {}
        save(c, chatId, o);
    }

    /** 日记式：这一段原文被压成小作文，埋在里面的字符也跟着没了。 */
    public static void diaryCompressed(Store s, String chatId, int startPos, int endPos) {
        lose(s.context(), chatId, "被日记压缩覆盖", startPos, endPos, 0);
    }

    /** 暴力式：超出逐字记忆预算后，最老的一段被挤出去。 */
    public static void bruteTrimmed(Store s, String chatId, int total, int budget) {
        int cut = total - budget;
        if (cut > 0) lose(s.context(), chatId, "超出逐字记忆容量", 0, cut, 0);
        grow(s, chatId);
    }

    /** 人类式：节点被裁掉后，比最早留存印象还老的字符就淡忘了。 */
    public static void humanTrimmed(Store s, String chatId, JSONObject memory) {
        JSONArray nodes = memory.optJSONArray("nodes");
        if (nodes != null && nodes.length() >= 30) {
            long oldest = Long.MAX_VALUE;
            for (int i = 0; i < nodes.length(); i++) {
                JSONObject n = nodes.optJSONObject(i);
                if (n == null) continue;
                long born = n.optLong("born", 0);
                if (born > 0 && born < oldest) oldest = born;
            }
            if (oldest != Long.MAX_VALUE) lose(s.context(), chatId, "人类式记忆淡忘", -1, -1, oldest);
        }
        grow(s, chatId);
    }

    public static Result diagnose(Store s, String chatId) {
        Result r = new Result();
        JSONObject o = load(s.context(), chatId);
        JSONArray marks = o.optJSONArray("marks");
        r.charsTotal = chars(s, chatId);
        if (marks == null) return r;
        for (int i = 0; i < marks.length(); i++) {
            JSONObject mo = marks.optJSONObject(i);
            if (mo == null) continue;
            Mark m = Mark.fromJson(mo);
            if (m.code == null || m.code.isEmpty()) continue;
            r.marks.add(m);
            r.total++;
            if (!m.lost) r.alive++;
        }
        if (r.total > 0) {
            r.percent = Math.round(r.alive * 100f / r.total);
            r.remainingChars = r.alive * SPAN;
        }
        return r;
    }

    public static void record(Store s, Store.Chat chat, Persona p, Result r) {
        if (chat == null || p == null || r == null || r.total <= 0) return;
        Context c = s.context();
        Record rec = new Record();
        rec.time = System.currentTimeMillis();
        rec.chatTitle = chat.title;
        rec.personaName = p.name;
        rec.mode = p.memoryText();
        rec.percent = r.percent;
        rec.alive = r.alive;
        rec.total = r.total;
        StringBuilder miss = new StringBuilder();
        StringBuilder detail = new StringBuilder();
        for (int i = 0; i < r.marks.size(); i++) {
            Mark m = r.marks.get(i);
            if (!m.lost) continue;
            if (miss.length() > 0) miss.append("、");
            miss.append(m.code);
        }
        for (int i = 0; i < r.marks.size(); i++) {
            Mark m = r.marks.get(i);
            if (i > 0) detail.append("；");
            detail.append(i + 1).append("：").append(m.code).append(m.lost ? "（已丢失）" : "（存在）");
        }
        rec.missing = miss.toString();
        rec.detail = detail.toString();

        JSONArray arr;
        try { arr = new JSONArray(sp(c).getString("health_hist_" + chat.id, "[]")); }
        catch (Exception e) { arr = new JSONArray(); }
        arr.put(rec.toJson());
        while (arr.length() > 40) arr.remove(0);
        sp(c).edit().putString("health_hist_" + chat.id, arr.toString()).apply();
    }

    public static List<Record> history(Context c, String chatId) {
        List<Record> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("health_hist_" + chatId, "[]"));
            for (int i = a.length() - 1; i >= 0; i--) {
                JSONObject o = a.optJSONObject(i);
                if (o != null) out.add(Record.fromJson(o));
            }
        } catch (Exception ignored) {}
        return out;
    }

    public static String time(long ms) {
        try { return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(new Date(ms)); }
        catch (Exception e) { return String.valueOf(ms); }
    }
}
