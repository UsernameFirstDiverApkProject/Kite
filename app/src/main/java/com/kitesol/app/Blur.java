package com.kitesol.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

/** Downscale + repeated box blur, so the glass backdrop is cheap on every device. */
public final class Blur {
    private Blur() {}

    public static Bitmap of(View root) {
        int w = root.getWidth();
        int h = root.getHeight();
        if (w <= 0 || h <= 0) return null;
        int sw = Math.max(1, w / 10);
        int sh = Math.max(1, h / 10);
        Bitmap small = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(small);
        c.scale(sw / (float) w, sh / (float) h);
        root.draw(c);
        return blur(small, 3);
    }

    public static Bitmap blur(Bitmap src, int rounds) {
        int w = src.getWidth();
        int h = src.getHeight();
        int[] pix = new int[w * h];
        src.getPixels(pix, 0, w, 0, 0, w, h);
        for (int r = 0; r < rounds; r++) {
            boxPass(pix, w, h, true);
            boxPass(pix, w, h, false);
        }
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(pix, 0, w, 0, 0, w, h);
        return out;
    }

    private static void boxPass(int[] pix, int w, int h, boolean horizontal) {
        int radius = 2;
        int[] out = new int[pix.length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int a = 0, r = 0, g = 0, b = 0, n = 0;
                for (int k = -radius; k <= radius; k++) {
                    int sx = horizontal ? x + k : x;
                    int sy = horizontal ? y : y + k;
                    if (sx < 0 || sy < 0 || sx >= w || sy >= h) continue;
                    int p = pix[sy * w + sx];
                    a += (p >>> 24) & 0xFF;
                    r += (p >> 16) & 0xFF;
                    g += (p >> 8) & 0xFF;
                    b += p & 0xFF;
                    n++;
                }
                out[y * w + x] = ((a / n) << 24) | ((r / n) << 16) | ((g / n) << 8) | (b / n);
            }
        }
        System.arraycopy(out, 0, pix, 0, pix.length);
    }
}
