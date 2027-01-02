package com.kitesol.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 星野-style creation sheet, all drawn in-app. */
public class PersonaActivity extends Activity {
    private Theme th;
    private Persona p = new Persona();
    private String chatName = "未命名对话";
    private String editChatId = "";
    private Store store;
    private boolean editing;

    private EditText nameField, settingField, greetField;
    private RowView voiceRow, musicRow, memRow;
    private PreviewRow bgRow;
    private DashedBox lookBox;
    private final List<Chip> genderChips = new ArrayList<>();
    private VoiceBank.Preview preview;
    private GlassDialog activeDialog;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        th = Theme.of(this);
        store = new Store(this);
        editChatId = getIntent().getStringExtra("editChatId");
        editing = editChatId != null && !editChatId.isEmpty();
        chatName = getIntent().getStringExtra("chatName");
        if (editing) {
            Store.Chat c = store.get(editChatId);
            if (c != null) {
                chatName = c.title;
                Persona draft = store.pendingPersona(c.id);
                p = (draft != null ? draft : c.persona).copy();
            } else {
                editing = false;
            }
        }
        if (chatName == null || chatName.trim().isEmpty()) chatName = "未命名对话";
        // 1.9.6：新建角色默认套用最近一次「使用」过的音色模板（不再是原声）；手动选过/编辑中的不动。
        if (!editing) p.voice = VoiceBank.defaultMix(this);

