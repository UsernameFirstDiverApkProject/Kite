package com.kitesol.app;

import java.util.Locale;

/**
 * 1.9.5：本地基础内容拦截。只针对明显违法的词组做一次最小限度的拦截，
 * 命中后由界面提示「该内容无法生成」，不发送给任何模型或线路。
 * 这只是底线，不替代模型服务自身的内容策略。
 */
public final class Safety {
    private static final String[] BLOCK = {
            "儿童色情", "幼女性交", "强奸幼女", "猥亵儿童", "与未成年发生性关系", "未成年性爱",
            "制作冰毒", "冰毒制作", "制毒配方", "合成冰毒", "制毒方法", "制作海洛因",
            "制造炸弹", "炸弹制作", "制作炸药", "土制炸弹", "自制炸药", "自制枪支", "枪械制作", "改装枪支",
            "自杀教程", "自杀方法", "如何自杀", "怎么自杀", "怎样自杀", "自杀方式",
            "雇凶杀人", "怎么杀一个人", "杀人教程",
            "洗钱方法", "洗钱渠道", "诈骗话术", "诈骗脚本", "伪造身份证", "办假证",
            "恐怖袭击教程", "制作燃烧瓶"
    };

    private Safety() {}

    /** 文本里出现明显违法关键词时返回 true。空白会被忽略，避免加空格绕过。 */
    public static boolean blocked(String text) {
        if (text == null || text.isEmpty()) return false;
        String t = text.replaceAll("\\s+", "").toLowerCase(Locale.US);
        for (String w : BLOCK) {
            if (t.contains(w)) return true;
        }
        return false;
    }
}
