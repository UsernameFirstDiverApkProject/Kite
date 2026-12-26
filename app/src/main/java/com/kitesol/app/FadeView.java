package com.kitesol.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

/** Soft vertical fade so floating bars never collide with scrolled content. */
class FadeView extends View {
    private final Paint p = new Paint();
    private final int[] colors;

    FadeView(Context c, int[] colors) {
        super(c);
        this.colors = colors;
    }

    @Override
    protected void onDraw(Canvas c) {
        p.setShader(new LinearGradient(0, 0, 0, getHeight(), colors, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, getWidth(), getHeight(), p);
    }
}
