package com.kitesol.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/**
 * Wallpaper layer. The light blobs are painted at 1/8 resolution and then
 * scaled up with filtering, which gives the soft frosted-glass backdrop while
 * staying cheap enough to animate continuously.
 */
public final class FrostView extends View {
    private final Theme theme;
    private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint upPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint scrim = new Paint();
    private final long start = SystemClock.uptimeMillis();
    private Bitmap low;
    private Canvas lowCanvas;
    private int frame;
    private int w, h;

    public FrostView(Context c) {
        super(c);
        theme = Theme.of(c);
        blobPaint.setMaskFilter(new BlurMaskFilter(18f, BlurMaskFilter.Blur.NORMAL));
        upPaint.setFilterBitmap(true);
        upPaint.setDither(true);
    }

    @Override
    protected void onSizeChanged(int nw, int nh, int ow, int oh) {
        super.onSizeChanged(nw, nh, ow, oh);
        w = nw; h = nh;
        low = Bitmap.createBitmap(Math.max(1, nw / 8), Math.max(1, nh / 8), Bitmap.Config.ARGB_8888);
        lowCanvas = new Canvas(low);
        basePaint.setShader(new LinearGradient(0, 0, 0, h,
                theme.bgTop, theme.bgBottom, Shader.TileMode.CLAMP));
    }

    private void paintLow(long now) {
        if (lowCanvas == null) return;
        float t = (now - start) / 1000f;
        lowCanvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR);
        lowCanvas.drawRect(0, 0, low.getWidth(), low.getHeight(), basePaint);

        float lw = low.getWidth(), lh = low.getHeight();
        if (theme.liquid) {
            // 液态玻璃：更饱和的彩色流体、缓慢舒展的光带与顶部镜面反光。
            float[] cx = {0.10f, 0.90f, 0.56f, 0.20f, 0.82f};
            float[] cy = {0.16f, 0.20f, 0.88f, 0.76f, 0.58f};
            int[] colors = {theme.blobA, theme.blobB, theme.blobC, theme.accent, theme.blobB};
            float[] rads = {0.48f, 0.44f, 0.42f, 0.34f, 0.30f};
            for (int i = 0; i < 5; i++) {
                float dx = (float) Math.sin(t * 0.23f + i * 1.9f) * lw * 0.13f;
                float dy = (float) Math.cos(t * 0.19f + i * 1.3f) * lh * 0.08f;
                blobPaint.setStyle(Paint.Style.FILL);
                blobPaint.setColor(colors[i]);
                blobPaint.setAlpha(theme.night ? 138 : 200);
                lowCanvas.drawCircle(cx[i] * lw + dx, cy[i] * lh + dy, rads[i] * lw, blobPaint);
            }
            // 三条横向流动的折射光带。
            blobPaint.setStyle(Paint.Style.STROKE);
            blobPaint.setStrokeCap(Paint.Cap.ROUND);
            blobPaint.setStrokeWidth(Math.max(8f, lw * 0.085f));
            for (int k = 0; k < 3; k++) {
                float baseY = (0.24f + 0.21f * k) * lh;
                float off = (float) Math.sin(t * 0.24f + k * 2.1f) * lh * 0.09f;
                Path path = new Path();
                path.moveTo(-0.15f * lw, baseY + off);
                path.cubicTo(lw * 0.28f, baseY - lh * 0.16f + off,
                        lw * 0.62f, baseY + lh * 0.18f - off,
                        lw * 1.15f, baseY - lh * 0.04f + off * 0.5f);
                blobPaint.setColor(0xFFFFFFFF);
                blobPaint.setAlpha(theme.night ? (18 + k * 5) : (62 + k * 8));
                lowCanvas.drawPath(path, blobPaint);
            }
            blobPaint.setStyle(Paint.Style.FILL);
            // 顶部大镜面光与底部深色托底。
            blobPaint.setColor(0xFFFFFFFF);
            blobPaint.setAlpha(theme.night ? 18 : 62);
            lowCanvas.drawCircle(lw * 0.50f, -lh * 0.04f, lw * 0.62f, blobPaint);
            scrim.setShader(new LinearGradient(0, lh * 0.55f, 0, lh,
                    0x00000000, theme.night ? 0x77020710 : 0x221A3C66, Shader.TileMode.CLAMP));
            lowCanvas.drawRect(0, 0, lw, lh, scrim);
            scrim.setShader(null);
            return;
        }
        float[] cx = {0.18f, 0.86f, 0.62f};
        float[] cy = {0.22f, 0.30f, 0.88f};
        int[] colors = {theme.blobA, theme.blobB, theme.blobC};
        for (int i = 0; i < 3; i++) {
            float dx = (float) Math.sin(t * 0.20f + i * 2.1f) * lw * 0.10f;
            float dy = (float) Math.cos(t * 0.16f + i * 1.4f) * lh * 0.06f;
            blobPaint.setColor(colors[i]);
            blobPaint.setAlpha(theme.night ? 150 : 190);
            lowCanvas.drawCircle(cx[i] * lw + dx, cy[i] * lh + dy,
                    (theme.night ? 0.34f : 0.40f) * lw, blobPaint);
        }
        // A soft horizontal band keeps the middle readable behind cards.
        blobPaint.setColor(theme.night ? 0x332B4E86 : 0x33FFFFFF);
        blobPaint.setAlpha(theme.night ? 110 : 160);
        lowCanvas.drawCircle(lw * 0.5f, lh * 0.52f, lw * 0.30f, blobPaint);

        scrim.setColor(theme.night ? 0x66000000 : 0x18FFFFFF);
        lowCanvas.drawRect(0, 0, lw, lh, scrim);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        if (low == null) return;
        if ((frame++ & 1) == 0) paintLow(now);
        canvas.drawBitmap(low, null, new android.graphics.Rect(0, 0, w, h), upPaint);
        postInvalidateOnAnimation();
    }
}
