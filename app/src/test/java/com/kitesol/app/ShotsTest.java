package com.kitesol.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, application = App.class, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ShotsTest {
    private int W = 1080, H = 2340;

    private void shot(Activity a, String name) throws Exception {
        var dm = a.getResources().getDisplayMetrics();
        W = dm.widthPixels; H = dm.heightPixels;
        View decor = a.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        decor.draw(c);
        File out = new File("/tmp/kite_shots");
        out.mkdirs();
        FileOutputStream fos = new FileOutputStream(new File(out, name + ".png"));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        fos.close();
        System.out.println("SHOT " + name + " -> " + new File(out, name + ".png"));
        bmp.recycle();
    }

    @Test
    public void captureDay() throws Exception {
        Theme.forceNight = false;
        shot(Robolectric.buildActivity(LegalActivity.class, new android.content.Intent(org.robolectric.RuntimeEnvironment.getApplication(), LegalActivity.class).putExtra("doc", LegalActivity.TERMS)).setup().get(), "20_day_terms");
        Store store = new Store(RuntimeEnvironment.getApplication());
        Persona p = new Persona();
        p.name = "林见夏";
        p.greeting = "（把书合上，抬眼看你）……找什么书？";
        VoiceBank.Tone shotTone = new VoiceBank.Tone();
        shotTone.pitch = 94; shotTone.rate = 98; shotTone.clarity = 2; shotTone.space = 18;
        p.voice.apply(new VoiceBank.Template("shot_v1", "旧书店的耳语", shotTone));
        Store.Chat chat = store.create("和见夏的第一晚", p);
        store.saveMessages(chat.id, new java.util.ArrayList<Store.Msg>() {{
            add(new Store.Msg(false, p.greeting, ""));
            add(new Store.Msg(true, "随便看看。你这儿有没有那种……看了会睡不着的书？", ""));
        }});
        shot(Robolectric.buildActivity(MainActivity.class).setup().get(), "21_day_chat");
        Theme.forceNight = null;
    }

    @Test
    public void captureScreens() throws Exception {
        Theme th = Theme.of(RuntimeEnvironment.getApplication());
        System.out.println("THEME night=" + th.night);

        shot(Robolectric.buildActivity(SplashActivity.class).setup().get(), "01_splash");
        shot(Robolectric.buildActivity(LegalActivity.class, new android.content.Intent(org.robolectric.RuntimeEnvironment.getApplication(), LegalActivity.class).putExtra("doc", LegalActivity.PRIVACY)).setup().get(), "02_privacy");
        shot(Robolectric.buildActivity(AgeGateActivity.class).setup().get(), "03_age");

        Context app = RuntimeEnvironment.getApplication();
        Store store = new Store(app);
        Persona p = new Persona();
        p.name = "林见夏";
        p.gender = 0;
        p.look = "二十岁出头，短发压在耳后，总穿一件洗旧的深灰外套";
        p.setting = "在旧书店打工，话少，回答前会先停半秒；嘴上冷淡，但会记住你说过的小事。";
        p.bio = "旧书店里那个总在发呆的人。";
        p.greeting = "（把书合上，抬眼看你）……找什么书？";
        p.memoryMode = Persona.MEM_DIARY;
        p.textPlay = true;
        p.deepThink = true;
        VoiceBank.Tone shotTone = new VoiceBank.Tone();
        shotTone.pitch = 94; shotTone.rate = 98; shotTone.clarity = 2; shotTone.space = 18;
        p.voice.apply(new VoiceBank.Template("shot_v1", "旧书店的耳语", shotTone));
        Store.Chat chat = store.create("和见夏的第一晚", p);
        store.saveMessages(chat.id, new java.util.ArrayList<Store.Msg>() {{
            add(new Store.Msg(false, p.greeting, ""));
            add(new Store.Msg(true, "随便看看。你这儿有没有那种……看了会睡不着的书？", ""));
            add(new Store.Msg(false, "（他从柜台底下抽出一本，封面磨得发白）这本。看完别怪我。", ""));
        }});

        IntentHolder.i = new android.content.Intent(app, PersonaActivity.class);
        IntentHolder.i.putExtra("chatName", "测试");
        shot(Robolectric.buildActivity(PersonaActivity.class, IntentHolder.i).setup().get(), "04_persona");
        shot(Robolectric.buildActivity(MainActivity.class).setup().get(), "05_chat");

        Activity main = Robolectric.buildActivity(MainActivity.class).setup().get();
        shot(main, "06_chat2");
    }

    static class IntentHolder { static android.content.Intent i; }
}
