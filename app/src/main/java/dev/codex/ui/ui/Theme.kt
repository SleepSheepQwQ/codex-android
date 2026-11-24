package dev.codex.ui.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * 只有一套方案：暗色。
 *
 * 曾经同时存在 Light 分支，而所有组件都按暗色令牌写死前景色，系统是浅色模式时
 * 就变成白底白字（对比度 1.02:1）。不要再加第二套配色；要改颜色请改 Tokens。
 */
private val DarkScheme = darkColorScheme(
    primary = Color(0xFFAEBFFF),
    onPrimary = Color(0xFF08090D),
    secondary = Color(0xFF8C5CFF),
    onSecondary = Color(0xFF08090D),
    background = Color(0xFF08090D),
    onBackground = Color(0xFFF7F6F0),
    surface = Color(0xFF171A2E),
    onSurface = Color(0xFFF7F6F0),
    surfaceVariant = Color(0xFF1E2135),
    onSurfaceVariant = Color(0xFFA7A4B7),
    outline = Color(0x33FFFFFF),
    error = Color(0xFFFF6B78),
    onError = Color(0xFF08090D),
)

@Composable
fun CodexTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        typography = Typography(),
        content = content,
    )
}
