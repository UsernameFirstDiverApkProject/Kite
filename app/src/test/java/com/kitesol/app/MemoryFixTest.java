package com.kitesol.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, application = App.class)
public class MemoryFixTest {

    private Store.Chat chat(Context c, Persona p, String title) {
        Store s = new Store(c);
        Store.Chat ch = s.create(title, p);
        s.savePersona(ch.id, p);
        return ch;
    }

    private void talk(Store s, String id, int count, int len) {
        List<Store.Msg> msgs = s.messages(id);
        for (int i = 0; i < count; i++) {
            StringBuilder sb = new StringBuilder("第" + i + "句：");
            while (sb.length() < len) sb.append("今天说的话");
            msgs.add(new Store.Msg(i % 2 == 0, sb.toString(), ""));
        }
        s.saveMessages(id, msgs);
    }

    @Test
    public void humanMemoryDoesNotBlurBeforeThreshold() {
        Context c = RuntimeEnvironment.getApplication();
        Store s = new Store(c);
        Persona p = new Persona();
        p.memoryMode = Persona.MEM_HUMAN;
        Store.Chat ch = chat(c, p, "人类记忆测试");
        talk(s, ch.id, 8, 60); // 约 500 字

        Memory.afterTurn(s, ch.id, p, null);
        JSONObject m = s.memory(ch.id);
        JSONArray nodes = m.optJSONArray("nodes");
        assertNotNull(nodes);
        assertTrue(nodes.length() > 0);
        for (int i = 0; i < nodes.length(); i++) {
            double score = nodes.optJSONObject(i).optDouble("s", 0);
            assertTrue("保底前不该变淡，实际 " + score, score >= 0.8);
        }
        assertTrue(m.optInt("pend", 0) > 0);
        assertEquals(0, m.optInt("mark", 0));

        String block = Memory.block(s, ch.id, p);
        assertTrue(block.contains("第0句"));
    }

    @Test
    public void humanMemoryBlursOnceAfterThreshold() {
        Context c = RuntimeEnvironment.getApplication();
        Store s = new Store(c);
        Persona p = new Persona();
        p.memoryMode = Persona.MEM_HUMAN;
        Store.Chat ch = chat(c, p, "人类记忆保底");
        talk(s, ch.id, 30, 220); // 6600 字，越过 5000 保底

        Memory.afterTurn(s, ch.id, p, null);
        JSONObject m = s.memory(ch.id);
        assertEquals("触发一次后计数归零", 0, m.optInt("pend", 0));
        assertTrue("应记下压缩位置", m.optInt("mark", 0) > 0);
        JSONArray nodes = m.optJSONArray("nodes");
        boolean faded = false;
        for (int i = 0; i < nodes.length(); i++) {
            if (nodes.optJSONObject(i).optDouble("s", 1) < 0.8) faded = true;
        }
        assertTrue("保底后应做一次精简模糊", faded);
    }

    @Test
    public void diaryKeepsEverythingBeforeThreshold() {
        Context c = RuntimeEnvironment.getApplication();
        Store s = new Store(c);
        Persona p = new Persona();
        p.memoryMode = Persona.MEM_DIARY;
        Store.Chat ch = chat(c, p, "日记测试");
        talk(s, ch.id, 10, 100);

        Memory.afterTurn(s, ch.id, p, null);
        JSONObject m = s.memory(ch.id);
        assertEquals("没到 5000 字不该压缩", "", m.optString("sum", ""));
        assertTrue(m.optInt("pend", 0) >= 1000);
        assertEquals(0, m.optInt("mark", 0));
    }

    @Test
    public void healthMarksAndDiagnosis() {
        Context c = RuntimeEnvironment.getApplication();
        Store s = new Store(c);
        Persona p = new Persona();
        p.memoryMode = Persona.MEM_DIARY;
        Store.Chat ch = chat(c, p, "字符测试");
        Health.start(s, ch.id);
        talk(s, ch.id, 20, 100); // 2000 字，应埋 0/700/1400 三个字符

        Health.grow(s, ch.id);
        Health.Result r = Health.diagnose(s, ch.id);
        assertEquals(3, r.total);
        assertEquals(3, r.alive);
        assertEquals(100, r.percent);

        Health.diaryCompressed(s, ch.id, 0, 1500);
        Health.Result after = Health.diagnose(s, ch.id);
        assertTrue(after.alive < after.total);
        assertTrue(after.percent < 100);

        Health.record(s, ch, p, after);
        assertEquals(1, Health.history(c, ch.id).size());
        assertEquals(0, Health.history(c, "another").size());
    }

    @Test
    public void pendingPersonaIsIsolated() {
        Context c = RuntimeEnvironment.getApplication();
        Store s = new Store(c);
        Persona a = new Persona(); a.name = "A";
        Persona b = new Persona(); b.name = "B";
        Store.Chat ca = chat(c, a, "A对话");
        Store.Chat cb = chat(c, b, "B对话");

        Persona draft = a.copy();
        draft.name = "A改";
        s.savePendingPersona(ca.id, draft);
        assertTrue(s.hasPending(ca.id));
        assertFalse(s.hasPending(cb.id));
        assertEquals("A", s.get(ca.id).persona.name);
        assertEquals("A改", s.pendingPersona(ca.id).name);

        Persona merged = Store.merge(s.get(ca.id).persona, s.pendingPersona(ca.id));
        assertEquals("A改", merged.name);
    }
}
