package com.stillpage.app.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * 静页深色主题（SP-0101 主题实验页的初稿）。
 *
 * 取色方向来自产品规范 5.1：深灰黑背景、柔和浅灰正文、低饱和蓝灰强调色。
 * 这里的色值是实验初稿，不是最终设计定稿；正式 token 在后续任务中确认。
 */
private val StillpageDarkColors = darkColorScheme(
    background = Color(0xFF141414),
    onBackground = Color(0xFFE6E6E6),
    surface = Color(0xFF1B1B1B),
    onSurface = Color(0xFFE6E6E6),
    primary = Color(0xFF8FA6B8),
)

@Composable
fun StillpageTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StillpageDarkColors,
        content = content,
    )
}
