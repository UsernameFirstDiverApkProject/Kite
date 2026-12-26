package com.kitesol.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HealthShotsTest {

    private static void shot(Activity a, String name) throws Exception {
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        View v = a.getWindow().getDecorView();
        v.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 1233, 2673);
        Bitmap b = Bitmap.createBitmap(1233, 2673, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        v.draw(c);
        File out = new File("/tmp/kite_health_shots");
        out.mkdirs();
        FileOutputStream fos = new FileOutputStream(new File(out, name + ".png"));
        b.compress(Bitmap.CompressFormat.PNG, 100, fos);
        fos.close();
        System.out.println("SHOT " + name);
    }

    private static <T extends View> void collect(View v, Class<T> cls, List<T> out) {
        if (cls.isInstance(v)) out.add((T) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), cls, out);
        }
    }

    private Store.Chat seed(Store store, String title) {
        Persona p = new Persona();
        p.name = "陈法";
        p.memoryMode = Persona.MEM_HUMAN;
        Store.Chat chat = store.create(title, p);
        store.savePersona(chat.id, p);
        List<Store.Msg> msgs = new ArrayList<>();
        msgs.add(new Store.Msg(false, "（她张了张嘴，半天没说出话）那我算啥。", ""));
        for (int i = 0; i < 40; i++) {
            msgs.add(new Store.Msg(i % 2 == 0, "第" + i + "句：" + repeat("这是我们一起说过的事情，", 24), ""));
        }
        store.saveMessages(chat.id, msgs);
        Health.start(store, chat.id);
        Health.grow(store, chat.id);
        Health.diaryCompressed(store, chat.id, 0, 900);
        Health.Result r = Health.diagnose(store, chat.id);
        Health.record(store, chat, p, r);
        Health.record(store, chat, p, r);
        return chat;
    }

    private static String repeat(String s, int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append(s);
        return sb.toString();
    }

    @Test
    public void diagnosisAndHistory() throws Exception {
        Theme.forceNight = true;
        Store store = new Store(RuntimeEnvironment.getApplication());
        Store.Chat chat = seed(store, "另一个我，镜像宇宙");
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        HealthUi.diagnosis(a, store, chat, chat.persona, false);
        shot(a, "01_diagnosis_dark");
    }

    @Test
    public void historyShot() throws Exception {
        Theme.forceNight = false;
        Store store = new Store(RuntimeEnvironment.getApplication());
        Store.Chat chat = seed(store, "另一个我，镜像宇宙");
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        HealthUi.history(a, store, chat);
        shot(a, "02_history_light");
    }

    @Test
    public void settingsBottomShot() throws Exception {
        Theme.forceNight = false;
        Store store = new Store(RuntimeEnvironment.getApplication());
        Store.Chat chat = seed(store, "另一个我，镜像宇宙");
        store.setCurrent(chat.id);
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1233, 2673);
        List<IconButton> icons = new ArrayList<>();
        collect(root, IconButton.class, icons);
        icons.get(1).performClick();
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        List<ScrollView> scrolls = new ArrayList<>();
        collect(root, ScrollView.class, scrolls);
        for (ScrollView sv : scrolls) sv.fullScroll(View.FOCUS_DOWN);
        shot(a, "04_settings_bottom");
    }

    @Test
    public void chatListShot() throws Exception {
        Theme.forceNight = false;
        Store store = new Store(RuntimeEnvironment.getApplication());
        Store.Chat chat = seed(store, "另一个我，镜像宇宙");
        store.setCurrent(chat.id);
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1233, 2673);
        List<IconButton> icons = new ArrayList<>();
        collect(root, IconButton.class, icons);
        icons.get(0).performClick();
        shot(a, "05_chat_list");
    }

    @Test
    public void personaEditShot() throws Exception {
        Theme.forceNight = false;
        Store store = new Store(RuntimeEnvironment.getApplication());
        Store.Chat chat = seed(store, "另一个我，镜像宇宙");
        Intent i = new Intent(RuntimeEnvironment.getApplication(), PersonaActivity.class);
        i.putExtra("editChatId", chat.id);
        PersonaActivity a = Robolectric.buildActivity(PersonaActivity.class, i).setup().get();
        shot(a, "03_persona_edit");
    }
}
