package com.kitesol.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.text.TextPaint;

import java.util.ArrayList;
import java.util.List;

/** Hand-drawn chat bubble with its own line breaking and a small tail. */
public final class BubbleView extends android.view.View {
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Theme th;
    private final boolean mine;
    private String text = "";
    private final List<String> lines = new ArrayList<>();
    private float lineH;
    private int maxWidth;

    public BubbleView(Context c, boolean mine, int maxWidthPx) {
        super(c);
        th = Theme.of(c);
        this.mine = mine;
        maxWidth = maxWidthPx;
        tp.setTextSize(Theme.sp(c, 15f));
        tp.setTypeface(U.REG);
        tp.setColor(mine ? th.bubbleMeText : th.bubbleBotText);
        lineH = Theme.sp(c, 15f) * 1.55f;
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(Theme.dp(c, 1f));
        edge.setColor(th.night ? 0x22FFFFFF : 0x22FFFFFF);
    }

    public void setText(String s) {
        text = s == null ? "" : s;
        relayout();
        requestLayout();
        invalidate();
    }

    public String text() { return text; }

    public void setMaxWidth(int px) { maxWidth = px; relayout(); requestLayout(); invalidate(); }

    private void relayout() {
        lines.clear();
        if (maxWidth <= 0) return;
        int pad = (int) Theme.dp(getContext(), 14f);
        int avail = Math.max((int) Theme.dp(getContext(), 60f), maxWidth - pad * 2);
        for (String raw : text.split("\n", -1)) {
            if (raw.isEmpty()) { lines.add(""); continue; }
            int start = 0;
            while (start < raw.length()) {
                int count = tp.breakText(raw, start, raw.length(), true, avail, null);
                if (count <= 0) count = 1;
                lines.add(raw.substring(start, start + count));
                start += count;
            }
        }
    }


    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        if (maxWidth <= 0) maxWidth = MeasureSpec.getSize(wSpec);
        if (lines.isEmpty()) relayout();
        int pad = (int) Theme.dp(getContext(), 14f);
        int w = 0;
        for (String l : lines) w = Math.max(w, (int) tp.measureText(l));
        w = Math.min(maxWidth, w + pad * 2);
        int h = (int) (lines.size() * lineH) + pad * 2 - (int) Theme.dp(getContext(), 2f);
        setMeasuredDimension(Math.max((int) Theme.dp(getContext(), 48f), w), Math.max((int) Theme.dp(getContext(), 40f), h));
    }

    @Override
    protected void onDraw(Canvas c) {
        RectF r = new RectF(0, 0, getWidth(), getHeight());
        float rad = Theme.dp(getContext(), th.liquid ? 22f : 16f);
        if (th.liquid) {
            if (mine) {
                bg.setStyle(Paint.Style.FILL);
                bg.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                        new int[]{th.night ? 0xFF5AD2FF : 0xFF4CC0FF, th.accent, LiquidGlass.accent2(th)},
                        new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
                c.drawRoundRect(r, rad, rad, bg);
                bg.setShader(null);
                int save = c.save();
                Path clip = new Path();
                clip.addRoundRect(r, rad, rad, Path.Direction.CW);
                c.clipPath(clip);
                bg.setShader(new LinearGradient(0, r.top, 0, r.top + r.height() * 0.62f,
                        0x66FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
                c.drawRect(r, bg);
                bg.setShader(new RadialGradient(r.left + r.width() * 0.2f, r.top + r.height() * 0.08f,
                        Math.max(r.width() * 0.75f, rad * 2.5f), 0x55FFFFFF, 0x00FFFFFF,
                        Shader.TileMode.CLAMP));
                c.drawRect(r, bg);
                bg.setShader(null);
                c.restoreToCount(save);
                edge.setStyle(Paint.Style.STROKE);
                edge.setStrokeWidth(Theme.dp(getContext(), 1.2f));
                edge.setColor(0x99FFFFFF);
                RectF rr = new RectF(r.left + Theme.dp(getContext(), 0.6f), r.top + Theme.dp(getContext(), 0.6f),
                        r.right - Theme.dp(getContext(), 0.6f), r.bottom - Theme.dp(getContext(), 0.6f));
                c.drawRoundRect(rr, rad - Theme.dp(getContext(), 0.6f), rad - Theme.dp(getContext(), 0.6f), edge);
                tp.setColor(0xFFFFFFFF);
            } else {
                LiquidGlass.panel(c, r, rad, th, -1);
                tp.setColor(th.bubbleBotText);
            }
        } else {
            bg.setColor(mine ? th.bubbleMe : th.bubbleBot);
            c.drawRoundRect(r, rad, rad, bg);
            if (!mine) {
                edge.setColor(th.night ? 0x1FFFFFFF : 0x14FFFFFF);
                c.drawRoundRect(r, rad, rad, edge);
            }
        }
        float pad = Theme.dp(getContext(), 14f);
        float y = pad - tp.ascent() + Theme.dp(getContext(), 2f);
        for (String l : lines) {
            c.drawText(l, pad, y, tp);
            y += lineH;
        }
    }
}
