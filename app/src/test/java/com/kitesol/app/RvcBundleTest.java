package com.kitesol.app;

import static org.junit.Assert.*;

import android.content.Context;
import android.net.Uri;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, application = App.class)
public class RvcBundleTest {
    private Context app;

    @Before public void setUp() {
        app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).edit().clear().commit();
        rm(new File(app.getFilesDir(), "rvc_voices"));
        Theme.forceNight = null;
        Theme.forceLiquid = null;
    }

    private void rm(File f) {
        if (f == null || !f.exists()) return;
        File[] ks = f.listFiles();
        if (ks != null) for (File k : ks) rm(k);
        f.delete();
    }

    private File makeZip(String name, String[]... groups) throws Exception {
        File zf = new File(app.getCacheDir(), name);
        zf.delete();
        ZipOutputStream z = new ZipOutputStream(new FileOutputStream(zf));
        byte[] model = new byte[600_000];
        for (String[] g : groups) {
            String dir = g[0], display = g[1], extra = g[2];
            String modelName = g.length > 3 ? g[3] : "model_stream_qdq.onnx";
            String json = "{\"name\":\"" + display + "\",\"author\":\"tester\",\"desc\":\"RVC v2 40k→48k 流式\","
                    + "\"outFrames\":35,\"embChannels\":768" + extra + "}";
            z.putNextEntry(new ZipEntry(dir + "/info.json"));
            z.write(json.getBytes(StandardCharsets.UTF_8));
            z.closeEntry();
            z.putNextEntry(new ZipEntry(dir + "/" + modelName));
            z.write(model);
            z.closeEntry();
        }
        z.close();
        return zf;
    }

    @Test public void bundleImportsAllVoicesAtOnce() throws Exception {
        File zip = makeZip("bundle.zip",
                new String[]{"原神-芙宁娜", "芙宁娜", ""},
                new String[]{"崩铁-流萤", "流萤", ""});
        List<VoiceBank.Template> got = RvcImporter.importAll(app, Uri.fromFile(zip));
        assertEquals(2, got.size());
        assertEquals("芙宁娜", got.get(0).name);
        assertEquals("流萤", got.get(1).name);
        assertEquals(2, VoiceBank.Library.all(app).size());
        for (VoiceBank.Template t : got) {
            assertNotNull(t.rvcId); assertFalse(t.rvcId.isEmpty());
            File model = new File(new File(app.getFilesDir(), "rvc_voices"), t.rvcId + "/model.onnx");
            assertTrue(model.isFile());
            assertEquals(600_000L, model.length());
            assertTrue(t.rvcNote.contains("tester"));
        }
        // 同名再导一次，自动变成 芙宁娜(2) 不覆盖旧模型
        List<VoiceBank.Template> again = RvcImporter.importAll(app, Uri.fromFile(zip));
        assertEquals("芙宁娜(2)", again.get(0).name);
        assertEquals(4, VoiceBank.Library.all(app).size());
    }

    @Test public void singleZipStillImportsOne() throws Exception {
        File zip = makeZip("single.zip", new String[]{"诗梦", "诗梦", ""});
        List<VoiceBank.Template> got = RvcImporter.importAll(app, Uri.fromFile(zip));
        assertEquals(1, got.size());
        assertEquals("诗梦", got.get(0).name);
    }

    @Test public void bundleSkipsIncompatibleV1Group() throws Exception {
        File zip = makeZip("mixed.zip",
                new String[]{"v1", "旧模型", ",\"embChannels\":256"},
                new String[]{"v2", "可用模型", ""});
        // 上面 extra 会重复 embChannels，换成覆盖写法单独造一个
        rm(zip);
        zip = new File(app.getCacheDir(), "mixed.zip");
        ZipOutputStream z = new ZipOutputStream(new FileOutputStream(zip));
        byte[] model = new byte[600_000];
        String[] dirs = {"v1", "v2"};
        String[] okJson = {
                "{\"name\":\"旧模型\",\"embChannels\":256,\"outFrames\":35}",
                "{\"name\":\"可用模型\",\"embChannels\":768,\"outFrames\":35}"};
        for (int i = 0; i < 2; i++) {
            z.putNextEntry(new ZipEntry(dirs[i] + "/info.json"));
            z.write(okJson[i].getBytes(StandardCharsets.UTF_8));
            z.closeEntry();
            z.putNextEntry(new ZipEntry(dirs[i] + "/m_stream_qdq.onnx"));
            z.write(model);
            z.closeEntry();
        }
        z.close();
        List<VoiceBank.Template> got = RvcImporter.importAll(app, Uri.fromFile(zip));
        assertEquals(1, got.size());
        assertEquals("可用模型", got.get(0).name);
    }

    @Test public void b50FileSets55OutFrames() throws Exception {
        File zip = makeZip("b50.zip",
                new String[]{"b50only", "省电档", "", "x_stream_b50_qdq.onnx"});
        List<VoiceBank.Template> got = RvcImporter.importAll(app, Uri.fromFile(zip));
        assertEquals(1, got.size());
        String info = read(new File(new File(app.getFilesDir(), "rvc_voices"), got.get(0).rvcId + "/info.json"));
        assertTrue(info.contains("\"outFrames\":55"));
    }

    private String read(File f) throws Exception {
        byte[] b = new byte[(int) f.length()];
        java.io.FileInputStream in = new java.io.FileInputStream(f);
        int r = in.read(b);
        in.close();
        return new String(b, 0, r, StandardCharsets.UTF_8);
    }
}