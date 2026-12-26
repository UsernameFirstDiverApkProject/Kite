package com.kitesol.app;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, application = App.class)
public class TopNavTest {
    @Test public void tabOrderIsSettingsVoiceChat() throws Exception {
        FloatingTabBar bar = new FloatingTabBar(RuntimeEnvironment.getApplication());
        Field lf = FloatingTabBar.class.getDeclaredField("labels");
        lf.setAccessible(true);
        assertArrayEquals(new String[]{"设置", "音色", "对话"}, (String[]) lf.get(bar));
        Field s = FloatingTabBar.class.getDeclaredField("TAB_SETTINGS");
        Field c = FloatingTabBar.class.getDeclaredField("TAB_CHAT");
        Field v = FloatingTabBar.class.getDeclaredField("TAB_VOICE");
        s.setAccessible(true); c.setAccessible(true); v.setAccessible(true);
        assertEquals(0, s.getInt(null));
        assertEquals(1, v.getInt(null));
        assertEquals(2, c.getInt(null));
        assertEquals(0, bar.getCurrent());
        bar.select(2, false, false);
        assertEquals(2, bar.getCurrent());
        bar.select(0, false, false);
        assertEquals(0, bar.getCurrent());
    }
}
