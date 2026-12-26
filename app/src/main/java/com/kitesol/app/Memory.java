package com.kitesol.app;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Three memory modes, all scoped to a single chat id.
 *  0 brute  -> verbatim, every character is kept
 *  1 diary  -> every 5000 accumulated characters the session is compressed to a short note, counter resets
 *  2 human  -> salient moments stay, trivia fades and shrinks with every pass
 */
public final class Memory {
    public static final int DIARY_LIMIT = 5000;
    public static final int BRUTE_CHAR_BUDGET = 24000;

    private Memory() {}

    // ---- context handed to the model ---------------------------------------
    public static String block(Store s, String chatId, Persona p) {
        JSONObject m = s.memory(chatId);
        switch (p.memoryMode) {
            case Persona.MEM_BRUTE:
                return "【记忆方式：暴力记忆】\n你把这段对话的每个字都记得，包括标点、语气词和停顿。"
                        + "引用往事时要贴近原话，不要概括、不要美化。";
            case Persona.MEM_HUMAN: {
                JSONArray nodes = m.optJSONArray("nodes");
                StringBuilder sb = new StringBuilder("【记忆方式：人类式记忆】\n像人一样：琐事会淡，重要的事终身不忘。"
                        + "模糊的经历只能说出大概，不能编造细节。\n");
                if (nodes == null || nodes.length() == 0) {
                    sb.append("（暂时还没有值得说起的往事）\n");
                } else {
                    List<JSONObject> list = new ArrayList<>();
                    for (int i = 0; i < nodes.length(); i++) {
                        JSONObject o = nodes.optJSONObject(i);
                        if (o != null) list.add(o);
                    }
                    Collections.sort(list, new Comparator<JSONObject>() {
                        @Override public int compare(JSONObject a, JSONObject b) {
                            return Double.compare(b.optDouble("s", 0), a.optDouble("s", 0));
                        }
                    });
                    for (JSONObject o : list) {
                        double st = o.optDouble("s", 0);
                        String t = o.optString("t");
                        if (st >= 0.72) sb.append("- 记得很清楚：").append(t).append("\n");
                        else if (st >= 0.45) sb.append("- 记得大概：").append(cut(t, 42)).append("……\n");
                        else if (st >= 0.2) sb.append("- 只隐约记得：").append(cut(t, 16)).append("……（细节想不起来了）\n");
                        else if (o.optBoolean("i")) sb.append("- 记不清细节，但这件事一直没忘：").append(cut(t, 14)).append("……\n");
                    }
                }
                return sb.toString();
            }
            default: {
                String sum = m.optString("sum", "");
                return "【记忆方式：日记式记忆】\n你对这段关系有写日记的习惯，只记住发生过什么，不逐字背原话。\n"
                        + (sum.isEmpty() ? "（还没到压缩的时候，最近说过的都还清楚）\n" : "【日记摘录】\n" + sum + "\n");
            }
        }
    }

    private static String cut(String s, int n) {
        return s.length() <= n ? s : s.substring(0, n);
    }

    public static String flatten(List<Store.Msg> msgs, int budget) {
        StringBuilder sb = new StringBuilder();
        int start = 0;
        int total = 0;
        for (Store.Msg m : msgs) total += m.text.length() + 4;
        int skip = Math.max(0, total - budget);
        for (Store.Msg m : msgs) {
            String line = (m.user ? "用户：" : "你：") + m.text + "\n";
            if (skip > 0) { skip -= line.length(); continue; }
            start++;
            sb.append(line);
        }
        return sb.toString();
    }

