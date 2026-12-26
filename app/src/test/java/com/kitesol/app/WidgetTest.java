package com.kitesol.app;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.MotionEvent;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class WidgetTest {

    @Test
    public void toggleRespondsToTouch() {
        ToggleSwitch t = new ToggleSwitch(RuntimeEnvironment.getApplication(), false);
        final int[] fired = {0};
        t.onChange(() -> fired[0]++);
        t.measure(View.MeasureSpec.makeMeasureSpec(200, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(80, View.MeasureSpec.EXACTLY));
        t.layout(0, 0, 200, 80);

        long now = android.os.SystemClock.uptimeMillis();
        t.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 100f, 40f, 0));
        t.dispatchTouchEvent(MotionEvent.obtain(now, now + 50, MotionEvent.ACTION_UP, 100f, 40f, 0));

        assertTrue(t.isChecked());
        assertTrue("onChange should fire exactly once, got " + fired[0], fired[0] == 1);

        t.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 100f, 40f, 0));
        t.dispatchTouchEvent(MotionEvent.obtain(now, now + 50, MotionEvent.ACTION_UP, 100f, 40f, 0));
        assertFalse(t.isChecked());
        assertTrue(fired[0] == 2);
    }
}
