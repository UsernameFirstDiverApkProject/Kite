package com.kitesol.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.VideoView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private Theme th;
    private Store store;
    private final MusicBank.Player player = new MusicBank.Player();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private FrameLayout root;
    private LinearLayout thread;
    private ScrollView scroll;
    private EditText input;
    private IconButton send;
    private LinearLayout thinkWrap;
    private ToggleSwitch thinkSwitch;
    private TextView title, status;

    private Store.Chat chat;
    private Persona persona;
    private List<Store.Msg> msgs = new ArrayList<>();
    private boolean busy;
    private int maxBubble;

    private static final int TAB_SETTINGS = 0, TAB_VOICE = 1, TAB_CHAT = 2;
    private GlassDialog settingsDialog;
    private GlassDialog bgSheetDialog;
    private LinearLayout chatPage;
    private LinearLayout voicePage;
    private VoiceProgressBar progressBar;
    private PillButton voicePreviewBtn;
    private int currentTab = TAB_CHAT;
    private IconButton plus;
    private String pendingImage = "";
    private LinearLayout attachRow;
    private View bgLayer, bgScrim;
    private VideoView bgVideo;
    private VoiceBank.Preview speaker;
    private long lastBackAt;
    private MessageActions speakingActions;
    private RowView settingsMemRow;
    private RowView settingsVoiceRow;
    /** 1.9.6：试听 / 合成看门狗：超过 40 秒没有任何进度就停下并给出可操作提示，不再永远卡在 93%。 */
    private long voiceProgressAt = 0L;
    private final Runnable voiceStallWatch = new Runnable() {
        @Override public void run() {
            if (currentTab != TAB_VOICE || progressBar == null
                    || progressBar.state() != VoiceProgressBar.SYNTH) return;
            if (System.currentTimeMillis() - voiceProgressAt > 40000L) {
                if (speaker != null) speaker.stop();
                progressBar.setError("合成长时间没动静，已停下；点「试听当前声音」重试");
                return;
            }
            ui.postDelayed(this, 4000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        th = Theme.of(this);
        store = new Store(this);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        maxBubble = (int) (getResources().getDisplayMetrics().widthPixels * 0.74f);

        root = new FrameLayout(this);
        root.addView(new FrostView(this), new FrameLayout.LayoutParams(-1, -1));

        LinearLayout page = new LinearLayout(this);
        chatPage = page;
        page.setOrientation(LinearLayout.VERTICAL);
        // 主界面不再放三项导航（它们挪进了右上角三点弹窗的顶部），聊天页顶栏回到原位。
        page.setPadding(0, (int) Theme.dp(this, 30f), 0, 0);

        // top bar
        GlassBox bar = new GlassBox(this).radius(18f);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding((int) Theme.dp(this, 6f), (int) Theme.dp(this, 6f),
                (int) Theme.dp(this, 6f), (int) Theme.dp(this, 6f));
        IconButton back = new IconButton(this, IconButton.BACK, th);
        back.setOnClickListener(v -> openChatList());
        bar.addView(back);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setGravity(Gravity.CENTER_VERTICAL);
        title = U.text(this, "", 16.5f, th.text, U.MED);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        status = U.text(this, "", 10.5f, th.faint, U.REG);
        status.setSingleLine(true);
        status.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titles.addView(title);
        titles.addView(status);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, -2, 1f);
        tLp.leftMargin = (int) Theme.dp(this, 6f);
        bar.addView(titles, tLp);

        IconButton menu = new IconButton(this, IconButton.MENU, th);
        menu.setOnClickListener(v -> openSettings());
        bar.addView(menu);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(-1, -2);
        barLp.setMargins((int) Theme.dp(this, 10f), 0, (int) Theme.dp(this, 10f), 0);
        page.addView(bar, barLp);

        // thread
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        thread = new LinearLayout(this);
        thread.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) Theme.dp(this, 16f);
        thread.setPadding(pad, (int) Theme.dp(this, 14f), pad, (int) Theme.dp(this, 14f));
        scroll.addView(thread);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        // input
        GlassBox inputBox = new GlassBox(this).radius(22f);
        inputBox.setOrientation(LinearLayout.VERTICAL);
        inputBox.setPadding((int) Theme.dp(this, 10f), (int) Theme.dp(this, 8f),
                (int) Theme.dp(this, 10f), (int) Theme.dp(this, 8f));

        thinkWrap = new LinearLayout(this);
        thinkWrap.setOrientation(LinearLayout.HORIZONTAL);
        thinkWrap.setGravity(Gravity.CENTER_VERTICAL);
        thinkWrap.addView(U.text(this, "深度思考", 11f, th.sub, U.MED));
        thinkWrap.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        thinkSwitch = new ToggleSwitch(this, false);
        thinkSwitch.onChange(() -> {
            if (persona != null) {
                persona.thinkOn = thinkSwitch.isChecked();
                store.savePersona(chat.id, persona);
            }
        });
        thinkWrap.addView(thinkSwitch);
        thinkWrap.setPadding(0, 0, 0, (int) Theme.dp(this, 4f));
        thinkWrap.setVisibility(View.GONE);
        inputBox.addView(thinkWrap, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.BOTTOM);

        input = new EditText(this);
        input.setHint("说点什么");
        input.setHintTextColor(th.faint);
        input.setTextColor(th.text);
        input.setTextSize(15f);
        input.setBackground(null);
        input.setMaxLines(4);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setPadding((int) Theme.dp(this, 10f), (int) Theme.dp(this, 10f),
                (int) Theme.dp(this, 6f), (int) Theme.dp(this, 10f));
        inputRow.addView(input, new LinearLayout.LayoutParams(0, -2, 1f));

        plus = new IconButton(this, IconButton.PLUS, th);
        plus.setOnClickListener(v -> pickImage());
        plus.setVisibility(View.GONE);
        inputRow.addView(plus);

        send = new IconButton(this, IconButton.SEND, th);
        send.fill(true);
        send.setOnClickListener(v -> doSend());
        inputRow.addView(send);
        attachRow = new LinearLayout(this);
        attachRow.setOrientation(LinearLayout.HORIZONTAL);
        attachRow.setVisibility(View.GONE);
        attachRow.setPadding(0, 0, 0, (int) Theme.dp(this, 6f));
        inputBox.addView(attachRow, new LinearLayout.LayoutParams(-1, -2));

        inputBox.addView(inputRow, new LinearLayout.LayoutParams(-1, -2));

        page.addView(inputBox, margin(-1, -2, 10, 8, 10, 12));
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));

        // 音色整页（先占位，进入时按当前对话重建内容）
        voicePage = new LinearLayout(this);
        voicePage.setOrientation(LinearLayout.VERTICAL);
        voicePage.setVisibility(View.GONE);
        root.addView(voicePage, new FrameLayout.LayoutParams(-1, -1));

        setContentView(root);
        UpdateChecker.checkOnLaunch(this);

        String cur = store.currentId();
        if (!cur.isEmpty()) loadChat(cur);
        else showEmpty();
    }

    private LinearLayout.LayoutParams margin(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
        lp.setMargins((int) Theme.dp(this, l), (int) Theme.dp(this, t),
                (int) Theme.dp(this, r), (int) Theme.dp(this, b));
        return lp;
    }

    // ---- state -------------------------------------------------------------
    private void showEmpty() {
        chat = null;
        persona = null;
        title.setText("风筝");
        status.setText("");
        thinkWrap.setVisibility(View.GONE);
        thread.removeAllViews();

        GlassBox card = new GlassBox(this).radius(22f);
        card.setPadding((int) Theme.dp(this, 18f), (int) Theme.dp(this, 22f),
                (int) Theme.dp(this, 18f), (int) Theme.dp(this, 20f));
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.addView(U.text(this, "还没有对话", 20f, th.text, U.MED));
        TextView hint = U.text(this, "先捏一个人出来，写清楚他是什么样的人，\n再跟他聊。", 12.5f, th.sub, U.REG);
        hint.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = (int) Theme.dp(this, 8f);
        card.addView(hint, hp);
        PillButton go = new PillButton(this, "新建对话", true);
        go.setOnClickListener(v -> newChatFlow());
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, (int) Theme.dp(this, 50f));
        gp.topMargin = (int) Theme.dp(this, 18f);
        card.addView(go, gp);
        thread.addView(card, margin(-1, -2, 4, 40, 4, 0));
    }

    private void loadChat(String id) {
        Store.Chat c = store.get(id);
        if (c == null) { showEmpty(); return; }
        chat = c;
        persona = c.persona.copy();
        store.setCurrent(id);
        title.setText(c.title);
        thinkWrap.setVisibility(persona.deepThink ? View.VISIBLE : View.GONE);
        thinkSwitch.setChecked(persona.thinkOn, false);
        refreshStatus();
        msgs = store.messages(id);
        thread.removeAllViews();
        TextView aiTag = U.text(this, "内容由 AI 生成，仅供参考", 10.5f, th.faint, U.REG);
        aiTag.setGravity(Gravity.CENTER);
        thread.addView(aiTag, margin(-1, -2, 0, 4, 0, 12));
        if (msgs.isEmpty() && !persona.greeting.isEmpty()) {
            Store.Msg g = new Store.Msg(false, persona.greeting, "");
            msgs.add(g);
            store.saveMessages(id, msgs);
            addRow(g, false);
        } else {
            for (Store.Msg m : msgs) addRow(m, false);
        }
        if (msgs.isEmpty()) {
            TextView t = U.text(this, "先说一句吧。Ta 在等。", 12.5f, th.faint, U.REG);
            t.setGravity(Gravity.CENTER);
            thread.addView(t, margin(-1, -2, 0, 40, 0, 0));
        }
        updateVisionButton();
        applyBackground();
        scrollToBottom();
        player.play(this, persona.musicId);
    }

    private void applyBackground() {
        if (bgLayer != null) { root.removeView(bgLayer); bgLayer = null; }
        if (bgScrim != null) { root.removeView(bgScrim); bgScrim = null; }
        if (bgVideo != null) { bgVideo.stopPlayback(); bgVideo = null; }
        String path = persona == null ? "" : persona.bgPath;
        if (path == null || path.isEmpty() || !new java.io.File(path).exists()) return;

        if ("video".equals(persona.bgType)) {
            bgVideo = new VideoView(this);
            bgVideo.setVideoPath(path);
            bgVideo.setOnPreparedListener(mp -> {
                mp.setLooping(true);
                mp.setVolume(0f, 0f);
                bgVideo.start();
            });
            bgLayer = bgVideo;
        } else {
            android.widget.ImageView iv = new android.widget.ImageView(this);
            iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(PreviewRow.load(this, path, false));
            bgLayer = iv;
        }
        bgLayer.setAlpha(0.92f);
        root.addView(bgLayer, 1, new FrameLayout.LayoutParams(-1, -1));

        bgScrim = new View(this);
        bgScrim.setBackgroundColor(th.night ? 0x7A000000 : 0x40FFFFFF);
        root.addView(bgScrim, 2, new FrameLayout.LayoutParams(-1, -1));
    }

    private void refreshStatus() {
        if (chat == null || persona == null) { status.setText(""); return; }
        String line = persona.memoryText() + " · " + Memory.status(store, chat.id, persona);
        if (store.hasPending(chat.id)) line += " · 人设有改动，重启后生效";
        // 1.9.5：正在用免费线路时在状态栏持续显示线路名（不再只提示一次）
        if (FreePool.enabled(this) || ApiClient.key(this).trim().isEmpty()) {
            java.util.List<FreePool.Provider> rp = FreePool.ready(this);
            if (!rp.isEmpty()) line += " · 免费线路 " + rp.get(0).name;
        }
        status.setText(line);
    }

    // ---- rows --------------------------------------------------------------
    private void addRow(Store.Msg m, boolean animate) {
        if (persona == null) return;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(m.user ? Gravity.END : Gravity.TOP);

        if (!m.user) {
            AvatarBadge av = new AvatarBadge(this, persona.name, persona.avatar);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-2, -2);
            alp.rightMargin = (int) Theme.dp(this, 8f);
            alp.topMargin = (int) Theme.dp(this, 4f);
            row.addView(av, alp);
        }

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams trackLp = new LinearLayout.LayoutParams(maxBubble, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (!m.user) {
            TextView nm = U.text(this, persona.name, 10.5f, th.faint, U.REG);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-2, -2);
            nlp.bottomMargin = (int) Theme.dp(this, 4f);
            col.addView(nm, nlp);
        }
        if (!m.user && !m.think.isEmpty() && persona.deepThink && persona.thinkOn) {
            ThinkView tv = new ThinkView(this, m.think, maxBubble);
            tv.setOnClickListener(v -> {
                tv.toggle();
                tv.requestLayout();
                scrollToBottom();
            });
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
            tlp.bottomMargin = (int) Theme.dp(this, 6f);
            col.addView(tv, tlp);
        }
        if (m.user && m.image != null && !m.image.isEmpty()) {
            android.widget.ImageView iv = new android.widget.ImageView(this);
            iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(PreviewRow.load(this, m.image, false));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    (int) Theme.dp(this, 150f), (int) Theme.dp(this, 150f));
            ilp.bottomMargin = (int) Theme.dp(this, 5f);
            ilp.gravity = Gravity.END;
            col.addView(iv, ilp);
        }
        BubbleView bubble = new BubbleView(this, m.user, maxBubble);
        bubble.setText(m.text);
        col.addView(bubble);
        if (!m.user) attachActions(col, m);

        row.addView(col, m.user ? new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT) : trackLp);
        thread.addView(row, margin(-1, -2, 0, 12, 0, 0));

        if (animate) typeIn(bubble, m.text);
        scrollToBottom();
    }

    // ---- message actions ---------------------------------------------------
    private MessageActions attachActions(LinearLayout col, Store.Msg m) {
        MessageActions acts = new MessageActions(this);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-2, -2);
        alp.topMargin = (int) Theme.dp(this, 6f);
        col.addView(acts, alp);
        acts.onAction(which -> {
            switch (which) {
                case MessageActions.REGENERATE: regenerate(m); break;
                case MessageActions.EDIT: editReply(m); break;
                case MessageActions.SPEAK: toggleSpeak(acts, m); break;
                case MessageActions.COPY: copyText(m); break;
            }
        });
        return acts;
    }

    private void copyText(Store.Msg m) {
        android.content.ClipboardManager cm = (android.content.ClipboardManager)
                getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(android.content.ClipData.newPlainText("风筝", m.text));
        Tip.show(this, "已复制这段文字");
    }

    private void ensureSpeaker() {
        if (speaker != null) return;
        speaker = new VoiceBank.Preview(this, null);
        speaker.setOnProgress(new VoiceBank.OnProgress() {
            @Override public void onSynth(float fraction, String stage) {
                voiceProgressAt = System.currentTimeMillis();
                if (progressBar != null) progressBar.setSynth(fraction, stage);
            }
            @Override public void onPlay() {
                voiceProgressAt = System.currentTimeMillis();
                if (progressBar != null) progressBar.setPlaying();
            }
            @Override public void onPlayPos(long posMs, long durMs) {
                if (progressBar != null) progressBar.setPlayback(posMs, durMs);
            }
            @Override public void onDone() {
                if (progressBar != null) progressBar.setDone();
            }
            @Override public void onFail(String message) {
                if (progressBar != null) progressBar.setError(message);
            }
            @Override public void onNotice(String message) {
                if (progressBar != null) progressBar.setNotice(message);
            }
        });
        speaker.onFinish(() -> runOnUiThread(() -> {
            if (speakingActions != null) speakingActions.setSpeaking(false);
            speakingActions = null;
        }));
    }

    private void autoSpeak(Store.Msg m, MessageActions acts) {
        if (isFinishing() || persona == null) return;
        ensureSpeaker();
        if (speaker.isPlaying()) speaker.stop();
        if (speakingActions != null) speakingActions.setSpeaking(false);
        speakingActions = acts;
        if (acts != null) acts.setSpeaking(true);
        speaker.speak(readable(m.text), persona.voice);
    }

    private void toggleSpeak(MessageActions acts, Store.Msg m) {
        if (speaker != null && speaker.isPlaying() && speakingActions == acts) {
            speaker.stop();
            acts.setSpeaking(false);
            speakingActions = null;
            return;
        }
        if (speaker != null) speaker.stop();
        if (speakingActions != null) speakingActions.setSpeaking(false);
        ensureSpeaker();
        speakingActions = acts;
        acts.setSpeaking(true);
        speaker.speak(readable(m.text), persona.voice);
    }

    /** Drop stage directions and brackets so the reading sounds like speech, not stage script. */
    private static String readable(String text) {
        String t = text.replaceAll("（[^）]*）", "").replaceAll("\\([^)]*\\)", "");
        t = t.replaceAll("[*#>`_]", "").trim();
        if (t.length() > 1200) t = t.substring(0, 1200);
        return t.isEmpty() ? text : t;
    }

    private void editReply(Store.Msg m) {
        final int idx = indexOf(m);
        if (idx < 0) return;
        GlassDialog d = new GlassDialog(this, "修改这条回复", "改完会写回对话，也会同步进 Ta 的记忆。", false);
        EditText e = new EditText(this);
        e.setText(m.text);
        e.setTextColor(th.text);
        e.setTextSize(13f);
        e.setBackground(null);
        e.setMinLines(4);
        e.setPadding((int) Theme.dp(this, 10f), (int) Theme.dp(this, 10f),
                (int) Theme.dp(this, 10f), (int) Theme.dp(this, 10f));
        d.addView(boxed(e));
        d.addButton("取消", false, d::dismiss);
        d.addButton("保存修改", true, () -> {
            String t = e.getText().toString().trim();
            if (t.isEmpty()) { Tip.show(this, "不能改成空的"); return; }
            msgs.set(idx, new Store.Msg(false, t, m.think));
            store.saveMessages(chat.id, msgs);
            Memory.revise(store, chat.id, persona, m.text, t, () -> refreshStatus());
            rerender();
            d.dismiss();
            Tip.show(this, "已修改，记忆已同步");
        });
        d.show();
    }

    private int indexOf(Store.Msg m) {
        for (int i = 0; i < msgs.size(); i++) if (msgs.get(i) == m) return i;
        return -1;
    }

    private void regenerate(Store.Msg m) {
        if (busy) { Tip.show(this, "还在回复，等一下"); return; }
        int idx = indexOf(m);
        if (idx < 0 || idx != msgs.size() - 1) {
            Tip.show(this, "只能重说最后一条回复");
            return;
        }
        int u = idx - 1;
        while (u >= 0 && !msgs.get(u).user) u--;
        if (u < 0) { Tip.show(this, "还没有你的话，先发一句"); return; }
        final String asked = msgs.get(u).text;
        final List<Store.Msg> history = new ArrayList<>(msgs.subList(0, u));
        msgs = new ArrayList<>(msgs.subList(0, idx));
        store.saveMessages(chat.id, msgs);
        rerender();
        busy = true;
        send.setAlpha(0.4f);
        beginRequest(history, asked);
    }

    private void rerender() {
        thread.removeAllViews();
        for (Store.Msg x : msgs) addRow(x, false);
        scrollToBottom();
    }

    private void typeIn(BubbleView bubble, String full) { typeIn(bubble, full, null); }

    private void typeIn(BubbleView bubble, String full, Runnable onDone) {
        ui.postDelayed(new Runnable() {
            int i = 0;
            @Override public void run() {
                if (!isFinishing() && i <= full.length()) {
                    int step = Math.max(2, full.length() / 50);
                    i = Math.min(full.length(), i + step);
                    bubble.setText(full.substring(0, i));
                    scrollToBottom();
                    if (i < full.length()) ui.postDelayed(this, 28);
                    else if (onDone != null) onDone.run();
                }
            }
        }, 120);
    }

    private void scrollToBottom() {
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    // ---- sending -----------------------------------------------------------
    private void doSend() {
        if (busy) { Tip.show(this, "上一条还在回，等一下"); return; }
        if (chat == null || persona == null) { newChatFlow(); return; }
        String text = input.getText().toString().trim();
        final String img = pendingImage;
        if (text.isEmpty() && img.isEmpty()) return;
        if (Safety.blocked(text)) {          // 1.9.5：明显违法的关键词在本地直接拦下
            Tip.show(this, "该内容无法生成");
            return;
        }

        List<Store.Msg> history = store.messages(chat.id);
        Store.Msg mine = new Store.Msg(true, text, "", img);
        msgs.add(mine);
        store.append(chat.id, mine);
        Health.grow(store, chat.id);
        input.setText("");
        clearAttachment();
        addRow(mine, false);

        busy = true;
        send.setAlpha(0.4f);
        beginRequest(history, text, img);
    }

    /** One request: placeholder bubble, call, then either type-in the reply or an inline retry. */
    private void beginRequest(final java.util.List<Store.Msg> history, final String asked) {
        beginRequest(history, asked, "");
    }

    private void beginRequest(final java.util.List<Store.Msg> history, final String asked, final String imagePath) {
        final String memBlock = Memory.block(store, chat.id, persona);
        final boolean deep = persona.deepThink && thinkSwitch.isChecked();
        final Profile profile = Profile.load(this);
        List<Store.Msg> promptHistory = history;
        if (persona.memoryMode != Persona.MEM_BRUTE) {
            int from = store.memory(chat.id).optInt("mark", 0);
            if (from > 0 && from < promptHistory.size()) {
                promptHistory = new ArrayList<>(promptHistory.subList(from, promptHistory.size()));
            }
        }

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        AvatarBadge av = new AvatarBadge(this, persona.name, persona.avatar);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-2, -2);
        alp.rightMargin = (int) Theme.dp(this, 8f);
        alp.topMargin = (int) Theme.dp(this, 4f);
        row.addView(av, alp);
        LinearLayout liveCol = new LinearLayout(this);
        liveCol.setOrientation(LinearLayout.VERTICAL);
        liveCol.addView(U.text(this, persona.name, 10.5f, th.faint, U.REG),
                new LinearLayout.LayoutParams(-2, -2));
        final BubbleView bubble = new BubbleView(this, false, maxBubble);
        bubble.setText("……");
        liveCol.addView(bubble);
        row.addView(liveCol, new LinearLayout.LayoutParams(maxBubble, ViewGroup.LayoutParams.WRAP_CONTENT));
        thread.addView(row, margin(-1, -2, 0, 12, 0, 0));
        scrollToBottom();

        ApiClient.chat(this, persona, profile, memBlock, promptHistory, asked, imagePath, deep, new ApiClient.Cb() {
            @Override public void ok(String content, String reasoning) {
                busy = false;
                send.setAlpha(1f);
                Store.Msg reply = new Store.Msg(false, content, reasoning);
                msgs.add(reply);
                store.append(chat.id, reply);
                if (deep && reasoning != null && !reasoning.trim().isEmpty()) {
                    LinearLayout col = (LinearLayout) bubble.getParent();
                    ThinkView tv = new ThinkView(MainActivity.this, reasoning, maxBubble);
                    tv.setOnClickListener(v -> { tv.toggle(); tv.requestLayout(); scrollToBottom(); });
                    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
                    tlp.bottomMargin = (int) Theme.dp(MainActivity.this, 6f);
                    int idx = col.indexOfChild(bubble);
                    col.addView(tv, idx, tlp);
                }
                final MessageActions acts = attachActions(liveCol, reply);
                typeIn(bubble, content, () -> {
                    if (getSharedPreferences(Store.PREF, MODE_PRIVATE).getBoolean("auto_read", false)) {
                        autoSpeak(reply, acts);
                    }
                });
                Memory.afterTurn(store, chat.id, persona, () -> refreshStatus());
                scrollToBottom();
            }

            @Override public void fail(String message) {
                busy = false;
                send.setAlpha(1f);
                ViewGroup parent = (ViewGroup) row.getParent();
                if (parent != null) parent.removeView(row);
                final TextView err = U.text(MainActivity.this,
                        "没发出去：" + message + "　点这里重发", 12f, th.danger, U.REG);
                err.setPadding(0, (int) Theme.dp(MainActivity.this, 10f), 0, 0);
                err.setOnClickListener(v -> {
                    thread.removeView(err);
                    List<Store.Msg> h = store.messages(chat.id);
                    if (!h.isEmpty()) {
                        Store.Msg last = h.get(h.size() - 1);
                        if (last.user && last.text.equals(asked)) h = h.subList(0, h.size() - 1);
                    }
                    busy = true;
                    send.setAlpha(0.4f);
                    beginRequest(h, asked, imagePath);
                });
                thread.addView(err, margin(-1, -2, 4, 2, 4, 0));
                scrollToBottom();
            }
        });
    }

    // ---- new chat ----------------------------------------------------------
    private void newChatFlow() {
        final GlassDialog d = new GlassDialog(this, "先给这段对话起个名字", "起个好认的，回头在列表里一眼就能找到它。", false);
        final EditText e = new EditText(this);
        e.setHint("比如：和见夏的第一晚");
        e.setHintTextColor(th.faint);
        e.setTextColor(th.text);
        e.setTextSize(15f);
        e.setBackground(null);
        e.setPadding((int) Theme.dp(this, 12f), (int) Theme.dp(this, 12f),
                (int) Theme.dp(this, 12f), (int) Theme.dp(this, 12f));
        GlassBox box = new GlassBox(this).radius(14f);
        box.addView(e, new LinearLayout.LayoutParams(-1, -2));
        d.addView(box);
        TextView note = U.text(this, "这个名字只用来找对话，不是 Ta 的名字。", 11.5f, th.faint, U.REG);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.topMargin = (int) Theme.dp(this, 10f);
        d.addView(note, np);

        d.addButton("取消", false, d::dismiss);
        d.addButton("下一步", true, () -> {
            String name = e.getText().toString().trim();
            if (name.isEmpty()) { Tip.show(this, "还没起名字呢"); return; }
            d.dismiss();
            Intent i = new Intent(this, PersonaActivity.class);
            i.putExtra("chatName", name);
            startActivityForResult(i, 1001);
        });
        d.show();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (RvcImporter.handle(this, req, res, data)) return;
        switch (req) {
            case 3020: onPickImage(res, data); break;
            case 1001: onNewChat(res, data); break;
            case 1002: if (res == RESULT_OK) { refreshStatus(); if (chat != null) loadChat(chat.id); } break;
            case 3013: onPickBackground(res, data, false); break;
            case 3014: onPickBackground(res, data, true); break;
            case 3030: if (res == RESULT_OK && data != null && data.getData() != null) doExport(data.getData()); break;
            case 3031: if (res == RESULT_OK && data != null && data.getData() != null) doImport(data.getData()); break;
            default: break;
        }
    }

    private void onNewChat(int res, Intent data) {
        if (res != RESULT_OK || data == null) return;
        String id = data.getStringExtra("chatId");
        if (id != null) loadChat(id);
    }

    private void onPickImage(int res, Intent data) {
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        try {
            java.io.File dir = new java.io.File(getFilesDir(), "chat_img");
            if (!dir.exists()) dir.mkdirs();
            java.io.File out = new java.io.File(dir, "img_" + System.currentTimeMillis() + ".jpg");
            copyTo(data.getData(), out);
            attachPreview(out.getAbsolutePath());
        } catch (Exception e) {
            Tip.show(this, "没读成这张图");
        }
    }

    private void onPickBackground(int res, Intent data, boolean video) {
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        if (persona == null || chat == null) return;
        try {
            java.io.File dir = new java.io.File(getFilesDir(), "bg");
            if (!dir.exists()) dir.mkdirs();
            java.io.File out = new java.io.File(dir, "bg_" + System.currentTimeMillis()
                    + (video ? ".vid" : ".img"));
            copyTo(data.getData(), out);
            persona.bgPath = out.getAbsolutePath();
            persona.bgType = video ? "video" : "image";
            store.savePersona(chat.id, persona);
            applyBackground();
            Tip.show(this, video ? "动态背景已生效" : "背景图片已生效");
        } catch (Exception e) {
            Tip.show(this, "没读成这个文件");
        }
    }

    private void copyTo(android.net.Uri uri, java.io.File out) throws Exception {
        java.io.InputStream in = getContentResolver().openInputStream(uri);
        java.io.FileOutputStream fos = new java.io.FileOutputStream(out);
        byte[] buf = new byte[8192];
        int n;
        while (in != null && (n = in.read(buf)) > 0) fos.write(buf, 0, n);
        if (in != null) in.close();
        fos.close();
    }


    // ---- chat list ---------------------------------------------------------
    private void openChatList() {
        final GlassDialog d = new GlassDialog(this, "所有对话", "每个对话的人设、声音、记性都是分开的。", true);
        List<Store.Chat> all = store.chats();
        if (all.isEmpty()) {
            d.addView(U.text(this, "还没有对话，点下面新建一个。", 13f, th.sub, U.REG));
        }
        for (final Store.Chat c : all) {
            LinearLayout row = U.row(this, 0);
            row.setPadding(0, (int) Theme.dp(this, 12f), 0, (int) Theme.dp(this, 12f));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.addView(U.text(this, c.title, 15f, th.text, U.MED));
            col.addView(U.text(this, c.persona.name + " · " + c.persona.memoryText(), 11f, th.faint, U.REG));
            row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
            Chip edit = new Chip(this, "修改");
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-2, -2);
            elp.rightMargin = (int) Theme.dp(this, 8f);
            edit.setOnClickListener(v -> { d.dismiss(); openEditPersona(c); });
            row.addView(edit, elp);
            Chip del = new Chip(this, "删除");
            del.setOnClickListener(v -> confirmDelete(c, d));
            row.addView(del);
            row.setOnClickListener(v -> {
                d.dismiss();
                loadChat(c.id);
            });
            d.addView(row);
            View line = new View(this);
            line.setBackgroundColor(th.divider);
            d.addView(line, new LinearLayout.LayoutParams(-1, (int) Theme.dp(this, 0.6f)));
        }
        d.addButton("新建对话", false, () -> {
            d.dismiss();
            newChatFlow();
        });
        d.addButton("导出对话", false, () -> askExport(d));
        d.addButton("导入对话", false, () -> askImport(d));
        d.show();
    }

    private void openEditPersona(Store.Chat c) {
        Intent i = new Intent(this, PersonaActivity.class);
        i.putExtra("editChatId", c.id);
        startActivityForResult(i, 1002);
    }

    private void askExport(GlassDialog list) {
        if (chat == null) {
            Tip.show(this, "先打开一个对话再导出");
            return;
        }
        list.dismiss();
        android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(android.content.Intent.CATEGORY_OPENABLE);
        i.setType("application/zip");
        i.putExtra(android.content.Intent.EXTRA_TITLE, "风筝_" + safeName(chat.title) + ".zip");
        try {
            startActivityForResult(i, 3030);
        } catch (Exception e) {
            Tip.show(this, "这台手机没有可用的文件选择器");
        }
    }

    private void askImport(GlassDialog list) {
        list.dismiss();
        android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(android.content.Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(android.content.Intent.EXTRA_MIME_TYPES,
                new String[]{"application/zip", "application/x-zip-compressed", "application/octet-stream"});
        try {
            startActivityForResult(i, 3031);
        } catch (Exception e) {
            Tip.show(this, "这台手机没有可用的文件选择器");
        }
    }

    private static String safeName(String s) {
        String t = s == null ? "" : s.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        return t.isEmpty() ? "chat" : t;
    }

    private void doExport(final android.net.Uri uri) {
        final Store.Chat target = chat;
        if (target == null) return;
        final List<Store.Msg> data = store.messages(target.id);
        final org.json.JSONObject mem = store.memory(target.id);
        final String model = getSharedPreferences(Store.PREF, MODE_PRIVATE).getString("model", "");
        final String url = getSharedPreferences(Store.PREF, MODE_PRIVATE).getString("apiUrl", "");
        new Thread(() -> {
            try {
                java.io.OutputStream os = getContentResolver().openOutputStream(uri);
                if (os == null) throw new Exception("无法写入");
                int n = Archive.exportTo(os, target, data, mem, model, url, "1.7.0");
                os.flush();
                os.close();
                runOnUiThread(() -> Tip.show(this, "已导出，含 " + n + " 个图片/背景文件"));
            } catch (Exception e) {
                runOnUiThread(() -> Tip.show(this, "导出失败：" + e.getMessage()));
            }
        }).start();
    }

    private void doImport(final android.net.Uri uri) {
        // 1.9.5：先只读解析包基本信息，弹确认框给用户看（对话包可以被伪造）
        new Thread(() -> {
            try {
                java.io.InputStream in = getContentResolver().openInputStream(uri);
                if (in == null) throw new Exception("无法读取");
                final org.json.JSONObject pv;
                try { pv = Archive.preview(in); } finally { try { in.close(); } catch (Exception ignored) {} }
                runOnUiThread(() -> confirmImport(uri, pv));
            } catch (Exception e) {
                runOnUiThread(() -> Tip.show(this, "导入失败：" + e.getMessage()));
            }
        }).start();
    }

    private void confirmImport(final android.net.Uri uri, final org.json.JSONObject pv) {
        final GlassDialog d = new GlassDialog(this, "导入这个对话包？", "对话包可能被人为伪造，请确认来源可信。", false);
        String body = "标题：" + pv.optString("title", "")
                + "\n角色：" + (pv.optString("name", "").isEmpty() ? "（未命名）" : pv.optString("name", ""))
                + "\n消息：" + pv.optInt("count", 0) + " 条"
                + (pv.optBoolean("hasMemory") ? " · 含记忆摘要" : "")
                + (pv.optBoolean("hasAvatar") ? " · 含头像" : "")
                + (pv.optBoolean("hasBg") ? " · 含背景" : "");
        d.addView(U.text(this, body, 13f, th.text, U.REG));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = (int) Theme.dp(this, 8f);
        d.addView(U.text(this, "只有你自己导出的、或信任的人发来的对话包才应该导入。"
                + "陌生人的包可能包含虚假的人设、记忆或聊天记录。", 12f, th.faint, U.REG), lp);
        d.addButton("取消", false, d::dismiss);
        d.addButton("导入", true, () -> {
            d.dismiss();
            importNow(uri);
        });
        d.show();
    }

    private void importNow(final android.net.Uri uri) {
        new Thread(() -> {
            try {
                java.io.InputStream in = getContentResolver().openInputStream(uri);
                if (in == null) throw new Exception("无法读取");
                String id = Archive.importFrom(this, store, in, "1.7.0");
                in.close();
                runOnUiThread(() -> {
                    loadChat(id);
                    Tip.show(this, "已导入并切换过去");
                });
            } catch (Exception e) {
                runOnUiThread(() -> Tip.show(this, "导入失败：" + e.getMessage()));
            }
        }).start();
    }

    private void confirmDelete(final Store.Chat c, final GlassDialog parent) {
        final GlassDialog d = new GlassDialog(this, "删掉「" + c.title + "」？", "聊天记录和记忆会一起删掉，找不回来。", false);
        d.addButton("留着", false, d::dismiss);
        d.addButton("删掉", true, () -> {
            store.delete(c.id);
            if (chat != null && chat.id.equals(c.id)) showEmpty();
            d.dismiss();
            parent.dismiss();
            openChatList();
        });
        d.show();
    }

    // ---- settings ----------------------------------------------------------
    private void confirmRestart(final GlassDialog parent) {
        if (chat == null || persona == null) return;
        if (parent != null) parent.dismiss();
        final GlassDialog d = new GlassDialog(this, "重启「" + chat.title + "」？",
                "重启会清空这个对话的全部上下文和记忆，无法恢复。"
                        + "如果刚改过人设，改动会在重启后生效；没改过的话，就是单纯忘掉所有事。", false);
        d.addButton("取消", false, d::dismiss);
        d.addButton("重启", true, () -> {
            Persona draft = store.pendingPersona(chat.id);
            boolean applied = draft != null;
            if (draft != null) {
                store.savePersona(chat.id, draft);
                store.clearPending(chat.id);
            }
            store.saveMessages(chat.id, new ArrayList<>());
            store.saveMemory(chat.id, new org.json.JSONObject());
            store.resetTurns(chat.id);
            Health.reset(store, chat.id);
            d.dismiss();
            loadChat(chat.id);
            Tip.show(this, applied ? "人设已更新，对话已从零开始" : "已清空，Ta 会忘掉之前所有事");
        });
        d.show();
    }

    // ---- free pool ---------------------------------------------------------
    private void openFreePanel(GlassDialog parent) {
        if (parent != null) parent.hide();
        final GlassDialog d = new GlassDialog(this, "免费方案", "配了 Key 的线路优先，零认证线路兜底。线路由第三方提供，内容会发给它们。", true);

        LinearLayout sw = U.row(this, 0);
        sw.setPadding(0, (int) Theme.dp(this, 6f), 0, (int) Theme.dp(this, 6f));
        sw.addView(U.text(this, "启用免费线路", 14.5f, th.text, U.MED), new LinearLayout.LayoutParams(0, -2, 1f));
        final ToggleSwitch t = new ToggleSwitch(this, FreePool.enabled(this));
        t.onChange(() -> {
            Profile profNow = Profile.load(this);
            if (t.isChecked() && profNow != null && profNow.childMode()) {   // 1.9.5：儿童模式禁用第三方免费线路
                t.setChecked(false, false);
                Tip.show(this, "儿童模式下不能开启免费线路，请使用自己的接口");
                return;
            }
            if (t.isChecked()
                    && !getSharedPreferences(Store.PREF, MODE_PRIVATE).getBoolean("free_notice_ok", false)) {
                t.setChecked(false, false);
                confirmFreeNotice(() -> {
                    getSharedPreferences(Store.PREF, MODE_PRIVATE).edit()
                            .putBoolean("free_notice_ok", true).apply();
                    t.setChecked(true, false);
                    FreePool.setEnabled(this, true);
                    updateVisionButton();
                    refreshStatus();
                    Tip.show(this, "已切到免费线路");
                });
                return;
            }
            FreePool.setEnabled(this, t.isChecked());
            updateVisionButton();
            refreshStatus();
            Tip.show(this, t.isChecked() ? "已切到免费线路" : "已回到自己的接口");
        });
        sw.addView(t);
        d.addView(sw);

        d.addView(U.text(this, "开启后优先走下面这些线路；某条超时或失败会自动换下一条，不会打断你。"
                + "全部不可用时，如果你填过 Key，会静默回落到自己的接口。", 11.5f, th.faint, U.REG));

        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        d.addView(list);

        renderProviders(list, d);

        d.addButton("重新检测", false, () -> {
            list.removeAllViews();
            renderProviders(list, d);
        });
        d.addButton("关闭", true, d::dismiss);
        d.onDismiss(() -> { if (parent != null && parent.isShowing()) parent.reveal(); });
        d.show();
    }

    private void confirmZeroAuth(final FreePool.Provider p) {
        String host = p.url;
        try { host = new java.net.URL(p.url).getHost(); } catch (Exception ignored) {}
        final GlassDialog d = new GlassDialog(this, "零认证线路：" + host,
                "这条线路不需要 Key，对话内容会直接发往该域名。", true);
        d.addView(U.text(this, "「" + p.name + "」不验证任何身份，请求将发送到 " + p.url
                + "。该服务由不明第三方运行，可用性与隐私政策不受本应用控制，"
                + "请勿通过它发送敏感内容。", 12.5f, th.sub, U.REG));
        d.addButton("取消", false, d::dismiss);
        d.addButton("同意并启用", true, () -> {
            d.dismiss();
            FreePool.setEnabled(this, true);
            refreshStatus();
            Tip.show(this, "已启用免费线路");
        });
        d.show();
    }

    private void confirmFreeNotice(final Runnable onAgree) {
        final GlassDialog d = new GlassDialog(this, "启用免费线路前请确认",
                "这一页只出现一次，请读完再决定。", true);
        String body = "免费线路由第三方机构提供，不属于本应用，也不受本应用控制。开启后，你的对话内容"
                + "（含人设设定、历史消息、你发送的图片描述）将通过互联网传输至该第三方服务器进行处理与存储，"
                + "其隐私政策、数据留存期限与用途由该第三方决定。\n\n"
                + "本应用不做中转、不记录这些请求，但无法保证第三方不记录、不分析、不用于模型训练，"
                + "也无法保证线路持续可用或回复准确。\n\n"
                + "列表里标「免 Key」的线路为匿名线路，切换前会再次显示它的域名。\n\n"
                + "请勿通过免费线路发送身份证件、住址、联系方式、账户密码、财务与医疗信息等敏感内容。"
                + "因使用免费线路导致的隐私泄露、内容错误、服务中断、账号或财产损失及其他任何后果，"
                + "由你自行承担，本应用开发者不承担任何责任。\n\n"
                + "点击「同意并开启」即表示你已阅读、理解并接受上述全部风险。";
        d.addView(U.text(this, body, 12.5f, th.sub, U.REG));
        d.addButton("取消", false, d::dismiss);
        d.addButton("同意并开启", true, () -> {
            d.dismiss();
            onAgree.run();
        });
        d.show();
    }

    private void renderProviders(final LinearLayout list, final GlassDialog d) {
        list.removeAllViews();
        for (final FreePool.Provider p : FreePool.ranked(this)) {
            boolean hasKey = !FreePool.keyOf(this, p.id).isEmpty();
            String tail = p.note + " · " + p.limit();
            final MenuRow row = new MenuRow(this, p.name, tail);
            if (p.requiresKey && !hasKey) {
                row.badge("需配置").accent(false);
            } else {
                row.badge(p.requiresKey ? "已配置" : "免 Key").accent(true);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = (int) Theme.dp(this, 2f);
            list.addView(row, lp);
            row.setOnClickListener(v -> {
                if (p.requiresKey && FreePool.keyOf(this, p.id).isEmpty()) {
                    editProviderKey(p, list, d);
                    return;
                }
                Profile profNow = Profile.load(this);
                if (profNow != null && profNow.childMode()) {
                    Tip.show(this, "儿童模式下不能开启免费线路");
                    return;
                }
                if (!p.requiresKey) {
                    confirmZeroAuth(p);
                    return;
                }
                FreePool.setEnabled(this, true);
                refreshStatus();
                Tip.show(this, "已启用，优先走 " + p.name);
            });
            if (p.requiresKey && !hasKey) continue;
            FreePool.ping(p, (ok, ms) -> runOnUiThread(() -> {
                int rate = FreePool.successRate(this, p.id);
                String r = rate >= 0 ? " · 成功率 " + rate + "%" : "";
                row.setDesc((ok ? "可用 " + (ms / 1000f) + " 秒" : "这会儿不可用") + r
                        + " · " + p.limit());
                row.badge(ok ? "在线" : "离线").accent(ok);
            }));
        }
    }

    private void editProviderKey(final FreePool.Provider p, final LinearLayout list, final GlassDialog panel) {
        final GlassDialog d = new GlassDialog(this, p.name, "填这家自己的 Key，只存在本机。", false);
        final EditText f = inlineField("API Key", FreePool.keyOf(this, p.id));
        f.setSingleLine(true);
        d.addView(boxed(f));
        d.addView(U.text(this, "限速 " + p.limit() + "；免费额度由对方随时调整。",
                11.5f, th.faint, U.REG));
        d.addButton("清除", false, () -> {
            FreePool.setKey(this, p.id, "");
            d.dismiss();
            renderProviders(list, panel);
            Tip.show(this, "已清除");
        });
        d.addButton("保存", true, () -> {
            FreePool.setKey(this, p.id, f.getText().toString());
            d.dismiss();
            renderProviders(list, panel);
            Tip.show(this, "已保存，点一下就能用");
        });
        d.show();
    }


    // ---- image -------------------------------------------------------------
    private void pickImage() {
        android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(android.content.Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        try {
            startActivityForResult(i, 3020);
        } catch (Exception e) {
            Tip.show(this, "这台手机没有能挑图片的界面");
        }
    }

    private void clearAttachment() {
        pendingImage = "";
        if (attachRow != null) {
            attachRow.removeAllViews();
            attachRow.setVisibility(View.GONE);
        }
    }

    private void updateVisionButton() {
        if (plus == null) return;
        plus.setVisibility(ApiClient.visionAvailable(this) ? View.VISIBLE : View.GONE);
    }

    private void attachPreview(String path) {
        pendingImage = path;
        attachRow.removeAllViews();
        android.widget.ImageView iv = new android.widget.ImageView(this);
        iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        iv.setImageBitmap(PreviewRow.load(this, path, false));
        attachRow.addView(iv, new LinearLayout.LayoutParams((int) Theme.dp(this, 44f), (int) Theme.dp(this, 44f)));
        TextView x = U.text(this, " 移除图片  ", 11.5f, th.danger, U.MED);
        x.setOnClickListener(v -> clearAttachment());
        attachRow.addView(x);
        attachRow.setVisibility(View.VISIBLE);
    }

    private void openSettings() {
        settingsMemRow = null;
        settingsVoiceRow = null;
        // 三项导航放进三点弹窗标题栏：设置排第一，原来的「设置」两个大字标题去掉。
        FloatingTabBar tabs = new FloatingTabBar(this, true);
        tabs.select(TAB_SETTINGS, false, false);
        final GlassDialog d = new GlassDialog(this, null, null, true, tabs);
        settingsDialog = d;
        tabs.setListener(idx -> {
            if (idx == TAB_SETTINGS) return;
            d.dismiss();
            showTab(idx);
        });
        d.onDismiss(() -> {
            settingsMemRow = null;
            settingsVoiceRow = null;
            if (settingsDialog == d) settingsDialog = null;
        });

        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-1, -2);
        subLp.bottomMargin = (int) Theme.dp(this, 10f);
        d.addView(U.text(this, "接口地址和模型名默认不动也能用，填上 Key 就行。",
                12.5f, th.sub, U.REG), subLp);

        d.addView(U.text(this, "接口", 12.5f, th.sub, U.MED));
        final EditText url = inlineField("接口地址", ApiClient.url(this));
        final EditText model = inlineField("模型名", ApiClient.model(this));
        final EditText key = inlineField("API Key", ApiClient.key(this));
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        d.addView(boxed(url));
        d.addView(boxed(model));
        d.addView(boxed(key));
        // 1.9.5：密钥库降级 / 解密失败不再静默
        String kvNote = KeyVault.note(this);
        if (kvNote.startsWith("decrypt")) {
            LinearLayout.LayoutParams knlp = new LinearLayout.LayoutParams(-1, -2);
            knlp.topMargin = (int) Theme.dp(this, 4f);
            d.addView(U.text(this, "已保存的密钥解不开了（可能换过机或系统密钥库被重置），请在下面重新填写 API Key。",
                    11f, th.danger, U.REG), knlp);
        } else if ("fallback".equals(kvNote)) {
            LinearLayout.LayoutParams knlp = new LinearLayout.LayoutParams(-1, -2);
            knlp.topMargin = (int) Theme.dp(this, 4f);
            d.addView(U.text(this, "本机硬件密钥库不可用，密钥只能以较低保护级别保存。",
                    11f, th.danger, U.REG), knlp);
        }

        d.addView(new View(this), new LinearLayout.LayoutParams(1, (int) Theme.dp(this, 14f)));

        d.addView(U.text(this, "这个对话", 12.5f, th.sub, U.MED));
        if (persona != null) {
            Persona draft0 = store.pendingPersona(chat.id);
            RowView mem = new RowView(this, "记忆方式",
                    (draft0 == null ? persona : draft0).memoryText() + (draft0 == null ? "" : "（待重启）"));
            settingsMemRow = mem;
            mem.setOnClickListener(v -> openMemorySheet(d));
            d.addView(mem);

            RowView voice = new RowView(this, "声音", VoiceBank.pickerName(persona.voice));
            settingsVoiceRow = voice;
            voice.setOnClickListener(v -> openVoicePicker());
            d.addView(voice);

            RowView music = new RowView(this, "背景音乐", MusicBank.nameOf(this, persona.musicId));
            music.setOnClickListener(v -> openMusicSheet(d));
            d.addView(music);

            Profile pr = Profile.load(this);
            RowView birth = new RowView(this, "出生日期", pr == null ? "未设置" : pr.display());
            birth.setOnClickListener(v -> {
                d.dismiss();
                startActivity(new android.content.Intent(this, AgeGateActivity.class).putExtra("edit", true));
            });
            d.addView(birth);

            RowView bg = new RowView(this, "对话背景",
                    (persona.bgPath == null || persona.bgPath.isEmpty()) ? "未设置"
                            : ("video".equals(persona.bgType) ? "动态视频" : "图片"));
            bg.setOnClickListener(v -> openBgSheet(d));
            bg.setOnLongClickListener(v -> {
                persona.bgPath = "";
                persona.bgType = "";
                store.savePersona(chat.id, persona);
                applyBackground();
                Tip.show(this, "已清除背景");
                return true;
            });
            d.addView(bg);

            LinearLayout tpRow = U.row(this, 0);
            tpRow.setPadding(0, (int) Theme.dp(this, 8f), 0, (int) Theme.dp(this, 8f));
            tpRow.addView(U.text(this, "文字 play", 14.5f, th.text, U.MED), new LinearLayout.LayoutParams(0, -2, 1f));
            Persona draftTp = store.pendingPersona(chat.id);
            final ToggleSwitch tp = new ToggleSwitch(this,
                    draftTp == null ? persona.textPlay : draftTp.textPlay);
            tp.onChange(() -> {
                Persona draft = store.pendingPersona(chat.id);
                if (draft == null) draft = persona.copy();
                draft.textPlay = tp.isChecked();
                store.savePendingPersona(chat.id, draft);
                refreshStatus();
                Tip.show(this, "文字 play 已记下，重启对话后生效");
            });
            tpRow.addView(tp);
            d.addView(tpRow);

            LinearLayout thinkRow = U.row(this, 0);
            thinkRow.setPadding(0, (int) Theme.dp(this, 8f), 0, (int) Theme.dp(this, 8f));
            thinkRow.addView(U.text(this, "深度思考开关", 14.5f, th.text, U.MED), new LinearLayout.LayoutParams(0, -2, 1f));
            final ToggleSwitch tk = new ToggleSwitch(this, persona.deepThink);
            tk.onChange(() -> {
                persona.deepThink = tk.isChecked();
                thinkWrap.setVisibility(persona.deepThink ? View.VISIBLE : View.GONE);
                if (!persona.deepThink) {
                    persona.thinkOn = false;
                    thinkSwitch.setChecked(false, false);
                }
                store.savePersona(chat.id, persona);
            });
            thinkRow.addView(tk);
            d.addView(thinkRow);
            d.addView(U.text(this, "这两项都只作用于当前对话。", 11f, th.faint, U.REG));
        } else {
            d.addView(U.text(this, "还没有对话，先新建一个。", 12f, th.faint, U.REG));
        }

        d.addView(new View(this), new LinearLayout.LayoutParams(1, (int) Theme.dp(this, 14f)));

        final boolean canThink = !FreePool.enabled(this) && !key.getText().toString().trim().isEmpty();
        LinearLayout thinkRow = U.row(this, 0);
        thinkRow.setPadding(0, (int) Theme.dp(this, 10f), 0, 0);
        thinkRow.addView(U.text(this, "Thinking 模式（思考用英文）", 14.5f, th.text, U.MED),
                new LinearLayout.LayoutParams(0, -2, 1f));
        final ToggleSwitch tk = new ToggleSwitch(this,
                getSharedPreferences(Store.PREF, MODE_PRIVATE).getBoolean("talking_mode", false));
        tk.setEnabled(canThink);
        tk.onChange(() -> getSharedPreferences(Store.PREF, MODE_PRIVATE).edit()
                .putBoolean("talking_mode", tk.isChecked()).apply());
        thinkRow.addView(tk);
        d.addView(thinkRow);
        LinearLayout.LayoutParams tklp = new LinearLayout.LayoutParams(-1, -2);
        tklp.topMargin = (int) Theme.dp(this, 4f);
        String thinkHint = canThink
                ? "只在深度思考打开时生效：思考过程用英文，最后回复仍是中文。"
                : (FreePool.enabled(this) ? "免费线路不支持思考语言控制" : "未填 API Key，无法控制思考语言");
        d.addView(U.text(this, thinkHint, 10.5f, th.faint, U.REG), tklp);

        d.addView(new View(this), new LinearLayout.LayoutParams(1, (int) Theme.dp(this, 14f)));
        d.addView(U.text(this, "关于", 12.5f, th.sub, U.MED));
        d.addView(U.text(this, "风筝 1.9.6 · 对话内容由第三方模型生成，会发送到上面填的接口。"
                + "生日与聊天记录只存在本机。", 11.5f, th.faint, U.REG));
        LinearLayout.LayoutParams lastLp = new LinearLayout.LayoutParams(-1, -2);
        lastLp.topMargin = (int) Theme.dp(this, 4f);
        d.addView(U.text(this, "1.9.4 是最后一个导出的对话包可被旧版本导入的版本；本版 1.9.6 仍完整保留旧对话包导入："
                + "1.9.4 及更早版本导出的对话包都能在这里导入。1.9.4 与本版同包名同签名，可直接覆盖升级，不会丢数据。",
                11.5f, th.sub, U.REG), lastLp);
        if (UpdateChecker.cachedApkSize(this) > 0) {
            RowView cleanRow = new RowView(this, "清理更新缓存",
                    "已下载的更新包 " + (UpdateChecker.cachedApkSize(this) / 1024 / 1024) + " MB，安装完可删");
            cleanRow.setOnClickListener(v -> {
                boolean ok = UpdateChecker.clearCachedApk(this);
                Tip.show(this, ok ? "已清理更新缓存" : "清理失败，请稍后再试");
            });
            d.addView(cleanRow);
        }

        LinearLayout autoWrap = new LinearLayout(this);
        autoWrap.setOrientation(LinearLayout.VERTICAL);
        autoWrap.setPadding((int) Theme.dp(this, 14f), (int) Theme.dp(this, 4f),
                (int) Theme.dp(this, 14f), (int) Theme.dp(this, 6f));
        View line = new View(this);
        line.setBackgroundColor(th.divider);
        autoWrap.addView(line, new LinearLayout.LayoutParams(-1, (int) Theme.dp(this, 0.8f)));
        LinearLayout autoRow = U.row(this, 0);
        autoRow.setPadding(0, (int) Theme.dp(this, 10f), 0, 0);
        autoRow.addView(U.text(this, "每条消息 AI 自动朗读", 14.5f, th.text, U.MED),
                new LinearLayout.LayoutParams(0, -2, 1f));
        final ToggleSwitch au = new ToggleSwitch(this,
                getSharedPreferences(Store.PREF, MODE_PRIVATE).getBoolean("auto_read", false));
        au.onChange(() -> {
            getSharedPreferences(Store.PREF, MODE_PRIVATE).edit()
                    .putBoolean("auto_read", au.isChecked()).apply();
            Tip.show(this, au.isChecked() ? "以后每条回复都会自动读出来" : "已关闭自动朗读");
        });
        autoRow.addView(au);
        autoWrap.addView(autoRow);
        LinearLayout.LayoutParams hlp2 = new LinearLayout.LayoutParams(-1, -2);
        hlp2.topMargin = (int) Theme.dp(this, 4f);
        autoWrap.addView(U.text(this, "对所有对话生效；每条回复下方的喇叭仍可手动开关。",
                10.5f, th.faint, U.REG), hlp2);
        d.addView(autoWrap);

        d.addView(new View(this), new LinearLayout.LayoutParams(1, (int) Theme.dp(this, 14f)));
        d.addView(U.text(this, "记忆与重启", 12.5f, th.sub, U.MED));
        if (persona != null) {
            RowView restart = new RowView(this, "重启对话", store.hasPending(chat.id) ? "有改动待生效" : "清空记忆，从零开始");
            restart.setOnClickListener(v -> confirmRestart(d));
            d.addView(restart);

            RowView diag = new RowView(this, "寿命诊断", "检查记忆字符完整度");
            diag.setOnClickListener(v -> {
                d.dismiss();
                HealthUi.diagnosis(this, store, chat, persona, true);
            });
            d.addView(diag);

            RowView hist = new RowView(this, "历史记录查看", "每次诊断的结果都存在这里");
            hist.setOnClickListener(v -> {
                d.dismiss();
                HealthUi.history(this, store, chat);
            });
            d.addView(hist);
        } else {
            d.addView(U.text(this, "先新建一个对话，才能重启或诊断。", 11.5f, th.faint, U.REG));
        }

        d.addView(new View(this), new LinearLayout.LayoutParams(1, (int) Theme.dp(this, 14f)));
        RowView themeRow = new RowView(this, "主题风格", Theme.styleSummary(this));
        themeRow.setOnClickListener(v -> openThemeSheet(d));
        d.addView(themeRow);
        LinearLayout.LayoutParams thlp = new LinearLayout.LayoutParams(-1, -2);
        thlp.topMargin = (int) Theme.dp(this, 4f);
        d.addView(U.text(this, "液态玻璃、白昼模式、黑夜模式和昼夜循环都在这里面。", 11f, th.faint, U.REG), thlp);

        d.addButton("免费方案", false, () -> openFreePanel(d));
        d.addButton("取消", false, d::dismiss);
        d.addButton("保存", true, () -> {
            String u = url.getText().toString().trim();
            String m = model.getText().toString().trim();
            String k = key.getText().toString().trim();
            if (u.isEmpty()) u = ApiClient.DEFAULT_URL;
            if (m.isEmpty()) m = ApiClient.DEFAULT_MODEL;
            getSharedPreferences(Store.PREF, MODE_PRIVATE).edit()
                    .putString("apiUrl", u).putString("model", m).apply();
            KeyVault.set(this, "apiKey", k);
            if (persona != null) store.savePersona(chat.id, persona);
            updateVisionButton();
            refreshStatus();
            Tip.show(this, "已保存");
            d.dismiss();
        });
        d.show();
    }

    private EditText inlineField(String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(th.faint);
        e.setTextColor(th.text);
        e.setTextSize(13f);
        e.setBackground(null);
        e.setSingleLine(true);
        e.setText(value);
        e.setPadding((int) Theme.dp(this, 12f), (int) Theme.dp(this, 9f),
                (int) Theme.dp(this, 12f), (int) Theme.dp(this, 9f));
        return e;
    }

    private View boxed(View v) {
        GlassBox box = new GlassBox(this).radius(14f);
        box.addView(v, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = (int) Theme.dp(this, 8f);
        box.setLayoutParams(lp);
        return box;
    }

    private void openThemeSheet(final GlassDialog parent) {
        if (parent != null) parent.hide();
        final String origMode = Theme.mode(this);
        final boolean origLiquid = Theme.liquidEnabled(this);
        final GlassDialog d = new GlassDialog(this, "主题风格",
                "默认保持现在的经典毛玻璃。选好后点「完成」，整个界面立刻换过去。", true);
        final boolean[] applied = {false};

        d.addView(U.text(this, "外观材质", 12.5f, th.sub, U.MED));
        LinearLayout liqRow = U.row(this, 0);
        liqRow.setPadding(0, (int) Theme.dp(this, 10f), 0, (int) Theme.dp(this, 8f));
        liqRow.addView(U.text(this, "启用液态玻璃风格", 14.5f, th.text, U.MED),
                new LinearLayout.LayoutParams(0, -2, 1f));
        final ToggleSwitch liq = new ToggleSwitch(this, origLiquid);
        liqRow.addView(liq);
        d.addView(liqRow);
        d.addView(U.text(this, "给卡片、按钮、气泡、输入框和弹窗加上通透的玻璃高光、折射亮边和悬浮光晕。"
                + "默认关闭，进来还是现在的旧毛玻璃风格。", 11f, th.faint, U.REG));

        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(1, (int) Theme.dp(this, 16f));
        d.addView(new View(this), gap);
        d.addView(U.text(this, "明暗模式", 12.5f, th.sub, U.MED));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(-1, -2);
        glp.topMargin = (int) Theme.dp(this, 6f);
        d.addView(U.text(this, "三个模式只能开一个：手动开了白昼或黑夜后就不再按时间自动切换；"
                + "再点「开启昼夜循环」才会恢复自动切换。", 11f, th.faint, U.REG), glp);

        final String[] labels = {"主动开启白昼模式", "主动开启黑夜模式", "开启昼夜循环"};
        final String[] descs = {"固定白昼，不再自动切到黑夜。", "固定黑夜，不再自动切到白昼。",
                "按时间自动昼夜切换；开启后上面两个自动关闭。"};
        final String[] modes = {Theme.MODE_DAY, Theme.MODE_NIGHT, Theme.MODE_AUTO};
        final ToggleSwitch[] sw = new ToggleSwitch[3];
        final String[] sel = {origMode};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            LinearLayout row = U.row(this, 0);
            row.setPadding(0, (int) Theme.dp(this, 10f), 0, (int) Theme.dp(this, 4f));
            row.addView(U.text(this, labels[i], 14.5f, th.text, U.MED),
                    new LinearLayout.LayoutParams(0, -2, 1f));
            final ToggleSwitch ts = new ToggleSwitch(this, origMode.equals(modes[i]));
            sw[i] = ts;
            Runnable pick = () -> {
                sel[0] = modes[idx];
                for (int j = 0; j < 3; j++) sw[j].setChecked(j == idx, false);
            };
            row.setOnClickListener(v -> pick.run());
            ts.setOnClickListener(v -> pick.run());
            row.addView(ts);
            d.addView(row);
            d.addView(U.text(this, descs[i], 11f, th.faint, U.REG));
        }

        d.addButton("取消", false, d::dismiss);
        d.addButton("完成", true, () -> {
            applied[0] = true;
            Theme.setMode(this, sel[0]);
            Theme.setLiquid(this, liq.isChecked());
            d.dismiss();
        });
        d.onDismiss(() -> {
            if (!applied[0]) {
                Theme.setMode(this, origMode);
                Theme.setLiquid(this, origLiquid);
                if (parent != null && parent.isShowing()) parent.reveal();
                return;
            }
            if (parent != null) parent.dismiss();
            recreate();
        });
        d.show();
    }

    private void openMemorySheet() { openMemorySheet(null); }

    private void openMemorySheet(GlassDialog parent) {
        if (parent != null) parent.hide();
        final GlassDialog d = new GlassDialog(this, "记忆方式", "只对这个对话生效。", true);
        String[] names = {"暴力记忆", "日记式记忆", "人类式记忆"};
        String[] desc = {
                "逐字逐句全存，连标点和错字都不放过。",
                "聊满 5000 字就压成一篇小作文，只留事情和情绪，然后计数归零。",
                "琐事慢慢变模糊，重要的事记一辈子。"
        };
        Persona draftMem = store.pendingPersona(chat.id);
        int curMode = draftMem == null ? persona.memoryMode : draftMem.memoryMode;
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            boolean cur = curMode == idx;
            MenuRow r = new MenuRow(this, names[i], desc[i]);
            if (cur) r.badge(draftMem == null ? "使用中" : "待重启").accent(true);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-1, -2);
            mlp.topMargin = (int) Theme.dp(this, 4f);
            r.setOnClickListener(v -> {
                Persona draft = store.pendingPersona(chat.id);
                if (draft == null) draft = persona.copy();
                draft.memoryMode = idx;
                store.savePendingPersona(chat.id, draft);
                if (settingsMemRow != null) settingsMemRow.setValue(draft.memoryText() + "（待重启）");
                refreshStatus();
                Tip.show(this, "记忆方式已记下，重启对话后生效");
                d.dismiss();
            });
            d.addView(r, mlp);
        }
        d.onDismiss(() -> { if (parent != null && parent.isShowing()) parent.reveal(); });
        d.show();
    }

    private String pDesc(int idx, String desc) {
        return persona != null && persona.memoryMode == idx ? "使用中" : desc;
    }

    private void openVoiceSheet() { openVoiceSheet(null); }

    /**
     * 1.9.6：试听统一读一句完整的示例话，不再拿角色开场白当试听词。
     * 开场白常常只是「哼」「嗯……」这样的语气词，合成出来就一声哼，根本听不出音色好不好。
     */
    private String voiceSample() {
        String nm = persona == null || persona.name == null ? "" : persona.name.trim();
        if (!nm.isEmpty()) return "你好呀，我是" + nm + "。这就是我用现在这个声音说话的样子，你听听看。";
        return "你好呀，这就是我现在说话的声音，你听听看喜不喜欢。";
    }

    private VoiceSheet.Listener voiceListener() {
        return new VoiceSheet.Listener() {
            @Override public void onApply(VoiceBank.Mix mix) {
                if (persona == null) return;
                persona.voice = mix.copy();
                store.savePersona(chat.id, persona);
                VoiceBank.markLastUsed(MainActivity.this, persona.voice);
                refreshStatus();
                if (settingsVoiceRow != null) settingsVoiceRow.setValue(VoiceBank.pickerName(persona.voice));
            }

            @Override public void onPreview(VoiceBank.Mix mix, String s) {
                previewVoice(mix, s);
            }

            @Override public void addExtraRows(Activity a, LinearLayout body, Runnable refresh, Theme textTheme) {
                addVoiceEngineRows(body, refresh, textTheme);
            }
        };
    }

    private void openVoiceSheet(final GlassDialog parent) {
        if (persona == null) return;
        if (parent != null) parent.hide();
        VoiceSheet.open(this, persona.voice, voiceSample(), voiceListener(), () -> {
            if (speaker != null) speaker.stop();
            if (parent != null && parent.isShowing()) parent.reveal();
        });
    }

    // ---- 主界面只有 对话 / 音色 两页；三项导航在右上角三点弹窗里 ---------------
    private void showTab(int idx) {
        if (idx == TAB_VOICE) {
            if (persona == null) {
                Tip.show(this, "先新建一个对话，再捏声音");
                return;
            }
            stopVoicePreview();
            hideKeyboard();
            buildVoicePage();
            chatPage.setVisibility(View.GONE);
            voicePage.setVisibility(View.VISIBLE);
            currentTab = TAB_VOICE;
            if (persona.voice != null && persona.voice.hasRvc()) RvcEngine.prewarm(this, persona.voice.rvcId);
            return;
        }
        // 回到对话页：输入框在底部原位。
        stopVoicePreview();
        hideKeyboard();
        voicePage.setVisibility(View.GONE);
        chatPage.setVisibility(View.VISIBLE);
        currentTab = TAB_CHAT;
        // 1.9.6：回对话页时以磁盘上保存的人设为准确认当前声音，音色页刚「使用」的模板马上成为这个对话的默认声音。
        if (chat != null && persona != null) {
            Store.Chat fresh = store.get(chat.id);
            if (fresh != null && fresh.persona != null && fresh.persona.voice != null) {
                persona.voice = fresh.persona.voice.copy();
            }
        }
        refreshStatus();
    }

    private void stopVoicePreview() {
        ui.removeCallbacks(voiceStallWatch);
        if (speaker != null) speaker.stop();
        if (progressBar != null) progressBar.reset();
    }

    /** 1.9.6：记录一次进度时间并确保看门狗在跑。 */
    private void armVoiceWatchdog() {
        voiceProgressAt = System.currentTimeMillis();
        ui.removeCallbacks(voiceStallWatch);
        ui.postDelayed(voiceStallWatch, 5000);
    }

    private void buildVoicePage() {
        voicePage.removeAllViews();
        Theme vt = th.overlay();
        FrameLayout.LayoutParams vlp = (FrameLayout.LayoutParams) voicePage.getLayoutParams();
        if (th.liquid) {
            // 液态玻璃：整页放在一块深色半透明玻璃上，亮银蓝文字不再受浅色壁纸影响。
            android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
            gd.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
            gd.setCornerRadius(Theme.dp(this, 28f));
            gd.setColor(0x9C071324);
            gd.setStroke(Math.max(1, (int) Theme.dp(this, 1f)), 0x55BFE4FF);
            voicePage.setBackground(gd);
            voicePage.setPadding((int) Theme.dp(this, 4f), (int) Theme.dp(this, 14f),
                    (int) Theme.dp(this, 4f), (int) Theme.dp(this, 4f));
            if (vlp != null) {
                int side = (int) Theme.dp(this, 12f);
                vlp.setMargins(side, (int) Theme.dp(this, 12f), side, (int) Theme.dp(this, 10f));
                voicePage.setLayoutParams(vlp);
            }
        } else {
            voicePage.setBackground(null);
            voicePage.setPadding(0, (int) Theme.dp(this, 16f), 0, (int) Theme.dp(this, 14f));
            if (vlp != null) {
                vlp.setMargins(0, 0, 0, 0);
                voicePage.setLayoutParams(vlp);
            }
        }
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding((int) Theme.dp(this, 14f), 0, (int) Theme.dp(this, 24f), (int) Theme.dp(this, 6f));
        String vTitle = "音色";
        String vSub = "默认一个都不带。导入 RVC 音色包后点「调试」试听调参，保存后创建角色时「可选声音」里会出现它，"
                + "名字就是模板名；只在朗读时本机合成，不需要 root。";
        LinearLayout titleRow = U.row(this, 0);
        IconButton back = new IconButton(this, IconButton.BACK, vt);
        back.setOnClickListener(v -> showTab(TAB_CHAT));
        titleRow.addView(back, new LinearLayout.LayoutParams((int) Theme.dp(this, 40f), (int) Theme.dp(this, 40f)));
        titleRow.addView(vt.overlay ? U.overlayText(this, vTitle, 26f, vt.text, U.MED)
                : U.text(this, vTitle, 26f, vt.text, U.MED), new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(titleRow);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = (int) Theme.dp(this, 2f);
        sp.leftMargin = (int) Theme.dp(this, 4f);
        head.addView(vt.overlay ? U.overlayText(this, vSub, 12f, vt.sub, U.REG)
                : U.text(this, vSub, 12f, vt.sub, U.REG), sp);
        voicePage.addView(head);

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setClipToPadding(false);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding((int) Theme.dp(this, 16f), (int) Theme.dp(this, 8f),
                (int) Theme.dp(this, 16f), (int) Theme.dp(this, 12f));
        View embedded = VoiceSheet.embeddedView(this, persona.voice, voiceSample(), voiceListener());
        body.addView(embedded, new LinearLayout.LayoutParams(-1, -2));
        sv.addView(body);
        voicePage.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        progressBar = new VoiceProgressBar(this);
        LinearLayout.LayoutParams prlp = new LinearLayout.LayoutParams(-1, -2);
        prlp.setMargins((int) Theme.dp(this, 18f), (int) Theme.dp(this, 6f), (int) Theme.dp(this, 18f), (int) Theme.dp(this, 4f));
        voicePage.addView(progressBar, prlp);
        progressBar.reset();

        voicePreviewBtn = new PillButton(this, "试听当前声音", true);
        voicePreviewBtn.setOnClickListener(v -> startVoicePreview());
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, (int) Theme.dp(this, 48f));
        plp.setMargins((int) Theme.dp(this, 18f), (int) Theme.dp(this, 2f), (int) Theme.dp(this, 18f), 0);
        voicePage.addView(voicePreviewBtn, plp);
    }

    /** 点「试听当前声音」：立即切换进度条状态（按钮同时回弹一下），再开始合成。 */
    private void startVoicePreview() {
        if (persona == null) return;
        ensureSpeaker();
        speaker.stop();
        armVoiceWatchdog();
        if (progressBar != null) progressBar.setSynth(0.01f, "准备开始试听…");
        String text = voiceSample();
        if (text.length() > 60) text = text.substring(0, 60);
        speaker.speak(text, persona.voice.copy());
    }

    /** 声音弹窗 / 调试弹窗里点试听也走同一条进度条，保证界面反馈一致。 */
    private void previewVoice(VoiceBank.Mix mix, String s) {
        ensureSpeaker();
        speaker.stop();
        armVoiceWatchdog();
        if (progressBar != null) progressBar.setSynth(0.01f, "准备开始试听…");
        String text = s == null || s.trim().isEmpty() ? voiceSample() : s;
        text = text.replaceAll("[（）()]", "").trim();
        if (text.length() > 60) text = text.substring(0, 60);
        speaker.speak(text, mix == null ? new VoiceBank.Mix() : mix.copy());
    }

    /** 设置页「声音」点开：原声 + 已保存音色模板（按模板名字显示），也可进管理页导入调试。 */
    private void openVoicePicker() {
        if (persona == null) return;
        VoicePicker.show(this, persona.voice, new VoicePicker.Listener() {
            @Override public void onPick(VoiceBank.Mix mix) {
                if (persona == null || chat == null) return;
                persona.voice = mix.copy();
                store.savePersona(chat.id, persona);
                VoiceBank.markLastUsed(MainActivity.this, persona.voice);
                refreshStatus();
                if (settingsVoiceRow != null) settingsVoiceRow.setValue(VoiceBank.pickerName(persona.voice));
                if (speaker != null) speaker.stop();
            }

            @Override public void onManage() {
                openVoiceSheet();
            }
        }, null);
    }

    private void hideKeyboard() {
        try {
            android.view.inputmethod.InputMethodManager im = (android.view.inputmethod.InputMethodManager)
                    getSystemService(INPUT_METHOD_SERVICE);
            if (im != null && getCurrentFocus() != null) im.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
        } catch (Exception ignored) {}
    }

    /** 朗读引擎与引擎发音人行；这些是底层发声器，不是可调节的音色预设。 */
    private void addVoiceEngineRows(LinearLayout body, final Runnable refresh, Theme vt) {
        String curEngine = VoiceBank.currentEngine(this);
        String curLabel = "系统默认";
        if (OnlineTts.ENGINE.equals(curEngine)) curLabel = "在线语音 · 百度";
        if (SherpaTts.ENGINE.equals(curEngine)) curLabel = "离线神经语音";
        ensureSpeaker();
        if (!OnlineTts.ENGINE.equals(curEngine) && !SherpaTts.ENGINE.equals(curEngine))
            for (String[] e : speaker.engineList()) if (e[1].equals(curEngine)) curLabel = e[0];
        RowView engine = new RowView(this, "语音引擎", curLabel, vt);
        engine.setOnClickListener(v -> openEnginePicker(refresh));
        body.addView(engine);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-1, -2);
        elp.topMargin = (int) Theme.dp(this, 2f);
        elp.setMargins((int) Theme.dp(this, 16f), (int) Theme.dp(this, 2f),
                (int) Theme.dp(this, 16f), 0);
        String engineTip = "装了离线语音包（讯飞、小米等）后这里能选到，通常比系统默认好听。";
        body.addView(vt.overlay ? U.overlayText(this, engineTip, 10.5f, vt.faint, U.REG)
                : U.text(this, engineTip, 10.5f, vt.faint, U.REG), elp);

        String curVoice = VoiceBank.currentVoice(this);
        String voiceLabel = "引擎默认";
        if (OnlineTts.ENGINE.equals(curEngine)) {
            voiceLabel = "标准女声";
            for (String[] vv : OnlineTts.VOICES) if (vv[1].equals(curVoice)) voiceLabel = vv[0].split(" ·")[0];
        } else if (SherpaTts.ENGINE.equals(curEngine)) {
            voiceLabel = "晓雅";
            for (String[] vv : SherpaTts.VOICES) if (vv[1].equals(curVoice)) voiceLabel = vv[0].split(" ·")[0];
        } else {
            for (String[] vv : speaker.voiceList()) if (vv[1].equals(curVoice)) voiceLabel = vv[0];
        }
        RowView voice = new RowView(this, "引擎音色", voiceLabel, vt);
        voice.setOnClickListener(v -> openVoicePicker(refresh));
        body.addView(voice);
    }

    private void openVoicePicker(final Runnable refresh) {
        final GlassDialog d = new GlassDialog(this, "引擎音色", "同一引擎里的具体发音人，离线优先靠前。", true);
        ensureSpeaker();
        String engineNow = VoiceBank.currentEngine(this);
        java.util.List<String[]> list = new java.util.ArrayList<>();
        if (SherpaTts.ENGINE.equals(engineNow)) {
            for (String[] vv : SherpaTts.VOICES) list.add(new String[]{vv[0], vv[1], "1"});
        } else if (OnlineTts.ENGINE.equals(engineNow)) {
            for (String[] vv : OnlineTts.VOICES) list.add(new String[]{vv[0], vv[1], "0"});
        } else {
            list.addAll(speaker.voiceList());
        }
        String cur = VoiceBank.currentVoice(this);
        if (OnlineTts.ENGINE.equals(engineNow) && cur.isEmpty()) cur = "std";
        if (SherpaTts.ENGINE.equals(engineNow) && cur.isEmpty()) cur = "xiaoya";
        RowView def = new RowView(this, "引擎默认", cur.isEmpty() ? "使用中" : "跟随引擎");
        def.accent(cur.isEmpty());
        def.noChevron();
        def.setOnClickListener(v -> { d.dismiss(); applyVoice("", "引擎默认", refresh); });
        d.addView(def);
        if (list.isEmpty()) {
            d.addView(U.text(this, "这个引擎没有可选的发音人，换一个引擎再试。", 12f, th.faint, U.REG));
        }
        for (final String[] v : list) {
            RowView r = new RowView(this, v[0], v[1].equals(cur) ? "使用中" : ("1".equals(v[2]) ? "离线" : "在线"));
            r.accent(v[1].equals(cur));
            r.noChevron();
            r.setOnClickListener(v2 -> { d.dismiss(); applyVoice(v[1], v[0], refresh); });
            d.addView(r);
        }
        d.addButton("关闭", true, d::dismiss);
        d.show();
    }

    private void applyVoice(String name, String label, Runnable refresh) {
        VoiceBank.setVoice(this, name);
        if (speaker != null) { speaker.release(); speaker = null; }
        ensureSpeaker();
        Tip.show(this, "已切到 " + label);
        if (refresh != null) refresh.run();
    }

    private void openEnginePicker(final Runnable refresh) {
        final GlassDialog d = new GlassDialog(this, "语音引擎",
                "换引擎后立刻生效，点试听确认。在线语音会把朗读文本发给百度（fanyi.baidu.com）。", true);
        String cur = VoiceBank.currentEngine(this);
        ensureSpeaker();
        RowView off = new RowView(this, "离线神经语音（内置）",
                SherpaTts.ENGINE.equals(cur) ? "使用中" : "免联网 · 20MB 模型");
        off.accent(SherpaTts.ENGINE.equals(cur));
        off.noChevron();
        off.setOnClickListener(v -> {
            VoiceBank.setEngine(this, SherpaTts.ENGINE);
            if (VoiceBank.currentVoice(this).isEmpty()) VoiceBank.setVoice(this, "xiaoya");
            if (speaker != null) { speaker.release(); speaker = null; }
            d.dismiss();
            Tip.show(this, "已切到 离线神经语音，首次朗读要解包几秒");
            if (refresh != null) refresh.run();
        });
        d.addView(off);
        RowView edge = new RowView(this, "在线语音 · 百度",
                OnlineTts.ENGINE.equals(cur) ? "使用中" : "免Key · 需联网 · 文本发给百度");
        edge.accent(OnlineTts.ENGINE.equals(cur));
        edge.noChevron();
        edge.setOnClickListener(v -> {
            VoiceBank.setEngine(this, OnlineTts.ENGINE);
            if (VoiceBank.currentVoice(this).isEmpty()) VoiceBank.setVoice(this, "std");
            if (speaker != null) { speaker.release(); speaker = null; }
            d.dismiss();
            Tip.show(this, "已切到 在线语音 · 百度");
            if (refresh != null) refresh.run();
        });
        d.addView(edge);
        for (final String[] e : speaker.engineList()) {
            RowView r = new RowView(this, e[0], e[1].equals(cur) ? "使用中" : (e[1].isEmpty() ? "跟随系统" : e[1]));
            r.accent(e[1].equals(cur));
            r.noChevron();
            r.setOnClickListener(v -> {
                VoiceBank.setEngine(this, e[1]);
                if (speaker != null) { speaker.release(); speaker = null; }
                d.dismiss();
                Tip.show(this, "已切到 " + e[0]);
                if (refresh != null) refresh.run();
            });
            d.addView(r);
        }
        d.show();
    }

    private void openMusicSheet() { openMusicSheet(null); }

    private void openMusicSheet(GlassDialog parent) {
        if (parent != null) parent.hide();
        final GlassDialog d = new GlassDialog(this, "背景音乐", "选一首，循环放着。", true);
        for (final MusicBank.Track t : MusicBank.all(this)) {
            RowView r = new RowView(this, t.name, t.id.equals(persona.musicId) ? "播放中" : (t.user ? "我的" : "内置"));
            r.accent(t.id.equals(persona.musicId));
            r.noChevron();
            r.setOnClickListener(v -> {
                persona.musicId = t.id.equals(persona.musicId) ? "" : t.id;
                store.savePersona(chat.id, persona);
                player.play(this, persona.musicId);
                refreshStatus();
                d.dismiss();
            });
            d.addView(r);
        }
        d.addButton("不播放", false, () -> {
            persona.musicId = "";
            store.savePersona(chat.id, persona);
            player.stop();
            refreshStatus();
            d.dismiss();
        });
        d.onDismiss(() -> { if (parent != null && parent.isShowing()) parent.reveal(); });
        d.show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Theme nowTheme = Theme.of(this);
        if (th.night != nowTheme.night || th.liquid != nowTheme.liquid) {
            recreate();
            return;
        }
        if (persona != null) player.play(this, persona.musicId);
        if (bgVideo != null) bgVideo.start();
    }

    @Override
    public void onBackPressed() {
        if (GlassDialog.handleBack()) return;
        if (currentTab != TAB_CHAT) {
            showTab(TAB_CHAT);
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastBackAt < 2000) {
            finish();
            return;
        }
        lastBackAt = now;
        Tip.show(this, "再按一次返回退出");
    }

    private void openBgSheet() { openBgSheet(null); }

    private void openBgSheet(GlassDialog parent) {
        if (parent != null) parent.hide();
        GlassDialog d = new GlassDialog(this, "对话背景", "静态背景铺满对话页；动态背景静音循环。", false);
        d.addButton("动态背景", false, () -> { d.dismiss(); pickBg("video/*", 3014); });
        d.addButton("静态背景", false, () -> { d.dismiss(); pickBg("image/*", 3013); });
        d.addButton("关闭", false, d::dismiss);
        bgSheetDialog = d;
        d.onDismiss(() -> { if (parent != null && parent.isShowing()) parent.reveal(); });
        d.show();
    }

    private void pickBg(String type, int req) {
        android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(android.content.Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(android.content.Intent.EXTRA_MIME_TYPES, new String[]{type});
        try {
            startActivityForResult(i, req);
        } catch (Exception e) {
            android.content.Intent g = new android.content.Intent(android.content.Intent.ACTION_GET_CONTENT);
            g.setType(type);
            try { startActivityForResult(g, req); }
            catch (Exception ex) { Tip.show(this, "这台手机没有能挑文件的界面"); }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        player.stop();
        if (speaker != null) speaker.stop();
        if (bgVideo != null) bgVideo.pause();
    }

    @Override
    protected void onDestroy() {
        GlassDialog.clearStackFor(this);
        super.onDestroy();
        if (bgVideo != null) bgVideo.stopPlayback();
        if (speaker != null) { speaker.release(); speaker = null; }
        player.stop();
        ui.removeCallbacksAndMessages(null);
    }
}
