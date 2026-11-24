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
    primary = Tokens.Accent,
    onPrimary = Tokens.Bg,
    secondary = Tokens.Link,
    onSecondary = Tokens.Bg,
    background = Tokens.Bg,
    onBackground = Tokens.Text,
    surface = Tokens.Surface,
    onSurface = Tokens.Text,
    surfaceVariant = Tokens.SurfaceHigh,
    onSurfaceVariant = Tokens.Muted,
    outline = Tokens.Border,
    error = Tokens.Danger,
    onError = Tokens.Bg,
)

@Composable
fun CodexTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        typography = Typography(),
        content = content,
    )
}
