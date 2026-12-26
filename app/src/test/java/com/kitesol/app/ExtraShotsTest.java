package com.kitesol.app;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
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

import java.io.File;
import java.io.FileOutputStream;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ExtraShotsTest {

    private static File makeBg() throws Exception {
        Bitmap b = Bitmap.createBitmap(600, 1200, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint();
        p.setShader(new LinearGradient(0, 0, 600, 1200, new int[]{0xFF2B4A6F, 0xFF8A5A7A, 0xFF1B2430}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, 600, 1200, p);
        File f = new File(RuntimeEnvironment.getApplication().getCacheDir(), "test_bg.png");
        FileOutputStream fos = new FileOutputStream(f);
        b.compress(Bitmap.CompressFormat.PNG, 100, fos);
        fos.close();
        return f;
    }

    private static void shot(Activity a, String name) throws Exception {
        View v = a.getWindow().getDecorView();
        v.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 1233, 2673);
        Bitmap b = Bitmap.createBitmap(1233, 2673, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        v.draw(c);
        File out = new File("/tmp/kite_shots");
        out.mkdirs();
        FileOutputStream fos = new FileOutputStream(new File(out, name + ".png"));
        b.compress(Bitmap.CompressFormat.PNG, 100, fos);
        fos.close();
        System.out.println("SHOT " + name);
    }

    @Test
    public void personaBottom() throws Exception {
        Theme.forceNight = true;
        Activity a = Robolectric.buildActivity(PersonaActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1233, 2673);
        ScrollView sv = find(root, ScrollView.class);
        if (sv != null) { sv.scrollTo(0, (int) Theme.dp(a, 720f)); }
        shot(a, "22_persona_bg_row");
        Theme.forceNight = null;
    }

    @Test
    public void chatWithImageBg() throws Exception {
        Theme.forceNight = false;
        File f = makeBg();
        Store store = new Store(RuntimeEnvironment.getApplication());
        Persona p = new Persona();
        p.name = "林见夏";
        p.greeting = "（把书合上，抬眼看你）……找什么书？";
        p.bgPath = f.getAbsolutePath();
        p.bgType = "image";
        Store.Chat chat = store.create("背景测试", p);
        java.util.List<Store.Msg> m = new java.util.ArrayList<>();
        m.add(new Store.Msg(false, p.greeting, ""));
        m.add(new Store.Msg(true, "随便看看。", ""));
        m.add(new Store.Msg(false, "（把书推过来）这本，看完会睡不着。", ""));
        store.saveMessages(chat.id, m);
        shot(Robolectric.buildActivity(MainActivity.class).setup().get(), "23_chat_bg");
        Theme.forceNight = null;
    }

    @Test
    public void chatActions() throws Exception {
        Theme.forceNight = true;
        Store store = new Store(RuntimeEnvironment.getApplication());
        Persona p = new Persona();
        p.name = "林见夏";
        p.greeting = "（把书合上，抬眼看你）……找什么书？";
        Store.Chat chat = store.create("动作测试", p);
        java.util.List<Store.Msg> m = new java.util.ArrayList<>();
        m.add(new Store.Msg(false, p.greeting, ""));
        m.add(new Store.Msg(true, "随便看看。", ""));
        m.add(new Store.Msg(false, "（把书推过来）这本，看完会睡不着。", ""));
        store.saveMessages(chat.id, m);
        shot(Robolectric.buildActivity(MainActivity.class).setup().get(), "24_chat_actions");
        Theme.forceNight = null;
    }

    @Test
    public void bgDialog() throws Exception {
        Theme.forceNight = false;
        Activity a = Robolectric.buildActivity(PersonaActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1233, 2673);
        ScrollView sv = find(root, ScrollView.class);
        PreviewRow pr = find(root, PreviewRow.class);
        if (sv != null) sv.scrollTo(0, (int) Theme.dp(a, 720f));
        System.out.println("PR=" + pr);
        if (pr != null) System.out.println("click=" + pr.performClick());
        org.robolectric.shadows.ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        try { Thread.sleep(500); } catch (Exception ignored) {}
        org.robolectric.shadows.ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        System.out.println("children=" + ((ViewGroup) root).getChildCount());
        shot(a, "25_bg_dialog");
        Theme.forceNight = null;
    }

    @Test
    public void settingsBottom() throws Exception {
        Theme.forceNight = false;
        Store store = new Store(RuntimeEnvironment.getApplication());
        Persona p = new Persona();
        p.name = "林见夏";
        Store.Chat chat = store.create("设置测试", p);
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1233, 2673);
        // open settings via the menu button (last IconButton in the top bar)
        java.util.List<IconButton> icons = new java.util.ArrayList<>();
        collect(root, IconButton.class, icons);
        if (icons.size() > 1) icons.get(1).performClick();

        org.robolectric.shadows.ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        try { Thread.sleep(300); } catch (Exception ignored) {}
        org.robolectric.shadows.ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        java.util.List<ScrollView> svs = new java.util.ArrayList<>();
        collect(root, ScrollView.class, svs);
        if (svs.size() > 1) svs.get(svs.size() - 1).scrollTo(0, 10000);
        shot(a, "26_settings_bottom");
        Theme.forceNight = null;
    }

    private static <T extends View> void collect(View v, Class<T> cls, java.util.List<T> out) {
        if (cls.isInstance(v)) out.add((T) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), cls, out);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends View> T find(View v, Class<T> cls) {
        if (cls.isInstance(v)) return (T) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                T r = find(g.getChildAt(i), cls);
                if (r != null) return r;
            }
        }
        return null;
    }
}
