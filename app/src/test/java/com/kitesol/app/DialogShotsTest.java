package com.kitesol.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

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
public class DialogShotsTest {
    private int W = 1233, H = 2673;

    private void settle(Activity a) {
        View decor = a.findViewById(android.R.id.content);
        if (!(decor instanceof android.view.ViewGroup)) return;
        android.view.ViewGroup g = (android.view.ViewGroup) decor;
        if (g.getChildCount() < 2) return;
        android.view.View layer = g.getChildAt(g.getChildCount() - 1);
        layer.setAlpha(1f);
        if (layer instanceof android.view.ViewGroup) {
            android.view.ViewGroup lg = (android.view.ViewGroup) layer;
            for (int i = 0; i < lg.getChildCount(); i++) {
                android.view.View v = lg.getChildAt(i);
                v.setAlpha(1f);
                v.setScaleX(1f); v.setScaleY(1f); v.setTranslationY(0f);
            }
        }
    }

    private void shot(Activity a, String name) throws Exception {
        var dm = a.getResources().getDisplayMetrics();
        W = dm.widthPixels; H = dm.heightPixels;
        settle(a);
        View decor = a.findViewById(android.R.id.content);
        if (decor instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) decor;
            for (int i = 0; i < g.getChildCount(); i++) {
                View ch = g.getChildAt(i);
                dump("DECOR child " + i + " " + ch.getClass().getSimpleName()
                        + " " + ch.getWidth() + "x" + ch.getHeight() + " a=" + ch.getAlpha()
                        + " vis=" + ch.getVisibility());
                if (ch instanceof android.view.ViewGroup && ((android.view.ViewGroup) ch).getChildCount() > 0) {
                    android.view.ViewGroup cg = (android.view.ViewGroup) ch;
                    for (int k = 0; k < cg.getChildCount(); k++) {
                        View c = cg.getChildAt(k);
                        dump("   sub " + k + " " + c.getClass().getSimpleName()
                                + " " + c.getWidth() + "x" + c.getHeight() + " a=" + c.getAlpha()
                                + " y=" + c.getY() + " vis=" + c.getVisibility());
                    }
                }
            }
        }
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bmp));
        File dir = new File("/tmp/kite_shots");
        dir.mkdirs();
        FileOutputStream fos = new FileOutputStream(new File(dir, name + ".png"));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        fos.close();
        System.out.println("SHOT " + name);
    }

    private void dump(String s) {
        try {
            java.io.FileWriter fw = new java.io.FileWriter("/tmp/dump.txt", true);
            fw.write(s.replace("\n", " ") + "\n");
            fw.close();
        } catch (Exception ignored) {}
    }

    private void call(Activity a, String m) throws Exception {
        Method mm = a.getClass().getDeclaredMethod(m);
        mm.setAccessible(true);
        mm.invoke(a);
    }

    @Test
    public void dialogs() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        Store store = new Store(app);
        Persona p = new Persona();
        p.name = "林见夏";
        p.memoryMode = Persona.MEM_DIARY;
        p.deepThink = true;
        VoiceBank.Tone shotTone = new VoiceBank.Tone();
        shotTone.pitch = 94; shotTone.rate = 98; shotTone.clarity = 2; shotTone.space = 18;
        p.voice.apply(new VoiceBank.Template("shot_v1", "旧书店的耳语", shotTone));
        p.greeting = "（把书合上，抬眼看你）……找什么书？";
        Store.Chat chat = store.create("和见夏的第一晚", p);
        store.saveMessages(chat.id, new ArrayList<Store.Msg>() {{ add(new Store.Msg(false, p.greeting, "")); }});

        Activity main = Robolectric.buildActivity(MainActivity.class).setup().get();
        call(main, "openChatList");
        shot(main, "07_chatlist");
        Activity mainS = Robolectric.buildActivity(MainActivity.class).setup().get();
        call(main, "openSettings");
        shot(main, "08_settings");

        Activity main2 = Robolectric.buildActivity(MainActivity.class).setup().get();
        call(main2, "newChatFlow");
        shot(main2, "09_newname");

        Activity main3 = Robolectric.buildActivity(MainActivity.class).setup().get();
        call(main3, "openMemorySheet");
        shot(main3, "10_memory");

        Activity main4 = Robolectric.buildActivity(MainActivity.class).setup().get();
        call(main4, "openMusicSheet");
        shot(main4, "11_music");

        Activity main5 = Robolectric.buildActivity(MainActivity.class).setup().get();
        call(main5, "openVoiceSheet");
        shot(main5, "12_voice");
    }
}
