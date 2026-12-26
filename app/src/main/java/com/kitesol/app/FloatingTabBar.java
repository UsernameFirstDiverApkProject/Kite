package com.kitesol.app;

import android.animation.TimeInterpolator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * MicMask 同款悬浮玻璃导航条（停靠在三点弹窗标题栏，顺序：设置 / 音色 / 对话）：
 *  - 选中胶囊用真正的阻尼弹簧积分（欠阻尼，落位有轻微回弹）；
 *  - 滑动速度越快，胶囊横向收得越窄，形成「拉伸 / 挤压」的果冻感；
 *  - 按下图标缩到 0.88，松手用 OvershootInterpolator 弹回；
 *  - 背景直接复用 GlassBox / LiquidGlass，经典与液态玻璃两套主题都适配。
 */
public final class FloatingTabBar extends GlassBox {
    public interface Listener {
        void onTabSelected(int index);
    }

    private static final int TAB_SETTINGS = 0;
    private static final int TAB_VOICE = 1;
    private static final int TAB_CHAT = 2;

    private final Theme th;
    private final String[] labels = {"设置", "音色", "对话"};
    /** 与 labels 一一对应：0 齿轮 / 2 声波 / 1 对话气泡。 */
    private final int[] glyphTypes = {0, 2, 1};
    private final TabGlyph[] glyphs = new TabGlyph[3];
    private final TextView[] texts = new TextView[3];
    private final LinearLayout[] items = new LinearLayout[3];

    private final Paint pill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pillStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pillRect = new RectF();

    private Listener listener;
    private int current = 0;
    private int target = 0;
    private float pos = 0f;
    private float vel = 0f;
    private long lastFrameNs = 0L;
    private boolean running = false;
    private float tabWidth = 0f;
    private float inset = 0f;
    private final TimeInterpolator pop = new OvershootInterpolator(0.8f);

    private final android.view.Choreographer.FrameCallback frame = new android.view.Choreographer.FrameCallback() {
        @Override public void doFrame(long frameTimeNanos) {
            if (!running) return;
            float dt = lastFrameNs == 0L ? 1 / 60f : (frameTimeNanos - lastFrameNs) / 1_000_000_000f;
            lastFrameNs = frameTimeNanos;
            dt = Math.max(0.001f, Math.min(0.032f, dt));
            // 欠阻尼弹簧：k=420, c=26 → 阻尼比 ≈0.63，落位会轻轻过冲再回弹。
            final float k = 420f;
            final float c = 26f;
            float acc = -k * (pos - target) - c * vel;
            vel += acc * dt;
            pos += vel * dt;
            if (Math.abs(pos - target) < 0.0015f && Math.abs(vel) < 0.02f) {
                pos = target;
                vel = 0f;
                running = false;
                lastFrameNs = 0L;
                invalidate();
                return;
            }
            invalidate();
            android.view.Choreographer.getInstance().postFrameCallback(this);
        }
    };

    public FloatingTabBar(Context c) { this(c, false); }

