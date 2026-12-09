package dev.codex.ui.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 从 codex-webui/public/style.css 直接翻译的令牌。
 * 取值来源：@media(prefers-color-scheme:dark) 的 --app-* 变量 + 移动端 max-width:720px 覆盖。
 *
 * 不做任何"设计改动"，CSS 写多少就是多少。
 */
object Tokens {

    /* ---------- 颜色：--app-* 深色主题 ---------- */

    val Bg = Color(0xFF181818)            // --app-main
    val Sidebar = Color(0xFF202020)       // --app-sidebar
    val Surface = Color(0xFF242424)       // --app-input / --surface
    val SurfaceHigh = Color(0xFF2B2B2B)   // --surface-raised
    val SurfaceHover = Color(0xFF303030)  // --surface-hover
    val Hover = Color(0x0EFFFFFF)         // rgba(255,255,255,.055)
    val Border = Color(0x0EFFFFFF)        // --app-border
    val BorderStrong = Color(0x16FFFFFF)  // --app-border-default (.085)
    val Fog = Color(0x06FFFFFF)           // --app-fog (.025)

    val Text = Color(0xFFF2F2F2)          // --app-text
    val TextStrong = Color(0xFFFFFFFF)
    val Muted = Color(0xFFAAAAAA)         // --muted
    val Faint = Color(0xFF737373)         // --faint

    val Accent = Color(0xFFE7E7E7)
    val Link = Color(0xFF9BB9E5)          // --app-link
    val Success = Color(0xFF75AD8C)       // --app-success
    val Warning = Color(0xFFD7A95E)
    val Danger = Color(0xFFD17770)        // --app-danger

    /** 代码块底（.message-text pre 的 #111）。 */
    val CodeBg = Color(0xFF111111)
    /** 用户消息底：color-mix(--app-text 5%, transparent)。 */
    val UserBubbleBg = Color(0x0DF2F2F2)
    /** 审批命令底（.approval-command code 的 #151515）。 */
    val CommandBg = Color(0xFF151515)
    /** 发送按钮（.send-button 的 #ececec）。 */
    val SendButtonBg = Color(0xFFECECEC)

    /* ---------- 字号：CSS px 直译 ---------- */

    val FontBody = 13.sp        // --codex-chat-font-size
    val FontCode = 12.sp        // --codex-chat-code-font-size
    val FontComposer = 14.sp    // .composer textarea
    val FontRow = 14.sp         // .sidebar-row / .thread-name（覆盖后）
    val FontTitle = 11.sp       // .activity-summary
    val FontMeta = 10.5.sp      // .activity-name / .assistant-header
    val FontTiny = 9.5.sp       // .activity-detail / .context-label
    val FontCaption = 9.sp      // .composer-caption
    val FontH1 = 24.sp
    val FontH2 = 20.sp
    val FontH3 = 17.sp
    val FontH5 = 15.sp

    /* ---------- 行高 ---------- */

    val LineBody = 21.sp        // calc(13px + 8px)
    val LineCode = 20.sp        // 12px/20px
    val LineComposer = 20.sp    // 14 * 1.45
    val LineH3 = 22.sp
    val LineH5 = 20.sp
    val LineQuote = 24.sp

    /* ---------- 圆角 ---------- */

    val RadiusUserBubble = 16.dp   // .user-message
    val RadiusComposer = 22.dp     // .composer
    val RadiusCode = 9.dp          // .message-text pre
    val RadiusRow = 7.dp           // .activity-item
    val RadiusButton = 8.dp        // .utility-button / .select-button
    val RadiusSidebarRow = 10.dp   // .sidebar-row / .thread-item
    val RadiusApproval = 24.dp     // .approval-card
    val RadiusPill = 9999.dp       // .approval-actions button

    /* ---------- 间距：移动端 media query ---------- */

    val ConversationPadH = 13.dp   // .conversation padding 22px 13px 18px
    val ConversationPadTop = 22.dp
    val ConversationPadBottom = 18.dp
    val ItemGap = 16.dp           // --conversation-item-gap
    val GroupGap = 4.dp           // --conversation-grouped-item-gap

    /* ---------- 高度 ---------- */

    val TopbarH = 46.dp
    val RowH = 30.dp
    val ActivityH = 34.dp
    val ComposerFooterH = 43.dp
    val ButtonH = 30.dp
    val SendButton = 32.dp
    val IconButton = 32.dp
    val ComposerMinH = 62.dp   // .composer textarea 手机断点最终值 62px

    /* ---------- --app-* 派生（color-mix 计算值） ---------- */

    /** --app-panel = --app-main */
    val Panel = Color(0xFF181818)
    /** --app-text-secondary: color-mix(text 65%, transparent) on #181818 */
    val TextApp = Color(0xFF9F9F9F)
    /** --app-text-tertiary: color-mix(text 52%, transparent) on #181818 */
    val TextAppTertiary = Color(0xFF8A8A8A)
    /** --app-selection = --app-hover */
    val Selection = Color(0x0EFFFFFF)

    /* ---------- 兼容别名（旧组件仍引用这些名字） ---------- */

    val TextPrimary = Text
    val TextSecondary = Muted
    val TextTertiary = Faint
    val Line = Border
    val LineStrong = BorderStrong
    val Hairline = Border
    val HairlineStrong = BorderStrong
    val Stroke = 1.dp
    val RuleThick = 2.dp
    val AccentViolet = Link

    val FontSmall = 13.sp
    val FontMicro = 9.5.sp
    val LineSmall = 20.sp
    val LineMeta = 14.sp

    val RadiusCard = 9.dp
    val RadiusChip = 7.dp
    val RadiusBubble = 16.dp
    val RadiusBubbleTail = 16.dp
    val RadiusField = 8.dp
    val RadiusSheet = 12.dp

    val ScreenPadding = 13.dp
    val BlockGap = 16.dp
    val CardPaddingH = 12.dp
    val CardPaddingV = 10.dp
    val S1 = 4.dp
    val S2 = 8.dp
    val S3 = 12.dp
    val S4 = 16.dp
    val S6 = 24.dp
    val S8 = 32.dp
    val FontBodyLine = LineBody
    val FontSmallLine = LineSmall
    val FontDisplay = 22.sp
    val LineDisplay = 30.sp
    val FontTitleLarge = 22.sp
}
