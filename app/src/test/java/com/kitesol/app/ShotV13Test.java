package com.kitesol.app;

import android.app.Activity;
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
public class ShotV13Test {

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

    private static <T extends View> void collect(View v, Class<T> cls, List<T> out) {
        if (cls.isInstance(v)) out.add((T) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), cls, out);
        }
    }

    private Activity chatActivity() {
        Store store = new Store(RuntimeEnvironment.getApplication());
        Persona p = new Persona();
        p.name = "林见夏";
        p.greeting = "（把书合上，抬眼看你）……找什么书？";
        Store.Chat c = store.create("资料查询", p);
        List<Store.Msg> m = new ArrayList<>();
        m.add(new Store.Msg(false, p.greeting, ""));
        m.add(new Store.Msg(true, "随便看看。", ""));
        m.add(new Store.Msg(false, "（把书推过来）这本，看完会睡不着。", ""));
        store.saveMessages(c.id, m);
        return Robolectric.buildActivity(MainActivity.class).setup().get();
    }

    @Test
    public void settingsAndMemory() throws Exception {
        Theme.forceNight = false;
        Activity a = chatActivity();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1233, 2673);
        List<IconButton> icons = new ArrayList<>();
        collect(root, IconButton.class, icons);
        icons.get(1).performClick();
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        Thread.sleep(300);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        shot(a, "30_settings_free");

        // scroll to the memory row and open it
        List<RowView> rows = new ArrayList<>();
        collect(root, RowView.class, rows);
        for (RowView r : rows) if ("记忆方式".equals(r.label())) { r.performClick(); break; }
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        Thread.sleep(300);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        shot(a, "31_memory_sheet");

        // back once should return to settings, not to chat
        a.onBackPressed();
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        Thread.sleep(300);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        shot(a, "32_after_back");
        Theme.forceNight = null;
    }

    @Test
    public void chatListButtons() throws Exception {
        Theme.forceNight = false;
        Activity a = chatActivity();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1233, 2673);
        List<IconButton> icons = new ArrayList<>();
        collect(root, IconButton.class, icons);
        icons.get(0).performClick();
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        Thread.sleep(300);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        shot(a, "37_chat_list");
        Theme.forceNight = null;
    }

    @Test
    public void freeNotice() throws Exception {
        Theme.forceNight = true;
        Activity a = chatActivity();
        java.lang.reflect.Method m = MainActivity.class.getDeclaredMethod("confirmFreeNotice", Runnable.class);
        m.setAccessible(true);
        m.invoke(a, (Runnable) () -> {});
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        Thread.sleep(300);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        shot(a, "38_free_notice");
        Theme.forceNight = null;
    }

    @Test
    public void settingsBottom() throws Exception {
        Theme.forceNight = false;
        Activity a = chatActivity();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1233, 2673);
        List<IconButton> icons = new ArrayList<>();
        collect(root, IconButton.class, icons);
        icons.get(1).performClick();
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        Thread.sleep(200);
        List<ScrollView> sv = new ArrayList<>();
        collect(root, ScrollView.class, sv);
        if (!sv.isEmpty()) {
            ScrollView sc = sv.get(sv.size() - 1);
            int inner = sc.getChildCount() > 0 ? sc.getChildAt(0).getHeight() : 0;
            sc.scrollTo(0, Math.max(0, inner - sc.getHeight() + 40));
            System.out.println("SCROLL inner=" + inner + " h=" + sc.getHeight());
        }
        a.getWindow().getDecorView().measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.EXACTLY));
        a.getWindow().getDecorView().layout(0, 0, 1233, 2673);
        Thread.sleep(200);
        shot(a, "36_settings_thinking");
        Theme.forceNight = null;
    }

    @Test
    public void voiceSheet() throws Exception {
        Theme.forceNight = false;
        Activity a = chatActivity();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1233, 2673);
        List<IconButton> icons = new ArrayList<>();
        collect(root, IconButton.class, icons);
        icons.get(1).performClick();
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        Thread.sleep(200);
        List<RowView> rows = new ArrayList<>();
        collect(root, RowView.class, rows);
        for (RowView r : rows) if ("声音".equals(r.label())) { r.performClick(); break; }
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        Thread.sleep(300);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        shot(a, "35_voice_sheet");
        Theme.forceNight = null;
    }

    @Test
    public void freePanel() throws Exception {
        Theme.forceNight = true;
        Activity a = chatActivity();
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1233, 2673);
        List<IconButton> icons = new ArrayList<>();
        collect(root, IconButton.class, icons);
        icons.get(1).performClick();
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        Thread.sleep(200);
        List<android.widget.Button> none = new ArrayList<>();
        // footer leading button is a PillButton (custom View); click by label position
        List<View> all = new ArrayList<>();
        collect(root, View.class, all);
        View firstPill = null;
        for (View v2 : all) {
            if (v2.getClass().getSimpleName().equals("PillButton")) { firstPill = v2; break; }
        }
        if (firstPill != null) firstPill.performClick();
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        Thread.sleep(300);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        shot(a, "33_free_panel");
        Theme.forceNight = null;
    }
}
