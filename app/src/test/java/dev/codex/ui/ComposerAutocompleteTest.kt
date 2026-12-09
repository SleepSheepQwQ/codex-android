package dev.codex.ui

import dev.codex.ui.ThreadInfo
import dev.codex.ui.ui.webui.AutocompleteItem
import dev.codex.ui.ui.webui.AutocompleteMatch
import dev.codex.ui.ui.webui.FileSearchItem
import dev.codex.ui.ui.webui.applySuggestion
import dev.codex.ui.ui.webui.matchAutocomplete
import dev.codex.ui.ui.webui.mentionCandidates
import dev.codex.ui.ui.webui.slashCommandCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 动态检查：composer 自动补全的纯逻辑（匹配 / 替换 / 候选目录）。
 * 全部为无 Android 依赖的纯函数，可在 JVM 单元测试中真实执行。
 */
class ComposerAutocompleteTest {

    @Test
    fun match_slash_command_at_eof() {
        val match = matchAutocomplete("/mod")
        assertEquals("slash", match?.type)
        assertEquals("mod", match?.query)
        assertEquals(0, match?.start)
        assertEquals(4, match?.end)
    }

    @Test
    fun match_mention_at_eof() {
        val match = matchAutocomplete("hello @src/M")
        assertEquals("mention", match?.type)
        assertEquals("src/M", match?.query)
        // start 落在 '@' 前一个字符（hello 长度 6，@ 在下标 6）
        assertEquals(6, match?.start)
        assertEquals(12, match?.end)
    }

    @Test
    fun match_returns_null_when_no_token() {
        assertNull(matchAutocomplete("plain text"))
        assertNull(matchAutocomplete("/model and more"))
    }

    @Test
    fun match_empty_mention_at_sign() {
        // "@" 触发 mention 空态（与 web 一致），返回空查询的 mention。
        val match = matchAutocomplete("@")
        assertEquals("mention", match?.type)
        assertEquals("", match?.query)
    }

    @Test
    fun apply_suggestion_replaces_and_adds_trailing_space() {
        // 替换会覆盖 [start,end) 区间："/mod" 整体被 "model " 覆盖，斜杠被移除。
        val match = AutocompleteMatch("slash", "mod", 0, 4)
        val applied = applySuggestion("/mod", match, "model")
        assertEquals("model ", applied.text)
        assertEquals(6, applied.cursor)
    }

    @Test
    fun apply_suggestion_no_extra_space_when_text_follows() {
        // "@src/M" 占下标 6..12，后随空格，无需补空格。
        val match = AutocompleteMatch("mention", "src/M", 6, 12)
        val applied = applySuggestion("hello @src/M world", match, "@src/Main.kt")
        assertEquals("hello @src/Main.kt world", applied.text)
        assertEquals(6 + "@src/Main.kt".length, applied.cursor)
    }

    @Test
    fun slash_catalog_filters_requires_thread_commands() {
        val withoutThreads = slashCommandCatalog(threadsActive = false)
        assertTrue(withoutThreads.any { it.id == "model" })
        assertTrue(withoutThreads.none { it.id == "compact" })
        assertTrue(withoutThreads.none { it.id == "status" })

        val withThreads = slashCommandCatalog(threadsActive = true)
        assertTrue(withThreads.any { it.id == "compact" })
        assertTrue(withThreads.any { it.id == "status" })
    }

    @Test
    fun mention_candidates_choose_project_when_no_thread() {
        val items = mentionCandidates(query = "", threads = emptyList(), files = emptyList(), chooseProject = true)
        assertEquals(1, items.size)
        assertEquals("choose-project", items[0].id)
    }

    @Test
    fun mention_candidates_merges_files_and_tasks_when_query() {
        val threads = listOf(ThreadInfo(id = "t1", title = "Fix bug", updatedAt = 0L, model = null, cwd = "/home/x"))
        val files = listOf(FileSearchItem("file", "src/Main.kt"))
        val items = mentionCandidates(query = "main", threads = threads, files = files, chooseProject = false)
        assertTrue(items.any { it.id == "file:src/Main.kt" })
        // "Fix bug" 不含 main，任务不应出现
        assertTrue(items.none { it.source == "task" })
    }
}
