package com.kitesol.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Dashed "set the look" slot, drawn by hand like the rest of the UI. */
public final class DashedBox extends View {
    private final Paint dash = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint plus = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Theme th;
    private String label = "点击设定 Ta 的容貌、形象";
    private boolean filled;

    public DashedBox(Context c) {
        super(c);
        th = Theme.of(c);
        dash.setStyle(Paint.Style.STROKE);
        dash.setStrokeWidth(Theme.dp(c, 1.1f));
        dash.setColor(Theme.of(c).night ? 0x44FFFFFF : 0x33000000);
        dash.setPathEffect(new DashPathEffect(new float[]{Theme.dp(c, 6f), Theme.dp(c, 5f)}, 0));
        tp.setColor(th.sub);
        tp.setTextSize(Theme.sp(c, 13f));
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(U.REG);
        plus.setStrokeWidth(Theme.dp(c, 1.4f));
        plus.setColor(th.faint);
        plus.setStyle(Paint.Style.STROKE);
    }

    public void setLabel(String s, boolean filledState) {
        label = s;
        filled = filledState;
        invalidate();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        setMeasuredDimension(w > 0 ? w : (int) Theme.dp(getContext(), 320f), (int) Theme.dp(getContext(), 92f));
    }

    @Override
    protected void onDraw(Canvas c) {
        float inset = Theme.dp(getContext(), 2f);
        RectF r = new RectF(inset, inset, getWidth() - inset, getHeight() - inset);
        if (th.liquid) {
            LiquidGlass.panel(c, r, Theme.dp(getContext(), 16f), th, -1);
            dash.setStrokeWidth(Theme.dp(getContext(), 1.3f));
            dash.setColor(Theme.withAlpha(th.accent, 0.62f));
            c.drawRoundRect(new RectF(r.left + Theme.dp(getContext(), 2f), r.top + Theme.dp(getContext(), 2f),
                    r.right - Theme.dp(getContext(), 2f), r.bottom - Theme.dp(getContext(), 2f)),
                    Theme.dp(getContext(), 14f), Theme.dp(getContext(), 14f), dash);
            plus.setColor(th.accent);
        } else {
            c.drawRoundRect(r, Theme.dp(getContext(), 14f), Theme.dp(getContext(), 14f), dash);
        }
        float cy = getHeight() / 2f;
        if (!filled) {
            float px = Theme.dp(getContext(), 14f);
            Path p = new Path();
            p.moveTo(px - Theme.dp(getContext(), 5f), cy);
            p.lineTo(px + Theme.dp(getContext(), 5f), cy);
            p.moveTo(px, cy - Theme.dp(getContext(), 5f));
            p.lineTo(px, cy + Theme.dp(getContext(), 5f));
            c.drawPath(p, plus);
            tp.setTextAlign(Paint.Align.LEFT);
            c.drawText(label, px + Theme.dp(getContext(), 16f),
                    cy - (tp.descent() + tp.ascent()) / 2f, tp);
        } else {
            c.save();
            c.clipRect(r.left + Theme.dp(getContext(), 10f), r.top, r.right - Theme.dp(getContext(), 10f), r.bottom);
            tp.setTextAlign(Paint.Align.LEFT);
            int maxW = (int) (r.width() - Theme.dp(getContext(), 32f));
            String line = label;
            if (tp.measureText(line) > maxW) {
                int n = tp.breakText(line, true, maxW, null);
                line = line.substring(0, Math.max(1, n - 1)) + "…";
            }
            c.drawText(line, r.left + Theme.dp(getContext(), 14f), cy - (tp.descent() + tp.ascent()) / 2f, tp);
            c.restore();
        }
        tp.setTextAlign(Paint.Align.CENTER);
    }
}
