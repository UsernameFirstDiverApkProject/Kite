package com.kitesol.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.widget.LinearLayout;

/** Self-drawn frosted card: translucent fill, hairline stroke, top light. */
public class GlassBox extends LinearLayout {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private Theme theme;
    private float radius = 24f;
    private int fillColor = -1;

    public GlassBox(Context c) { this(c, null); }

    public GlassBox(Context c, AttributeSet attrs) {
        super(c, attrs);
        setWillNotDraw(false);
        setOrientation(VERTICAL);
        theme = Theme.of(c);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Theme.dp(c, 1f));
        shadow.setColor(0x33000000);
        radius = Theme.dp(c, 24f);
    }

    public GlassBox radius(float dp) { radius = Theme.dp(getContext(), dp); return this; }

    public GlassBox fill(int color) { fillColor = color; invalidate(); return this; }

    @Override
    protected void onDraw(Canvas canvas) {
        float pad = Theme.dp(getContext(), 10f);
        r.set(pad, pad, getWidth() - pad, getHeight() - pad);
        if (theme.liquid) {
            LiquidGlass.panel(canvas, r, radius, theme, fillColor);
            return;
        }
        stroke.setColor(theme.stroke);
        fill.setColor(fillColor != -1 ? fillColor : theme.glass);
        canvas.drawRoundRect(r, radius, radius, fill);
        canvas.drawRoundRect(r, radius, radius, stroke);
        sheen.setShader(new LinearGradient(0, r.top, 0, r.top + r.height() * 0.45f,
                theme.night ? 0x14FFFFFF : 0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(r, radius, radius, sheen);
    }
}
