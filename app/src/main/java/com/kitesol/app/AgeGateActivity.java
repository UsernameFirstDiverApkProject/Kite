package com.kitesol.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import java.util.Calendar;

public class AgeGateActivity extends Activity {
    private WheelView y, m, d;
    private Theme th;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        th = Theme.of(this);
        Profile saved = Profile.load(this);
        int sy = saved != null ? saved.year : 2005;
        int sm = saved != null ? saved.month : 6;
        int sd = saved != null ? saved.day : 15;

        FrameLayout root = new FrameLayout(this);
        root.addView(new FrostView(this), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) Theme.dp(this, 22f);
        col.setPadding(pad, (int) Theme.dp(this, 70f), pad, (int) Theme.dp(this, 30f));

        col.addView(U.text(this, "请填入你的出生日期", 26f, th.text, U.MED));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = (int) Theme.dp(this, 10f);
        col.addView(U.text(this, "该日期只保存在本机，用于推算大致年龄并调整对话口径；随请求仅发送“约 N 岁”。之后可在设置中修改。",
                13f, th.sub, U.REG), lp);

        GlassBox card = new GlassBox(this).radius(22f);
        card.setPadding((int) Theme.dp(this, 8f), (int) Theme.dp(this, 14f),
                (int) Theme.dp(this, 8f), (int) Theme.dp(this, 16f));
        LinearLayout wheels = new LinearLayout(this);
        wheels.setOrientation(LinearLayout.HORIZONTAL);
        wheels.setGravity(Gravity.CENTER);

        y = new WheelView(this, Profile.MIN_YEAR, Profile.maxYear(), sy);
        y.suffix("年");
        m = new WheelView(this, 1, 12, sm).padTwo(true).suffix("月");
        d = new WheelView(this, 1, 31, sd).padTwo(true).suffix("日");

        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(0, (int) Theme.dp(this, 210f), 1.35f);
        wheels.addView(y, wl);
        LinearLayout.LayoutParams wl2 = new LinearLayout.LayoutParams(0, (int) Theme.dp(this, 210f), 1f);
        wheels.addView(m, wl2);
        LinearLayout.LayoutParams wl3 = new LinearLayout.LayoutParams(0, (int) Theme.dp(this, 210f), 1f);
        wheels.addView(d, wl3);
        card.addView(wheels);

        m.onChange(() -> d.setRange(1, days(y.value(), m.value())));
        y.onChange(() -> d.setRange(1, days(y.value(), m.value())));
        d.setRange(1, days(sy, sm));

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        clp.topMargin = (int) Theme.dp(this, 22f);
        col.addView(card, clp);

        PillButton go = new PillButton(this, "就是这个", true);
        go.setOnClickListener(v -> {
            new Profile(y.value(), m.value(), d.value()).save(this);
            if (getIntent().getBooleanExtra("edit", false)) { finish(); return; }
            startActivity(new Intent(this, MainActivity.class));
            finish();
        });
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(-1, (int) Theme.dp(this, 52f));
        glp.topMargin = (int) Theme.dp(this, 26f);
        col.addView(go, glp);

        ViewGroup note = new LinearLayout(this);
        ((LinearLayout) note).setOrientation(LinearLayout.VERTICAL);
        ((LinearLayout) note).addView(U.text(this, "1999 年 1 月 1 日 — 2026 年 11 月 11 日", 11.5f, th.faint, U.REG));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = (int) Theme.dp(this, 14f);
        col.addView(note, nlp);

        root.addView(col, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
    }

    private int days(int yy, int mm) {
        Calendar c = Calendar.getInstance();
        c.set(yy, mm - 1, 1);
        return c.getActualMaximum(Calendar.DAY_OF_MONTH);
    }
}
