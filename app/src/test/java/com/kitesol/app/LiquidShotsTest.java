package com.kitesol.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, application = App.class, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class LiquidShotsTest {
    private Context app;
    private Store store;

    @Before public void setUp() {
        app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).edit().clear().commit();
        Theme.forceNight = null;
        Theme.forceLiquid = null;
        store = new Store(app);
    }

    @After public void tearDown() {
        Theme.forceNight = null;
        Theme.forceLiquid = null;
    }

    private VoiceBank.Template template(String name, int pitch, int clarity, int space) {
        VoiceBank.Tone t = new VoiceBank.Tone();
        t.pitch = pitch; t.rate = 98; t.clarity = clarity; t.brightness = 2;
        t.deMuffle = 30; t.husky = 22; t.space = space; t.volume = 90;
        return new VoiceBank.Template("t" + name.hashCode(), name, t);
    }

    private Store.Chat seedChat() {
        Persona p = new Persona();
        p.name = "林见夏";
        p.greeting = "（把书合上，抬眼看你）……找什么书？";
        p.look = "二十岁出头，短发压在耳后，总穿一件洗旧的深灰外套";
        p.setting = "在旧书店打工，话少，回答前会先停半秒；嘴上冷淡，但会记住你说过的小事。";
        VoiceBank.Template t1 = VoiceBank.Library.save(app, template("旧书店的耳语", 92, 2, 24));
        VoiceBank.Library.save(app, template("雨夜电台", 82, -1, 48));
        p.voice.apply(t1);
        Store.Chat chat = store.create("和见夏的第一晚", p);
        store.saveMessages(chat.id, new ArrayList<Store.Msg>() {{
            add(new Store.Msg(false, p.greeting, ""));
            add(new Store.Msg(true, "随便看看。你这儿有没有那种……看了会睡不着的书？", ""));
            add(new Store.Msg(false, "（他从柜台底下抽出一本，封面磨得发白）这本。看完别怪我。", ""));
        }});
        return chat;
    }

    private void settle(Activity a) {
        View decor = a.findViewById(android.R.id.content);
        if (!(decor instanceof ViewGroup)) return;
        ViewGroup g = (ViewGroup) decor;
        for (int i = 0; i < g.getChildCount(); i++) {
            View ch = g.getChildAt(i);
            ch.setAlpha(1f);
            if (ch instanceof ViewGroup) {
                ViewGroup cg = (ViewGroup) ch;
                for (int k = 0; k < cg.getChildCount(); k++) {
                    View c = cg.getChildAt(k);
                    c.setAlpha(1f);
                    c.setScaleX(1f); c.setScaleY(1f); c.setTranslationY(0f);
                }
            }
        }
    }

    private void shot(Activity a, String name) throws Exception {
        settle(a);
        View decor = a.findViewById(android.R.id.content);
        int W = a.getResources().getDisplayMetrics().widthPixels;
        int H = a.getResources().getDisplayMetrics().heightPixels;
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bmp));
        File dir = new File("/tmp/kite_shots_liquid");
        dir.mkdirs();
        FileOutputStream fos = new FileOutputStream(new File(dir, name + ".png"));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        fos.close();
        bmp.recycle();
        System.out.println("LIQUID SHOT " + name);
    }

    private void call(Object target, String name, Object... args) throws Exception {
        for (Method m : target.getClass().getDeclaredMethods()) {
            if (!m.getName().equals(name)) continue;
            if (m.getParameterTypes().length != args.length) continue;
            m.setAccessible(true);
            m.invoke(target, args);
            return;
        }
        throw new NoSuchMethodException(name);
    }

    private View findPill(View v, String label) throws Exception {
        if (v instanceof PillButton) {
            Field f = PillButton.class.getDeclaredField("label");
            f.setAccessible(true);
            if (label.equals(f.get(v))) return v;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = findPill(g.getChildAt(i), label);
                if (r != null) return r;
            }
        }
        return null;
    }

    @Test public void captureLiquidAndVoiceRounds() throws Exception {
        seedChat();
        // 1) 液态玻璃 · 白昼 · 聊天页
        Theme.forceNight = false; Theme.forceLiquid = true;
        Activity chatDay = Robolectric.buildActivity(MainActivity.class).setup().get();
        shot(chatDay, "01_liquid_day_chat");
        // 2) 液态玻璃 · 黑夜 · 聊天页
        Theme.forceNight = true; Theme.forceLiquid = true;
        Activity chatNight = Robolectric.buildActivity(MainActivity.class).setup().get();
        shot(chatNight, "02_liquid_night_chat");
        // 3) 经典旧风格（默认）白昼 · 聊天页，确认没有被改花
        Theme.forceNight = false; Theme.forceLiquid = false;
        Activity oldChat = Robolectric.buildActivity(MainActivity.class).setup().get();
        shot(oldChat, "03_old_day_chat");
        // 4) 主题风格面板（旧风格下）
        call(chatDay, "openSettings");
        call(chatDay, "openThemeSheet", (Object) null);
        shot(chatDay, "04_theme_sheet");
        // 5) 声音面板：空模板库 + 液态白昼
        app.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).edit().remove(VoiceBank.PREF_KEY).commit();
        Theme.forceNight = false; Theme.forceLiquid = true;
        Activity emptyChat = Robolectric.buildActivity(MainActivity.class).setup().get();
        call(emptyChat, "openVoiceSheet");
        shot(emptyChat, "05_liquid_voice_empty");
        // 6) 新建模板编辑器
        View addBtn = findPill(emptyChat.findViewById(android.R.id.content), "新建音色模板");
        if (addBtn != null) {
            addBtn.performClick();
            org.robolectric.shadows.ShadowLooper.idleMainLooper();
            shot(emptyChat, "06_liquid_voice_editor");
        }
        // 7) 有模板的声音面板（旧风格白昼）
        seedChat();
        Theme.forceNight = false; Theme.forceLiquid = false;
        Activity listChat = Robolectric.buildActivity(MainActivity.class).setup().get();
        call(listChat, "openVoiceSheet");
        shot(listChat, "07_old_voice_list");
        // 8) 液态黑夜声音面板
        Theme.forceNight = true; Theme.forceLiquid = true;
        Activity listNight = Robolectric.buildActivity(MainActivity.class).setup().get();
        call(listNight, "openVoiceSheet");
        shot(listNight, "08_liquid_night_voice_list");
        // 9) 液态白昼角色编辑页
        Theme.forceNight = false; Theme.forceLiquid = true;
        android.content.Intent pi = new android.content.Intent(app, PersonaActivity.class);
        pi.putExtra("chatName", "和见夏的第一晚");
        Activity persona = Robolectric.buildActivity(PersonaActivity.class, pi).setup().get();
        shot(persona, "09_liquid_persona");
        // 10) 液态白昼设置面板
        Activity setChat = Robolectric.buildActivity(MainActivity.class).setup().get();
        call(setChat, "openSettings");
        shot(setChat, "10_liquid_settings");
        // 11) 液态白昼下的主题风格面板
        Activity themeChat = Robolectric.buildActivity(MainActivity.class).setup().get();
        call(themeChat, "openSettings");
        call(themeChat, "openThemeSheet", (Object) null);
        shot(themeChat, "11_liquid_theme_sheet");
    }

    @Test public void captureTopTabsAndVoicePage() throws Exception {
        seedChat();
        // 1) 旧风格 · 音色整页（顶部三项 + 卡片调节 + 进度条）
        Theme.forceNight = false; Theme.forceLiquid = false;
        Activity oldA = Robolectric.buildActivity(MainActivity.class).setup().get();
        call(oldA, "showTab", 1);
        shot(oldA, "12_old_voice_page");
        // 2) 液态白昼 · 音色整页 + 合成进度
        Theme.forceNight = false; Theme.forceLiquid = true;
        Activity liqA = Robolectric.buildActivity(MainActivity.class).setup().get();
        call(liqA, "showTab", 1);
        shot(liqA, "13_liquid_voice_page");
        Field pf = MainActivity.class.getDeclaredField("progressBar");
        pf.setAccessible(true);
        Object bar = pf.get(liqA);
        bar.getClass().getMethod("setSynth", float.class, String.class)
                .invoke(bar, 0.42f, "本机合成音色 · 2/3");
        shot(liqA, "14_voice_progress_synth");
        bar.getClass().getMethod("setPlayback", long.class, long.class)
                .invoke(bar, 12300L, 45000L);
        shot(liqA, "15_voice_progress_play");
        // 3) 设置页 · 旧风格白昼
        Theme.forceNight = false; Theme.forceLiquid = false;
        Activity setA = Robolectric.buildActivity(MainActivity.class).setup().get();
        call(setA, "openSettings");
        shot(setA, "16_old_settings_page");
        // 4) 可选声音弹窗
        Theme.forceLiquid = true;
        Activity pickA = Robolectric.buildActivity(MainActivity.class).setup().get();
        call(pickA, "openVoicePicker");
        shot(pickA, "17_voice_picker");
    }

    @Test public void captureChatListNoGhost() throws Exception {
        seedChat();
        Theme.forceNight = false; Theme.forceLiquid = true;
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        call(a, "openSettings");
        call(a, "openChatList");
        shot(a, "18_chat_list_no_ghost");
    }
}
