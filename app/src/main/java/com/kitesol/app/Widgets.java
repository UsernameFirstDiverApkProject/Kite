package com.kitesol.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/** Small self-drawn controls; no platform buttons, switches or sliders are used. */
final class U {
    public static final Typeface REG = Typeface.create("sans-serif", Typeface.NORMAL);
    public static final Typeface MED = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    public static final Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL);

    private U() {}

    public static TextView text(Context c, CharSequence s, float sizeSp, int color, Typeface tf) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        t.setTypeface(tf);
        t.setIncludeFontPadding(false);
        t.setLineSpacing(Theme.dp(c, 4f), 1f);
        return t;
    }

    /** 压在用户壁纸上的文字：带一层深色柔影，亮银蓝在亮背景上也能看清。 */
    public static TextView overlayText(Context c, CharSequence s, float sizeSp, int color, Typeface tf) {
        TextView t = text(c, s, sizeSp, color, tf);
        t.setShadowLayer(Theme.dp(c, 4.5f), 0f, Theme.dp(c, 1.2f), 0xCC04101F);
        return t;
    }

    public static TextView title(Context c, CharSequence s, Theme th) {
        return text(c, s, 21f, th.text, MED);
    }

    public static TextView body(Context c, CharSequence s, Theme th) {
        TextView t = text(c, s, 14f, th.sub, REG);
        t.setLineSpacing(Theme.dp(c, 5f), 1f);
        return t;
    }

    public static LinearLayout row(Context c, int heightDp) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setMinimumHeight((int) Theme.dp(c, heightDp));
        return l;
    }

    public static View spacer(Context c, float dp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, (int) Theme.dp(c, dp)));
        return v;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }
}

/** Filled or outlined pill button. */
class PillButton extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final String label;
    private final boolean primary;
    private final Theme th;
    private final float h;

    public PillButton(Context c, String label, boolean primary) {
        super(c);
        this.label = label;
        this.primary = primary;
        th = Theme.of(c);
        h = Theme.dp(c, 50f);
        tp.setTypeface(U.MED);
        tp.setTextSize(Theme.sp(c, 15.5f));
        tp.setTextAlign(Paint.Align.CENTER);
        p.setStyle(Paint.Style.FILL);
    }

    public void setLabel(String s) {
        // label is final for simplicity; buttons that need dynamic text are rebuilt.
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        tp.setTextSize(Theme.sp(getContext(), 15.5f));
        int tw = (int) tp.measureText(label);
        int width = tw + (int) Theme.dp(getContext(), 56f);
        int mode = MeasureSpec.getMode(wSpec);
        int size = MeasureSpec.getSize(wSpec);
        if (mode == MeasureSpec.EXACTLY) width = size;
        setMeasuredDimension(width, (int) h);
    }

    /** 按下微缩、松手带回弹地弹一下，让点击有明确的“灵动”反馈。 */
    @Override
    public boolean onTouchEvent(android.view.MotionEvent ev) {
        int act = ev.getActionMasked();
        if (act == android.view.MotionEvent.ACTION_DOWN) {
            animate().cancel();
            animate().scaleX(0.955f).scaleY(0.955f).setDuration(90).start();
        } else if (act == android.view.MotionEvent.ACTION_UP || act == android.view.MotionEvent.ACTION_CANCEL) {
            animate().cancel();
            animate().scaleX(1f).scaleY(1f)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(2.6f))
                    .setDuration(420).start();
        }
        return super.onTouchEvent(ev);
    }

    @Override
    protected void onDraw(Canvas c) {
        float pad = Theme.dp(getContext(), th.liquid ? 4f : 6f);
        r.set(pad, pad, getWidth() - pad, getHeight() - pad);
        float rad = r.height() / 2f;
        if (th.liquid) {
            LiquidGlass.pill(c, r, rad, th, primary, isPressed());
            tp.setColor(primary ? 0xFFFFFFFF : th.text);
            float baseline = r.centerY() - (tp.descent() + tp.ascent()) / 2f;
            c.drawText(label, r.centerX(), baseline, tp);
            return;
        }
        float alpha = isPressed() ? 0.78f : 1f;
        if (primary) {
            p.setShader(new LinearGradient(0, r.top, 0, r.bottom,
                    th.night ? 0xFF4C82FF : 0xFF3D78FF, th.accent, Shader.TileMode.CLAMP));
            p.setAlpha((int) (255 * alpha));
            c.drawRoundRect(r, rad, rad, p);
            p.setShader(null);
            tp.setColor(0xFFFFFFFF);
        } else {
            p.setColor(th.night ? 0x22FFFFFF : 0x99FFFFFF);
            c.drawRoundRect(r, rad, rad, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Theme.dp(getContext(), 1f));
            p.setColor(th.night ? 0x44FFFFFF : 0x55FFFFFF);
            c.drawRoundRect(r, rad, rad, p);
            p.setStyle(Paint.Style.FILL);
            tp.setColor(th.text);
        }
        float baseline = r.centerY() - (tp.descent() + tp.ascent()) / 2f;
        c.drawText(label, r.centerX(), baseline, tp);
    }
}

