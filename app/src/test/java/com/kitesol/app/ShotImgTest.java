package com.kitesol.app;

import android.app.Activity;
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
import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ShotImgTest {

    @Test
    public void plusAndImageBubble() throws Exception {
        Theme.forceNight = false;
        Store store = new Store(RuntimeEnvironment.getApplication());
        store.raw().edit().putString("model", "gpt-4o").apply();
        Bitmap src = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888);
        Canvas c0 = new Canvas(src);
        c0.drawColor(0xFF88AACC);
        File img = new File(RuntimeEnvironment.getApplication().getCacheDir(), "shot_in.png");
        FileOutputStream fos = new FileOutputStream(img);
        src.compress(Bitmap.CompressFormat.PNG, 100, fos);
        fos.close();

        Persona p = new Persona();
        p.name = "林见夏";
        p.greeting = "（把书合上，抬眼看你）……找什么书？";
        Store.Chat ch = store.create("资料查询", p);
        List<Store.Msg> m = new ArrayList<>();
        m.add(new Store.Msg(false, p.greeting, ""));
        Store.Msg u = new Store.Msg(true, "看这个封面。", "", img.getAbsolutePath());
        m.add(u);
        m.add(new Store.Msg(false, "（凑近看了一会儿）这个封面我见过。", ""));
        store.saveMessages(ch.id, m);

        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        View v = a.getWindow().getDecorView();
        v.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 1233, 2673);
        Bitmap b = Bitmap.createBitmap(1233, 2673, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        File out = new File("/tmp/kite_shots");
        out.mkdirs();
        FileOutputStream o2 = new FileOutputStream(new File(out, "34_plus_image.png"));
        b.compress(Bitmap.CompressFormat.PNG, 100, o2);
        o2.close();
        System.out.println("SHOT 34");
        Theme.forceNight = null;
    }
}