    /** compact=true 用在弹窗标题栏里：更矮、更窄的内边距，刚好贴合弹窗内容宽度。 */
    public FloatingTabBar(Context c, boolean compact) {
        super(c);
        th = Theme.of(c);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        radius(compact ? 22f : 30f);
        int padH = (int) Theme.dp(c, compact ? 8f : 12f);
        int padV = (int) Theme.dp(c, compact ? 3f : 6f);
        setPadding(padH, padV, padH, padV);
        setClipToPadding(false);
        setWillNotDraw(false);

        inset = Theme.dp(c, compact ? 5f : 9f);
        pill.setStyle(Paint.Style.FILL);
        pillStroke.setStyle(Paint.Style.STROKE);
        pillStroke.setStrokeWidth(Theme.dp(c, 1f));
        glow.setStyle(Paint.Style.FILL);

        for (int i = 0; i < 3; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(c);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setClickable(true);
            item.setFocusable(true);
            TabGlyph g = new TabGlyph(c, glyphTypes[i], th);
            int gs = (int) Theme.dp(c, compact ? 19f : 22f);
            item.addView(g, new LinearLayout.LayoutParams(gs, gs));
            TextView t = U.text(c, labels[i], compact ? 10f : 10.5f, th.sub, U.MED);
            t.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
            tlp.topMargin = (int) Theme.dp(c, compact ? 1f : 2f);
            item.addView(t, tlp);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, -1, 1f);
            addView(item, ilp);
            items[i] = item;
            glyphs[i] = g;
            texts[i] = t;
            item.setOnClickListener(v -> select(idx, true, true));
            item.setOnTouchListener((v, ev) -> {
                int a = ev.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    v.animate().cancel();
                    v.animate().scaleX(0.86f).scaleY(0.86f).setDuration(90).start();
                    g.setGlyphPressed(true);
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    v.animate().cancel();
                    v.animate().scaleX(1f).scaleY(1f).setInterpolator(pop).setDuration(320).start();
                    g.setGlyphPressed(false);
                }
                return false;
            });
        }
        applyLooks();
    }

    public void setListener(Listener l) { listener = l; }

    public int getCurrent() { return current; }

    /** 程序切换选中项（不回调监听器）。 */
    public void select(int index, boolean animate, boolean notify) {
        if (index < 0 || index > 2) return;
        final int old = current;
        current = index;
        target = index;
        if (!animate) {
            pos = target;
            vel = 0f;
            running = false;
            invalidate();
        } else {
            moveTo(target, true);
        }
        applyLooks();
        if (old != index) bounceIcon(index);
        if (notify && listener != null) listener.onTabSelected(index);
    }

    public void moveTo(int index, boolean animate) {
        target = index & 3;
        if (target > 2) target = 0;
        if (!animate) {
            pos = target;
            vel = 0f;
            running = false;
            invalidate();
            return;
        }
        if (!running) {
            running = true;
            lastFrameNs = 0L;
            android.view.Choreographer.getInstance().postFrameCallback(frame);
        }
    }

    private void bounceIcon(int index) {
        if (index < 0 || index >= 3) return;
        View v = items[index];
        v.animate().cancel();
        v.setScaleX(0.9f);
        v.setScaleY(0.9f);
        v.animate().scaleX(1.02f).scaleY(1.02f).setInterpolator(pop).setDuration(360)
                .withEndAction(() -> {
                    items[index].animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                }).start();
    }

    private void applyLooks() {
        for (int i = 0; i < 3; i++) {
            boolean sel = i == current;
            texts[i].setTextColor(sel ? th.accent : th.sub);
            glyphs[i].setActive(sel);
            if (i != current) {
                // 非选中项恢复标准大小（避免上次弹跳遗留）
                if (!items[i].isPressed()) {
                    items[i].setScaleX(1f);
                    items[i].setScaleY(1f);
                }
            }
        }
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float usable = Math.max(1f, w - 2f * inset);
        tabWidth = usable / 3f;
        // 首次布局时直接落在当前项，不从 0 滑过来。
        if (!running && Math.abs(pos - target) > 0.01f && Math.abs(vel) < 0.01f && lastFrameNs == 0L) {
            pos = target;
        }
    }

    @Override protected void dispatchDraw(Canvas canvas) {
        if (tabWidth > 0f) drawPill(canvas);
        super.dispatchDraw(canvas);
    }

    private void drawPill(Canvas canvas) {
        float top = inset + Theme.dp(getContext(), 1.5f);
        float bottom = getHeight() - inset - Theme.dp(getContext(), 1.5f);
        float left = inset + pos * tabWidth + Theme.dp(getContext(), 2f);
        float right = inset + (pos + 1f) * tabWidth - Theme.dp(getContext(), 2f);
        // 速度越快，胶囊越「瘦」；停稳后恢复原宽，像果冻被甩出去。
        float stretch = Math.min(1f, Math.abs(vel) / 9f);
        float shrink = Theme.dp(getContext(), 6.5f) * stretch;
        left += shrink;
        right -= shrink;
        // 轻微纵向鼓起，配合横向收缩保持体积感
        float bulge = Theme.dp(getContext(), 1.2f) * stretch;
        top -= bulge;
        bottom += bulge;
        pillRect.set(left, top, right, bottom);
        float rad = Math.min(pillRect.height() / 2f, Theme.dp(getContext(), 22f));

        int accent = th.accent;
        if (th.liquid) {
            LiquidGlass.panel(canvas, pillRect, rad, th, Theme.withAlpha(accent, th.night ? 0.22f : 0.14f));
        } else {
            glow.setColor(Theme.withAlpha(accent, th.night ? 0.18f : 0.12f));
            canvas.drawRoundRect(pillRect.left - Theme.dp(getContext(), 2f), pillRect.top - Theme.dp(getContext(), 1f),
                    pillRect.right + Theme.dp(getContext(), 2f), pillRect.bottom + Theme.dp(getContext(), 1f),
                    rad + Theme.dp(getContext(), 2f), rad + Theme.dp(getContext(), 2f), glow);
            pill.setColor(Theme.withAlpha(accent, th.night ? 0.26f : 0.16f));
            canvas.drawRoundRect(pillRect, rad, rad, pill);
        }
        pillStroke.setColor(Theme.withAlpha(accent, th.night ? 0.5f : 0.38f));
        canvas.drawRoundRect(pillRect, rad, rad, pillStroke);
    }

    /** 三个手绘小图标：齿轮（设置）/ 声波（音色）/ 对话气泡。 */
    static final class TabGlyph extends View {
        private final int type;
        private final Theme th;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean active;
        private boolean pressed;
        private float anim = 0f;
        private final Path path = new Path();

        TabGlyph(Context c, int type, Theme th) {
            super(c);
            this.type = type;
            this.th = th;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            fill.setStyle(Paint.Style.FILL);
        }

        void setActive(boolean a) {
            if (active == a) return;
            active = a;
            animate().cancel();
            animate().setDuration(220).setInterpolator(new OvershootInterpolator(1.2f))
                    .scaleX(active ? 1.08f : 1f).scaleY(active ? 1.08f : 1f).start();
            invalidate();
        }

        void setGlyphPressed(boolean v) { pressed = v; invalidate(); }

        @Override protected void onDraw(Canvas canvas) {
            int color = active || pressed ? th.accent : th.sub;
            p.setColor(color);
            fill.setColor(color);
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f;
            float base = Theme.dp(getContext(), 23f);
            float fit = Math.min(1f, Math.min(w, h) / base);
            canvas.save();
            canvas.scale(fit, fit, cx, cy);
            float d = Theme.dp(getContext(), 1f);
            p.setStrokeWidth(1.8f * d);

            if (type == 1) {
                // 对话气泡：圆角框 + 左下方小尾巴
                float l = cx - 9f * d, t = cy - 7f * d, r = cx + 9f * d, b = cy + 5f * d;
                path.reset();
                path.moveTo(l + 4f * d, t);
                path.lineTo(r - 4f * d, t);
                path.quadTo(r, t, r, t + 4f * d);
                path.lineTo(r, b - 4f * d);
                path.quadTo(r, b, r - 4f * d, b);
                path.lineTo(l + 6f * d, b);
                path.lineTo(l + 2f * d, b + 4f * d);
                path.lineTo(l + 2f * d, b);
                path.lineTo(l + 4f * d, b);
                path.quadTo(l, b, l, b - 4f * d);
                path.lineTo(l, t + 4f * d);
                path.quadTo(l, t, l + 4f * d, t);
                canvas.drawPath(path, p);
                if (active) {
                    // 选中时点三颗小点
                    float r0 = 1.25f * d;
                    canvas.drawCircle(cx - 4.2f * d, cy - 1f * d, r0, fill);
                    canvas.drawCircle(cx, cy - 1f * d, r0, fill);
                    canvas.drawCircle(cx + 4.2f * d, cy - 1f * d, r0, fill);
                }
            } else if (type == 2) {
                // 声波：五根高低不同的圆头竖条
                float[] hs = {6f, 12f, 17f, 10f, 5f};
                float gap = 4.1f * d;
                float total = (hs.length - 1) * gap;
                for (int i = 0; i < hs.length; i++) {
                    float x = cx - total / 2f + i * gap;
                    float hh = hs[i] * d * (active ? 1f : 0.92f);
                    canvas.drawLine(x, cy - hh / 2f, x, cy + hh / 2f, p);
                }
            } else {
                // 齿轮：中空圆 + 八根齿
                float rr = 6.2f * d;
                canvas.drawCircle(cx, cy, rr, p);
                canvas.drawCircle(cx, cy, 2.1f * d, fill);
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4.0;
                    float x0 = (float) (cx + Math.cos(a) * (rr + 2.2f * d));
                    float y0 = (float) (cy + Math.sin(a) * (rr + 2.2f * d));
                    float x1 = (float) (cx + Math.cos(a) * (rr + 5.0f * d));
                    float y1 = (float) (cy + Math.sin(a) * (rr + 5.0f * d));
                    canvas.drawLine(x0, y0, x1, y1, p);
                }
            }
            canvas.restore();
        }
    }
}