    // ---- after each completed turn -----------------------------------------
    public static void afterTurn(Store s, String chatId, Persona p, Runnable done) {
        JSONObject m = s.memory(chatId);
        List<Store.Msg> msgs = s.messages(chatId);
        Health.grow(s, chatId);
        int seen = Math.min(m.optInt("seen", 0), msgs.size());
        int addedChars = 0;
        StringBuilder newUser = new StringBuilder();
        for (int i = seen; i < msgs.size(); i++) {
            Store.Msg g = msgs.get(i);
            addedChars += g.text.length() + 4;
            if (g.user) newUser.append(g.text).append("\n");
        }
        try { m.put("seen", msgs.size()); } catch (Exception ignored) {}

        switch (p.memoryMode) {
            case Persona.MEM_BRUTE: {
                m.remove("nodes");
                m.remove("sum");
                m.remove("pend");
                s.saveMemory(chatId, m);
                Health.bruteTrimmed(s, chatId, Health.chars(s, chatId), BRUTE_CHAR_BUDGET);
                if (done != null) done.run();
                break;
            }
            case Persona.MEM_DIARY: {
                int pend = m.optInt("pend", 0) + addedChars;
                try { m.put("pend", pend); } catch (Exception ignored) {}
                if (pend >= DIARY_LIMIT) {
                    final int mark = Math.min(m.optInt("mark", 0), msgs.size());
                    final String seg = flatten(msgs.subList(mark, msgs.size()), 9000);
                    int startPos = 0;
                    for (int i = 0; i < mark; i++) startPos += msgs.get(i).text.length();
                    Health.diaryCompressed(s, chatId, startPos, Health.chars(s, chatId));
                    try { m.put("mark", msgs.size()); m.put("pend", 0); } catch (Exception ignored) {}
                    s.saveMemory(chatId, m);
                    ApiClient.compress(seg, new ApiClient.Cb() {
                        @Override public void ok(String content, String reasoning) {
                            JSONObject fresh = s.memory(chatId);
                            String old = fresh.optString("sum", "");
                            String sum = (old.isEmpty() ? "" : old + "\n") + content.trim();
                            try { fresh.put("sum", sum); } catch (Exception ignored) {}
                            s.saveMemory(chatId, fresh);
                            if (done != null) done.run();
                        }
                        @Override public void fail(String msg) {
                            JSONObject fresh = s.memory(chatId);
                            String old = fresh.optString("sum", "");
                            String sum = (old.isEmpty() ? "" : old + "\n") + localSummary(seg);
                            try { fresh.put("sum", sum); } catch (Exception ignored) {}
                            s.saveMemory(chatId, fresh);
                            if (done != null) done.run();
                        }
                    });
                } else {
                    s.saveMemory(chatId, m);
                    if (done != null) done.run();
                }
                break;
            }
            default: {
                JSONArray nodes = m.optJSONArray("nodes");
                if (nodes == null) nodes = new JSONArray();

                List<String> parts = split(newUser.toString());
                for (String part : parts) {
                    String text = cut(part.trim(), 90);
                    if (text.length() < 5) continue;
                    boolean imp = important(text);
                    boolean dup = false;
                    for (int i = 0; i < nodes.length(); i++) {
                        JSONObject o = nodes.optJSONObject(i);
                        if (o != null && o.optString("t").equals(text)) {
                            try { o.put("s", Math.min(1.0, o.optDouble("s", 0.5) + 0.1)); } catch (Exception ignored) {}
                            dup = true;
                            break;
                        }
                    }
                    if (dup) continue;
                    JSONObject o = new JSONObject();
                    try {
                        o.put("t", text).put("s", imp ? 1.0 : 0.82).put("i", imp)
                                .put("age", 0).put("born", System.currentTimeMillis());
                    } catch (Exception ignored) {}
                    nodes.put(o);
                }

                // 记忆不会每轮都变淡：攒满一次“保底”才做一次精简模糊
                int pend = m.optInt("pend", 0) + addedChars;
                boolean compress = pend >= DIARY_LIMIT;
                if (compress) {
                    for (int i = 0; i < nodes.length(); i++) {
                        JSONObject o = nodes.optJSONObject(i);
                        if (o == null) continue;
                        double st = o.optDouble("s", 0.5);
                        st -= o.optBoolean("i") ? 0.012 : 0.052;
                        st = Math.max(0.08, st);
                        String text = o.optString("t");
                        if (st < 0.16) text = cut(text, 12);
                        else if (st < 0.3) text = cut(text, 26);
                        else if (st < 0.5) text = cut(text, 52);
                        try { o.put("s", st); o.put("t", text); o.put("age", o.optInt("age") + 1); }
                        catch (Exception ignored) {}
                    }
                    if (nodes.length() > 40) {
                        List<JSONObject> all = new ArrayList<>();
                        for (int i = 0; i < nodes.length(); i++) all.add(nodes.optJSONObject(i));
                        Collections.sort(all, (a, b) -> Double.compare(b.optDouble("s", 0), a.optDouble("s", 0)));
                        JSONArray keep = new JSONArray();
                        for (int i = 0; i < Math.min(38, all.size()); i++) keep.put(all.get(i));
                        nodes = keep;
                    }
                    try { m.put("mark", msgs.size()).put("pend", 0); } catch (Exception ignored) {}
                    try { m.put("nodes", nodes); } catch (Exception ignored) {}
                    s.saveMemory(chatId, m);
                    Health.humanTrimmed(s, chatId, m);
                } else {
                    try { m.put("pend", pend).put("nodes", nodes); } catch (Exception ignored) {}
                    s.saveMemory(chatId, m);
                    Health.grow(s, chatId);
                }
                if (done != null) done.run();
            }
        }
    }

