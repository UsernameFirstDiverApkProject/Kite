package com.kitesol.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

/** Two-line option row: title on top, wrapped description underneath. No overlap, ever. */
public class MenuRow extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint dp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint bp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Theme th;
    private final String title;
    private String desc;
    private String badge;
    private boolean accent;
    private boolean chevron;
    private StaticLayout layout;

    public MenuRow(Context c, String title, String desc) {
        super(c);
        th = Theme.of(c);
        this.title = title == null ? "" : title;
        this.desc = desc == null ? "" : desc;
        tp.setTypeface(U.MED);
        tp.setTextSize(Theme.sp(c, 14.5f));
        dp.setTypeface(U.REG);
        dp.setTextSize(Theme.sp(c, 11.8f));
        bp.setTypeface(U.MED);
        bp.setTextSize(Theme.sp(c, 11.5f));
        bp.setTextAlign(Paint.Align.RIGHT);
        p.setStyle(Paint.Style.STROKE);
    }

    public MenuRow badge(String b) { badge = b; invalidate(); return this; }

    public MenuRow accent(boolean a) { accent = a; invalidate(); return this; }

    public MenuRow chevron() { chevron = true; return this; }

    public void setDesc(String d) { desc = d; layout = null; requestLayout(); invalidate(); }

    private float pad() { return Theme.dp(getContext(), 15f); }

    private int textWidth() {
        float reserved = pad() * 2 + (chevron ? Theme.dp(getContext(), 16f) : 0);
        return (int) Math.max(Theme.dp(getContext(), 80f), getWidth() - reserved);
    }

    private void buildLayout() {
        if (TextUtils.isEmpty(desc)) { layout = null; return; }
        layout = StaticLayout.Builder
                .obtain(desc, 0, desc.length(), dp, Math.max(60, textWidth()))
                .setLineSpacing(Theme.dp(getContext(), 3f), 1f)
                .setIncludePad(false)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        if (w <= 0) w = (int) Theme.dp(getContext(), 260f);
        setMeasuredDimension(w, heightFor(w));
    }

    private int heightFor(int w) {
        int th2 = (int) Math.ceil(tp.descent() + Math.abs(tp.ascent()));
        if (!TextUtils.isEmpty(desc)) {
            int avail = (int) Math.max(60, w - pad() * 2 - (chevron ? Theme.dp(getContext(), 16f) : 0));
            StaticLayout l = StaticLayout.Builder
                    .obtain(desc, 0, desc.length(), dp, avail)
                    .setLineSpacing(Theme.dp(getContext(), 3f), 1f)
                    .setIncludePad(false)
                    .build();
            return (int) (pad() * 2 + th2 + Theme.dp(getContext(), 5f) + l.getHeight());
        }
        return (int) (pad() * 2 + th2);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        buildLayout();
    }

    @Override
    protected void onDraw(Canvas c) {
        float x = pad();
        float y = pad();
        tp.setColor(th.text);
        c.drawText(title, x, y - tp.ascent(), tp);
        if (!TextUtils.isEmpty(badge)) {
            bp.setColor(accent ? th.accent : th.faint);
            c.drawText(badge, getWidth() - pad(), y - bp.ascent(), bp);
        }
        if (layout == null) buildLayout();
        if (layout != null) {
            c.save();
            c.translate(x, y + (tp.descent() - tp.ascent()) + Theme.dp(getContext(), 5f));
            dp.setColor(accent ? th.accent : th.sub);
            layout.draw(c);
            c.restore();
        }
        if (chevron) {
            p.setStrokeWidth(Theme.dp(getContext(), 1.5f));
            p.setColor(th.faint);
            float cx = getWidth() - pad() - Theme.dp(getContext(), 5f);
            float cy = getHeight() / 2f;
            Path path = new Path();
            path.moveTo(cx - Theme.dp(getContext(), 3.5f), cy - Theme.dp(getContext(), 4.5f));
            path.lineTo(cx, cy);
            path.lineTo(cx - Theme.dp(getContext(), 3.5f), cy + Theme.dp(getContext(), 4.5f));
            c.drawPath(path, p);
        }
    }
}
