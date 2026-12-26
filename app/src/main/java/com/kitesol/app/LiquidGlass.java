package com.kitesol.app;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * 液态玻璃的自绘工具：分层透明填充 + 顶部镜面高光 + 底部厚度暗边 +
 * 随圆角转折的亮边。全部使用 Canvas 渐变 / 裁剪，Android 7.0 起都能画；
 * 不依赖 Android 13 的 AGSL 折射着色器（思路参考 iOS 26 Liquid Glass
 * 以及 MicMask 的圆角玻璃透镜：边缘折射亮带 + 顶部高光 + 软阴影）。
 */
final class LiquidGlass {
    private LiquidGlass() {}

    /** Canvas.getDensity() 返回的是 dpi（160 = mdpi），这里换算成 dp 倍率。 */
    private static float dp(Canvas c) {
        int dpi = c.getDensity();
        return dpi > 0 ? dpi / 160f : 1f;
    }

    static int whiteTop(Theme th) { return th.night ? 0x52FFFFFF : 0xB8FFFFFF; }
    static int whiteBottom(Theme th) { return th.night ? 0x12FFFFFF : 0x5CFFFFFF; }
    static int rim(Theme th) { return th.night ? 0xC4FFFFFF : 0xFFFFFFFF; }
    static int rimSoft(Theme th) { return th.night ? 0x33FFFFFF : 0x66FFFFFF; }
    static int accent2(Theme th) { return th.night ? 0xFF9C7CFF : 0xFF3EC7FF; }
    static int shadow(Theme th) { return th.night ? 0x66000000 : 0x30245792; }

    static int topBlue(Theme th) { return th.night ? 0xFF62D8FF : 0xFF58CCFF; }
    static int bottomBlue(Theme th) { return th.night ? 0xFF2B68FF : 0xFF0A6CFF; }
    static int deepBlue(Theme th) { return th.night ? 0xFF7C56FF : 0xFF5C5CFF; }

    private static Path roundPath(RectF r, float rad) {
        Path p = new Path();
        p.addRoundRect(r, rad, rad, Path.Direction.CW);
        return p;
    }

    private static RectF inset(RectF r, float d) {
        return new RectF(r.left + d, r.top + d, r.right - d, r.bottom - d);
    }

    private static int baseColor(Theme th, int override, boolean top) {
        if (override == -1) return top ? whiteTop(th) : whiteBottom(th);
        float a = ((override >>> 24) & 0xFF) / 255f;
        float na = top ? Math.min(1f, a * 0.92f + 0.08f) : Math.min(1f, a * 0.55f + 0.04f);
        return Theme.withAlpha(override, na);
    }

