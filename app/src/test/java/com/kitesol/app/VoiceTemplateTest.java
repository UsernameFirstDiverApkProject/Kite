package com.kitesol.app;

import static org.junit.Assert.*;

import android.content.Context;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33, application = App.class)
public class VoiceTemplateTest {
    private Context app;

    @Before public void setUp() {
        app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences(Store.PREF, Context.MODE_PRIVATE).edit().clear().commit();
        Theme.forceNight = null;
        Theme.forceLiquid = null;
    }

    @After public void tearDown() {
        Theme.forceNight = null;
        Theme.forceLiquid = null;
    }

    @Test public void libraryStartsEmptyAndNeverBringsBackBuiltIns() {
        assertTrue(VoiceBank.Library.all(app).isEmpty());
    }

    @Test public void saveHandCraftedTemplateAndUniqueNames() {
        VoiceBank.Tone t = new VoiceBank.Tone();
        t.pitch = 88; t.rate = 105; t.depth = 3; t.clarity = -2; t.brightness = 4;
        t.deMuffle = 35; t.husky = 20; t.space = 40; t.volume = 80;
        VoiceBank.Template a = VoiceBank.Library.save(app, new VoiceBank.Template("", "耳语", t));
        assertNotNull(a);
        assertEquals("耳语", a.name);
        VoiceBank.Template b = VoiceBank.Library.save(app, new VoiceBank.Template("", "耳语", t));
        assertEquals("耳语(2)", b.name);
        assertEquals(2, VoiceBank.Library.all(app).size());
        assertEquals(t.pitch, VoiceBank.Library.find(app, a.id).tone.pitch);
        // 编辑自己时保留原名，不误加序号
        b.tone.space = 10;
        VoiceBank.Template saved = VoiceBank.Library.save(app, b);
        assertEquals("耳语(2)", saved.name);
        assertEquals(10, VoiceBank.Library.find(app, b.id).tone.space);
    }

    @Test public void shareCodeRoundTripAndEmbeddedInMessage() {
        VoiceBank.Tone t = new VoiceBank.Tone();
        t.pitch = 120; t.rate = 90; t.depth = -4; t.brightness = 5; t.husky = 60; t.space = 75;
        VoiceBank.Template src = new VoiceBank.Template("id1", "沙沙的风", t);
        String code = src.shareCode();
        assertTrue(code.startsWith("KITE-VOICE:"));
        VoiceBank.Template parsed = VoiceBank.parseShareCode("朋友发来一段：\n" + code + "\n你导入看看");
        assertNotNull(parsed);
        assertEquals("沙沙的风", parsed.name);
        assertEquals(60, parsed.tone.husky);
        assertEquals(75, parsed.tone.space);

        VoiceBank.Template added = VoiceBank.Library.importCode(app, "xx " + code + " yy");
        assertNotNull(added);
        assertNotEquals(src.id, added.id);
        assertNotNull(VoiceBank.Library.importCode(app, code));
        assertEquals(2, VoiceBank.Library.all(app).size());
        assertEquals("沙沙的风(2)", VoiceBank.Library.all(app).get(1).name);
        assertNull(VoiceBank.Library.importCode(app, "随便一段不是模板的文字"));
        assertNull(VoiceBank.Library.importCode(app, "KITE-VOICE:not-base64!!"));
    }

    @Test public void oldPresetJsonDoesNotResurrect() throws Exception {
        org.json.JSONObject old = new org.json.JSONObject(
                "{\"ids\":[0,1,-1],\"w\":[60,40,0],\"rate\":108,\"pitch\":100,\"on\":true,\"n\":false}");
        VoiceBank.Mix m = VoiceBank.Mix.fromJson(old);
        assertFalse(m.enabled);
        assertFalse(m.neutral);
        assertEquals("未启用", m.describe());
        assertFalse(m.hasTemplate());
    }

    @Test public void newMixJsonRoundTrip() throws Exception {
        VoiceBank.Tone t = new VoiceBank.Tone();
        t.pitch = 112; t.rate = 95; t.clarity = 3; t.depth = -2; t.brightness = 5;
        t.deMuffle = 30; t.husky = 40; t.space = 55; t.volume = 88;
        VoiceBank.Mix m = new VoiceBank.Mix();
        m.apply(new VoiceBank.Template("tid", "我的音色", t));
        VoiceBank.Mix back = VoiceBank.Mix.fromJson(new org.json.JSONObject(m.toJson().toString()));
        assertTrue(back.enabled);
        assertFalse(back.neutral);
        assertEquals("我的音色", back.templateName);
        assertEquals("tid", back.templateId);
        assertEquals(40, back.tone.husky);
        assertEquals(55, back.tone.space);
        assertEquals(m.outPitch(), back.outPitch(), 0.001f);
    }

