package dev.codex.ui

import dev.codex.ui.ui.webui.WebuiStrings
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 动态检查：纯 JVM 单元测试，真实执行 i18n 字符串逻辑。
 * 覆盖用户可见文案的中/英切换，确保界面文案在两种语言下都正确。
 */
class StringsTest {
    @Test
    fun tr_picks_chinese_by_default() {
        val strings = WebuiStrings(english = false)
        assertEquals("请求审批", strings.requestApproval)
        assertEquals("开启完全访问权限？", strings.turnOnFullAccess)
    }

    @Test
    fun tr_picks_english_when_enabled() {
        val strings = WebuiStrings(english = true)
        assertEquals("Ask for approval", strings.requestApproval)
        assertEquals("Turn on Full access?", strings.turnOnFullAccess)
    }

    @Test
    fun tr_returns_first_argument_when_not_english() {
        val strings = WebuiStrings(english = false)
        assertEquals("中文", strings.tr("中文", "English"))
    }

    @Test
    fun tr_returns_second_argument_when_english() {
        val strings = WebuiStrings(english = true)
        assertEquals("English", strings.tr("中文", "English"))
    }
}
