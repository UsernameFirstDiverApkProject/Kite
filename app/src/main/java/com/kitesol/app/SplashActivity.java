package com.kitesol.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

public class SplashActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Theme th = Theme.of(this);
        FrameLayout root = new FrameLayout(this);
        root.addView(new FrostView(this), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        TextView name = U.text(this, "风筝", 48f, th.text, U.LIGHT);
        name.setLetterSpacing(0.08f);
        name.setGravity(Gravity.CENTER);
        TextView sub = U.text(this, "把每一次心动都留在原地", 13f, th.sub, U.REG);
        sub.setGravity(Gravity.CENTER);
        sub.setAlpha(0f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = (int) Theme.dp(this, 14f);
        col.addView(name);
        col.addView(sub, lp);
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));

        name.setAlpha(0f);
        name.setTranslationY(Theme.dp(this, 14f));
        name.animate().alpha(1f).translationY(0f).setDuration(700).start();
        sub.animate().alpha(1f).setDuration(500).setStartDelay(300).start();

        View dot = new View(this) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            private float a;

            @Override protected void onDraw(Canvas c) {
                a += 0.016f;
                p.setColor(Theme.of(SplashActivity.this).accent);
                p.setAlpha((int) (120 + 100 * Math.abs((float) Math.sin(a))));
                c.drawCircle(getWidth() / 2f, getHeight() / 2f, Theme.dp(SplashActivity.this, 3f), p);
                postInvalidateOnAnimation();
            }
        };
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams((int) Theme.dp(this, 20f), (int) Theme.dp(this, 20f));
        dlp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        dlp.bottomMargin = (int) Theme.dp(this, 56f);
        root.addView(dot, dlp);

        setContentView(root);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            boolean terms = getSharedPreferences(Store.PREF, Context.MODE_PRIVATE)
                    .getBoolean("agree_terms", false);
            boolean privacy = getSharedPreferences(Store.PREF, Context.MODE_PRIVATE)
                    .getBoolean("agree_privacy", false);
            boolean birth = getSharedPreferences(Store.PREF, Context.MODE_PRIVATE)
                    .getBoolean("birth_set", false);
            Intent next;
            if (!terms) next = new Intent(this, LegalActivity.class).putExtra("doc", LegalActivity.TERMS);
            else if (!privacy) next = new Intent(this, LegalActivity.class).putExtra("doc", LegalActivity.PRIVACY);
            else if (!birth) next = new Intent(this, AgeGateActivity.class);
            else next = new Intent(this, MainActivity.class);
            startActivity(next);
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            finish();
        }, 1300);
    }
}
