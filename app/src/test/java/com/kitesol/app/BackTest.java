package com.kitesol.app;

import android.app.Activity;
import android.view.ViewGroup;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import static org.junit.Assert.assertEquals;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, qualifiers = "w411dp-h891dp-xxhdpi")
public class BackTest {

    private int layers(Activity a) {
        ViewGroup content = a.findViewById(android.R.id.content);
        int n = 0;
        for (int i = 0; i < content.getChildCount(); i++) {
            if (content.getChildAt(i) instanceof ViewGroup) n++;
        }
        return n;
    }

    @Test
    public void backClosesInsteadOfOpeningMoreDialogs() {
        Theme.forceNight = false;
        Store store = new Store(RuntimeEnvironment.getApplication());
        Persona p = new Persona();
        p.name = "陈沄";
        store.create("资料查询", p);
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();

        a.onBackPressed();
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        System.out.println("stack after back1=" + GlassDialog.stackSize() + " layers=" + layers(a));
        int first = GlassDialog.stackSize();
        a.onBackPressed();
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        System.out.println("stack after back2=" + GlassDialog.stackSize() + " layers=" + layers(a));
        a.onBackPressed();
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        System.out.println("stack after back3=" + GlassDialog.stackSize() + " layers=" + layers(a)
                + " finishing=" + a.isFinishing());
        Theme.forceNight = null;
        assertEquals(0, GlassDialog.stackSize());
    }
}
