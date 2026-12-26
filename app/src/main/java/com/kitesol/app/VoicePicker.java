package com.kitesol.app;

import android.app.Activity;
import android.view.View;
import android.widget.LinearLayout;

import java.util.List;

/**
 * 创建角色 / 设置里用的「可选声音」列表：
 * 原声 + 所有保存过的音色模板，名字就直接用模板名（例如：纳西达）。
 * 导入 / 调试 / 导入合集统一走「管理 / 导入音色模板」进入完整音色页。
 */
public final class VoicePicker {
    public interface Listener {
        void onPick(VoiceBank.Mix mix);
        void onManage();
    }

    private VoicePicker() {}

    public static GlassDialog show(Activity a, VoiceBank.Mix current, Listener listener, Runnable onDismiss) {
        Theme th = Theme.of(a);
        VoiceBank.Mix cur = current == null ? new VoiceBank.Mix() : current.copy();
        GlassDialog d = new GlassDialog(a, "可选声音",
                "点一下就给这个角色换声音；名字就是音色模板的名字。调好的变调、语速会跟模板一起保存。", true);

        final boolean rawSel = !cur.enabled || cur.neutral;
        RowView raw = new RowView(a, "原声", rawSel ? "使用中" : "系统引擎原声直出");
        raw.accent(rawSel);
        raw.setOnClickListener(v -> {
            VoiceBank.Mix m = new VoiceBank.Mix();
            m.enabled = true;
            m.neutral = true;
            listener.onPick(m);
            d.dismiss();
        });
        d.addView(raw);

        List<VoiceBank.Template> list = VoiceBank.Library.all(a);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
        hlp.topMargin = (int) Theme.dp(a, 14f);
        d.addView(U.text(a, "已保存的音色 · 共 " + list.size() + " 个", 12.5f, th.sub, U.MED), hlp);

        if (list.isEmpty()) {
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-1, -2);
            elp.topMargin = (int) Theme.dp(a, 8f);
            d.addView(U.text(a, "还没有保存的音色。点下面「管理 / 导入音色模板」，"
                    + "导入 RVC 音色包或手搓模板，试听调好后点保存，下次创建角色就能在这里直接选。",
                    12f, th.faint, U.REG), elp);
        } else {
            for (final VoiceBank.Template t : list) {
                final boolean sel = cur.enabled && !cur.neutral && t.id.equals(cur.templateId);
                RowView r = new RowView(a, t.name, sel ? "使用中" : VoiceBank.pickerNote(t));
                r.accent(sel);
                r.setOnClickListener(v -> {
                    VoiceBank.Mix m = new VoiceBank.Mix();
                    m.apply(t);
                    listener.onPick(m);
                    d.dismiss();
                });
                d.addView(r);
            }
        }

        d.addButton("管理 / 导入音色模板", false, () -> {
            d.dismiss();
            if (listener != null) listener.onManage();
        });
        d.addButton("关闭", false, d::dismiss);
        d.onDismiss(onDismiss);
        d.show();
        return d;
    }
}