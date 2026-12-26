package com.kitesol.app;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** 寿命诊断与诊断历史的界面。所有内容都只针对传入的那个对话。 */
public final class HealthUi {
    private HealthUi() {}

    public static void diagnosis(final Activity a, final Store store, final Store.Chat chat,
                                 final Persona persona, final boolean record) {
        final Theme th = Theme.of(a);
        final Health.Result r = Health.diagnose(store, chat.id);
        if (record) Health.record(store, chat, persona, r);

        final GlassDialog d = new GlassDialog(a, "寿命诊断",
                "统计这段记忆里系统埋下的字符。字符对 AI 不可见，只用来判断记忆还完整多少。", true);

        if (r.total == 0) {
            d.addView(U.text(a, "这段对话还没有生成过记忆字符。", 15f, th.text, U.MED));
            d.addView(U.text(a, "先聊一句，或重启一次对话，系统会在记忆最前端埋下第一个五位数字。",
                    12f, th.sub, U.REG));
            d.addButton("关闭", true, d::dismiss);
            d.show();
            return;
        }

        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView big = U.text(a, r.percent + "%", 34f,
                r.percent >= 100 ? th.ok : (r.percent >= 60 ? th.warn : th.danger), U.MED);
        head.addView(big);
        LinearLayout right = new LinearLayout(a);
        right.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, -2, 1f);
        rlp.leftMargin = (int) Theme.dp(a, 14f);
        right.addView(U.text(a, "记忆完整度", 12f, th.sub, U.REG));
        right.addView(U.text(a, "剩余可记住约 " + r.remainingChars + " 字", 12f, th.faint, U.REG));
        head.addView(right, rlp);
        d.addView(head);

        d.addView(bar(a, r.percent, th));

        d.addView(U.text(a, "字符 " + r.alive + " / " + r.total
                + "　·　当前记忆 " + r.charsTotal + " 字　·　" + persona.memoryText()
                + "　·　" + Health.time(System.currentTimeMillis()), 11.5f, th.faint, U.REG));

        d.addView(U.text(a, "字符清单", 13f, th.sub, U.MED));
        LinearLayout table = new LinearLayout(a);
        table.setOrientation(LinearLayout.VERTICAL);
        table.addView(tableRow(a, th, "序", "字符", "生成时间", "状态", true));
        for (int i = 0; i < r.marks.size(); i++) {
            Health.Mark m = r.marks.get(i);
            table.addView(tableRow(a, th, String.valueOf(i + 1), m.code,
                    Health.time(m.born), m.lost ? (m.why.isEmpty() ? "已丢失" : m.why) : "存在", false));
        }
        d.addView(table);

        if (r.percent < 100) {
            d.addView(U.text(a, "缺失的字符说明对应那段记忆已经被压缩或挤出了上下文。"
                    + "百分比越低，这个智能体记住往事的能力越差。", 11.5f, th.warn, U.REG));
        } else {
            d.addView(U.text(a, "当前所有字符都还在，这段记忆是完整的。", 11.5f, th.ok, U.REG));
        }

