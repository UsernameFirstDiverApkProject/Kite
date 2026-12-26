package com.kitesol.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Calendar;

/** Birthday captured once, stored locally, then summarised as a rough age for the model. */
public final class Profile {
    public static final int MIN_YEAR = 1930;   // 1.9.4：原先 1999 导致 “>40 岁” 分支永远不可达
    public static int maxYear() {
        return java.util.Calendar.getInstance().get(java.util.Calendar.YEAR);
    }

    public final int year, month, day;

    public Profile(int y, int m, int d) { year = y; month = m; day = d; }

    public static Profile load(Context c) {
        SharedPreferences sp = c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE);
        int y = sp.getInt("birth_y", 0);
        int m = sp.getInt("birth_m", 0);
        int d = sp.getInt("birth_d", 0);
        if (y == 0) return null;
        return new Profile(y, m, d);
    }

    public void save(Context c) {
        c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).edit()
                .putInt("birth_y", year).putInt("birth_m", month).putInt("birth_d", day)
                .putBoolean("birth_set", true).apply();
    }

    public int age() {
        Calendar now = Calendar.getInstance();
        int a = now.get(Calendar.YEAR) - year;
        int cm = now.get(Calendar.MONTH) + 1;
        int cd = now.get(Calendar.DAY_OF_MONTH);
        if (cm < month || (cm == month && cd < day)) a--;
        return Math.max(0, a);
    }

    public boolean suspiciousOld() { return age() > 40; }

    public boolean childMode() { return age() < 10; }

    public String display() {
        return String.format(java.util.Locale.US, "%04d-%02d-%02d", year, month, day);
    }

    /** Text injected into the system prompt as the "rough age" hint. */
    public String promptBlock() {
        int a = age();
        StringBuilder sb = new StringBuilder();
        sb.append("【用户登记信息】用户自报大致年龄约 ").append(a).append(" 岁（用户自述，仅作参考，不要追问生日）。\n");
        if (suspiciousOld()) {
            sb.append("注意：该年龄明显偏大，疑似为避免未成年人限制而故意填大。请按更保守的标准回应，"
                    + "不提供任何成人向、酒类、赌博、危险行为细节内容，并按青少年可接受的口吻交流。\n");
        } else if (childMode()) {
            sb.append("注意：用户可能为儿童（10 岁以下）。请使用简单、温和、易理解的表达；不涉及恋爱、暴力、恐怖、"
                    + "自伤、成瘾等不适宜内容；遇到困惑或危险时引导其告诉家长或老师。\n");
        } else if (a < 18) {
            sb.append("注意：用户可能为未成年人。避免成人向、恋爱推进、酒精烟草、危险挑战等内容。\n");
        }
        return sb.toString();
    }
}
