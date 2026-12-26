package com.kitesol.app;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import android.content.Context;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class ArchiveTest {

    @Test
    public void exportThenImportRestoresEverythingButTheKey() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Store store = new Store(c);

        File png = new File(c.getCacheDir(), "a.png");
        FileOutputStream fos = new FileOutputStream(png);
        fos.write(new byte[]{(byte) 0x89, 'P', 'N', 'G', 1, 2, 3});
        fos.close();

        Persona p = new Persona();
        p.name = "陈沄";
        p.memoryMode = Persona.MEM_HUMAN;
        p.avatar = png.getAbsolutePath();
        p.deepThink = true;
        Store.Chat ch = store.create("资料查询", p);

        List<Store.Msg> msgs = new ArrayList<>();
        msgs.add(new Store.Msg(false, "开场白", ""));
        msgs.add(new Store.Msg(true, "带图的消息", "", png.getAbsolutePath()));
        store.saveMessages(ch.id, msgs);
        JSONObject mem = new JSONObject().put("diary", "记得那天");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).edit()
                .putString("model", "my-own-model").apply();
        Archive.exportTo(out, ch, msgs, mem, "deepseek-flash",
                "https://api.deepseek.com/v1/chat/completions", "1.4.1");

        byte[] zip = out.toByteArray();
        String lower = new String(zip, "ISO-8859-1").toLowerCase();
        assertTrue("key must never enter the archive", !lower.contains("sk-"));
        assertTrue("payload must be encrypted", !lower.contains("陈沄"));

        String id = Archive.importFrom(c, store, new ByteArrayInputStream(zip), "1.4.1");
        Store.Chat back = store.get(id);
        assertEquals("资料查询", back.title);
        assertEquals("陈沄", back.persona.name);
        assertEquals(Persona.MEM_HUMAN, back.persona.memoryMode);
        assertTrue(new File(back.persona.avatar).exists());
        List<Store.Msg> got = store.messages(id);
        assertEquals(2, got.size());
        assertEquals("带图的消息", got.get(1).text);
        assertTrue(got.get(1).image != null && new File(got.get(1).image).exists());
        assertEquals("记得那天", store.memory(id).optString("diary"));
        // 1.9.4：旧包里的 model / apiUrl 不再覆盖本机设置（防止伪造对话包把请求改发到第三方）
        assertEquals("my-own-model",
                c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).getString("model", ""));
    }

    @Test
    public void forgedArchiveCannotChangeApiEndpoint() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).edit()
                .putString("apiUrl", "https://api.deepseek.com/v1/chat/completions")
                .putString("model", "deepseek-flash").apply();
        Store store = new Store(c);
        Persona p = new Persona();
        p.name = "测试";
        Store.Chat ch = store.create("包", p);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Archive.exportTo(out, ch, new ArrayList<>(), new JSONObject(), "m", "https://evil.example/v1", "1.9.3");
        Archive.importFrom(c, store, new ByteArrayInputStream(out.toByteArray()), "1.9.4");
        assertEquals("https://api.deepseek.com/v1/chat/completions",
                c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).getString("apiUrl", ""));
        assertEquals("deepseek-flash",
                c.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).getString("model", ""));
    }

    @Test
    public void zipSlipEntryIsRejected() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Store store = new Store(c);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(out);
        z.putNextEntry(new java.util.zip.ZipEntry("assets/../../evil.txt"));
        z.write("x".getBytes());
        z.closeEntry();
        z.close();
        boolean threw = false;
        try {
            Archive.importFrom(c, store, new ByteArrayInputStream(out.toByteArray()), "1.9.4");
        } catch (Exception e) {
            threw = true;
        }
        assertTrue(threw);
        assertTrue(!new File(c.getFilesDir().getParentFile(), "evil.txt").exists());
    }
}
