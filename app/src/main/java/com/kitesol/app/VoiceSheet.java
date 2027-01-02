package com.kitesol.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * 两处声音入口共用的一套面板：原声、手搓模板库、新建 / 编辑 / 试听 /
 * 分享码 / 导入 / 删除。这里不出现任何内置音色，初始模板库为空。
 */
public final class VoiceSheet {
    public interface Listener {
        /** 面板里任何选择变化时立即回调，由宿主保存到当前对话或草稿。 */
        void onApply(VoiceBank.Mix mix);
        /** 试听当前参数或编辑器里的草稿参数。 */
        void onPreview(VoiceBank.Mix mix, String sample);
        /** 可选：在声音面板里补上引擎 / 引擎发音人选择行。 */
        default void addExtraRows(Activity a, LinearLayout body, Runnable refresh, Theme th) {}
    }

    private final Activity a;
    private final Theme th;
    private final VoiceBank.Mix work;
    private final String sample;
    private final Listener listener;
    private final GlassDialog dialog;
    private final LinearLayout content;

    private VoiceSheet(Activity a, VoiceBank.Mix mix, String sample, Listener listener,
                       Runnable onDismiss, boolean embedded) {
        this.a = a;
        this.th = embedded ? Theme.of(a).overlay() : Theme.of(a);
        this.work = mix == null ? new VoiceBank.Mix() : mix.copy();
        this.sample = sample == null ? "" : sample;
        this.listener = listener;
        if (embedded) {
            dialog = null;
        } else {
            dialog = new GlassDialog(a, "声音", "默认不带任何音色。自己捏一个，或者导入别人的音色模板。", true);
            dialog.addButton("试听", false, () -> listener.onPreview(work.copy(), this.sample));
            dialog.addButton("完成", true, dialog::dismiss);
            dialog.onDismiss(onDismiss);
        }
        content = new LinearLayout(a);
        content.setOrientation(LinearLayout.VERTICAL);
        if (dialog != null) dialog.addView(content);
    }

    public static GlassDialog open(Activity a, VoiceBank.Mix mix, String sample,
                                   Listener listener, Runnable onDismiss) {
        VoiceSheet sheet = new VoiceSheet(a, mix, sample, listener, onDismiss, false);
        sheet.renderContent();
        sheet.dialog.show();
        return sheet.dialog;
    }

    /** 把同一套「原声 / 模板库 / 导入」内容嵌进整页（底部「音色」页使用），不弹窗。 */
    public static View embeddedView(Activity a, VoiceBank.Mix mix, String sample, Listener listener) {
        VoiceSheet sheet = new VoiceSheet(a, mix, sample, listener, null, true);
        sheet.renderContent();
        return sheet.content;
    }

    /** 音色整页压在壁纸上时用亮银蓝 + 柔影；弹窗里保持普通配色。 */
    private TextView text(CharSequence s, float sizeSp, int color, android.graphics.Typeface tf) {
        return th.overlay ? U.overlayText(a, s, sizeSp, color, tf) : U.text(a, s, sizeSp, color, tf);
    }