        d.addLeadingButton("历史记录", () -> {
            d.dismiss();
            history(a, store, chat);
        });
        d.addButton("关闭", true, d::dismiss);
        d.show();
    }

    private static View bar(Activity a, int percent, Theme th) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(Theme.dp(a, 7f));
        bg.setColor(th.night ? 0x22FFFFFF : 0x14000000);
        box.setBackground(bg);
        box.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, (int) Theme.dp(a, 10f));
        lp.topMargin = (int) Theme.dp(a, 12f);
        lp.bottomMargin = (int) Theme.dp(a, 10f);
        box.setLayoutParams(lp);

        View fill = new View(a);
        GradientDrawable fg = new GradientDrawable();
        fg.setCornerRadius(Theme.dp(a, 7f));
        fg.setColor(percent >= 100 ? th.ok : (percent >= 60 ? th.warn : th.danger));
        fill.setBackground(fg);
        box.addView(fill, new LinearLayout.LayoutParams(0, -1, Math.max(1, percent)));
        box.addView(new View(a), new LinearLayout.LayoutParams(0, -1, Math.max(1, 100 - percent)));
        return box;
    }

    private static View tableRow(Activity a, Theme th, String idx, String code, String time,
                                 String status, boolean header) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, (int) Theme.dp(a, header ? 6f : 7f), 0, (int) Theme.dp(a, header ? 6f : 7f));
        int color = header ? th.sub : (status.startsWith("存在") ? th.text : th.danger);
        float size = header ? 11f : 11.5f;
        row.addView(cell(a, idx, size, color, 0.5f, header));
        row.addView(cell(a, code, size, color, 1.1f, header));
        row.addView(cell(a, time, size, color, 1.9f, header));
        row.addView(cell(a, status, size, color, 1.6f, header));
        if (!header) {
            View line = new View(a);
            line.setBackgroundColor(th.divider);
            // wrap row + line so each entry reads as its own line
            LinearLayout wrap = new LinearLayout(a);
            wrap.setOrientation(LinearLayout.VERTICAL);
            wrap.addView(row, new LinearLayout.LayoutParams(-1, -2));
            wrap.addView(line, new LinearLayout.LayoutParams(-1, (int) Theme.dp(a, 0.6f)));
            return wrap;
        }
        return row;
    }

    private static TextView cell(Activity a, String s, float size, int color, float weight, boolean header) {
        TextView t = U.text(a, s, size, color, header ? U.MED : U.REG);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, -2, weight));
        return t;
    }

    public static void history(final Activity a, final Store store, final Store.Chat chat) {
        final Theme th = Theme.of(a);
        final GlassDialog d = new GlassDialog(a, "历史记录",
                "只显示「" + chat.title + "」这个对话的诊断记录，别的对话不会混进来。", true);

        List<Health.Record> list = Health.history(a, chat.id);
        d.addView(U.text(a, chat.persona.name + " · " + chat.persona.memoryText(), 12f, th.faint, U.REG));

        if (list.isEmpty()) {
            d.addView(U.text(a, "还没有诊断记录。点一次「寿命诊断」，结果会自动记在这里。",
                    13f, th.sub, U.REG));
            d.addButton("关闭", true, d::dismiss);
            d.show();
            return;
        }

        for (Health.Record rec : list) {
            GlassBox card = new GlassBox(a).radius(18f);
            card.setOrientation(LinearLayout.VERTICAL);
            int pad = (int) Theme.dp(a, 14f);
            card.setPadding(pad, pad, pad, pad);

            LinearLayout top = new LinearLayout(a);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(U.text(a, rec.percent + "% 完整", 22f,
                    rec.percent >= 100 ? th.ok : (rec.percent >= 60 ? th.warn : th.danger), U.MED),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            top.addView(U.text(a, Health.time(rec.time), 10.5f, th.faint, U.REG));
            card.addView(top);

            card.addView(U.text(a, "对话：" + rec.chatTitle + "　智能体：" + rec.personaName + "　记忆："
                    + rec.mode, 11.5f, th.sub, U.REG));
            card.addView(U.text(a, "字符 " + rec.alive + " / " + rec.total
                    + (rec.missing.isEmpty() ? "，没有缺失" : "，缺失：" + rec.missing), 11.5f,
                    rec.missing.isEmpty() ? th.faint : th.warn, U.REG));
            if (!rec.detail.isEmpty()) {
                TextView detail = U.text(a, rec.detail, 10.5f, th.faint, U.REG);
                detail.setMaxLines(4);
                detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
                card.addView(detail);
            }

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = (int) Theme.dp(a, 10f);
            d.addView(card, lp);
        }

        d.addButton("关闭", true, d::dismiss);
        d.show();
    }
}