    @Test public void neutralAndDisabledProduceCleanPlayback() {
        VoiceBank.Tone t = new VoiceBank.Tone();
        t.pitch = 130; t.rate = 140; t.depth = 6; t.husky = 100; t.space = 100; t.volume = 50;
        VoiceBank.Mix m = new VoiceBank.Mix();
        m.apply(new VoiceBank.Template("tid", "重口", t));
        assertTrue(m.outPitch() > 1.2f);
        assertTrue(m.outVolume() < 0.6f);
        m.neutral = true;
        assertEquals(1f, m.outPitch(), 0.0001f);
        assertEquals(1f, m.outRate(), 0.0001f);
        assertEquals(1f, m.outVolume(), 0.0001f);
        assertEquals(0, m.huskyAmount());
        assertEquals(0, m.reverbPreset());
        for (float g : m.eqCurve()) assertEquals(0f, g, 0.0001f);
        m.clear();
        assertEquals("未启用", m.describe());
    }

    @Test public void themeModePersistsAndLiquidDefaultsOff() {
        assertFalse(Theme.liquidEnabled(app));
        assertEquals(Theme.MODE_AUTO, Theme.mode(app));
        Theme.setMode(app, Theme.MODE_DAY);
        assertEquals(Theme.MODE_DAY, Theme.mode(app));
        assertFalse(Theme.of(app).night);
        Theme.setMode(app, Theme.MODE_NIGHT);
        assertTrue(Theme.of(app).night);
        Theme.setMode(app, Theme.MODE_AUTO);
        assertEquals(Theme.MODE_AUTO, Theme.mode(app));
        Theme.setLiquid(app, true);
        assertTrue(Theme.of(app).liquid);
        Theme.setLiquid(app, false);
        assertFalse(Theme.of(app).liquid);
    }

    @Test public void rvcTemplateKeepsPitchAndListsByTemplateName() throws Exception {
        VoiceBank.Tone t = new VoiceBank.Tone();
        VoiceBank.Template rvc = new VoiceBank.Template("rvc1", "纳西妲", t, "rvc_abc");
        rvc.rvcPitch = 3;
        VoiceBank.Template saved = VoiceBank.Library.save(app, rvc);
        assertNotNull(saved);
        VoiceBank.Template back = VoiceBank.Library.find(app, saved.id);
        assertNotNull(back);
        assertEquals("纳西妲", back.name);
        assertEquals("rvc_abc", back.rvcId);
        assertEquals(3, back.rvcPitch);
        assertTrue(back.isRvc());
        VoiceBank.Mix m = new VoiceBank.Mix();
        m.apply(back);
        assertEquals("纳西妲", m.describe());
        assertEquals("纳西妲", VoiceBank.pickerName(m));
        assertEquals(3, m.rvcPitch);
        assertEquals(1f, m.outPitch(), 0.0001f);
        VoiceBank.Mix j = VoiceBank.Mix.fromJson(new org.json.JSONObject(m.toJson().toString()));
        assertEquals(3, j.rvcPitch);
        assertEquals("纳西妲", j.describe());
        assertEquals("纳西妲", VoiceBank.pickerName(j));
        assertTrue(VoiceBank.pickerNote(back).contains("RVC"));
        assertTrue(VoiceBank.pickerNote(back).contains("变调 +3"));
        // 声道参数写回模板 JSON 后仍保留
        back.rvcPitch = -5;
        VoiceBank.Template saved2 = VoiceBank.Library.save(app, back);
        assertEquals(-5, VoiceBank.Library.find(app, saved2.id).rvcPitch);
    }

    @Test public void voiceOverlayUsesBlueSmallTextOnLightButSilverBlueOnDark() {
        Theme.setLiquid(app, false);
        Theme.setMode(app, Theme.MODE_DAY);
        Theme light = Theme.of(app).overlay();
        assertFalse(light.overlay);
        assertTrue(android.graphics.Color.blue(light.sub) > android.graphics.Color.red(light.sub));
        assertTrue(android.graphics.Color.blue(light.faint) > android.graphics.Color.red(light.faint));
        Theme.setMode(app, Theme.MODE_NIGHT);
        Theme dark = Theme.of(app).overlay();
        assertTrue(dark.overlay);
        assertEquals(0xFF8BE0FF, dark.accent);
        Theme.setMode(app, Theme.MODE_AUTO);
    }
}
