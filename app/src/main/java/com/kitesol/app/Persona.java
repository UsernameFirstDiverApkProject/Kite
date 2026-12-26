package com.kitesol.app;

import org.json.JSONObject;

/** Everything that belongs to one conversation: persona, voice, memory mode, switches. */
public final class Persona {
    public static final int MEM_BRUTE = 0, MEM_DIARY = 1, MEM_HUMAN = 2;

    public String name = "";
    public int gender = 0;           // 0 female, 1 male, 2 undisclosed
    public String look = "";
    public String avatar = "";
    public String bgPath = "";
    public String bgType = "";
    public String setting = "";
    public String bio = "";
    public String greeting = "";
    public String relation = "朋友";
    public int memoryMode = MEM_DIARY;
    public boolean textPlay = true;
    public boolean deepThink = false;
    public boolean thinkOn = false;
    public String musicId = "";
    public VoiceBank.Mix voice = new VoiceBank.Mix();

    public String genderText() {
        return gender == 1 ? "男" : gender == 0 ? "女" : "暂不透露";
    }

    public String memoryText() {
        switch (memoryMode) {
            case MEM_BRUTE: return "暴力记忆";
            case MEM_HUMAN: return "人类式记忆";
            default: return "日记式记忆";
        }
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("name", name).put("gender", gender).put("look", look).put("avatar", avatar).put("bgPath", bgPath).put("bgType", bgType)
                    .put("setting", setting).put("bio", bio).put("greeting", greeting)
                    .put("relation", relation).put("mem", memoryMode)
                    .put("textPlay", textPlay).put("deep", deepThink).put("thinkOn", thinkOn)
                    .put("music", musicId).put("voice", voice.toJson());
        } catch (Exception ignored) {}
        return o;
    }

    public static Persona fromJson(JSONObject o) {
        Persona p = new Persona();
        if (o == null) return p;
        p.name = o.optString("name", "");
        p.gender = o.optInt("gender", 0);
        p.look = o.optString("look", "");
        p.avatar = o.optString("avatar", "");
        p.bgPath = o.optString("bgPath", "");
        p.bgType = o.optString("bgType", "");
        p.setting = o.optString("setting", "");
        p.bio = o.optString("bio", "");
        p.greeting = o.optString("greeting", "");
        p.relation = o.optString("relation", "朋友");
        p.memoryMode = o.optInt("mem", MEM_DIARY);
        p.textPlay = o.optBoolean("textPlay", true);
        p.deepThink = o.optBoolean("deep", false);
        p.thinkOn = o.optBoolean("thinkOn", false);
        p.musicId = o.optString("music", "");
        p.voice = VoiceBank.Mix.fromJson(o.optJSONObject("voice"));
        return p;
    }

    public Persona copy() { return fromJson(toJson()); }
}
