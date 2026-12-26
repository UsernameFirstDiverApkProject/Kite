package com.kitesol.app;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.List;

import static org.junit.Assert.assertEquals;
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
                + "- 1.9.4 是最后一个兼容旧对话包的版本\n\n"
                + "## 校验值\n"
                + "SHA-256: abcdef0123\n";
        List<String> notes = UpdateChecker.parseNotes(body);
        assertEquals(2, notes.size());
        assertEquals("新增启动自动检测更新，弹框与软件 UI 同款", notes.get(0));
        assertEquals("1.9.4 是最后一个兼容旧对话包的版本", notes.get(1));
    }

    @Test
    public void emptyBodyGivesNoNotes() {
        assertTrue(UpdateChecker.parseNotes("").isEmpty());
        assertTrue(UpdateChecker.parseNotes(null).isEmpty());
    }
}