/** Outline chip with a selected state. */
class Chip extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Theme th;
    private String label;
    private boolean selected;

    public Chip(Context c, String label) { this(c, label, Theme.of(c)); }

    public Chip(Context c, String label, Theme th) {
        super(c);
        this.label = label;
        this.th = th;
        tp.setTypeface(U.MED);
        tp.setTextSize(Theme.sp(c, 13.5f));
        tp.setTextAlign(Paint.Align.CENTER);
        if (th.overlay) tp.setShadowLayer(Theme.dp(c, 3.5f), 0f, Theme.dp(c, 1f), 0xCC04101F);
    }

    public Chip select(boolean s) { selected = s; invalidate(); return this; }

    public void setLabel(String s) { label = s; requestLayout(); invalidate(); }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int tw = (int) tp.measureText(label);
        int width = tw + (int) Theme.dp(getContext(), 34f);
        if (MeasureSpec.getMode(wSpec) == MeasureSpec.EXACTLY) width = MeasureSpec.getSize(wSpec);
        setMeasuredDimension(width, (int) Theme.dp(getContext(), 38f));
    }

    @Override
    public boolean onTouchEvent(android.view.MotionEvent ev) {
        int act = ev.getActionMasked();
        if (act == android.view.MotionEvent.ACTION_DOWN) {
            animate().cancel();
            animate().scaleX(0.93f).scaleY(0.93f).setDuration(80).start();
        } else if (act == android.view.MotionEvent.ACTION_UP || act == android.view.MotionEvent.ACTION_CANCEL) {
            animate().cancel();
            animate().scaleX(1f).scaleY(1f)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(2.8f))
                    .setDuration(380).start();
        }
        return super.onTouchEvent(ev);
    }

    @Override
    protected void onDraw(Canvas c) {
        r.set(0, 0, getWidth(), getHeight());
        float rad = r.height() / 2f;
        if (th.liquid) {
            LiquidGlass.chip(c, r, th, selected);
            tp.setColor(selected ? th.accent : th.sub);
            c.drawText(label, r.centerX(), r.centerY() - (tp.descent() + tp.ascent()) / 2f, tp);
            return;
        }
        if (selected) {
            p.setColor(th.accentSoft);
            c.drawRoundRect(r, rad, rad, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Theme.dp(getContext(), 1.2f));
            p.setColor(th.accent);
            c.drawRoundRect(r, rad, rad, p);
            p.setStyle(Paint.Style.FILL);
            tp.setColor(th.accent);
        } else {
            p.setColor(th.night ? 0x14FFFFFF : 0x66FFFFFF);
            c.drawRoundRect(r, rad, rad, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Theme.dp(getContext(), 1f));
            p.setColor(th.night ? 0x2AFFFFFF : 0x33FFFFFF);
            c.drawRoundRect(r, rad, rad, p);
            p.setStyle(Paint.Style.FILL);
            tp.setColor(th.sub);
        }
        c.drawText(label, r.centerX(), r.centerY() - (tp.descent() + tp.ascent()) / 2f, tp);
    }
}

