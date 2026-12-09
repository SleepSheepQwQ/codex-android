package dev.codex.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import dev.codex.ui.ui.webui.WebuiApp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 动态检查：Compose UI 冒烟测试（Robolectric 在 JVM 上提供 Android 环境）。
 * 覆盖核心界面骨架，确保主界面可渲染、无崩溃。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ComposerTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Composable
    private fun webuiApp(onPickPermission: (String) -> Unit = {}) =
        WebuiApp(
            blocks = emptyList(),
            connected = true,
            busy = false,
            status = "",
            threadTitle = "测试任务",
            threadPath = "",
            modelLabel = "模型",
            effortLabel = "",
            permissionLabel = "请求审批",
            models = emptyList(),
            input = "",
            onInput = {},
            onSend = {},
            onStop = {},
            onNewTask = {},
            onPickModel = {},
            onPickEffort = {},
            onPickPermission = onPickPermission,
            onOpenThreads = {},
        )

    @Test
    fun app_shell_renders() {
        composeRule.setContent { webuiApp() }
        composeRule.onNodeWithText("测试任务").assertIsDisplayed()
    }

    @Test
    fun full_access_confirm_dialog_does_not_show_on_launch() {
        // 回归：启动时不应弹出完全访问确认弹窗（此前会卡死界面）。
        composeRule.setContent { webuiApp() }
        composeRule.onAllNodesWithText("开启完全访问权限？").assertCountEquals(0)
    }
}