        FrameLayout root = new FrameLayout(this);
        root.addView(new FrostView(this), new FrameLayout.LayoutParams(-1, -1));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) Theme.dp(this, 16f);
        col.setPadding(pad, (int) Theme.dp(this, 120f), pad, (int) Theme.dp(this, 128f));

        col.addView(U.text(this, editing ? "修改智能体" : "创建智能体", 27f, th.text, U.MED));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = (int) Theme.dp(this, 8f);
        col.addView(U.text(this, editing
                        ? "改名字、性别、设定、声音与记忆方式。记忆内容不会被改动，保存后要点「重启对话」才生效。"
                        : "写给一个具体的人：他怎么长大、说话多快、会为什么沉默。写得越具体，他越像真的。",
                12.5f, th.sub, U.REG), lp);

        // 形象
        lookBox = new DashedBox(this);
        if (!p.look.isEmpty() || !p.avatar.isEmpty()) {
            lookBox.setLabel(p.look.isEmpty() ? "形象已设定，点一下可以改" : p.look, true);
        }
        lookBox.setOnClickListener(v -> openLook());
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(-1, -2);
        lp2.topMargin = (int) Theme.dp(this, 18f);
        col.addView(lookBox, lp2);

        // 昵称 + 性别
        GlassBox base = card("昵称与性别");
        nameField = field("比如：林见夏", 1, false);
        base.addView(label("昵称"));
        base.addView(boxed(nameField));
        base.addView(label("性别"));
        LinearLayout genders = U.row(this, 0);
        String[] gs = {"女", "男", "暂不透露"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            Chip c = new Chip(this, gs[i]);
            c.select(i == p.gender);
            c.setOnClickListener(v -> {
                p.gender = idx;
                for (int k = 0; k < genderChips.size(); k++) genderChips.get(k).select(k == idx);
            });
            genderChips.add(c);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
            clp.rightMargin = (int) Theme.dp(this, 8f);
            genders.addView(c, clp);
        }
        base.addView(genders);
        nameField.setText(p.name);
        addCard(col, base);

        // 设定
        GlassBox setting = card("智能体设定（决定回复效果）");
        settingField = field("他的过去、脾气、说话习惯、在意什么、怕什么。\n例：\"在旧书店打工，话少，回答前会先停半秒；嘴上冷淡，但会记住你说过的小事。\"", 6, true);
        settingField.setText(p.setting);
        setting.addView(boxed(settingField));
        addCard(col, setting);

        // 开场白
        GlassBox extra = card("开场白");
        greetField = field("他说的第一句话。例：（把书合上，抬眼看你）……找什么书？", 3, true);
        greetField.setText(p.greeting);
        extra.addView(label("开场白"));
        extra.addView(boxed(greetField));
        addCard(col, extra);

        // 声音 / 音乐 / 记忆
        GlassBox media = card("背景与氛围");
        bgRow = new PreviewRow(this, "对话背景");
        if (p.bgPath != null && !p.bgPath.isEmpty()) {
            bgRow.setMedia(p.bgPath, p.bgType, "video".equals(p.bgType) ? "动态背景" : "静态背景");
        }
        bgRow.setOnClickListener(v -> openBackground());
        bgRow.setOnLongClickListener(v -> {
            p.bgPath = "";
            p.bgType = "";
            bgRow.setMedia("", "", "");
            Tip.show(this, "已清除背景（长按可清除）");
            return true;
        });
        media.addView(bgRow);
        media.addView(U.text(this, "支持静态图片与循环视频；不设背景则用当前的昼夜光斑。", 11.5f, th.faint, U.REG));
        voiceRow = new RowView(this, "可选声音", VoiceBank.pickerName(p.voice));
        voiceRow.setOnClickListener(v -> openVoice());
        media.addView(voiceRow);
        musicRow = new RowView(this, "背景音乐", MusicBank.nameOf(this, p.musicId));
        musicRow.setOnClickListener(v -> openMusic());
        media.addView(musicRow);
        addCard(col, media);

        GlassBox memCard = card("他怎么记事情");
        memRow = new RowView(this, "记忆方式", p.memoryText());
        memRow.setOnClickListener(v -> openMemory());
        memCard.addView(memRow);
        memCard.addView(U.text(this, "只作用于这个对话，不会影响其他对话。", 11.5f, th.faint, U.REG));
        addCard(col, memCard);

        // 文字 play
        GlassBox tpCard = card("文字 play");
        LinearLayout tpRow = U.row(this, 0);
        tpRow.addView(U.text(this, "动作与心情写在括号里", 14f, th.text, U.MED), new LinearLayout.LayoutParams(0, -2, 1f));
        ToggleSwitch tpSwitch = new ToggleSwitch(this, p.textPlay);
        tpSwitch.onChange(() -> p.textPlay = tpSwitch.isChecked());
        tpRow.addView(tpSwitch);
        tpCard.addView(tpRow);
        tpCard.addView(U.text(this, "开启后 Ta 会先写（动作），再接台词；关闭则只说话。", 11.5f, th.faint, U.REG));
        addCard(col, tpCard);

        // 深度思考（放在最底下）
        GlassBox think = card("深度思考");
        LinearLayout thinkRow = U.row(this, 0);
        thinkRow.addView(U.text(this, "让 Ta 先想再说", 14f, th.text, U.MED), new LinearLayout.LayoutParams(0, -2, 1f));
        ToggleSwitch thinkSwitch = new ToggleSwitch(this, p.deepThink);
        thinkSwitch.onChange(() -> p.deepThink = thinkSwitch.isChecked());
        thinkRow.addView(thinkSwitch);
        think.addView(thinkRow);
        think.addView(U.text(this, "开了之后，这个对话的输入框上方会出现一个开关；关着是普通颜色，点开变蓝。"
                + "思考过程会折叠起来，点一下才展开。只对这个对话生效。", 11.5f, th.faint, U.REG));
        addCard(col, think);

        scroll.addView(col);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));

        // top bar
        View topSolid = new View(this);
        if (th.liquid) {
            topSolid.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{Theme.withAlpha(th.bgTop, 0.88f), 0x00000000}));
        } else {
            topSolid.setBackgroundColor(th.night ? 0xFF05070C : 0xFFEDF3FC);
        }
        FrameLayout.LayoutParams tslp = new FrameLayout.LayoutParams(-1, (int) Theme.dp(this, 96f));
        root.addView(topSolid, tslp);

        GlassBox barBox = new GlassBox(this).radius(18f);
        barBox.fill(th.liquid ? (th.night ? 0x990B1424 : 0xB3F5FAFF) : (th.night ? 0xFF05070C : 0xFFEDF3FC));
        barBox.setOrientation(LinearLayout.HORIZONTAL);
        barBox.setGravity(Gravity.CENTER_VERTICAL);
        barBox.setPadding((int) Theme.dp(this, 6f), (int) Theme.dp(this, 6f),
                (int) Theme.dp(this, 6f), (int) Theme.dp(this, 6f));
        IconButton back = new IconButton(this, IconButton.BACK, th);
        back.setOnClickListener(v -> finish());
        barBox.addView(back);
        barBox.addView(U.text(this, "返回", 13f, th.sub, U.REG), new LinearLayout.LayoutParams(0, -2, 1f));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(-1, -2);
        blp.topMargin = (int) Theme.dp(this, 22f);
        blp.setMargins((int) Theme.dp(this, 10f), (int) Theme.dp(this, 22f), (int) Theme.dp(this, 10f), 0);
        root.addView(barBox, blp);

        // footer
        View solid = new View(this);
        if (th.liquid) {
            solid.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x00000000, th.bgBottom, th.bgBottom}));
        } else {
            solid.setBackgroundColor(th.night ? 0xFF05070C : 0xFFEDF3FC);
        }
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(-1,
                (int) Theme.dp(this, th.liquid ? 160f : 92f));
        slp.gravity = Gravity.BOTTOM;
        root.addView(solid, slp);
        FadeView bottomFade = new FadeView(this, new int[]{0x00000000,
                th.liquid ? th.bgBottom : (th.night ? 0xFF05070C : 0xFFEDF3FC)});
        FrameLayout.LayoutParams bflp = new FrameLayout.LayoutParams(-1, (int) Theme.dp(this, 190f));
        bflp.gravity = Gravity.BOTTOM;
        bflp.bottomMargin = (int) Theme.dp(this, 88f);
        root.addView(bottomFade, bflp);

        GlassBox footer = new GlassBox(this).radius(th.liquid ? 28f : 20f);
        int fp = (int) Theme.dp(this, th.liquid ? 6f : 12f);
        footer.setPadding(fp, fp, fp, fp);
        PillButton create = new PillButton(this, editing ? "确定" : "创建对话", true);
        create.setOnClickListener(v -> submit());
        footer.addView(create, new LinearLayout.LayoutParams(-1, (int) Theme.dp(this, 50f)));
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(-1, -2);
        flp.gravity = Gravity.BOTTOM;
        flp.setMargins((int) Theme.dp(this, 10f), 0, (int) Theme.dp(this, 10f), (int) Theme.dp(this, 14f));
        root.addView(footer, flp);

        setContentView(root);
    }

    // ---- helpers -----------------------------------------------------------
    private GlassBox card(String title) {
        GlassBox c = new GlassBox(this).radius(20f);
        c.setPadding((int) Theme.dp(this, 14f), (int) Theme.dp(this, 14f),
                (int) Theme.dp(this, 14f), (int) Theme.dp(this, 16f));
        TextView t = U.text(this, title, 13f, th.sub, U.MED);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.bottomMargin = (int) Theme.dp(this, 6f);
        c.addView(t, tp);
        View line = new View(this);
        line.setBackgroundColor(th.divider);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-1, (int) Theme.dp(this, 0.6f));
        llp.bottomMargin = (int) Theme.dp(this, 8f);
        c.addView(line, llp);
        return c;
    }

    private void addCard(LinearLayout col, View card) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = (int) Theme.dp(this, 12f);
        col.addView(card, lp);
    }

    private TextView label(String s) {
        TextView t = U.text(this, s, 11.5f, th.faint, U.REG);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = (int) Theme.dp(this, 12f);
        lp.bottomMargin = (int) Theme.dp(this, 6f);
        t.setLayoutParams(lp);
        return t;
    }

    private EditText field(String hint, int lines, boolean multi) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(th.faint);
        e.setTextColor(th.text);
        e.setTextSize(14f);
        e.setBackground(null);
        e.setPadding((int) Theme.dp(this, 12f), (int) Theme.dp(this, 10f),
                (int) Theme.dp(this, 12f), (int) Theme.dp(this, 10f));
        e.setLineSpacing(Theme.dp(this, 5f), 1f);
        e.setInputType(InputType.TYPE_CLASS_TEXT | (multi ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
        e.setMinLines(lines);
        e.setGravity(Gravity.TOP | Gravity.START);
        return e;
    }

    private View boxed(View v) {
        GlassBox box = new GlassBox(this).radius(14f);
        box.setPadding((int) Theme.dp(this, 2f), (int) Theme.dp(this, 2f),
                (int) Theme.dp(this, 2f), (int) Theme.dp(this, 2f));
        box.addView(v, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = (int) Theme.dp(this, 4f);
        box.setLayoutParams(lp);
        return box;
    }

    // ---- look --------------------------------------------------------------
    private void openLook() {
        GlassDialog d = new GlassDialog(this, "他的样子", "写你第一眼看到的东西：脸、头发、衣服、站在哪。", true);
        EditText e = field("比如：二十岁上下，短发压在耳后，常年一件洗旧的深灰外套，左手食指有墨迹。", 5, true);
        e.setText(p.look);
        d.addView(boxed(e));
        d.addButton("取消", false, d::dismiss);
        d.addButton("选一张图", false, () -> pickAvatar());
        d.addButton("保存", true, () -> {
            p.look = e.getText().toString().trim();
            lookBox.setLabel(p.look.isEmpty() ? "点击设定 Ta 的容貌、形象" : p.look, !p.look.isEmpty());
            d.dismiss();
        });
        activeDialog = d;
        d.show();
    }

    // ---- memory ------------------------------------------------------------
    private void openMemory() {
        GlassDialog d = new GlassDialog(this, "他怎么记事情", "三种记性，选一种就好。只对这个对话生效。", true);
        String[] names = {"暴力记忆", "日记式记忆", "人类式记忆"};
        String[] desc = {
                "你说的每一个字、每一个标点他都存着，连你打错的字都记得。适合短对话，长了会占很多上下文。",
                "聊到 5000 字，他会把这段日子写成一篇小作文，只留发生了什么和情绪，然后计数归零重新开始。",
                "像人一样：不重要的事会慢慢变淡，最后只记得“好像有过”；但救过你、答应过你这类事，一辈子都不会忘。"
        };
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            GlassBox b = new GlassBox(this).radius(16f);
            b.setPadding((int) Theme.dp(this, 13f), (int) Theme.dp(this, 12f),
                    (int) Theme.dp(this, 13f), (int) Theme.dp(this, 13f));
            LinearLayout hr = U.row(this, 0);
            Chip chip = new Chip(this, names[i]);
            chip.select(p.memoryMode == idx);
            hr.addView(chip);
            hr.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
            TextView mark = U.text(this, p.memoryMode == idx ? "使用中" : "", 11f, th.accent, U.REG);
            hr.addView(mark, new LinearLayout.LayoutParams(-2, -2));
            b.addView(hr);
            TextView dd = U.text(this, desc[i], 12f, th.sub, U.REG);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
            dlp.topMargin = (int) Theme.dp(this, 8f);
            b.addView(dd, dlp);
            b.setOnClickListener(v -> {
                p.memoryMode = idx;
                memRow.setValue(p.memoryText());
                d.dismiss();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = i == 0 ? 0 : (int) Theme.dp(this, 10f);
            b.setLayoutParams(lp);
            d.addView(b);
        }
        activeDialog = d;
        d.show();
    }

    // ---- voice -------------------------------------------------------------
    /** 创建 / 编辑角色时的「可选声音」：原声 + 已保存模板，名字就是模板名；也可进管理页导入调试。 */
    private void openVoice() {
        activeDialog = VoicePicker.show(this, p.voice, new VoicePicker.Listener() {
            @Override public void onPick(VoiceBank.Mix mix) {
                p.voice = mix.copy();
                VoiceBank.markLastUsed(PersonaActivity.this, p.voice);
                if (voiceRow != null) voiceRow.setValue(VoiceBank.pickerName(p.voice));
            }

            @Override public void onManage() {
                openVoiceManager();
            }
        }, null);
    }

    /** 完整音色管理 / 导入 / 调试页；关闭后自动回到「可选声音」列表，新保存的音色马上可选。 */
    private void openVoiceManager() {
        // 1.9.6：调试 / 试听统一读完整示例句（开场白往往只有「哼」一声，听不出音色好坏）。
        String nm = nameField == null || nameField.getText() == null ? "" : nameField.getText().toString().trim();
        if (nm.isEmpty() && p != null && p.name != null) nm = p.name.trim();
        String sample = nm.isEmpty()
                ? "你好呀，这就是我现在说话的声音，你听听看喜不喜欢。"
                : "你好呀，我是" + nm + "。这就是我用现在这个声音说话的样子，你听听看。";
        if (sample.length() > 60) sample = sample.substring(0, 60);
        final String readSample = sample;
        activeDialog = VoiceSheet.open(this, p.voice, readSample, new VoiceSheet.Listener() {
            @Override public void onApply(VoiceBank.Mix mix) {
                p.voice = mix.copy();
                VoiceBank.markLastUsed(PersonaActivity.this, p.voice);
                if (voiceRow != null) voiceRow.setValue(VoiceBank.pickerName(p.voice));
            }

            @Override public void onPreview(VoiceBank.Mix mix, String text) {
                if (preview == null) preview = new VoiceBank.Preview(PersonaActivity.this, null);
                preview.stop();
                String s = text == null || text.trim().isEmpty() ? readSample : text;
                if (s.length() > 60) s = s.substring(0, 60);
                preview.speak(s, mix);
            }
        }, () -> {
            if (preview != null) { preview.release(); preview = null; }
            openVoice();
        });
    }

    // ---- background --------------------------------------------------------
    private void openBackground() {
        GlassDialog d = new GlassDialog(this, "对话背景", "动态背景会静音循环；静态背景铺满整页。选好后这一行会显示缩略。",
                false);
        d.addButton("动态背景", false, () -> pickBg(true, 3004));
        d.addButton("静态背景", false, () -> pickBg(false, 3003));
        d.addButton("关闭", false, d::dismiss);
        activeDialog = d;
        d.show();
    }

    private void pickBg(boolean video, int req) {
        if (activeDialog != null) activeDialog.dismiss();
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, req);
    }

    private void importBg(Uri uri, boolean preferVideo) {
        try {
            java.io.File dir = new java.io.File(getFilesDir(), "bg");
            if (!dir.exists()) dir.mkdirs();
            java.io.File tmp = new java.io.File(dir, "tmp_" + System.currentTimeMillis());
            java.io.InputStream in = getContentResolver().openInputStream(uri);
            java.io.FileOutputStream fos = new java.io.FileOutputStream(tmp);
            byte[] buf = new byte[8192];
            int n;
            while (in != null && (n = in.read(buf)) > 0) fos.write(buf, 0, n);
            if (in != null) in.close();
            fos.close();

            String mime = "";
            try { mime = getContentResolver().getType(uri); } catch (Exception ignored) {}
            boolean video = preferVideo;
            if (mime != null && !mime.isEmpty()) {
                if (mime.startsWith("video/")) video = true;
                else if (mime.startsWith("image/")) video = false;
            } else {
                video = !PreviewRow.canDecode(tmp.getAbsolutePath()) && PreviewRow.canPlayVideo(tmp.getAbsolutePath());
            }
            if (video && !PreviewRow.canPlayVideo(tmp.getAbsolutePath())
                    && PreviewRow.canDecode(tmp.getAbsolutePath())) {
                video = false;
            }
            if (!video && !PreviewRow.canDecode(tmp.getAbsolutePath())
                    && PreviewRow.canPlayVideo(tmp.getAbsolutePath())) {
                video = true;
            }
            if (!video && !PreviewRow.canDecode(tmp.getAbsolutePath())) {
                tmp.delete();
                Tip.show(this, "这个文件读不出画面，换一个试试");
                return;
            }
            if (video && !PreviewRow.canPlayVideo(tmp.getAbsolutePath())) {
                tmp.delete();
                Tip.show(this, "这个视频解码不了，换一个试试");
                return;
            }

            java.io.File out = new java.io.File(dir, "bg_" + System.currentTimeMillis() + (video ? ".vid" : ".img"));
            if (!tmp.renameTo(out)) {
                p.bgPath = tmp.getAbsolutePath();
            } else {
                p.bgPath = out.getAbsolutePath();
            }
            p.bgType = video ? "video" : "image";
            bgRow.setMedia(p.bgPath, p.bgType, video ? "动态背景" : "静态背景");
            Tip.show(this, video ? "动态背景已导入，这一行显示的是视频首帧" : "静态背景已导入");
        } catch (Exception e) {
            Tip.show(this, "没读成这个文件");
        }
    }

    // ---- music -------------------------------------------------------------
    private void openMusic() {
        GlassDialog d = new GlassDialog(this, "背景音乐", "循环播放，音量压得很低，像房间里的空气。", true);
        for (MusicBank.Track t : MusicBank.all(this)) {
            RowView r = new RowView(this, t.name, t.id.equals(p.musicId) ? "使用中" : (t.user ? "我的" : "内置"));
            r.accent(t.id.equals(p.musicId));
            r.setOnClickListener(v -> {
                p.musicId = t.id.equals(p.musicId) ? "" : t.id;
                musicRow.setValue(MusicBank.nameOf(this, p.musicId));
                d.dismiss();
            });
            d.addView(r);
        }
        d.addButton("导入本地音乐", false, this::pickMusic);
        d.addButton("不播放", false, () -> {
            p.musicId = "";
            musicRow.setValue("无");
            d.dismiss();
        });
        activeDialog = d;
        d.show();
    }

    private void pickAvatar() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        startActivityForResult(i, 3002);
    }

    private void pickMusic() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("audio/*");
        startActivityForResult(i, 3001);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 3002 && res == RESULT_OK && data != null && data.getData() != null) {
            try {
                java.io.File dir = new java.io.File(getFilesDir(), "faces");
                if (!dir.exists()) dir.mkdirs();
                java.io.File out = new java.io.File(dir, "face_" + System.currentTimeMillis() + ".img");
                java.io.InputStream in = getContentResolver().openInputStream(data.getData());
                java.io.FileOutputStream fos = new java.io.FileOutputStream(out);
                byte[] buf = new byte[8192];
                int n;
                while (in != null && (n = in.read(buf)) > 0) fos.write(buf, 0, n);
                if (in != null) in.close();
                fos.close();
                p.avatar = out.getAbsolutePath();
                lookBox.setLabel(p.look.isEmpty() ? "形象已设定，点一下可以改" : p.look, true);
                Tip.show(this, "形象已保存");
            } catch (Exception e) {
                Tip.show(this, "没读成这张图");
            }
            return;
        }
        if ((req == 3003 || req == 3004) && res == RESULT_OK && data != null && data.getData() != null) {
            importBg(data.getData(), req == 3004);
            return;
        }
        if (req == 3001 && res == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            GlassDialog d = new GlassDialog(this, "给这首歌起个名字", "下次在列表里就靠这个名字找它。", false);
            EditText e = field("比如：雨夜的钢琴", 1, false);
            d.addView(boxed(e));
            d.addButton("取消", false, d::dismiss);
            d.addButton("保存", true, () -> {
                String nm = e.getText().toString().trim();
                if (nm.isEmpty()) { hint("名字不能空着"); return; }
                try {
                    String id = MusicBank.addUser(this, uri, nm);
                    p.musicId = id;
                    musicRow.setValue(nm);
                    d.dismiss();
                } catch (Exception ex) {
                    hint("导入失败：" + ex.getMessage());
                }
            });
            activeDialog = d;
            d.show();
        }
    }

    private void hint(String s) { Tip.show(this, s); }

    // ---- submit ------------------------------------------------------------
    private void submit() {
        p.name = nameField.getText().toString().trim();
        if (p.name.isEmpty()) { hint("至少给 Ta 一个名字"); return; }
        p.setting = settingField.getText().toString().trim();
        p.greeting = greetField.getText().toString().trim();
        if (editing) {
            store.savePendingPersona(editChatId, p);
            Intent out = new Intent();
            out.putExtra("chatId", editChatId);
            setResult(RESULT_OK, out);
            Tip.show(this, "已保存，重启对话后生效");
            finish();
            return;
        }
        Store.Chat chat = store.create(chatName, p);
        store.savePersona(chat.id, p);
        Intent out = new Intent();
        out.putExtra("chatId", chat.id);
        setResult(RESULT_OK, out);
        finish();
    }
}
