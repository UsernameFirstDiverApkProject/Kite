package com.kitesol.app;

import android.app.Activity;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

/** In-app notice pill; no platform Toast is used anywhere. */
public final class Tip {
    private Tip() {}

    public static void show(Activity a, String msg) {
        ViewGroup decor = (ViewGroup) a.findViewById(android.R.id.content);
        Object old = decor.getTag(R.id.tip_tag);
        if (old instanceof FrameLayout) {
            decor.removeView((FrameLayout) old);
        }
        Theme th = Theme.of(a);
        FrameLayout wrap = new FrameLayout(a);
        GlassBox box = new GlassBox(a).radius(16f);
        box.setPadding((int) Theme.dp(a, 10f), (int) Theme.dp(a, 8f),
                (int) Theme.dp(a, 10f), (int) Theme.dp(a, 8f));
        TextView t = U.text(a, msg, 12.5f, th.text, U.REG);
        box.addView(t, new FrameLayout.LayoutParams(-2, -2));
        wrap.addView(box, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lp.bottomMargin = (int) Theme.dp(a, 120f);
        decor.addView(wrap, lp);
        decor.setTag(R.id.tip_tag, wrap);
        wrap.setAlpha(0f);
        wrap.setTranslationY(Theme.dp(a, 8f));
        wrap.animate().alpha(1f).translationY(0f).setDuration(180).start();
        wrap.postDelayed(() -> {
            wrap.animate().alpha(0f).translationY(Theme.dp(a, 6f)).setDuration(220)
                    .withEndAction(() -> decor.removeView(wrap)).start();
        }, 1700);
    }
}
