package dev.codex.ui.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 结构化设计系统（Swiss / terminal 风格）。
 *
 * 三条数学规则，所有数值都从它们派生：
 *   1. 网格：一切间距是 4dp 的整数倍。
 *   2. 字号：base 13sp × 1.2^k → 11 / 13 / 15 / 18 / 22。
 *   3. 行高：字号 + 8（沿用 webui 的 `line-height = font-size + 8`）。
 *
 * 视觉上只用三样东西：底色、1dp 线条、等宽字。没有渐变、没有阴影、没有大圆角。
 * 层级靠「线」和「缩进」表达，不靠色块堆叠。
 */
object Tokens {

    /* ---------------- 颜色：4 层灰 + 1 强调 ---------------- */

    val Bg = Color(0xFF0A0A0A)          // 页面
    val Surface = Color(0xFF111111)     // 卡片 / 面板
    val SurfaceHigh = Color(0xFF171717) // 选中行 / 代码块
    val Line = Color(0xFF222222)        // 常规分隔线
    val LineStrong = Color(0xFF333333)  // 卡片边框 / 重点分隔

    val TextPrimary = Color(0xFFE6E6E6)   // 对 Bg 14.6:1
    val TextSecondary = Color(0xFF9A9A9A) // 6.4:1
    val TextTertiary = Color(0xFF7A7A7A)  // 4.6:1（仅元数据，刚好过 AA）

    val Accent = Color(0xFF7A9EFF)
    val Success = Color(0xFF4ADE80)
    val Warning = Color(0xFFF5A524)
    val Danger = Color(0xFFF87171)

    /* ---------------- 形状：直角 ---------------- */

    val RadiusBubble = 2.dp   // 仅用户消息保留 2dp，避免与卡片混淆
    val RadiusBubbleTail = 0.dp
    val RadiusCard = 0.dp
    val RadiusChip = 2.dp
    val RadiusField = 2.dp
    val RadiusSheet = 0.dp

    /* ---------------- 间距：4 的倍数 ---------------- */

    val S1 = 4.dp
    val S2 = 8.dp
    val S3 = 12.dp
    val S4 = 16.dp
    val S6 = 24.dp
    val S8 = 32.dp

    val ScreenPadding = 16.dp
    val BlockGap = 8.dp
    val CardPaddingH = 12.dp
    val CardPaddingV = 10.dp
    val RowHeight = 32.dp      // 列表行 / 卡头统一高度

    /* ---------------- 字号：13 × 1.2^k ---------------- */

    val FontMicro = 11.sp   // 极小元数据
    val FontMeta = 12.sp    // 元数据（时间、状态、路径）
    val FontSmall = 13.sp   // 次要正文
    val FontBody = 15.sp    // 正文
    val FontTitle = 18.sp   // 区块标题
    val FontDisplay = 22.sp // 页面标题

    /* ---------------- 行高：字号 + 8 ---------------- */

    val LineMicro = 19.sp
    val LineMeta = 20.sp
    val LineSmall = 21.sp
    val LineBody = 23.sp
    val LineTitle = 26.sp
    val LineDisplay = 30.sp

    /* ---------------- 线：颜色与宽度分开 ---------------- */

    val Line = Color(0xFF222222)
    val LineStrong = Color(0xFF333333)

    /** 线宽（Dp）。注意与颜色区分：颜色用 Line / LineStrong。 */
    val Stroke = 1.dp
    val RuleThick = 2.dp   // 左侧竖线（引用 / 用户消息）

    /* ---------------- 兼容别名（旧引用） ---------------- */

    val Hairline = Line
    val HairlineStrong = LineStrong
    val AccentViolet = Color(0xFF9E7BFF)
    val FontBodyLine = LineBody
    val FontSmallLine = LineSmall
}
