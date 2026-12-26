package com.kitesol.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Four small round buttons under an AI bubble: regenerate, edit, read aloud, copy. */
public class MessageActions extends View {
    public static final int REGENERATE = 0, EDIT = 1, SPEAK = 2, COPY = 3;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint icon = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Theme th;
    private float r;
    private float gap;
    private int pressed = -1;
    private boolean speaking;
    public interface OnAction { void run(int which); }

    private OnAction onAction;

    public MessageActions(Context c) {
        super(c);
        th = Theme.of(c);
        r = Theme.dp(c, 12f);
        gap = Theme.dp(c, 10f);
        icon.setStrokeWidth(Theme.dp(c, 1.6f));
        icon.setStyle(Paint.Style.STROKE);
    }

    public MessageActions onAction(OnAction a) { onAction = a; return this; }

    public void setSpeaking(boolean v) { speaking = v; invalidate(); }

    @Override
    protected void onMeasure(int w, int h) {
        int width = (int) (4 * 2 * r + 3 * gap);
        setMeasuredDimension(width, (int) Theme.dp(getContext(), 28f));
    }

    private float cx(int i) { return r + i * (2 * r + gap); }
    private float cy() { return getHeight() / 2f; }

    @Override
    protected void onDraw(Canvas c) {
        for (int i = 0; i < 4; i++) {
            if (th.liquid) {
                LiquidGlass.glassCircle(c, cx(i), cy(), r - Theme.dp(getContext(), 0.5f), th,
                        (i == SPEAK && speaking) || i == pressed);
            } else {
                p.setStyle(Paint.Style.FILL);
                p.setColor(i == SPEAK && speaking ? th.accentSoft : (th.night ? 0x14FFFFFF : 0x0D000000));
                c.drawCircle(cx(i), cy(), r, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Theme.dp(getContext(), 0.8f));
                p.setColor(th.night ? 0x2AFFFFFF : 0x18000000);
                c.drawCircle(cx(i), cy(), r, p);
            }
            icon.setColor(i == SPEAK && speaking ? (th.liquid ? 0xFFFFFFFF : th.accent) : (i == pressed ? th.text : th.sub));
            drawGlyph(c, i, cx(i), cy());
        }
    }

    private void drawGlyph(Canvas c, int i, float x, float y) {
        float s = r * 0.62f;
        switch (i) {
            case REGENERATE: {
                RectF arc = new RectF(x - s, y - s, x + s, y + s);
                c.drawArc(arc, 35f, 250f, false, icon);
                Path head = new Path();
                head.moveTo(x + s * 0.35f, y - s * 1.05f);
                head.lineTo(x + s * 0.95f, y - s * 0.55f);
                head.lineTo(x + s * 0.30f, y - s * 0.15f);
                c.drawPath(head, icon);
                break;
            }
            case EDIT: {
                Path line = new Path();
                line.moveTo(x - s * 0.9f, y + s * 0.9f);
                line.lineTo(x + s * 0.55f, y - s * 0.55f);
                c.drawPath(line, icon);
                Path tip = new Path();
                tip.moveTo(x - s * 0.95f, y + s * 0.95f);
                tip.lineTo(x - s * 0.45f, y + s * 0.85f);
                tip.lineTo(x - s * 0.85f, y + s * 0.45f);
                tip.close();
                c.drawPath(tip, icon);
                break;
            }
            case SPEAK: {
                Path sp = new Path();
                sp.moveTo(x - s, y - s * 0.35f);
                sp.lineTo(x - s * 0.45f, y - s * 0.35f);
                sp.lineTo(x + s * 0.15f, y - s * 0.9f);
                sp.lineTo(x + s * 0.15f, y + s * 0.9f);
                sp.lineTo(x - s * 0.45f, y + s * 0.35f);
                sp.lineTo(x - s, y + s * 0.35f);
                sp.close();
                c.drawPath(sp, icon);
                RectF wave = new RectF(x + s * 0.1f, y - s * 0.7f, x + s * 1.3f, y + s * 0.7f);
                c.drawArc(wave, -55f, 110f, false, icon);
                break;
            }
            case COPY: {
                RectF back = new RectF(x - s * 0.95f, y - s * 0.95f, x + s * 0.25f, y + s * 0.25f);
                c.drawRoundRect(back, s * 0.22f, s * 0.22f, icon);
                RectF front = new RectF(x - s * 0.25f, y - s * 0.25f, x + s * 0.95f, y + s * 0.95f);
                c.drawRoundRect(front, s * 0.22f, s * 0.22f, icon);
                break;
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                pressed = hit(x, y);
                invalidate();
                return pressed >= 0;
            }
            case MotionEvent.ACTION_UP: {
                int up = hit(x, y);
                if (up >= 0 && up == pressed && onAction != null) {
                    onAction.run(up);
                }
                pressed = -1;
                invalidate();
                performClick();
                return true;
            }
            case MotionEvent.ACTION_CANCEL: {
                pressed = -1;
                invalidate();
                return true;
            }
            default:
                return pressed >= 0;
        }
    }

    private int hit(float x, float y) {
        if (Math.abs(y - cy()) > r) return -1;
        for (int i = 0; i < 4; i++) if (Math.abs(x - cx(i)) <= r) return i;
        return -1;
    }

    @Override
    public boolean performClick() { return super.performClick(); }
}
