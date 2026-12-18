package com.stillpage.app.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 静页深色主题基线（SP-0202）。
 *
 * 取色方向来自产品规范 5.1：深灰黑背景、柔和浅灰正文、低饱和蓝灰强调色。
 * 具体色值仍是可调整的初稿，正式 token 以 docs/design/TOKENS.md 为准。
 */
private val StillpageDarkColors = darkColorScheme(
    // 配色取自概念图：中深灰背景、更深色的顶栏与按钮、浅灰文字。
    background = Color(0xFF2A2A2A),
    onBackground = Color(0xFF8D8D8D),
    surface = Color(0xFF1F1F1F),
    onSurface = Color(0xFF8D8D8D),
    surfaceVariant = Color(0xFF1F1F1F),
    onSurfaceVariant = Color(0xFF6E6E6E),
    primary = Color(0xFF8FA6B8),
    onPrimary = Color(0xFF1F1F1F),
    outline = Color(0xFF1F1F1F),
    outlineVariant = Color(0xFF373737),
    error = Color(0xFFCF8A8A),
    onError = Color(0xFF2B2B2B),
)

/** 打包的宋体（思源宋体 SC 子集，常用字 + 标点）。 */
val StillpageSerif: androidx.compose.ui.text.font.FontFamily =
    androidx.compose.ui.text.font.FontFamily(
        androidx.compose.ui.text.font.Font(com.stillpage.app.R.font.noto_serif_sc),
    )

/**
 * 基础排版。
 *
 * 字号全部使用 sp，保证跟随系统字体缩放。
 * 正文行高偏宽，留给长时间阅读与写作。
 */
private val StillpageTypography = Typography().let { base ->
    fun serif(style: TextStyle): TextStyle = style.copy(fontFamily = StillpageSerif)
    Typography(
        displayLarge = serif(base.displayLarge),
        displayMedium = serif(base.displayMedium),
        displaySmall = serif(base.displaySmall),
        headlineLarge = serif(base.headlineLarge),
        headlineMedium = TextStyle(
            fontFamily = StillpageSerif,
            fontSize = 24.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Normal,
        ),
        headlineSmall = serif(base.headlineSmall),
        titleLarge = serif(base.titleLarge),
        titleMedium = serif(base.titleMedium),
        titleSmall = serif(base.titleSmall),
        bodyLarge = TextStyle(
            fontFamily = StillpageSerif,
            fontSize = 17.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Normal,
        ),
        bodyMedium = TextStyle(
            fontFamily = StillpageSerif,
            fontSize = 15.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Normal,
        ),
        bodySmall = TextStyle(
            fontFamily = StillpageSerif,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Normal,
        ),
        labelLarge = TextStyle(
            fontFamily = StillpageSerif,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Medium,
        ),
        labelMedium = serif(base.labelMedium),
        labelSmall = serif(base.labelSmall),
    )
}

/** 间距基线，避免页面各自硬编码不同的 dp 值。 */
object StillpageSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
}

@Composable
fun StillpageTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StillpageDarkColors,
        typography = StillpageTypography,
        content = content,
    )
}

