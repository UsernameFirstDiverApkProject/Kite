package com.kitesol.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.ArrayList;
import java.util.List;

/** Full-screen self-drawn sheet: blurred snapshot behind, glass card in front. */
public final class GlassDialog {
    private final Activity act;
    private final Theme th;
    private final Layer layer;
    private final GlassBox card;
    private final LinearLayout body;
    private final LinearLayout footer;
    private final List<PillButton> footButtons = new ArrayList<>();
    private final ScrollView scroller;
    private Runnable onDismiss;
    private boolean dismissible = true;
    private final java.util.Set<PillButton> leading = new java.util.HashSet<>();

    /** Top-most dialogs, so the system back gesture steps out one layer at a time. */
    private static final java.util.ArrayList<GlassDialog> STACK = new java.util.ArrayList<>();

    public static int stackSize() { return STACK.size(); }

    /** An Activity can die with sheets still open; drop those refs so nothing leaks. */
    public static void clearStackFor(Activity a) {
        for (int i = STACK.size() - 1; i >= 0; i--) {
            if (STACK.get(i).act == a) STACK.remove(i);
        }
    }

    public static boolean handleBack() {
        if (STACK.isEmpty()) return false;
        GlassDialog top = STACK.get(STACK.size() - 1);
        top.dismiss();
        return true;
    }

    public GlassDialog(Activity a, String title, String subtitle, boolean scrollable) {
        this(a, title, subtitle, scrollable, null);
    }

    /** 可选自定义标题栏视图（如设置弹窗顶部的 设置/对话/音色 切换），替换原来的标题/副标题区域，关闭按钮仍在最右。 */
    /** 弹窗遮罩层：截背景图时要把所有同类遮罩排除，避免旧弹窗淡出时被拍成残影。 */
    private static final class Layer extends FrameLayout {
        Layer(Context c) { super(c); }
    }

    /** 截取底图前先隐藏仍在视图树里的旧弹窗层（含正在淡出的），拍完原样恢复。 */
    private static Bitmap snapshot(Activity a) {
        View decor = a.getWindow().getDecorView();
        ArrayList<View> masked = new ArrayList<>();
        collectLayers(decor, masked);
        int[] old = new int[masked.size()];
        for (int i = 0; i < masked.size(); i++) {
            View v = masked.get(i);
            old[i] = v.getVisibility();
            if (old[i] == View.VISIBLE) v.setVisibility(View.INVISIBLE);
        }
        try {
            return Blur.of(decor);
        } finally {
            for (int i = 0; i < masked.size(); i++) {
                if (masked.get(i).getVisibility() != old[i]) masked.get(i).setVisibility(old[i]);
            }
        }
    }

