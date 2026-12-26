package com.kitesol.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Calendar;

/**
 * 两套外观材质（经典毛玻璃 / 液态玻璃）与三种明暗模式（昼夜循环 / 白昼 / 黑夜）。
 * 默认仍是 1.6.0 的经典毛玻璃 + 按时间自动昼夜切换。
 */
public final class Theme {
    public static final String MODE_AUTO = "auto";
    public static final String MODE_DAY = "day";
    public static final String MODE_NIGHT = "night";
    static final String KEY_MODE = "theme_mode";
    static final String KEY_LIQUID = "theme_liquid";

    public final boolean night;
    public final boolean liquid;
    /** 直接压在壁纸上的亮银蓝文字配色（音色整页专用），普通界面仍用原配色。 */
    public final boolean overlay;
    public final int bgTop, bgBottom;
    public final int blobA, blobB, blobC;
    public final int text, sub, faint;
    public final int glass, glassStrong, stroke, divider;
    public final int accent, accentSoft, bubbleMe, bubbleMeText, bubbleBot, bubbleBotText;
    public final int danger, ok, warn;

    private Theme(boolean night, boolean liquid) {
        this.night = night;
        this.liquid = liquid;
        this.overlay = false;
        if (!liquid) {
            if (night) {
                bgTop = 0xFF05070C; bgBottom = 0xFF0B1322;
                blobA = 0xFF17365F; blobB = 0xFF2A1F52; blobC = 0xFF0C3540;
                text = 0xFFE9F1FF; sub = 0xFF93A6BF; faint = 0xFF5E7089;
                glass = 0x0FFFFFFF; glassStrong = 0x33FFFFFF; stroke = 0x33FFFFFF;
                divider = 0x22FFFFFF;
                accent = 0xFF6FA8FF; accentSoft = 0x336FA8FF;
                bubbleMe = 0xFF2A5BEA; bubbleMeText = 0xFFFFFFFF;
                bubbleBot = 0x16FFFFFF; bubbleBotText = 0xFFE9F1FF;
                danger = 0xFFFF7A7A; ok = 0xFF57D9A3; warn = 0xFFFFC46B;
            } else {
                bgTop = 0xFFEDF3FC; bgBottom = 0xFFD9E5F7;
                blobA = 0xFFAFCBFF; blobB = 0xFFE3D6FF; blobC = 0xFFC4ECFF;
                text = 0xFF17233A; sub = 0xFF5B6B84; faint = 0xFF8B99AE;
                glass = 0x73FFFFFF; glassStrong = 0xCCFFFFFF; stroke = 0x40FFFFFF;
                divider = 0x1517233A;
                accent = 0xFF2E6BFF; accentSoft = 0x222E6BFF;
                bubbleMe = 0xFF2E6BFF; bubbleMeText = 0xFFFFFFFF;
                bubbleBot = 0xE6FFFFFF; bubbleBotText = 0xFF17233A;
                danger = 0xFFC8342F; ok = 0xFF12855C; warn = 0xFFA86400;
            }
        } else {
            // 液态玻璃：更通透的彩色流体底、更亮的边缘高光，文字保持足够对比度。
            if (night) {
                bgTop = 0xFF030812; bgBottom = 0xFF0A1A31;
                blobA = 0xFF1B62FF; blobB = 0xFF8A3DFF; blobC = 0xFF00CFFF;
                text = 0xFFF5F9FF; sub = 0xFFC6D8F0; faint = 0xFF9DB6D8;
                glass = 0x29FFFFFF; glassStrong = 0x4DFFFFFF; stroke = 0x66FFFFFF;
                divider = 0x24FFFFFF;
                accent = 0xFF67C8FF; accentSoft = 0x3D67C8FF;
                bubbleMe = 0xCC2566F0; bubbleMeText = 0xFFFFFFFF;
                bubbleBot = 0x29FFFFFF; bubbleBotText = 0xFFF5F9FF;
                danger = 0xFFFF7A7A; ok = 0xFF57D9A3; warn = 0xFFFFC46B;
            } else {
                bgTop = 0xFFE6F6FF; bgBottom = 0xFFF3ECFF;
                blobA = 0xFF7FD4FF; blobB = 0xFFFFB4E6; blobC = 0xFF9CFFE0;
                text = 0xFF0B1B34; sub = 0xFF344D6E; faint = 0xFF6A7F9C;
                glass = 0x66FFFFFF; glassStrong = 0xCCFFFFFF; stroke = 0x99FFFFFF;
                divider = 0x1F0B1B34;
                accent = 0xFF0A84FF; accentSoft = 0x2E0A84FF;
                bubbleMe = 0xE60A6CFF; bubbleMeText = 0xFFFFFFFF;
                bubbleBot = 0x99FFFFFF; bubbleBotText = 0xFF0B1B34;
                danger = 0xFFC8342F; ok = 0xFF0C8A61; warn = 0xFFA86400;
            }
        }
    }

