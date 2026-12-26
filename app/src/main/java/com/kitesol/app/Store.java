package com.kitesol.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** All conversation data is keyed by chat id; nothing is kept on a global field. */
public final class Store {
    public static final String PREF = "kitesol_v2";

    public static final class Msg {
        public final boolean user;
        public final String text;
        public final String think;
        public final String image;
        public Msg(boolean user, String text, String think) {
            this(user, text, think, "");
        }
        public Msg(boolean user, String text, String think, String image) {
            this.user = user; this.text = text; this.think = think == null ? "" : think;
            this.image = image == null ? "" : image;
        }
    }

    public static final class Chat {
        public String id, title;
        public long created;
        public Persona persona;
        public Chat(String id, String title, long created, Persona p) {
            this.id = id; this.title = title; this.created = created; this.persona = p;
        }
    }

    private final SharedPreferences sp;
    private final Context ctx;

    public Store(Context c) { ctx = c.getApplicationContext(); sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE); }

    public Context context() { return ctx; }

    public SharedPreferences raw() { return sp; }

    // ---- chats -------------------------------------------------------------
    public List<Chat> chats() {
        List<Chat> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString("chats", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                out.add(new Chat(o.optString("id"), o.optString("title", "对话"),
                        o.optLong("created", 0), Persona.fromJson(o.optJSONObject("persona"))));
            }
        } catch (Exception ignored) {}
        return out;
    }

    private void writeChats(List<Chat> list) {
        JSONArray a = new JSONArray();
        for (Chat c : list) {
            JSONObject o = new JSONObject();
            try {
                o.put("id", c.id).put("title", c.title).put("created", c.created)
                        .put("persona", c.persona.toJson());
            } catch (Exception ignored) {}
            a.put(o);
        }
        sp.edit().putString("chats", a.toString()).apply();
    }

    public Chat create(String title, Persona p) {
        List<Chat> list = chats();
        String id = "c" + System.currentTimeMillis();
        list.add(0, new Chat(id, title, System.currentTimeMillis(), p));
        writeChats(list);
        sp.edit().putString("current", id).putString("msg_" + id, "[]").apply();
        return list.get(0);
    }

    public Chat get(String id) {
        for (Chat c : chats()) if (c.id.equals(id)) return c;
        return null;
    }

    public void rename(String id, String title) {
        List<Chat> list = chats();
        for (Chat c : list) if (c.id.equals(id)) c.title = title;
        writeChats(list);
    }

    public void savePersona(String id, Persona p) {
        List<Chat> list = chats();
        for (Chat c : list) if (c.id.equals(id)) c.persona = p;
        writeChats(list);
    }

    public void delete(String id) {
        List<Chat> list = chats();
        List<Chat> keep = new ArrayList<>();
        for (Chat c : list) if (!c.id.equals(id)) keep.add(c);
        writeChats(keep);
        sp.edit().remove("msg_" + id).remove("mem_" + id).remove("turn_" + id)
                .remove("pending_" + id).remove("health_" + id).remove("health_hist_" + id).apply();
    }

    // ---- persona drafts: edits only take effect after 重启对话 -----------------
    public void savePendingPersona(String id, Persona p) {
        if (p == null) return;
        sp.edit().putString("pending_" + id, p.toJson().toString()).apply();
    }

    public Persona pendingPersona(String id) {
        String raw = sp.getString("pending_" + id, "");
        if (raw == null || raw.isEmpty()) return null;
        try { return Persona.fromJson(new JSONObject(raw)); } catch (Exception e) { return null; }
    }

    public boolean hasPending(String id) { return pendingPersona(id) != null; }

    public void clearPending(String id) { sp.edit().remove("pending_" + id).apply(); }

    /** Merge a pending draft into the live persona, keeping whichever fields the draft owns. */
    public static Persona merge(Persona live, Persona draft) {
        Persona out = live.copy();
        if (draft == null) return out;
        out.name = draft.name; out.gender = draft.gender; out.look = draft.look;
        out.avatar = draft.avatar; out.bgPath = draft.bgPath; out.bgType = draft.bgType;
        out.setting = draft.setting; out.bio = draft.bio; out.greeting = draft.greeting;
        out.relation = draft.relation; out.memoryMode = draft.memoryMode;
        out.textPlay = draft.textPlay; out.deepThink = draft.deepThink;
        out.thinkOn = draft.thinkOn; out.musicId = draft.musicId; out.voice = draft.voice;
        return out;
    }

    public void resetTurns(String id) { sp.edit().putInt("turn_" + id, 0).apply(); }

    public String currentId() { return sp.getString("current", ""); }

    public void setCurrent(String id) { sp.edit().putString("current", id).apply(); }

    // ---- messages ----------------------------------------------------------
    public List<Msg> messages(String chatId) {
        List<Msg> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString("msg_" + chatId, "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                out.add(new Msg(o.optBoolean("u"), o.optString("t"), o.optString("r", ""),
                        o.optString("img", "")));
            }
        } catch (Exception ignored) {}
        return out;
    }

    public void saveMessages(String chatId, List<Msg> msgs) {
        JSONArray a = new JSONArray();
        for (Msg m : msgs) {
            JSONObject o = new JSONObject();
            try { o.put("u", m.user).put("t", m.text).put("r", m.think).put("img", m.image); } catch (Exception ignored) {}
            a.put(o);
        }
        sp.edit().putString("msg_" + chatId, a.toString()).apply();
    }

    public void append(String chatId, Msg m) {
        JSONArray a;
        try { a = new JSONArray(sp.getString("msg_" + chatId, "[]")); }
        catch (Exception e) { a = new JSONArray(); }
        JSONObject o = new JSONObject();
        try { o.put("u", m.user).put("t", m.text).put("r", m.think).put("img", m.image); } catch (Exception ignored) {}
        a.put(o);
        sp.edit().putString("msg_" + chatId, a.toString()).apply();
    }

    // ---- memory ------------------------------------------------------------
    public JSONObject memory(String chatId) {
        try { return new JSONObject(sp.getString("mem_" + chatId, "{}")); }
        catch (Exception e) { return new JSONObject(); }
    }

    public void saveMemory(String chatId, JSONObject o) {
        sp.edit().putString("mem_" + chatId, o.toString()).apply();
    }

    public int turns(String chatId) {
        int n = sp.getInt("turn_" + chatId, 0);
        sp.edit().putInt("turn_" + chatId, n + 1).apply();
        return n;
    }
}