    private static void collectLayers(View v, List<View> out) {
        if (v instanceof Layer) { out.add(v); return; }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectLayers(g.getChildAt(i), out);
        }
    }

    public GlassDialog(Activity a, String title, String subtitle, boolean scrollable, View headerView) {
        act = a;
        th = Theme.of(a);
        layer = new Layer(a);
        layer.setClickable(true);
        layer.setBackgroundColor(th.liquid ? (th.night ? 0x99020810 : 0x73030912) : 0x66000000);

        Bitmap snap = snapshot(a);
        ImageView bg = new ImageView(a);
        if (snap != null) {
            bg.setImageBitmap(snap);
            bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
            bg.setAlpha(th.liquid ? (th.night ? 0.76f : 0.88f) : 0.92f);
            if (th.liquid && th.night) bg.setColorFilter(0x66000000);
        }
        FrameLayout.LayoutParams bgLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        bg.setLayoutParams(bgLp);
        layer.addView(bg);

        card = new GlassBox(a).radius(th.liquid ? 32f : 26f);
        if (th.liquid && th.night) card.fill(0x6B0F1E36);
        int screenH = a.getResources().getDisplayMetrics().heightPixels;
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.setMargins((int) Theme.dp(a, 16f), (int) Theme.dp(a, 54f),
                (int) Theme.dp(a, 16f), (int) Theme.dp(a, 42f));
        cardLp.gravity = Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL;
        card.setLayoutParams(cardLp);
        layer.addView(card, cardLp);
        card.setPadding((int) Theme.dp(a, 6f), (int) Theme.dp(a, 10f),
                (int) Theme.dp(a, 6f), (int) Theme.dp(a, 10f));

        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding((int) Theme.dp(a, 14f), (int) Theme.dp(a, 12f),
                (int) Theme.dp(a, 8f), (int) Theme.dp(a, 6f));
        if (headerView != null) {
            // 自定义标题栏固定 50dp 高，内嵌的 设置/对话/音色 切换条上下留白均匀、不贴边。
            head.addView(headerView, new LinearLayout.LayoutParams(0, (int) Theme.dp(a, 50f), 1f));
        } else {
            LinearLayout titles = new LinearLayout(a);
            titles.setOrientation(LinearLayout.VERTICAL);
            if (title != null && !title.isEmpty()) titles.addView(U.text(a, title, 19f, th.text, U.MED));
            if (subtitle != null && !subtitle.isEmpty()) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = title != null && !title.isEmpty() ? (int) Theme.dp(a, 6f) : 0;
                View sub = U.text(a, subtitle, 12.5f, th.sub, U.REG);
                sub.setLayoutParams(lp);
                titles.addView(sub);
            }
            head.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }

        IconButton close = new IconButton(a, IconButton.CLOSE, th);
        close.setOnClickListener(v -> dismiss());
        head.addView(close);
        card.addView(head);

        body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding((int) Theme.dp(a, 14f), (int) Theme.dp(a, 4f),
                (int) Theme.dp(a, 14f), (int) Theme.dp(a, 4f));

        final int cap = (int) (screenH * 0.60f);
        scroller = new ScrollView(a) {
            @Override
            protected void onMeasure(int w, int h) {
                super.onMeasure(w, View.MeasureSpec.makeMeasureSpec(cap, View.MeasureSpec.AT_MOST));
            }
        };
        scroller.setClipToPadding(false);
        scroller.setVerticalScrollBarEnabled(false);
        scroller.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroller.setVerticalFadingEdgeEnabled(true);
        scroller.setFadingEdgeLength((int) Theme.dp(a, 24f));
        scroller.addView(body);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        card.addView(scroller, scLp);

        footer = new LinearLayout(a);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.END);
        footer.setPadding((int) Theme.dp(a, 10f), (int) Theme.dp(a, 6f),
                (int) Theme.dp(a, 10f), (int) Theme.dp(a, 12f));
        card.addView(footer);

        layer.setOnClickListener(v -> { if (dismissible) dismiss(); });
        card.setClickable(true);
    }

    public LinearLayout body() { return body; }

    public GlassDialog addView(View v) { body.addView(v); return this; }

    /** Content pinned above the buttons, always visible even when the body scrolls. */
    public GlassDialog addPinned(View v) {
        int idx = Math.max(0, card.getChildCount() - 1);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins((int) Theme.dp(act, 14f), 0, (int) Theme.dp(act, 14f), 0);
        v.setLayoutParams(lp);
        card.addView(v, idx, lp);
        return this;
    }

    public GlassDialog addView(View v, LinearLayout.LayoutParams lp) { body.addView(v, lp); return this; }

    public GlassDialog addButton(String text, boolean primary, Runnable action) {
        PillButton b = new PillButton(act, text, primary);
        b.setOnClickListener(v -> action.run());
        footButtons.add(b);
        layoutButtons();
        return this;
    }

    /** A quiet text button pinned to the left edge of the footer row. */
    public GlassDialog addLeadingButton(String text, Runnable action) {
        PillButton b = new PillButton(act, text, false);
        b.setOnClickListener(v -> action.run());
        footButtons.add(0, b);
        leading.add(b);
        layoutButtons();
        return this;
    }

    /** One or two buttons sit in a row; three or more stack full-width so nothing gets clipped. */
    private void layoutButtons() {
        footer.removeAllViews();
        boolean stack = footButtons.size() >= 4;
        footer.setOrientation(stack ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.END);
        for (int i = 0; i < footButtons.size(); i++) {
            PillButton b = footButtons.get(i);
            LinearLayout.LayoutParams lp;
            if (!stack && leading.contains(b)) {
                lp = new LinearLayout.LayoutParams(0, (int) Theme.dp(act, 46f), 1f);
                footer.addView(b, lp);
                continue;
            }
            if (stack) {
                lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, (int) Theme.dp(act, 48f));
                if (i > 0) lp.topMargin = (int) Theme.dp(act, 8f);
            } else if (footButtons.size() == 3 && leading.isEmpty()) {
                // Three actions read better as one even row than as a stretched button plus two.
                lp = new LinearLayout.LayoutParams(0, (int) Theme.dp(act, 50f), 1f);
                if (i > 0) lp.leftMargin = (int) Theme.dp(act, 8f);
            } else {
                lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, (int) Theme.dp(act, 50f));
                if (i > 0) lp.leftMargin = (int) Theme.dp(act, 8f);
            }
            footer.addView(b, lp);
        }
    }

    public GlassDialog notDismissible() { dismissible = false; return this; }

    public GlassDialog onDismiss(Runnable r) { onDismiss = r; return this; }

    public boolean isShowing() { return layer.getParent() != null; }

    public void hide() { layer.setVisibility(View.GONE); }

    public void reveal() {
        layer.setVisibility(View.VISIBLE);
        layer.bringToFront();
    }

    public void show() {
        if (!STACK.contains(this)) STACK.add(this);
        ViewGroup host = (ViewGroup) act.findViewById(android.R.id.content);
        host.addView(layer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        layer.setAlpha(0f);
        card.setScaleX(0.96f);
        card.setScaleY(0.96f);
        card.setTranslationY(Theme.dp(act, 16f));
        layer.animate().alpha(1f).setDuration(200).start();
        card.animate().scaleX(1f).scaleY(1f).translationY(0f).setDuration(220).start();
    }

    public void dismiss() {
        STACK.remove(this);
        if (layer.getParent() == null) return;
        layer.animate().alpha(0f).setDuration(160).withEndAction(() -> {
            ViewGroup parent = (ViewGroup) layer.getParent();
            if (parent != null) parent.removeView(layer);
            if (onDismiss != null) onDismiss.run();
        }).start();
    }

    public Theme theme() { return th; }

    public static int s(int color, float alpha) {
        return Color.argb((int) (255 * alpha), Color.red(color), Color.green(color), Color.blue(color));
    }
}
