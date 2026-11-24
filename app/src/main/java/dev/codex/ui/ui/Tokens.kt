package dev.codex.ui.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 视觉令牌，全部取自 Hermes-Relay 的 BrandPalette（暗色）与 Type.kt：
 * 深底、低饱和紫蓝强调、等宽字做元数据语音。
 * 任何组件都必须用这里的常量，不要写字面量，保证整体一致。
 */
object Tokens {
    // 背景层（越往下越亮）
    val Bg = Color(0xFF08090D)
    val BgDeep = Color(0xFF05060A)
    val Surface = Color(0xFF121426)
    val SurfaceHigh = Color(0xFF191B31)
    val SurfaceHighest = Color(0xFF22243C)

    // 强调
    val Accent = Color(0xFFAEBFFF)        // 淡蓝，主强调
    val AccentViolet = Color(0xFF8C5CFF)  // 紫，渐变尾部

    // 文字
    val TextPrimary = Color(0xFFF7F6F0)
    val TextSecondary = Color(0xFFA7A4B7)
    val TextTertiary = Color(0xFF68647D)

    // 语义
    val Success = Color(0xFF58D36F)
    val Warning = Color(0xFFF2B14B)
    val Danger = Color(0xFFFF6B78)

    // 描边：都用低透明度白，不要纯色线
    val Hairline = Color(0x14FFFFFF)
    val HairlineStrong = Color(0x26FFFFFF)

    // 形状：方正、小圆角，卡片靠 1dp 描边区分，而不是靠大圆角
    val RadiusBubble = 10.dp
    val RadiusBubbleTail = 2.dp
    val RadiusCard = 8.dp
    val RadiusChip = 8.dp
    val RadiusField = 10.dp

    // 间距：8dp 网格
    val ScreenPadding = 16.dp
    val BlockGap = 8.dp
    val CardPaddingH = 12.dp
    val CardPaddingV = 10.dp

    // 字号（对应 Hermes Type.kt 的角色）
    val FontBody = 16.sp        // bodyLarge 16/24
    val FontBodyLine = 24.sp
    val FontSmall = 14.sp       // bodyMedium 14/20
    val FontSmallLine = 20.sp
    val FontMeta = 12.sp        // labelSmall 等宽
    val FontTitle = 16.sp       // titleMedium 16/24 Bold
    val FontTitleLarge = 22.sp  // titleLarge 22/28 Bold

    // 动画时长（Hermes 的 AccessibleMotion 节奏）
    const val FastMs = 120
    const val NormalMs = 220
    const val SlowMs = 360
}
