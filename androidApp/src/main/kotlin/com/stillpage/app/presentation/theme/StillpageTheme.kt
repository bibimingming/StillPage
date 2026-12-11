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
    background = Color(0xFF141414),
    onBackground = Color(0xFFE6E6E6),
    surface = Color(0xFF1B1B1B),
    onSurface = Color(0xFFE6E6E6),
    surfaceVariant = Color(0xFF222222),
    onSurfaceVariant = Color(0xFF9A9A9A),
    primary = Color(0xFF8FA6B8),
    onPrimary = Color(0xFF141414),
    outline = Color(0xFF3A3A3A),
    outlineVariant = Color(0xFF2A2A2A),
    error = Color(0xFFCF8A8A),
    onError = Color(0xFF141414),
)

/**
 * 基础排版。
 *
 * 字号全部使用 sp，保证跟随系统字体缩放。
 * 正文行高偏宽，留给长时间阅读与写作。
 */
private val StillpageTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyLarge = TextStyle(
        fontSize = 17.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodySmall = TextStyle(
        fontSize = 13.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    ),
    labelLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Medium,
    ),
)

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
