package com.kitesol.app;

import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class PoolTest {

    @Test
    public void configuredLinesComeFirstAndKeylessLast() {
        Context c = RuntimeEnvironment.getApplication();
        FreePool.setKey(c, "groq", "gsk_test");
        List<FreePool.Provider> r = FreePool.ranked(c);
        assertEquals("groq", r.get(0).id);
        int lastRequired = -1, pollination = -1;
        for (int i = 0; i < r.size(); i++) {
            if (r.get(i).requiresKey) lastRequired = i;
            if (r.get(i).id.equals("pollinations")) pollination = i;
        }
        assertTrue("keyless fallback must come after keyed lines", pollination > lastRequired);
        for (FreePool.Provider p : FreePool.ready(c)) {
            assertTrue(p.id, !p.requiresKey || !FreePool.keyOf(c, p.id).isEmpty());
        }
        assertFalse(FreePool.ready(c).isEmpty());
        assertEquals(13, FreePool.builtin().size());   // 1.9.4：移除了两个零认证、来源不明的开放线路
    }
}