    /** Keep memory in step when the user rewrites one of the character's lines. */
    public static void revise(Store s, String chatId, Persona p, String oldText, String newText, Runnable done) {
        JSONObject m = s.memory(chatId);
        try {
            switch (p.memoryMode) {
                case Persona.MEM_DIARY: {
                    String sum = m.optString("sum", "");
                    String add = "（手动修正）" + cut(newText, 80);
                    m.put("sum", sum.isEmpty() ? add : sum + "\n" + add);
                    break;
                }
                case Persona.MEM_BRUTE:
                    break;
                default: {
                    JSONArray nodes = m.optJSONArray("nodes");
                    if (nodes == null) nodes = new JSONArray();
                    JSONObject o = new JSONObject();
                    o.put("t", cut(newText, 90)).put("s", 1.0).put("i", true).put("age", 0)
                            .put("born", System.currentTimeMillis());
                    nodes.put(o);
                    m.put("nodes", nodes);
                    break;
                }
            }
        } catch (Exception ignored) {}
        s.saveMemory(chatId, m);
        Health.grow(s, chatId);
        if (done != null) done.run();
    }

    private static String localSummary(String seg) {
        StringBuilder sb = new StringBuilder();
        String[] lines = seg.split("\n");
        for (String l : lines) {
            if (l.trim().isEmpty()) continue;
            sb.append(cut(l.trim(), 48)).append("；");
            if (sb.length() > 260) break;
        }
        return sb.toString();
    }

    private static List<String> split(String text) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        for (String p : text.split("[。！？!?\\n]")) {
            String t = p.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    private static final String[] KEYS = {
            "第一次", "救", "答应", "承诺", "约定", "秘密", "对不起", "谢谢", "喜欢", "爱",
            "分手", "离开", "死", "害怕", "哭", "生日", "名字", "家人", "学校", "梦想",
            "再也不会", "永远", "记得", "忘了", "等我"
    };

    private static boolean important(String s) {
        for (String k : KEYS) if (s.contains(k)) return true;
        return false;
    }

    /** A short line for the chat header, e.g. "日记式记忆 · 已压缩 3 次". */
    public static String status(Store s, String chatId, Persona p) {
        JSONObject m = s.memory(chatId);
        switch (p.memoryMode) {
            case Persona.MEM_BRUTE: {
                int chars = 0;
                for (Store.Msg g : s.messages(chatId)) chars += g.text.length();
                return "逐字记录 " + chars + " 字";
            }
            case Persona.MEM_HUMAN: {
                JSONArray n = m.optJSONArray("nodes");
                return n == null ? "尚无印象" : ("印象 " + n.length() + " 条");
            }
            default: {
                int pend = m.optInt("pend", 0);
                return "待压缩 " + pend + "/" + DIARY_LIMIT + " 字";
            }
        }
    }
}
