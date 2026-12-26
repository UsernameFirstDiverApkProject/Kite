package com.kitesol.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.List;

/** Folded reasoning block: a one-line header that expands on tap. */
public final class ThinkView extends android.view.View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Theme th;
    private String body;
    private boolean open;
    private final List<String> lines = new ArrayList<>();
    private float lineH;
    private int width;

    public ThinkView(Context c, String body, int maxWidthPx) {
        super(c);
        th = Theme.of(c);
        this.body = body == null ? "" : body;
        width = maxWidthPx;
        tp.setTextSize(Theme.sp(c, 12.5f));
        tp.setTypeface(U.REG);
        tp.setColor(th.sub);
        lineH = Theme.sp(c, 12.5f) * 1.5f;
    }

    public void toggle() { open = !open; wrap(); requestLayout(); invalidate(); }

    public boolean isOpen() { return open; }

    private void wrap() {
        lines.clear();
        if (!open || width <= 0) return;
        int pad = (int) Theme.dp(getContext(), 12f);
        int avail = width - pad * 2;
        for (String raw : body.split("\n", -1)) {
            if (raw.isEmpty()) { lines.add(""); continue; }
            StringBuilder line = new StringBuilder();
            for (int i = 0; i < raw.length(); i++) {
                char ch = raw.charAt(i);
                if (line.length() > 0 && tp.measureText(line.toString() + ch) > avail) {
                    lines.add(line.toString());
                    line = new StringBuilder();
                }
                line.append(ch);
            }
            if (line.length() > 0) lines.add(line.toString());
        }
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        if (wSpec > 0 && width == 0) width = MeasureSpec.getSize(wSpec);
        if (lines.isEmpty()) wrap();
        int headerH = (int) Theme.dp(getContext(), 36f);
        int pad = (int) Theme.dp(getContext(), 12f);
        int h = headerH + (open ? (int) (lines.size() * lineH + pad * 2) : 0);
        setMeasuredDimension(width, h);
    }

    @Override
    protected void onDraw(Canvas c) {
        RectF r = new RectF(0, 0, getWidth(), getHeight());
        if (th.liquid) {
            LiquidGlass.panel(c, r, Theme.dp(getContext(), 14f), th, -1);
        } else {
            p.setColor(th.night ? 0x12FFFFFF : 0x0D000000);
            c.drawRoundRect(r, Theme.dp(getContext(), 12f), Theme.dp(getContext(), 12f), p);
        }

        tp.setColor(th.accent);
        float pad = Theme.dp(getContext(), 12f);
        float cy = Theme.dp(getContext(), 18f);
        c.drawText(open ? "思考过程 · 收起" : "思考过程 · 展开", pad, cy - (tp.descent() + tp.ascent()) / 2f, tp);

        // chevron
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Theme.dp(getContext(), 1.4f));
        p.setColor(th.faint);
        float x = getWidth() - pad - Theme.dp(getContext(), 4f);
        android.graphics.Path path = new android.graphics.Path();
        if (open) {
            path.moveTo(x - Theme.dp(getContext(), 4f), cy + Theme.dp(getContext(), 2f));
            path.lineTo(x, cy - Theme.dp(getContext(), 3f));
            path.lineTo(x + Theme.dp(getContext(), 4f), cy + Theme.dp(getContext(), 2f));
        } else {
            path.moveTo(x - Theme.dp(getContext(), 4f), cy - Theme.dp(getContext(), 3f));
            path.lineTo(x, cy + Theme.dp(getContext(), 2f));
            path.lineTo(x + Theme.dp(getContext(), 4f), cy - Theme.dp(getContext(), 3f));
        }
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);

        if (open) {
            tp.setColor(th.sub);
            float y = Theme.dp(getContext(), 36f) + Theme.dp(getContext(), 12f) - tp.ascent();
            for (String l : lines) {
                c.drawText(l, pad, y, tp);
                y += lineH;
            }
        }
    }
}
