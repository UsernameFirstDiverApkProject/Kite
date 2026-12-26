package com.kitesol.app;

import android.content.Context;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, application = App.class)
public class CoreTest {

    @Test
    public void personasAreIsolated() {
        Context c = RuntimeEnvironment.getApplication();
        Store s = new Store(c);

        Persona a = new Persona();
        a.name = "见夏"; a.textPlay = true; a.memoryMode = Persona.MEM_BRUTE; a.thinkOn = true;
        Persona b = new Persona();
        b.name = "沈层"; b.textPlay = false; b.memoryMode = Persona.MEM_HUMAN; b.deepThink = false;

        Store.Chat ca = s.create("对话A", a);
        Store.Chat cb = s.create("对话B", b);
        s.savePersona(ca.id, a);
        s.savePersona(cb.id, b);

        assertTrue(s.get(ca.id).persona.textPlay);
        assertFalse(s.get(cb.id).persona.textPlay);
        assertEquals(Persona.MEM_HUMAN, s.get(cb.id).persona.memoryMode);
        assertFalse(s.get(cb.id).persona.deepThink);
        assertEquals(0, s.messages(cb.id).size());

        String pa = Prompt.build(s.get(ca.id).persona, null, "【记忆方式：暴力记忆】", true);
        String pb = Prompt.build(s.get(cb.id).persona, null, "【记忆方式：人类式记忆】", false);
        assertTrue(pa.contains("文字 play】每条回复都要先用中文圆括号"));
        assertTrue(pb.contains("【文字 play】关闭"));
        assertTrue(pa.contains("【深度思考】"));
        assertFalse(pb.contains("【深度思考】"));
    }

    @Test
    public void diaryCompressesAt5000AndResets() {
        Context c = RuntimeEnvironment.getApplication();
        Store s = new Store(c);
        s.raw().edit().clear().apply();
        Persona p = new Persona();
        p.name = "见夏";
        p.memoryMode = Persona.MEM_DIARY;
        Store.Chat chat = s.create("日记", p);

        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 300; i++) big.append("今天又在下雨，我把伞放在门口，想着你也许会来。");
        s.append(chat.id, new Store.Msg(true, big.toString(), ""));
        s.append(chat.id, new Store.Msg(false, "（把伞往门边挪了挪）放着吧，反正我也不出门。", ""));

        Memory.afterTurn(s, chat.id, s.get(chat.id).persona, null);
        JSONObject mem = s.memory(chat.id);
        assertEquals(0, mem.optInt("pend", 0));
        assertTrue(mem.optString("sum").length() > 0);
        System.out.println("SUM=" + mem.optString("sum"));
    }

    @Test
    public void humanMemoryKeepsImportantFadesTrivia() {
        Context c = RuntimeEnvironment.getApplication();
        Store s = new Store(c);
        s.raw().edit().clear().apply();
        Persona p = new Persona();
        p.name = "见夏";
        p.memoryMode = Persona.MEM_HUMAN;
        Store.Chat chat = s.create("人类", p);

        s.append(chat.id, new Store.Msg(true, "今天中午吃的是楼下的面，汤有点咸。", ""));
        Memory.afterTurn(s, chat.id, p, null);
        s.append(chat.id, new Store.Msg(true, "那次在山崖边你拉住我，我答应过以后不再一个人走那条路。", ""));
        for (int i = 0; i < 14; i++) Memory.afterTurn(s, chat.id, p, null);

        String block = Memory.block(s, chat.id, p);
        System.out.println(block);
        assertTrue(block.contains("山崖") || block.contains("答应"));
        assertTrue(block.contains("模糊") || block.contains("大概") || block.contains("隐约"));
    }

    @Test
    public void bruteMemoryCountsEverything() {
        Context c = RuntimeEnvironment.getApplication();
        Store s = new Store(c);
        s.raw().edit().clear().apply();
        Persona p = new Persona();
        p.name = "见夏";
        p.memoryMode = Persona.MEM_BRUTE;
        Store.Chat chat = s.create("暴力", p);
        s.append(chat.id, new Store.Msg(true, "嗯。", ""));
        String st = Memory.status(s, chat.id, p);
        assertTrue(st.contains("逐字记录"));
    }
}
