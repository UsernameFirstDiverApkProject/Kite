package com.kitesol.app;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;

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
import java.lang.reflect.Method;
import java.util.ArrayList;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, application = App.class, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class V18ShotsTest {
    private android.content.Context app;
    private Store store;

    @Before public void setUp() {
        app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences(Store.PREF, android.content.Context.MODE_PRIVATE).edit().clear().commit();
        Theme.forceNight = null;
        Theme.forceLiquid = null;
        store = new Store(app);
    }

    @After public void tearDown() {
        Theme.forceNight = null;
        Theme.forceLiquid = null;
    }

    private void seed() {
        Persona p = new Persona();
        p.name = "林见夏";
        p.greeting = "（把书合上，抬眼看你）……找什么书？";
        p.look = "短发压在耳后，深灰外套";
        p.setting = "在旧书店打工。";
        VoiceBank.Tone t = new VoiceBank.Tone();
        t.pitch = 92; t.rate = 98; t.space = 24;
        VoiceBank.Template hand = VoiceBank.Library.save(app, new VoiceBank.Template("t1", "旧书店的耳语", t));
        VoiceBank.Template rvc = new VoiceBank.Template("t2", "诗梦", t);
        rvc.rvcId = "demo";
        rvc.rvcNote = "RVC v2 · 40k→48k 流式";
        VoiceBank.Library.save(app, rvc);
        p.voice.apply(hand);
        Store.Chat chat = store.create("和见夏的第一晚", p);
        store.saveMessages(chat.id, new ArrayList<Store.Msg>() {{
            add(new Store.Msg(false, p.greeting, ""));
            add(new Store.Msg(true, "随便看看。你这儿有没有那种……看了会睡不着的书？", ""));
            add(new Store.Msg(false, "（他从柜台底下抽出一本，封面磨得发白）这本。看完别怪我。", ""));
        }});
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
                    c.setAlpha(1f); c.setScaleX(1f); c.setScaleY(1f); c.setTranslationY(0f);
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
        File dir = new File("/tmp/kite_shots_v18");
        dir.mkdirs();
        FileOutputStream fos = new FileOutputStream(new File(dir, name + ".png"));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        fos.close();
        bmp.recycle();
    }

    private void call(Object target, String name, Object... args) throws Exception {
        for (Method m : target.getClass().getDeclaredMethods()) {
            if (!m.getName().equals(name) || m.getParameterTypes().length != args.length) continue;
            m.setAccessible(true);
            m.invoke(target, args);
            return;
        }
        throw new NoSuchMethodException(name);
    }

    @Test public void captureV18() throws Exception {
        seed();
        Theme.forceNight = false; Theme.forceLiquid = false;
        MainActivity chat = Robolectric.buildActivity(MainActivity.class).setup().get();
        shot(chat, "01_old_chat_bottom_bar");
        call(chat, "showTab", 1);
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        shot(chat, "02_old_voice_page");
        call(chat, "openSettings");
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        shot(chat, "03_old_settings_sheet");

        Theme.forceNight = true; Theme.forceLiquid = true;
        MainActivity liquid = Robolectric.buildActivity(MainActivity.class).setup().get();
        call(liquid, "showTab", 1);
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        shot(liquid, "04_liquid_night_voice_page");

        Theme.forceNight = false; Theme.forceLiquid = true;
        MainActivity dayLiquid = Robolectric.buildActivity(MainActivity.class).setup().get();
        call(dayLiquid, "showTab", 1);
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        shot(dayLiquid, "05_liquid_day_voice_page");
    }

}