package com.kitesol.app;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class UpdateCheckTest {

    @Test
    public void versionComparison() {
        assertTrue(UpdateChecker.compare("1.9.4", "1.9.3") > 0);
        assertTrue(UpdateChecker.compare("1.10.0", "1.9.9") > 0);
        assertTrue(UpdateChecker.compare("1.9.4", "1.9.4") == 0);
        assertTrue(UpdateChecker.compare("1.9.3", "1.9.4") < 0);
        assertTrue(UpdateChecker.compare("2.0", "1.9.9") > 0);
    }

    @Test
    public void releaseNotesComeFromBulletList() {
        String body = "## 更新内容\n"
                + "- 新增启动自动检测更新，弹框与软件 UI 同款\n"
                + "- 1.9.4 是最后一个导出的对话包可被旧版本导入的版本\n\n"
                + "## 校验值\n"
                + "SHA-256: abcdef0123\n";
        List<String> notes = UpdateChecker.parseNotes(body);
        assertEquals(2, notes.size());
        assertEquals("新增启动自动检测更新，弹框与软件 UI 同款", notes.get(0));
        assertEquals("1.9.4 是最后一个导出的对话包可被旧版本导入的版本", notes.get(1));
    }

    @Test
    public void emptyBodyGivesNoNotes() {
        assertTrue(UpdateChecker.parseNotes("").isEmpty());
        assertTrue(UpdateChecker.parseNotes(null).isEmpty());
    }

    @Test
    public void shaLineIsParsedFromReleaseBody() {
        String hex = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
        String body = "## 校验值\nKite-1.9.5.apk SHA-256：`" + hex + "`\n"
                + "签名证书 SHA-256：`ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff`\n";
        assertEquals(hex, UpdateChecker.expectedSha(body));
        assertEquals("", UpdateChecker.expectedSha("## 更新内容\n- 没有校验行\n"));
        assertEquals("", UpdateChecker.expectedSha(null));
    }

    @Test
    public void onlyPlainSemverTagsCount() {
        assertTrue(UpdateChecker.isReleaseTag("v1.9.5"));
        assertTrue(UpdateChecker.isReleaseTag("1.9.5"));
        assertFalse(UpdateChecker.isReleaseTag("v1.9.5-rc1"));
        assertFalse(UpdateChecker.isReleaseTag("v1.10"));
        assertFalse(UpdateChecker.isReleaseTag("nightly"));
        assertFalse(UpdateChecker.isReleaseTag(null));
    }
}