/** Custom toggle: rounded track, sliding knob, colour follows the theme. */
class ToggleSwitch extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Theme th;
    private boolean checked;
    private float anim;
    private Runnable onChange;

    private boolean pressed;

    public ToggleSwitch(Context c, boolean checked) {
        super(c);
        th = Theme.of(c);
        this.checked = checked;
        anim = checked ? 1f : 0f;
        setClickable(true);
        setFocusable(true);
    }

    @Override
    public boolean onTouchEvent(android.view.MotionEvent e) {
        if (!isEnabled()) return false;
        switch (e.getActionMasked()) {
            case android.view.MotionEvent.ACTION_DOWN:
                pressed = true;
                invalidate();
                return true;
            case android.view.MotionEvent.ACTION_UP:
                pressed = false;
                invalidate();
                performClick();
                return true;
            case android.view.MotionEvent.ACTION_CANCEL:
                pressed = false;
                invalidate();
                return true;
            default:
                return true;
        }
    }

    public boolean isChecked() { return checked; }

    public ToggleSwitch onChange(Runnable r) { onChange = r; return this; }

    public void setChecked(boolean v) { setChecked(v, true); }

    public void setChecked(boolean v, boolean notify) {
        if (checked == v) return;
        checked = v;
        animateTo(v ? 1f : 0f);
        if (notify && onChange != null) onChange.run();
    }

    private void animateTo(float target) {
        // Lightweight frame loop so the knob keeps up on old devices too.
        final long start = android.os.SystemClock.uptimeMillis();
        final float from = anim;
        post(new Runnable() {
            @Override public void run() {
                float t = Math.min(1f, (android.os.SystemClock.uptimeMillis() - start) / 180f);
                float e = 1f - (1f - t) * (1f - t);
                anim = from + (target - from) * e;
                invalidate();
                if (t < 1f) postDelayed(this, 16);
            }
        });
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension((int) Theme.dp(getContext(), 50f), (int) Theme.dp(getContext(), 30f));
    }

    @Override
    protected void onDraw(Canvas c) {
        float h = getHeight();
        float rad = h / 2f;
        RectF track = new RectF(0, 0, getWidth(), h);
        if (th.liquid) {
            Context ctx = getContext();
            float d = Theme.dp(ctx, 1f);
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0, 0, 0, h,
                    th.night ? 0x3DFFFFFF : 0x4D0B1B34,
                    th.night ? 0x14FFFFFF : 0x1F0B1B34, Shader.TileMode.CLAMP));
            c.drawRoundRect(track, rad, rad, p);
            p.setShader(null);
            if (anim > 0.01f) {
                p.setShader(new LinearGradient(0, 0, getWidth(), h,
                        LiquidGlass.topBlue(th), LiquidGlass.bottomBlue(th), Shader.TileMode.CLAMP));
                p.setAlpha((int) (255 * anim * (isEnabled() ? 1f : 0.45f)));
                c.drawRoundRect(track, rad, rad, p);
                p.setShader(null);
                p.setAlpha(255);
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.2f * d);
            p.setColor(th.night ? 0x70FFFFFF : 0xCCFFFFFF);
            RectF edge = new RectF(0.6f * d, 0.6f * d, getWidth() - 0.6f * d, h - 0.6f * d);
            c.drawRoundRect(edge, rad - 0.6f * d, rad - 0.6f * d, p);
            p.setStyle(Paint.Style.FILL);

            float knobR = rad - 3f * d;
            float cx = knobR + 3f * d + anim * (getWidth() - 2f * knobR - 6f * d);
            p.setColor(0x33000000);
            c.drawCircle(cx, h / 2f + 1.2f * d, knobR + 0.6f * d, p);
            p.setShader(new LinearGradient(cx, h / 2f - knobR, cx, h / 2f + knobR,
                    0xFFFFFFFF, 0xFFE8F4FF, Shader.TileMode.CLAMP));
            c.drawCircle(cx, h / 2f, knobR, p);
            p.setShader(new RadialGradient(cx - knobR * 0.35f, h / 2f - knobR * 0.45f, knobR * 1.4f,
                    0xCCFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawCircle(cx, h / 2f, knobR, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(0.9f * d);
            p.setColor(th.night ? 0x99FFFFFF : 0xFFFFFFFF);
            c.drawCircle(cx, h / 2f, knobR - 0.45f * d, p);
            p.setStyle(Paint.Style.FILL);
            return;
        }
        int offColor = th.night ? 0x26FFFFFF : 0x33000000;
        int onColor = th.accent;
        if (!isEnabled()) {
            offColor = th.night ? 0x1AFFFFFF : 0x1A000000;
            onColor = 0x55607D8B;
        }
        p.setColor(blend(offColor, onColor, anim));
        c.drawRoundRect(track, rad, rad, p);

        float knobR = rad - Theme.dp(getContext(), 4f);
        float cx = knobR + Theme.dp(getContext(), 4f) + anim * (getWidth() - 2f * knobR - Theme.dp(getContext(), 8f));
        p.setColor(0xFFFFFFFF);
        c.drawCircle(cx, h / 2f, knobR, p);
    }

    @Override
    public boolean performClick() {
        if (!isEnabled()) return false;
        setChecked(!checked);
        return super.performClick();
    }

    private static int blend(int a, int b, float t) {
        int aa = (int) (((a >>> 24) & 0xFF) * (1 - t) + ((b >>> 24) & 0xFF) * t);
        int ar = (int) (((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int ag = (int) (((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int ab = (int) ((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return (aa << 24) | (ar << 16) | (ag << 8) | ab;
    }
}

/** Percentage slider with a draggable knob. */
class SliderView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Theme th;
    private int value;
    private final int min, max;
    private final String unit;
    private Runnable onChange;

    public SliderView(Context c, int min, int max, int value, String unit) {
        super(c);
        th = Theme.of(c);
        this.min = min; this.max = max; this.value = value; this.unit = unit;
        tp.setTypeface(U.MED);
        tp.setTextSize(Theme.sp(c, 12f));
    }

    public int value() { return value; }

    public SliderView onChange(Runnable r) { onChange = r; return this; }

    public void setValue(int v, boolean notify) {
        int nv = Math.max(min, Math.min(max, v));
        if (nv == value) return;
        value = nv;
        invalidate();
        if (notify && onChange != null) onChange.run();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        setMeasuredDimension(w > 0 ? w : (int) Theme.dp(getContext(), 200f), (int) Theme.dp(getContext(), 46f));
    }

    private float trackLeft() { return Theme.dp(getContext(), 8f); }

    private float trackRight() { return getWidth() - Theme.dp(getContext(), 8f); }

    @Override
    protected void onDraw(Canvas c) {
        float cy = getHeight() / 2f;
        float l = trackLeft(), rr = trackRight();
        float t = (value - min) / (float) (max - min);
        float x = l + (rr - l) * t;

        if (th.liquid) {
            Context ctx = getContext();
            float d = Theme.dp(ctx, 1f);
            float half = 3.2f * d;
            RectF groove = new RectF(l, cy - half, rr, cy + half);
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0, groove.top, 0, groove.bottom,
                    th.night ? 0x3DFFFFFF : 0x3310203A,
                    th.night ? 0x14FFFFFF : 0x1410203A, Shader.TileMode.CLAMP));
            c.drawRoundRect(groove, half, half, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(0.9f * d);
            p.setColor(th.night ? 0x55FFFFFF : 0x99FFFFFF);
            RectF ge = new RectF(l + 0.45f * d, groove.top + 0.45f * d, rr - 0.45f * d, groove.bottom - 0.45f * d);
            c.drawRoundRect(ge, half - 0.45f * d, half - 0.45f * d, p);
            if (x > l + 0.5f) {
                p.setStyle(Paint.Style.FILL);
                p.setShader(new LinearGradient(l, 0, rr, 0,
                        th.accent, LiquidGlass.accent2(th), Shader.TileMode.CLAMP));
                c.drawRoundRect(new RectF(l, cy - half, Math.max(l + half, x), cy + half), half, half, p);
                p.setShader(null);
            }
            float kr = 9.2f * d;
            p.setColor(0x44000000);
            c.drawCircle(x, cy + 1.3f * d, kr + 0.8f * d, p);
            p.setShader(new LinearGradient(x, cy - kr, x, cy + kr, 0xFFFFFFFF, 0xFFE9F5FF, Shader.TileMode.CLAMP));
            c.drawCircle(x, cy, kr, p);
            p.setShader(new RadialGradient(x - kr * 0.35f, cy - kr * 0.42f, kr * 1.35f,
                    0xE6FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawCircle(x, cy, kr, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.1f * d);
            p.setColor(Theme.withAlpha(th.accent, 0.80f));
            c.drawCircle(x, cy, kr - 0.55f * d, p);
            p.setStyle(Paint.Style.FILL);
            tp.setColor(th.sub);
            tp.setTextAlign(Paint.Align.RIGHT);
            c.drawText(String.format(Locale.US, "%d", value) + unit, rr, cy - 13f * d, tp);
            return;
        }
        p.setColor(th.night ? 0x22FFFFFF : 0x22000000);
        c.drawRoundRect(new RectF(l, cy - Theme.dp(getContext(), 2.5f), rr, cy + Theme.dp(getContext(), 2.5f)),
                Theme.dp(getContext(), 3f), Theme.dp(getContext(), 3f), p);

        p.setColor(th.accent);
        c.drawRoundRect(new RectF(l, cy - Theme.dp(getContext(), 2.5f), x, cy + Theme.dp(getContext(), 2.5f)),
                Theme.dp(getContext(), 3f), Theme.dp(getContext(), 3f), p);

        p.setColor(0xFFFFFFFF);
        c.drawCircle(x, cy, Theme.dp(getContext(), 8f), p);

        tp.setColor(th.sub);
        tp.setTextAlign(Paint.Align.RIGHT);
        c.drawText(String.format(Locale.US, "%d", value) + unit, rr, cy - Theme.dp(getContext(), 13f), tp);

    }

    @Override
    public boolean onTouchEvent(android.view.MotionEvent e) {
        if (e.getAction() == android.view.MotionEvent.ACTION_DOWN
                || e.getAction() == android.view.MotionEvent.ACTION_MOVE) {
            float l = trackLeft(), rr = trackRight();
            float t = (e.getX() - l) / (rr - l);
            t = Math.max(0f, Math.min(1f, t));
            setValue((int) Math.round(min + t * (max - min)), true);
            return true;
        }
        if (e.getAction() == android.view.MotionEvent.ACTION_UP) {
            performClick();
            return true;
        }
        return super.onTouchEvent(e);
    }
}

/** Label + value + chevron row used across the settings sheets. */
class RowView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sp2 = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Theme th;
    private String label, value;
    private boolean chevron = true;
    private boolean accentValue;

    public RowView(Context c, String label, String value) { this(c, label, value, Theme.of(c)); }

    public RowView(Context c, String label, String value, Theme th) {
        super(c);
        this.th = th;
        this.label = label;
        this.value = value;
        tp.setTypeface(U.MED);
        tp.setTextSize(Theme.sp(c, 14.5f));
        sp2.setTypeface(U.REG);
        sp2.setTextSize(Theme.sp(c, 12.5f));
        sp2.setTextAlign(Paint.Align.RIGHT);
        p.setStyle(Paint.Style.STROKE);
        if (th.overlay) {
            float sl = Theme.dp(c, 4f), sy = Theme.dp(c, 1.2f);
            tp.setShadowLayer(sl, 0f, sy, 0xCC04101F);
            sp2.setShadowLayer(sl, 0f, sy, 0xCC04101F);
        }
    }

    public RowView noChevron() { chevron = false; return this; }

    public RowView accent(boolean a) { accentValue = a; invalidate(); return this; }

    public void setValue(String v) { value = v; invalidate(); }

    public String label() { return label; }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        setMeasuredDimension(w > 0 ? w : (int) Theme.dp(getContext(), 240f), (int) Theme.dp(getContext(), 56f));
    }

    @Override
    protected void onDraw(Canvas c) {
        float pad = Theme.dp(getContext(), 16f);
        float cy = getHeight() / 2f;
        tp.setColor(th.text);
        c.drawText(label, pad, cy - (tp.descent() + tp.ascent()) / 2f, tp);
        sp2.setColor(accentValue ? th.accent : th.sub);
        float right = getWidth() - pad - (chevron ? Theme.dp(getContext(), 18f) : 0f);
        if (!TextUtils.isEmpty(value)) {
            // 右侧说明太长时自动截断，绝不压到左侧标题上。
            float maxV = right - pad - tp.measureText(label) - Theme.dp(getContext(), 14f);
            CharSequence shown = value;
            if (maxV > 0 && sp2.measureText(value) > maxV) {
                android.text.TextPaint tpv = new android.text.TextPaint(sp2);
                shown = TextUtils.ellipsize(value, tpv, maxV, TextUtils.TruncateAt.END);
            }
            c.drawText(shown, 0, shown.length(), right, cy - (sp2.descent() + sp2.ascent()) / 2f, sp2);
        }
        if (chevron) {
            p.setStrokeWidth(Theme.dp(getContext(), 1.6f));
            p.setColor(th.faint);
            float x = getWidth() - pad - Theme.dp(getContext(), 6f);
            Path path = new Path();
            path.moveTo(x - Theme.dp(getContext(), 4f), cy - Theme.dp(getContext(), 5f));
            path.lineTo(x, cy);
            path.lineTo(x - Theme.dp(getContext(), 4f), cy + Theme.dp(getContext(), 5f));
            c.drawPath(path, p);
        }
    }
}

/** Vector glyph button, avoids emoji and platform icons entirely. */
class IconButton extends View {
    public static final int BACK = 0, MENU = 1, PLUS = 2, SEND = 3, CLOSE = 4, CHECK = 5;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Theme th;
    private final int kind;
    private boolean filled;

    public IconButton(Context c, int kind, Theme th) {
        super(c);
        this.kind = kind;
        this.th = th;
        p.setStrokeWidth(Theme.dp(c, 1.9f));
        p.setStyle(Paint.Style.STROKE);
    }

    public IconButton fill(boolean f) { filled = f; invalidate(); return this; }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension((int) Theme.dp(getContext(), 44f), (int) Theme.dp(getContext(), 44f));
    }

    @Override
    protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float u = Theme.dp(getContext(), 1f);
        if (th.liquid) {
            LiquidGlass.glassCircle(c, cx, cy, Theme.dp(getContext(), 18.5f), th, filled);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(filled ? 0xFFFFFFFF : th.text);
        } else if (filled) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(isPressed() ? 0xCC2E6BFF : th.accent);
            c.drawCircle(cx, cy, Theme.dp(getContext(), 19f), p);
            p.setStyle(Paint.Style.STROKE);
        }
        p.setColor(filled ? 0xFFFFFFFF : th.text);
        Path path = new Path();
        switch (kind) {
            case BACK:
                path.moveTo(cx + 5 * u, cy - 8 * u);
                path.lineTo(cx - 5 * u, cy);
                path.lineTo(cx + 5 * u, cy + 8 * u);
                break;
            case MENU:
                p.setStyle(Paint.Style.FILL);
                for (int i = -1; i <= 1; i++) c.drawCircle(cx, cy + i * 6f * u, 1.9f * u, p);
                return;
            case PLUS:
                path.moveTo(cx - 6 * u, cy); path.lineTo(cx + 6 * u, cy);
                path.moveTo(cx, cy - 6 * u); path.lineTo(cx, cy + 6 * u);
                break;
            case SEND:
                path.moveTo(cx, cy + 7 * u); path.lineTo(cx, cy - 8 * u);
                path.moveTo(cx - 5 * u, cy - 3 * u); path.lineTo(cx, cy - 8 * u);
                path.lineTo(cx + 5 * u, cy - 3 * u);
                break;
            case CLOSE:
                path.moveTo(cx - 6 * u, cy - 6 * u); path.lineTo(cx + 6 * u, cy + 6 * u);
                path.moveTo(cx + 6 * u, cy - 6 * u); path.lineTo(cx - 6 * u, cy + 6 * u);
                break;
            case CHECK:
                path.moveTo(cx - 6 * u, cy);
                path.lineTo(cx - 1.5f * u, cy + 5 * u);
                path.lineTo(cx + 6.5f * u, cy - 5 * u);
                break;
        }
        c.drawPath(path, p);
    }
}
