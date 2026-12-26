package com.kitesol.app;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, application = App.class, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class RowTest {
    @Test
    public void dump() {
        Context app = RuntimeEnvironment.getApplication();
        Store store = new Store(app);
        Persona p = new Persona();
        p.name = "林见夏";
        p.greeting = "（把书合上，抬眼看你）……找什么书？";
        Store.Chat chat = store.create("测试对话", p);
        store.saveMessages(chat.id, new ArrayList<Store.Msg>() {{
            add(new Store.Msg(false, p.greeting, ""));
            add(new Store.Msg(true, "随便看看。你这儿有没有那种……看了会睡不着的书？", ""));
        }});

        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        View decor = a.getWindow().getDecorView();
        var dm = app.getResources().getDisplayMetrics();
        System.out.println("DM " + dm.widthPixels + "x" + dm.heightPixels + " density=" + dm.density);
        decor.measure(View.MeasureSpec.makeMeasureSpec(dm.widthPixels, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(dm.heightPixels, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, dm.widthPixels, dm.heightPixels);

        List<BubbleView> bubbles = new ArrayList<>();
        find(decor, bubbles);
        for (BubbleView b : bubbles) {
            int lines = 0;
            try {
                java.lang.reflect.Field f = BubbleView.class.getDeclaredField("lines");
                f.setAccessible(true);
                lines = ((List<?>) f.get(b)).size();
                java.lang.reflect.Field mf = BubbleView.class.getDeclaredField("maxWidth");
                mf.setAccessible(true);
                System.out.println("BUBBLE maxW=" + mf.get(b) + " size=" + b.getWidth() + "x" + b.getHeight()
                        + " lines=" + lines + " parentW=" + ((View) b.getParent()).getWidth()
                        + " gpW=" + ((View) b.getParent().getParent()).getWidth()
                        + " text=" + b.text().substring(0, Math.min(8, b.text().length())));
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    private void find(View v, List<BubbleView> out) {
        if (v instanceof BubbleView) out.add((BubbleView) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) find(g.getChildAt(i), out);
        }
    }
}