    /** 通用液态玻璃面板：卡片、弹窗、提示条、输入框底座都用它。 */
    static void panel(Canvas c, RectF r, float rad, Theme th, int fillOverride) {
        if (r.width() <= 0f || r.height() <= 0f) return;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // 外发光 / 软阴影，替代高版本才有的实时模糊阴影。
        final float d = dp(c);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(5f * d);
        p.setColor(Theme.withAlpha(th.accent, th.night ? 0.13f : 0.10f));
        c.drawRoundRect(r, rad, rad, p);

        int top = baseColor(th, fillOverride, true);
        int bottom = baseColor(th, fillOverride, false);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(r.left, r.top, r.left, r.bottom, top, bottom, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, rad, rad, p);
        p.setShader(null);

        // 在玻璃内部叠镜面高光、彩色折射和底部厚度阴影。
        int save = c.save();
        c.clipPath(roundPath(r, rad));
        float w = r.width(), h = r.height();
        p.setShader(new RadialGradient(r.left + w * 0.20f, r.top + h * 0.02f,
                Math.max(w * 0.62f, rad * 2.4f),
                new int[]{Theme.withAlpha(0xFFFFFFFF, th.night ? 0.34f : 0.64f), 0x00FFFFFF},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(r, p);
        p.setShader(new RadialGradient(r.right - w * 0.12f, r.bottom + h * 0.12f,
                Math.max(w * 0.55f, rad * 2.2f),
                new int[]{Theme.withAlpha(accent2(th), th.night ? 0.26f : 0.20f), 0x00000000},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(r, p);
        p.setShader(new LinearGradient(0, r.top + h * 0.55f, 0, r.bottom,
                0x00000000, th.night ? 0x44000000 : 0x22204678, Shader.TileMode.CLAMP));
        c.drawRect(r, p);
        // 左上角的透镜亮斑，让玻璃像有弧度。
        p.setShader(new RadialGradient(r.left + w * 0.14f, r.top + h * 0.18f,
                Math.max(rad * 1.6f, w * 0.22f),
                new int[]{Theme.withAlpha(0xFFFFFFFF, th.night ? 0.26f : 0.44f), 0x00FFFFFF},
                new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(r, p);
        android.graphics.Paint s2 = p;
        s2.setShader(null);
        // 斜向折射带：一条宽而淡的弧形亮带。
        Path band = new Path();
        band.moveTo(r.left - rad * 0.4f, r.top + h * 0.56f);
        band.cubicTo(r.left + w * 0.28f, r.top + h * 0.20f, r.left + w * 0.62f, r.top + h * 0.62f,
                r.right + rad * 0.3f, r.top + h * 0.30f);
        s2.setStyle(Paint.Style.STROKE);
        s2.setStrokeCap(Paint.Cap.ROUND);
        s2.setStrokeWidth(Math.max(5f * d, h * 0.18f));
        s2.setColor(Theme.withAlpha(0xFFFFFFFF, th.night ? 0.07f : 0.12f));
        c.drawPath(band, s2);
        c.restoreToCount(save);

        // 外圈亮边：从左上高光过渡到右下柔和边线。
        p.setStyle(Paint.Style.STROKE);
        RectF rr = inset(r, 0.7f * d);
        p.setStrokeWidth(1.3f * d);
        p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                new int[]{rim(th), Theme.withAlpha(0xFFFFFFFF, 0.42f), rimSoft(th)},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(rr, Math.max(0f, rad - 0.7f), Math.max(0f, rad - 0.7f), p);
        p.setShader(null);
        // 内圈细边，模拟玻璃厚度。
        p.setStrokeWidth(0.9f * d);
        p.setColor(Theme.withAlpha(0xFFFFFFFF, th.night ? 0.14f : 0.30f));
        RectF r2 = inset(r, 2.4f * d);
        if (r2.width() > 0 && r2.height() > 0)
            c.drawRoundRect(r2, Math.max(0f, rad - 2.4f * d), Math.max(0f, rad - 2.4f * d), p);

        // 顶缘镜面高光短线，只画在中间偏左，避免像普通描边。
        if (r.width() > rad * 2f + 24f) {
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(1.5f * d);
            p.setColor(Theme.withAlpha(0xFFFFFFFF, th.night ? 0.62f : 0.90f));
            float y = r.top + 1.8f * d;
            c.drawLine(r.left + rad * 0.95f, y, r.right - rad * 1.55f, y, p);
        }
    }

    /** 胶囊按钮背景；文字由 PillButton 自己画。 */
    static void pill(Canvas c, RectF r, float rad, Theme th, boolean primary, boolean pressed) {
        if (primary) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            final float d = dp(c);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(6f * d);
            p.setColor(Theme.withAlpha(th.accent, pressed ? 0.16f : 0.26f));
            c.drawRoundRect(r, rad, rad, p);

            p.setStyle(Paint.Style.FILL);
            int top = th.night ? 0xFF6ADFFF : 0xFF5AD0FF;
            int mid = th.night ? 0xFF3472FF : 0xFF0C82FF;
            int bot = th.night ? 0xFF7256FF : 0xFF5C5CFF;
            p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                    new int[]{top, mid, bot}, new float[]{0f, 0.46f, 1f}, Shader.TileMode.CLAMP));
            p.setAlpha(pressed ? 205 : 255);
            c.drawRoundRect(r, rad, rad, p);
            p.setShader(null);

            int save = c.save();
            c.clipPath(roundPath(r, rad));
            p.setShader(new LinearGradient(0, r.top, 0, r.top + r.height() * 0.58f,
                    Theme.withAlpha(0xFFFFFFFF, 0.42f), 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
            p.setShader(new RadialGradient(r.left + r.width() * 0.22f, r.top + r.height() * 0.15f,
                    r.width() * 0.45f, Theme.withAlpha(0xFFFFFFFF, 0.38f), 0x00FFFFFF,
                    Shader.TileMode.CLAMP));
            c.drawRect(r, p);
            p.setShader(null);
            if (pressed) {
                p.setColor(0x18000000);
                c.drawRect(r, p);
            }
            c.restoreToCount(save);

            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.3f * d);
            p.setColor(Theme.withAlpha(0xFFFFFFFF, 0.62f));
            RectF rr = inset(r, 0.7f * d);
            c.drawRoundRect(rr, Math.max(0f, rad - 0.7f * d), Math.max(0f, rad - 0.7f * d), p);
            p.setStrokeWidth(1.6f * d);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(Theme.withAlpha(0xFFFFFFFF, 0.70f));
            if (r.width() > 60f * d)
                c.drawLine(r.left + rad * 0.8f, r.top + 2f * d, r.right - rad * 1.1f, r.top + 2f * d, p);
        } else {
            panel(c, r, rad, th, pressed ? th.glassStrong : -1);
        }
    }

    /** 小圆形玻璃按钮（顶栏图标 / 消息操作）。 */
    static void glassCircle(Canvas c, float cx, float cy, float rad, Theme th, boolean active) {
        final float d = dp(c);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (active) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(5f * d);
            p.setColor(Theme.withAlpha(th.accent, 0.28f));
            c.drawCircle(cx, cy, rad, p);
        }
        p.setStyle(Paint.Style.FILL);
        if (active) {
            p.setShader(new LinearGradient(cx, cy - rad, cx, cy + rad,
                    topBlue(th), bottomBlue(th), Shader.TileMode.CLAMP));
        } else {
            p.setShader(new LinearGradient(cx, cy - rad, cx, cy + rad,
                    th.night ? 0x55FFFFFF : 0xB8FFFFFF,
                    th.night ? 0x14FFFFFF : 0x4DFFFFFF, Shader.TileMode.CLAMP));
        }
        c.drawCircle(cx, cy, rad, p);
        p.setShader(null);
        p.setShader(new RadialGradient(cx - rad * 0.32f, cy - rad * 0.40f, rad * 1.05f,
                Theme.withAlpha(0xFFFFFFFF, th.night ? 0.34f : 0.58f), 0x00FFFFFF,
                Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, rad, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.2f * d);
        p.setColor(active ? Theme.withAlpha(0xFFFFFFFF, 0.68f) : rim(th));
        c.drawCircle(cx, cy, Math.max(0f, rad - 0.6f * d), p);
        p.setStyle(Paint.Style.FILL);
    }

    /** 小胶囊芯片。 */
    static void chip(Canvas c, RectF r, Theme th, boolean selected) {
        final float d = dp(c);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float rad = r.height() / 2f;
        p.setStyle(Paint.Style.FILL);
        if (th.overlay) {
            // 壁纸上的标签：深色玻璃底 + 亮银蓝描边，避免白底白字看不清。
            p.setColor(selected ? 0x66206BFF : 0x66071428);
            c.drawRoundRect(r, rad, rad, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.3f * d);
            p.setColor(selected ? 0xD97FD9FF : 0x88CBE8FF);
            RectF rr = inset(r, 0.65f * d);
            c.drawRoundRect(rr, Math.max(0f, rad - 0.65f * d), Math.max(0f, rad - 0.65f * d), p);
            return;
        }
        p.setColor(selected ? 0x550A84FF : 0x55FFFFFF);
        c.drawRoundRect(r, rad, rad, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.3f * d);
        p.setColor(selected ? 0xFF0A84FF : 0x88FFFFFF);
        RectF rr = inset(r, 0.65f * d);
        c.drawRoundRect(rr, Math.max(0f, rad - 0.65f * d), Math.max(0f, rad - 0.65f * d), p);
    }
}