    private void renderContent() {
        content.removeAllViews();

        content.addView(section("当前声音"));
        RowView raw = new RowView(a, "原声直出", work.neutral ? "使用中" : "不修饰，直接听引擎本色", th);
        raw.noChevron();
        raw.accent(work.neutral);
        raw.setOnClickListener(v -> {
            work.neutral = !work.neutral;
            if (work.neutral) {
                work.enabled = true;
            } else if (!work.hasTemplate()) {
                work.clear();
            } else {
                work.enabled = true;
            }
            applyChange();
        });
        content.addView(raw);
        TextView detail = text( work.detail(), 11.5f, work.enabled && !work.neutral ? th.accent : th.sub, U.REG);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.setMargins((int) Theme.dp(a, 16f), 0, (int) Theme.dp(a, 16f), (int) Theme.dp(a, 6f));
        content.addView(detail, dlp);

        listener.addExtraRows(a, content, this::renderContent, th);

        List<VoiceBank.Template> list = VoiceBank.Library.all(a);
        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
        hlp.topMargin = (int) Theme.dp(a, 16f);
        head.addView(text( "我的音色模板", 12.5f, th.sub, U.MED), new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(text( list.isEmpty() ? "还没有" : "共 " + list.size() + " 个", 11.5f, th.sub, U.MED));
        content.addView(head, hlp);

        if (list.isEmpty()) {
            LinearLayout empty = new LinearLayout(a);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setPadding((int) Theme.dp(a, 14f), (int) Theme.dp(a, 14f),
                    (int) Theme.dp(a, 14f), (int) Theme.dp(a, 14f));
            empty.addView(text( "目前一个音色都没有。", 13.5f, th.text, U.MED));
            LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(-1, -2);
            ep.topMargin = (int) Theme.dp(a, 6f);
            empty.addView(text( "点下面「新建音色模板」，从音高、语速和六个音色旋钮开始自己拧。"
                    + "也可以贴别人分享的模板码，或导入 RVC 音色包让 AI 换一副嗓子。", 12f, th.sub, U.REG), ep);
            GlassBox emptyBox = new GlassBox(a).radius(16f);
            if (th.overlay) emptyBox.fill(0x590A1626);
            emptyBox.addView(empty);
            LinearLayout.LayoutParams eblp = new LinearLayout.LayoutParams(-1, -2);
            eblp.topMargin = (int) Theme.dp(a, 8f);
            content.addView(emptyBox, eblp);
        } else {
            for (final VoiceBank.Template t : list) {
                content.addView(templateCard(t));
            }
        }

        PillButton rvc = new PillButton(a, "导入 RVC 音色包 / 合集（.zip / .onnx）", false);
        rvc.setOnClickListener(v -> RvcImporter.pick(a, () -> renderContent(), (imported, error) -> {
            renderContent();
            if (imported != null && !imported.isEmpty()) afterImport(imported);
        }));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, (int) Theme.dp(a, 46f));
        rlp.topMargin = (int) Theme.dp(a, 14f);
        content.addView(rvc, rlp);

        LinearLayout actions = new LinearLayout(a);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-1, -2);
        alp.topMargin = (int) Theme.dp(a, 14f);
        PillButton add = new PillButton(a, "新建音色模板", true);
        add.setOnClickListener(v -> openEditor(null));
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(0, (int) Theme.dp(a, 46f), 1f);
        al.rightMargin = (int) Theme.dp(a, 8f);
        actions.addView(add, al);
        PillButton imp = new PillButton(a, "导入音色模板", false);
        imp.setOnClickListener(v -> openImport());
        actions.addView(imp, new LinearLayout.LayoutParams(0, (int) Theme.dp(a, 46f), 1f));
        content.addView(actions, alp);

