package com.kitesol.app;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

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
@Config(sdk = 33, application = App.class, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FlowShotsTest {
    private int W = 1233, H = 2673;

    private void shot(Activity a, String name) throws Exception {
        var dm = a.getResources().getDisplayMetrics();
        W = dm.widthPixels; H = dm.heightPixels;
        View decor = a.getWindow().getDecorView();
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

    private void find(View v, List<ThinkView> out) {
        if (v instanceof ThinkView) out.add((ThinkView) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) find(g.getChildAt(i), out);
        }
    }

    @Test
    public void thinkAndError() throws Exception {
        Store store = new Store(RuntimeEnvironment.getApplication());
        store.raw().edit().clear().apply();
        Persona p = new Persona();
        p.name = "林见夏";
        p.deepThink = true;
        p.memoryMode = Persona.MEM_HUMAN;
        p.greeting = "（把书合上，抬眼看你）……找什么书？";
        Store.Chat chat = store.create("和见夏的第一晚", p);
        store.saveMessages(chat.id, new ArrayList<Store.Msg>() {{
            add(new Store.Msg(false, p.greeting, ""));
            add(new Store.Msg(true, "你这儿有没有那种看了会睡不着的书？", ""));
            add(new Store.Msg(false, "（他从柜台底下抽出一本，封面磨得发白）这本。看完别怪我。",
                    "用户是在试探，不是真的想借书。他其实想听人陪他说会儿话。先给书，再留一个可以坐下来的理由。"));
        }});

        Activity main = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        shot(main, "17_think_closed");

        List<ThinkView> thinks = new ArrayList<>();
        find(main.getWindow().getDecorView(), thinks);
        if (!thinks.isEmpty()) {
            thinks.get(0).performClick();
            shot(main, "18_think_open");
        }

        // send without an API key -> inline error, no crash, busy released
        EditText input = null;
        List<EditText> edits = new ArrayList<>();
        collectEdits(main.getWindow().getDecorView(), edits);
        if (!edits.isEmpty()) input = edits.get(edits.size() - 1);
        if (input != null) {
            input.setText("那我借了。");
            java.lang.reflect.Method m = MainActivity.class.getDeclaredMethod("doSend");
            m.setAccessible(true);
            m.invoke(main);
            ShadowLooper.idleMainLooper();
            shot(main, "19_error");
        }
    }

    private void collectEdits(View v, List<EditText> out) {
        if (v instanceof EditText) out.add((EditText) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectEdits(g.getChildAt(i), out);
        }
    }
}
