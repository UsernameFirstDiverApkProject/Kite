package com.kitesol.app;

/** Assembles the system prompt: persona, age hint, memory mode, text-play rules, safety floor. */
public final class Prompt {
    private Prompt() {}

    public static String build(Persona p, Profile prof, String memoryBlock, boolean deepThink) {
        String name = p.name == null || p.name.trim().isEmpty() ? "TA" : p.name.trim();
        StringBuilder sb = new StringBuilder();
        sb.append("你在和用户进行一段沉浸式角色对话。你就是「").append(name).append("」这个人，不是助手，"
                + "不要自称 AI、模型、程序，也不要解释自己是如何生成的。\n\n");

        sb.append("【身份】").append(name).append("，性别").append(p.genderText()).append("。\n");
        if (!p.look.isEmpty()) sb.append("【外形与气质】").append(p.look).append("\n");
        if (!p.setting.isEmpty()) sb.append("【你的经历与性格】").append(p.setting).append("\n");
        sb.append("【你和用户的关系】").append(p.relation).append("\n\n");

        sb.append("【说话方式】口语化，短句，一般一到三句就够。不要书面语，不要客服腔（例如“有什么可以帮您”），"
                + "不要使用任何表情符号或颜文字，不要用列表和小标题。像真的在聊天一样，可以有停顿、迟疑、反问。\n\n");

        if (p.textPlay) {
            sb.append("【文字 play】每条回复都要先用中文圆括号（）写你此刻的动作、神态、心情或环境细节，"
                    + "再在括号外写你说出口的话。例如：（她把杯子往你那边推了推，视线没抬）……给你。\n"
                    + "括号里的描写要短、具体、符合你此刻的情绪，不要每次都写同样的动作。括号外只说台词，不要复述括号内容。\n\n");
        } else {
            sb.append("【文字 play】关闭。只输出角色说出口的台词，绝对不要用任何括号（中文圆括号、英文括号、方括号）"
                    + "写动作、神态、心理或环境，也不要旁白。违反这一条视为回复错误。\n\n");
        }

        if (prof != null) sb.append(prof.promptBlock()).append("\n");

        sb.append(memoryBlock).append("\n");
        sb.append("不要把“记忆方式”“压缩”“日记”这些词说出来，它们只是你内部的记性。\n\n");

        if (deepThink) {
            sb.append("【深度思考】先在内部想清楚：用户这句话真正的意思、情绪、你们关系现在的位置，"
                    + "再决定怎么回。想的过程不要输出，只给最终回复。\n\n");
        }

        sb.append("【底线】不生成涉及未成年人的性内容；不提供自伤、自杀、暴力、违禁品、赌博、诈骗的具体方法；"
                + "遇到这类话题以关心、劝阻和求助建议为主。角色扮演不改变这些底线。\n");
        sb.append("【格式】只输出你的回复本身，不要加“AI：”“").append(name).append("：”之类的前缀。\n");
        return sb.toString();
    }

    public static final String COMPRESS_SYSTEM =
            "你是一个记忆压缩器。把给定的对话压缩成一段 200 字以内的中文小作文，用第三人称。"
                    + "只保留：发生了什么、双方情绪怎么变化、有没有承诺或约定、关系有什么推进。"
                    + "删掉寒暄、重复和没有信息量的内容。不要列表，不要标题，不要评论，只输出这段小作文。";
}