    /** 亮银蓝壁纸文字版：只改文字与强调色，保留当前明暗与材质。 */
    private Theme(Theme base) {
        night = base.night; liquid = base.liquid; overlay = true;
        bgTop = base.bgTop; bgBottom = base.bgBottom;
        blobA = base.blobA; blobB = base.blobB; blobC = base.blobC;
        glass = base.glass; glassStrong = base.glassStrong; stroke = base.stroke; divider = base.divider;
        bubbleMe = base.bubbleMe; bubbleMeText = base.bubbleMeText;
        bubbleBot = base.bubbleBot; bubbleBotText = base.bubbleBotText;
        danger = base.danger; ok = base.ok; warn = base.warn;
        text = 0xFFF6FBFF;
        sub = 0xFFD2ECFF;
        faint = 0xFFA9DAFF;
        accent = 0xFF8BE0FF;
        accentSoft = 0x408BE0FF;
    }

    /**
     * 音色页专用配色：
     *  - 液态玻璃 / 黑夜：纸上叠玻璃或深色底，用带柔影的亮银蓝；
     *  - 经典白昼：纸本身是浅色，用深色正文 + 清晰的亮蓝小字（不再用灰字），避免白字压白底看不清。
     */
    public Theme overlay() {
        if (liquid || night) return new Theme(this);
        Theme t = new Theme(this, true);
        return t;
    }

    /** 经典白昼的音色页配色：保留浅色玻璃卡片，只把次要文字/强调色换成亮蓝。 */
    private Theme(Theme base, boolean lightBlue) {
        night = base.night; liquid = base.liquid; overlay = false;
        bgTop = base.bgTop; bgBottom = base.bgBottom;
        blobA = base.blobA; blobB = base.blobB; blobC = base.blobC;
        glass = base.glass; glassStrong = base.glassStrong; stroke = base.stroke; divider = base.divider;
        bubbleMe = base.bubbleMe; bubbleMeText = base.bubbleMeText;
        bubbleBot = base.bubbleBot; bubbleBotText = base.bubbleBotText;
        danger = base.danger; ok = base.ok; warn = base.warn;
        text = base.text;
        sub = 0xFF2F5FA8;
        faint = 0xFF3A6DB8;
        accent = 0xFF2E6BFF;
        accentSoft = 0x222E6BFF;
    }

    /** 测试用：强制当前明暗；生产环境为 null。 */
    static Boolean forceNight = null;
    /** 测试用：强制液态玻璃开 / 关；生产环境为 null。 */
    static Boolean forceLiquid = null;

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE);
    }

    public static String mode(Context c) {
        String m = prefs(c).getString(KEY_MODE, MODE_AUTO);
        if (MODE_DAY.equals(m) || MODE_NIGHT.equals(m)) return m;
        return MODE_AUTO;
    }

    public static void setMode(Context c, String mode) {
        String m = MODE_DAY.equals(mode) || MODE_NIGHT.equals(mode) ? mode : MODE_AUTO;
        prefs(c).edit().putString(KEY_MODE, m).apply();
    }

    public static boolean liquidEnabled(Context c) {
        return prefs(c).getBoolean(KEY_LIQUID, false);
    }

    public static void setLiquid(Context c, boolean on) {
        prefs(c).edit().putBoolean(KEY_LIQUID, on).apply();
    }

    public static String modeLabel(Context c) {
        String m = mode(c);
        if (MODE_DAY.equals(m)) return "白昼模式";
        if (MODE_NIGHT.equals(m)) return "黑夜模式";
        return "昼夜循环";
    }

    public static String styleSummary(Context c) {
        Theme t = of(c);
        return (t.liquid ? "液态玻璃" : "经典毛玻璃") + " · " + modeLabel(c);
    }

    public static Theme of(Context c) {
        boolean night;
        if (forceNight != null) {
            night = forceNight;
        } else {
            String m = mode(c);
            if (MODE_DAY.equals(m)) night = false;
            else if (MODE_NIGHT.equals(m)) night = true;
            else {
                Calendar cal = Calendar.getInstance();
                int hour = cal.get(Calendar.HOUR_OF_DAY);
                night = hour < 6 || hour >= 19;
            }
        }
        boolean liquid = forceLiquid != null ? forceLiquid : liquidEnabled(c);
        return new Theme(night, liquid);
    }

    public static float dp(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    public static float sp(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().scaledDensity;
    }

    public static int withAlpha(int color, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255f)));
        return (color & 0x00FFFFFF) | (a << 24);
    }
}
