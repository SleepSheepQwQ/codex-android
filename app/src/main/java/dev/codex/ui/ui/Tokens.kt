package dev.codex.ui.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 唯一的视觉令牌来源。颜色取自 Hermes-Relay 的暗色品牌板，但按 WCAG AA 重新算过：
 * TextTertiary 从 #68647D 提到 #8E8AA8（对 Bg 6.02:1），描边从 0x14FFFFFF 提到 0x26FFFFFF，
 * 因为暗色下相邻面色拉不开，边界只能靠描边承担。
 *
 * 量级收敛：间距只有 4/8/12/16/24，圆角只有 2/8/12，字号只有 12/14/16/18/22。
 * 不要在组件里写字面量。
 */
object Tokens {
    // 背景与表面（三层，够用）
    val Bg = Color(0xFF08090D)
    val Surface = Color(0xFF171A2E)
    val SurfaceHigh = Color(0xFF1E2135)

    // 强调
    val Accent = Color(0xFFAEBFFF)
    val AccentViolet = Color(0xFF8C5CFF)

    // 文字
    val TextPrimary = Color(0xFFF7F6F0)
    val TextSecondary = Color(0xFFA7A4B7)
    val TextTertiary = Color(0xFF8E8AA8)

    // 语义
    val Success = Color(0xFF58D36F)
    val Warning = Color(0xFFF2B14B)
    val Danger = Color(0xFFFF6B78)

    // 描边
    val Hairline = Color(0x26FFFFFF)
    val HairlineStrong = Color(0x33FFFFFF)

    // 形状：2 / 8 / 12 三档
    val RadiusBubble = 8.dp
    val RadiusBubbleTail = 2.dp
    val RadiusCard = 8.dp
    val RadiusChip = 8.dp
    val RadiusField = 8.dp
    val RadiusSheet = 12.dp

    // 间距：4 / 8 / 12 / 16 / 24
    val ScreenPadding = 16.dp
    val BlockGap = 8.dp
    val CardPaddingH = 16.dp
    val CardPaddingV = 12.dp

    // 字号：12 / 14 / 16 / 18 / 22
    val FontMeta = 12.sp
    val FontSmall = 14.sp
    val FontBody = 16.sp
    val FontTitle = 18.sp
    val FontTitleLarge = 22.sp

    val FontSmallLine = 20.sp
    val FontBodyLine = 24.sp
}
