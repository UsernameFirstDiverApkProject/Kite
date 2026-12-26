package com.kitesol.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;

import java.util.Locale;

/**
 * Gear-style picker: a vertical strip of numbers that snaps to the nearest slot
 * and scales/fades with distance from the centre line. No platform widget involved.
 */
public final class WheelView extends View {
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Theme th;
    private int min, max, value;
    private float offset;        // in items, fractional
    private float velocity;
    private float itemH;
    private boolean dragging;
    private long lastT;
    private float lastY;
    private VelocityTracker vt;
    private Runnable onChange;
    private String suffix = "";
    private boolean padTwo;

    public WheelView(Context c, int min, int max, int value) {
        super(c);
        th = Theme.of(c);
        this.min = min; this.max = max; this.value = value;
        itemH = Theme.dp(c, 46f);
        offset = value - min;
        tp.setTypeface(U.MED);
        tp.setTextAlign(Paint.Align.CENTER);
        band.setColor(th.accentSoft);
        line.setColor(th.divider);
    }

    public WheelView suffix(String s) { suffix = s; return this; }

    public WheelView padTwo(boolean p) { padTwo = p; return this; }

    public WheelView onChange(Runnable r) { onChange = r; return this; }

    public int value() { return value; }

    public void setValue(int v, boolean notify) {
        int nv = Math.max(min, Math.min(max, v));
        value = nv;
        offset = nv - min;
        invalidate();
        if (notify && onChange != null) onChange.run();
    }

    public void setRange(int min, int max) {
        this.min = min; this.max = max;
        value = Math.max(min, Math.min(max, value));
        offset = value - min;
        invalidate();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        setMeasuredDimension(w > 0 ? w : (int) Theme.dp(getContext(), 110f), (int) Theme.dp(getContext(), 200f));
    }

    private void clampOffset() {
        offset = Math.max(0, Math.min(max - min, offset));
    }

    @Override
    protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float h = getHeight();
        int span = (int) Math.ceil(h / itemH / 2f) + 1;

        RectF r = new RectF(Theme.dp(getContext(), 8f), cy - itemH * 0.62f,
                getWidth() - Theme.dp(getContext(), 8f), cy + itemH * 0.62f);
        if (th.liquid) {
            LiquidGlass.panel(c, r, Theme.dp(getContext(), 16f), th, -1);
        } else {
            c.drawRoundRect(r, Theme.dp(getContext(), 14f), Theme.dp(getContext(), 14f), band);
            c.drawLine(r.left + Theme.dp(getContext(), 6f), r.top, r.right - Theme.dp(getContext(), 6f), r.top, line);
            c.drawLine(r.left + Theme.dp(getContext(), 6f), r.bottom, r.right - Theme.dp(getContext(), 6f), r.bottom, line);
        }

        int base = (int) Math.floor(offset);
        for (int i = base - span; i <= base + span; i++) {
            int idx = i;
            if (idx < 0 || idx > max - min) continue;
            float d = (idx - offset) * itemH;
            float y = cy + d;
            float dist = Math.abs(d) / (h / 2f);
            if (dist > 1f) continue;
            float scale = 1f - dist * 0.28f;
            int alpha = (int) (255 * (1f - dist * 0.9f));
            c.save();
            c.scale(scale, scale, cx, y);
            tp.setColor(th.text);
            tp.setAlpha(alpha);
            tp.setTextSize(Theme.sp(getContext(), 22f));
            String txt = (padTwo ? String.format(Locale.US, "%02d", idx + min) : String.valueOf(idx + min)) + suffix;
            c.drawText(txt, cx, y - (tp.descent() + tp.ascent()) / 2f, tp);
            c.restore();
        }
    }

    private void startSettle() {
        if (dragging) return;
        final float target = Math.max(0, Math.min(max - min, Math.round(offset)));
        final long t0 = SystemClock.uptimeMillis();
        final float from = offset;
        post(new Runnable() {
            @Override public void run() {
                float t = Math.min(1f, (SystemClock.uptimeMillis() - t0) / 200f);
                float e = 1f - (1f - t) * (1f - t);
                offset = from + (target - from) * e;
                invalidate();
                if (t >= 1f) {
                    offset = target;
                    int nv = (int) target + min;
                    if (nv != value) {
                        value = nv;
                        if (onChange != null) onChange.run();
                    }
                    invalidate();
                } else {
                    postDelayed(this, 16);
                }
            }
        });
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragging = true;
                lastY = e.getY();
                lastT = SystemClock.uptimeMillis();
                velocity = 0;
                if (vt == null) vt = VelocityTracker.obtain();
                vt.clear();
                vt.addMovement(e);
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE: {
                float dy = lastY - e.getY();
                offset += dy / itemH;
                clampOffset();
                lastY = e.getY();
                if (vt != null) vt.addMovement(e);
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                dragging = false;
                if (vt != null) {
                    vt.addMovement(e);
                    vt.computeCurrentVelocity(600);
                    velocity = -vt.getYVelocity() / itemH;
                    vt.recycle();
                    vt = null;
                }
                offset += velocity * 0.22f;
                clampOffset();
                startSettle();
                return true;
            }
        }
        return super.onTouchEvent(e);
    }
}
