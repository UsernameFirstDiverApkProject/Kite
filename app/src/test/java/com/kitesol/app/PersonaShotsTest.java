package com.kitesol.app;

import android.app.Activity;
import android.content.Intent;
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
import java.lang.reflect.Method;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, application = App.class, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PersonaShotsTest {
    private int W = 1233, H = 2673;

    private PersonaActivity open() {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), PersonaActivity.class);
        i.putExtra("chatName", "测试对话");
        return Robolectric.buildActivity(PersonaActivity.class, i).setup().get();
    }

    private void call(Activity a, String m) throws Exception {
        Method mm = a.getClass().getDeclaredMethod(m);
        mm.setAccessible(true);
        mm.invoke(a);
    }

    private void shot(Activity a, String name) throws Exception {
        var dm = a.getResources().getDisplayMetrics();
        W = dm.widthPixels; H = dm.heightPixels;
        View content = a.findViewById(android.R.id.content);
        View decor = a.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        if (content instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) content;
            if (g.getChildCount() > 1) {
                View layer = g.getChildAt(g.getChildCount() - 1);
                layer.setAlpha(1f);
                if (layer instanceof ViewGroup) {
                    ViewGroup lg = (ViewGroup) layer;
                    for (int i = 0; i < lg.getChildCount(); i++) {
                        lg.getChildAt(i).setAlpha(1f);
                        lg.getChildAt(i).setScaleX(1f);
                        lg.getChildAt(i).setScaleY(1f);
                        lg.getChildAt(i).setTranslationY(0f);
                    }
                }
            }
        }
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bmp));
        File dir = new File("/tmp/kite_shots");
        dir.mkdirs();
        FileOutputStream fos = new FileOutputStream(new File(dir, name + ".png"));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        fos.close();
        System.out.println("SHOT " + name);
    }

    @Test
    public void personaDialogs() throws Exception {
        PersonaActivity a1 = open();
        call(a1, "openVoice");
        shot(a1, "13_voice_mix");

        PersonaActivity a2 = open();
        call(a2, "openMemory");
        shot(a2, "14_memory");

        PersonaActivity a3 = open();
        call(a3, "openMusic");
        shot(a3, "15_music");

        PersonaActivity a4 = open();
        call(a4, "openLook");
        shot(a4, "16_look");
    }
}