        TextView note = text( "手搓模板只保存声音参数，不包含聊天内容；RVC 音色包（支持一次导入整个合集）会把本机合成模型存进应用私有目录，"
                + "仅在朗读时用于 AI 合成，不录音、不需要 root。", 11f, th.sub, U.REG);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.setMargins((int) Theme.dp(a, 4f), (int) Theme.dp(a, 10f), (int) Theme.dp(a, 4f), (int) Theme.dp(a, 6f));
        content.addView(note, nlp);
    }

    private TextView section(String text) {
        TextView t = text( text, 12.5f, th.sub, U.MED);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = (int) Theme.dp(a, 4f);
        t.setLayoutParams(lp);
        return t;
    }

    /** 弹窗里的分组标题：跟随弹窗自己的配色（不套音色页壁纸的亮银蓝）。 */
    private TextView dialogSection(String text) {
        Theme dt = Theme.of(a);
        TextView t = U.text(a, text, 12.5f, dt.sub, U.MED);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = (int) Theme.dp(a, 10f);
        t.setLayoutParams(lp);
        return t;
    }

    private View templateCard(final VoiceBank.Template t) {
        boolean selected = work.enabled && !work.neutral && t.id.equals(work.templateId);
        GlassBox card = new GlassBox(a).radius(16f);
        if (th.overlay) card.fill(0x660A1626);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) Theme.dp(a, 12f);
        card.setPadding(pad, pad, pad, (int) Theme.dp(a, 10f));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        clp.topMargin = (int) Theme.dp(a, 8f);

        LinearLayout top = U.row(a, 0);
        top.addView(text( t.name, 14.5f, selected ? th.accent : th.text, U.MED),
                new LinearLayout.LayoutParams(0, -2, 1f));
        Chip use = new Chip(a, selected ? "使用中" : "使用", th);
        use.select(selected);
        use.setOnClickListener(v -> useTemplate(t));
        top.addView(use);
        card.addView(top);

        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.topMargin = (int) Theme.dp(a, 4f);
        slp.bottomMargin = (int) Theme.dp(a, 2f);
        String sub = t.isRvc()
                ? ("RVC 神经音色 · 本机合成" + (t.rvcNote == null || t.rvcNote.isEmpty() ? "" : " · " + t.rvcNote))
                : t.tone.summary();
        card.addView(text( sub, 11.5f, th.sub, U.REG), slp);

        // 卡片中间的调节区：不用点进弹窗也能微调，调完自动存进模板。
        final int[] pitchVal = {t.isRvc() ? t.rvcPitch : t.tone.pitch};
        final String pitchLabel = t.isRvc() ? "变调" : "音高";
        final int pMin = t.isRvc() ? -12 : 50, pMax = t.isRvc() ? 12 : 150, pStep = t.isRvc() ? 1 : 5;
        LinearLayout pitchRow = stepperRow(pitchLabel, pMin, pMax, pStep,
                t.isRvc() ? " 半音" : "%", pitchVal, () -> {
                    if (t.isRvc()) t.rvcPitch = pitchVal[0];
                    else t.tone.pitch = pitchVal[0];
                    persistTemplate(t);
                });
        LinearLayout.LayoutParams s1lp = new LinearLayout.LayoutParams(-1, -2);
        s1lp.topMargin = (int) Theme.dp(a, 6f);
        card.addView(pitchRow, s1lp);

        final int[] rateVal = {t.tone.rate};
        LinearLayout rateRow = stepperRow("语速", 50, 150, 5, "%", rateVal, () -> {
            t.tone.rate = rateVal[0];
            persistTemplate(t);
        });
        LinearLayout.LayoutParams s2lp = new LinearLayout.LayoutParams(-1, -2);
        s2lp.topMargin = (int) Theme.dp(a, 3f);
        card.addView(rateRow, s2lp);

        LinearLayout acts = U.row(a, 0);
        LinearLayout.LayoutParams actsLp = new LinearLayout.LayoutParams(-1, -2);
        actsLp.topMargin = (int) Theme.dp(a, 8f);
        if (t.isRvc()) {
            Chip dbg = new Chip(a, "调试", th);
            dbg.setOnClickListener(v -> openDebug(t));
            acts.addView(dbg, weightLp(1f, 6f));
        } else {
            Chip edit = new Chip(a, "编辑", th);
            edit.setOnClickListener(v -> openEditor(t));
            acts.addView(edit, weightLp(1f, 6f));
            Chip share = new Chip(a, "分享", th);
            share.setOnClickListener(v -> shareTemplate(t));
            acts.addView(share, weightLp(1f, 6f));
        }
        Chip rst = new Chip(a, "还原", th);
        rst.setOnClickListener(v -> restoreTemplate(t));
        acts.addView(rst, weightLp(1f, 6f));
        Chip del = new Chip(a, "删除", th);
        del.setOnClickListener(v -> confirmDelete(t));
        acts.addView(del, weightLp(1f, 0f));
        card.addView(acts, actsLp);

        card.setOnClickListener(v -> useTemplate(t));
        return card;
    }

    private LinearLayout.LayoutParams weightLp(float weight, float rightDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, weight);
        if (rightDp > 0f) lp.rightMargin = (int) Theme.dp(a, rightDp);
        return lp;
    }

    /** 一行内联调节：名称 + − 数值 + ＋，整行铺满卡片宽度。 */
    private LinearLayout stepperRow(String label, int min, int max, int step, String unit,
                                    final int[] value, final Runnable onChanged) {
        LinearLayout row = U.row(a, 0);
        row.addView(text(label, 12.5f, th.sub, U.MED), new LinearLayout.LayoutParams(0, -2, 1f));
        Chip minus = new Chip(a, "−", th);
        Chip plus = new Chip(a, "＋", th);
        final TextView val = text(fmtVal(value[0], unit), 13f, th.accent, U.MED);
        val.setGravity(Gravity.CENTER);
        val.setClickable(true);
        minus.setOnClickListener(v -> {
            int nv = Math.max(min, value[0] - step);
            if (nv == value[0]) return;
            value[0] = nv;
            val.setText(fmtVal(nv, unit));
            onChanged.run();
        });
        plus.setOnClickListener(v -> {
            int nv = Math.min(max, value[0] + step);
            if (nv == value[0]) return;
            value[0] = nv;
            val.setText(fmtVal(nv, unit));
            onChanged.run();
        });
        row.addView(minus, new LinearLayout.LayoutParams((int) Theme.dp(a, 46f), -2));
        row.addView(val, new LinearLayout.LayoutParams(0, -2, 1.1f));
        row.addView(plus, new LinearLayout.LayoutParams((int) Theme.dp(a, 46f), -2));
        return row;
    }

    private static String fmtVal(int v, String unit) {
        return (v > 0 && " 半音".equals(unit) ? "+" : "") + v + unit;
    }

    /** 卡片上直接调参数时，立即写回模板库；如果正是当前使用中的模板，同步更新当前对话。 */
    private void persistTemplate(VoiceBank.Template t) {
        VoiceBank.Template saved = VoiceBank.Library.save(a, t);
        if (saved == null) return;
        if (work.enabled && !work.neutral && t.id.equals(work.templateId)) {
            work.apply(saved);
            listener.onApply(work.copy());
        }
    }

    /** 把模板参数还原到最开始的默认状态（保留模板名、模型与 id）。 */
    private void restoreTemplate(VoiceBank.Template t) {
        t.tone = new VoiceBank.Tone();
        t.rvcPitch = 0;
        VoiceBank.Template saved = VoiceBank.Library.save(a, t);
        if (saved == null) saved = t;
        if (work.enabled && !work.neutral && t.id.equals(work.templateId)) {
            work.apply(saved);
            listener.onApply(work.copy());
        }
        renderContent();
        Tip.show(a, "已还原为初始音色：" + saved.name);
    }

    /** 导入完成后：只导入一个就直接进调试；合集就列出来让用户挑一个先调。 */
    private void afterImport(final List<VoiceBank.Template> imported) {
        if (imported == null || imported.isEmpty()) return;
        if (imported.size() == 1) {
            openDebug(imported.get(0));
            return;
        }
        final GlassDialog dlg = new GlassDialog(a, "导入成功 · " + imported.size() + " 个音色",
                "先点一个进去调试，调好后点保存；保存完创建新角色时「可选声音」里就能选它。", true);
        for (final VoiceBank.Template t : imported) {
            RowView r = new RowView(a, t.name, "点这里调试", Theme.of(a));
            r.noChevron();
            r.setOnClickListener(v -> {
                dlg.dismiss();
                openDebug(t);
            });
            dlg.addView(r);
        }
        dlg.addButton("稍后再调", false, dlg::dismiss);
        dlg.show();
    }

    /** RVC 导入后的调试编辑器：改名字、变调、语速、均衡和空间感，试听后保存。 */
    private void openDebug(final VoiceBank.Template t) {
        final VoiceBank.Tone tone = t.tone.copy();
        final int[] rvcPitch = {Math.max(-12, Math.min(12, t.rvcPitch))};
        final GlassDialog dlg = new GlassDialog(a, "调试音色 · " + t.name,
                "调完点保存。保存后，下次创建新角色时「可选声音」里会出现它，名字就是这里的音色名。", true);

        final EditText name = new EditText(a);
        name.setHint("音色名称（创建角色时的可选声音名）");
        name.setHintTextColor(Theme.of(a).faint);
        name.setTextColor(Theme.of(a).text);
        name.setTextSize(15f);
        name.setBackground(null);
        name.setSingleLine(true);
        name.setInputType(InputType.TYPE_CLASS_TEXT);
        name.setText(t.name);
        name.setPadding((int) Theme.dp(a, 12f), (int) Theme.dp(a, 11f),
                (int) Theme.dp(a, 12f), (int) Theme.dp(a, 11f));
        GlassBox nb = new GlassBox(a).radius(14f);
        nb.addView(name, new LinearLayout.LayoutParams(-1, -2));
        dlg.addView(nb);

        dlg.addView(dialogSection("变调"));
        final List<SliderView> sliders = new ArrayList<>();
        final List<Integer> defaults = new ArrayList<>();
        addDebugSlider(dlg, "变调", -12, 12, rvcPitch[0], " 半音", v -> rvcPitch[0] = v, sliders, defaults, 0);
        dlg.addView(dialogSection("基础"));
        addDebugSlider(dlg, "语速", 50, 150, tone.rate, "%", v -> tone.rate = v, sliders, defaults, 100);
        addDebugSlider(dlg, "音量", 40, 100, tone.volume, "%", v -> tone.volume = v, sliders, defaults, 100);
        dlg.addView(dialogSection("音色微调"));
        addDebugSlider(dlg, "厚度（低频）", -6, 6, tone.depth, "dB", v -> tone.depth = v, sliders, defaults, 0);
        addDebugSlider(dlg, "清晰度（中频）", -6, 6, tone.clarity, "dB", v -> tone.clarity = v, sliders, defaults, 0);
        addDebugSlider(dlg, "明亮度（高频）", -6, 6, tone.brightness, "dB", v -> tone.brightness = v, sliders, defaults, 0);
        addDebugSlider(dlg, "空间感（混响）", 0, 100, tone.space, "%", v -> tone.space = v, sliders, defaults, 0);

        LinearLayout resetRow = U.row(a, 0);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.topMargin = (int) Theme.dp(a, 10f);
        Chip reset = new Chip(a, "还原默认", Theme.of(a));
        reset.setOnClickListener(v -> {
            for (int i = 0; i < sliders.size(); i++) sliders.get(i).setValue(defaults.get(i), true);
            rvcPitch[0] = 0;
            Tip.show(a, "已还原默认参数");
        });
        resetRow.addView(reset);
        dlg.addView(resetRow, rlp);

        dlg.addButton("试听", false, () -> {
            VoiceBank.Mix m = new VoiceBank.Mix();
            m.enabled = true; m.neutral = false;
            m.templateId = t.id;
            String nm = name.getText().toString().trim();
            m.templateName = nm.isEmpty() ? t.name : nm;
            m.rvcId = t.rvcId;
            m.rvcNote = t.rvcNote;
            m.rvcPitch = rvcPitch[0];
            m.tone = tone.copy();
            listener.onPreview(m, sample);
        });
        dlg.addButton("取消", false, dlg::dismiss);
        dlg.addButton("保存", true, () -> {
            String nm = name.getText().toString().trim();
            if (nm.isEmpty()) { Tip.show(a, "先给这个音色起个名字"); return; }
            VoiceBank.Template tpl = new VoiceBank.Template(t.id, nm, tone.copy(), t.rvcId);
            tpl.rvcNote = t.rvcNote;
            tpl.rvcPitch = rvcPitch[0];
            VoiceBank.Template saved = VoiceBank.Library.save(a, tpl);
            if (saved == null) { Tip.show(a, "没保存成功，再试一次"); return; }
            work.apply(saved);
            VoiceBank.markLastUsed(a, work);
            listener.onApply(work.copy());
            dlg.dismiss();
            renderContent();
            if (saved.isRvc()) RvcEngine.prewarm(a, saved.rvcId);
            Tip.show(a, "已保存「" + saved.name + "」，已设为当前使用的声音");
        });
        dlg.show();
    }

    private void addDebugSlider(GlassDialog dlg, String label, int min, int max, int value, String unit,
                                IntConsumer onChange, List<SliderView> sliders, List<Integer> defaults, int def) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = (int) Theme.dp(a, 8f);
        box.addView(U.text(a, label, 12f, Theme.of(a).sub, U.MED));
        SliderView s = new SliderView(a, min, max, value, unit);
        s.onChange(() -> onChange.accept(s.value()));
        box.addView(s, new LinearLayout.LayoutParams(-1, -2));
        sliders.add(s);
        defaults.add(def);
        dlg.addView(box, lp);
    }

    private void useTemplate(VoiceBank.Template t) {
        work.apply(t);
        applyChange();
        if (t.isRvc()) RvcEngine.prewarm(a, t.rvcId);
        Tip.show(a, "已使用音色：" + t.name + "，回到对话会一直用这个声音");
    }

    private void applyChange() {
        // 1.9.6：记住「最近使用」的模板：回到聊天 / 新建角色都默认用它。
        VoiceBank.markLastUsed(a, work);
        listener.onApply(work.copy());
        renderContent();
    }

    private void openEditor(final VoiceBank.Template editing) {
        if (editing != null && editing.isRvc()) { openDebug(editing); return; }
        final VoiceBank.Tone tone = editing == null ? new VoiceBank.Tone() : editing.tone.copy();
        final String editId = editing == null ? "" : editing.id;
        final GlassDialog dlg = new GlassDialog(a,
                editing == null ? "新建音色模板" : "编辑音色模板",
                "参数从中间值开始，按自己的耳朵慢慢拧；试听会直接用当前朗读引擎读一句话。", true);

        final EditText name = new EditText(a);
        name.setHint("给这个音色起个名字");
        name.setHintTextColor(Theme.of(a).faint);
        name.setTextColor(Theme.of(a).text);
        name.setTextSize(15f);
        name.setBackground(null);
        name.setSingleLine(true);
        name.setInputType(InputType.TYPE_CLASS_TEXT);
        name.setText(editing == null ? "" : editing.name);
        name.setPadding((int) Theme.dp(a, 12f), (int) Theme.dp(a, 11f),
                (int) Theme.dp(a, 12f), (int) Theme.dp(a, 11f));
        GlassBox nb = new GlassBox(a).radius(14f);
        nb.addView(name, new LinearLayout.LayoutParams(-1, -2));
        dlg.addView(nb);

        dlg.addView(dialogSection("基础"));
        final List<SliderView> sliders = new ArrayList<>();
        final List<Integer> defaults = new ArrayList<>();
        addSlider(dlg, "音高", 50, 150, tone.pitch, "%", v -> tone.pitch = v, sliders, defaults);
        addSlider(dlg, "语速", 50, 150, tone.rate, "%", v -> tone.rate = v, sliders, defaults);
        addSlider(dlg, "音量", 40, 100, tone.volume, "%", v -> tone.volume = v, sliders, defaults);

        dlg.addView(dialogSection("音色塑造"));
        addSlider(dlg, "厚度（低频）", -6, 6, tone.depth, "dB", v -> tone.depth = v, sliders, defaults);
        addSlider(dlg, "清晰度（中频）", -6, 6, tone.clarity, "dB", v -> tone.clarity = v, sliders, defaults);
        addSlider(dlg, "明亮度（高频）", -6, 6, tone.brightness, "dB", v -> tone.brightness = v, sliders, defaults);
        addSlider(dlg, "去闷（低切）", 0, 100, tone.deMuffle, "%", v -> tone.deMuffle = v, sliders, defaults);
        addSlider(dlg, "沙哑（毛边激励）", 0, 100, tone.husky, "%", v -> tone.husky = v, sliders, defaults);
        addSlider(dlg, "空间感（混响）", 0, 100, tone.space, "%", v -> tone.space = v, sliders, defaults);

        TextView tip = U.text(a,  "去闷越高，低频越薄；沙哑越高，中高频越毛；空间感越高，混响越大。"
                + "「原声直出」不套用这些参数。", 10.5f, Theme.of(a).faint, U.REG);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = (int) Theme.dp(a, 8f);
        dlg.addView(tip, tlp);

        Chip reset = new Chip(a, "全部归零", Theme.of(a));
        reset.setOnClickListener(v -> {
            for (int i = 0; i < sliders.size(); i++) {
                sliders.get(i).setValue(defaults.get(i), true);
            }
            Tip.show(a, "参数已归零");
        });
        LinearLayout resetRow = U.row(a, 0);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.topMargin = (int) Theme.dp(a, 10f);
        resetRow.addView(reset);
        dlg.addView(resetRow, rlp);

        dlg.addButton("试听", false, () -> {
            VoiceBank.Mix m = new VoiceBank.Mix();
            m.enabled = true; m.neutral = false; m.templateName = name.getText().toString().trim();
            m.tone = tone.copy();
            listener.onPreview(m, sample);
        });
        dlg.addButton("取消", false, dlg::dismiss);
        dlg.addButton("保存", true, () -> {
            String nm = name.getText().toString().trim();
            if (nm.isEmpty()) { Tip.show(a, "先给这个音色起个名字"); return; }
            VoiceBank.Template tpl = new VoiceBank.Template(editId, nm, tone.copy());
            VoiceBank.Template saved = VoiceBank.Library.save(a, tpl);
            if (saved == null) { Tip.show(a, "没保存成功，再试一次"); return; }
            work.apply(saved);
            listener.onApply(work.copy());
            dlg.dismiss();
            renderContent();
            Tip.show(a, "已保存音色：" + saved.name);
        });
        dlg.show();
    }

    private void addSlider(GlassDialog dlg, String label, int min, int max, int value, String unit,
                           IntConsumer onChange, List<SliderView> sliders, List<Integer> defaults) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = (int) Theme.dp(a, 8f);
        box.addView(U.text(a,  label, 12f, Theme.of(a).sub, U.MED));
        SliderView s = new SliderView(a, min, max, value, unit);
        s.onChange(() -> onChange.accept(s.value()));
        box.addView(s, new LinearLayout.LayoutParams(-1, -2));
        sliders.add(s);
        defaults.add(defaultFor(sliders.size() - 1));
        dlg.addView(box, lp);
    }

    /** 下标 0..2 是 100%，3..5 是 0dB，6..8 是 0。 */
    private int defaultFor(int index) {
        return index < 3 ? 100 : 0;
    }

    private void openImport() {
        final GlassDialog dlg = new GlassDialog(a, "导入音色模板",
                "把别人分享的模板码整段粘贴进来，KITE-VOICE: 开头。支持带聊天文字的整条消息。", true);
        final EditText code = new EditText(a);
        code.setHint("KITE-VOICE:...");
        code.setHintTextColor(Theme.of(a).faint);
        code.setTextColor(Theme.of(a).text);
        code.setTextSize(13f);
        code.setBackground(null);
        code.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        code.setMinLines(5);
        code.setMaxLines(10);
        code.setPadding((int) Theme.dp(a, 12f), (int) Theme.dp(a, 11f),
                (int) Theme.dp(a, 12f), (int) Theme.dp(a, 11f));
        GlassBox box = new GlassBox(a).radius(14f);
        box.addView(code, new LinearLayout.LayoutParams(-1, -2));
        dlg.addView(box);

        LinearLayout pasteRow = U.row(a, 0);
        Chip paste = new Chip(a, "从剪贴板粘贴", Theme.of(a));
        paste.setOnClickListener(v -> {
            try {
                ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null && cm.hasPrimaryClip()) {
                    ClipData cd = cm.getPrimaryClip();
                    if (cd != null && cd.getItemCount() > 0) {
                        CharSequence cs = cd.getItemAt(0).coerceToText(a);
                        if (cs != null && cs.length() > 0) {
                            code.setText(cs.toString());
                            code.setSelection(code.getText().length());
                            return;
                        }
                    }
                }
                Tip.show(a, "剪贴板里没有文字");
            } catch (Exception e) {
                Tip.show(a, "读不到剪贴板，手动粘贴一下吧");
            }
        });
        LinearLayout.LayoutParams prlp = new LinearLayout.LayoutParams(-1, -2);
        prlp.topMargin = (int) Theme.dp(a, 10f);
        pasteRow.addView(paste);
        dlg.addView(pasteRow, prlp);

        TextView hint = U.text(a,  "分享码里只有音色参数，没有聊天内容。导入后同名模板会自动加 (2)(3)。",
                11f, Theme.of(a).faint, U.REG);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
        hlp.topMargin = (int) Theme.dp(a, 10f);
        dlg.addView(hint, hlp);

        dlg.addButton("取消", false, dlg::dismiss);
        dlg.addButton("导入", true, () -> {
            VoiceBank.Template t = VoiceBank.Library.importCode(a, code.getText().toString());
            if (t == null) {
                Tip.show(a, "没认出模板码，确认复制完整再试");
                return;
            }
            work.apply(t);
            VoiceBank.markLastUsed(a, work);
            listener.onApply(work.copy());
            dlg.dismiss();
            renderContent();
            Tip.show(a, "已导入并设为当前声音：" + t.name);
        });
        dlg.show();
    }

    private void shareTemplate(final VoiceBank.Template t) {
        final String code = t.shareCode();
        GlassDialog dlg = new GlassDialog(a, "分享音色", "把整段分享码发给对方，对方在「导入音色模板」里粘贴即可。", true);
        dlg.addView(U.text(a,  t.name, 15f, Theme.of(a).text, U.MED));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.topMargin = (int) Theme.dp(a, 6f);
        dlg.addView(U.text(a,  t.tone.summary(), 11.5f, Theme.of(a).faint, U.REG), slp);

        TextView tv = U.text(a,  code, 12f, Theme.of(a).text, U.REG);
        tv.setTextIsSelectable(true);
        tv.setPadding((int) Theme.dp(a, 12f), (int) Theme.dp(a, 11f),
                (int) Theme.dp(a, 12f), (int) Theme.dp(a, 11f));
        GlassBox box = new GlassBox(a).radius(14f);
        box.addView(tv, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        blp.topMargin = (int) Theme.dp(a, 10f);
        dlg.addView(box, blp);

        dlg.addButton("关闭", false, dlg::dismiss);
        dlg.addButton("复制分享码", true, () -> {
            try {
                ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("风筝音色模板", code));
                Tip.show(a, "分享码已复制");
            } catch (Exception e) {
                Tip.show(a, "复制失败，长按上面的文字手动复制");
            }
        });
        dlg.show();
    }

    private void confirmDelete(final VoiceBank.Template t) {
        GlassDialog dlg = new GlassDialog(a, "删除音色模板？", "只会删掉模板库里这一条；已经用它的对话保留当前声音参数。", false);
        dlg.addView(U.text(a,  t.name + " · " + (t.isRvc() ? "RVC 神经音色" : t.tone.summary()), 12.5f, Theme.of(a).sub, U.REG));
        dlg.addButton("取消", false, dlg::dismiss);
        dlg.addButton("删除", true, () -> {
            VoiceBank.Library.delete(a, t.id);
            if (t.id.equals(work.templateId)) {
                if (!work.neutral) work.clear();
                else { work.templateId = ""; work.templateName = ""; }
                VoiceBank.markLastUsed(a, work);
                listener.onApply(work.copy());
            }
            dlg.dismiss();
            renderContent();
            Tip.show(a, "已删除：" + t.name);
        });
        dlg.show();
    }
}
