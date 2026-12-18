package com.stillpage.app.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stillpage.app.data.prefs.AppPreferences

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

/**
 * MD3 动态取色：整套颜色（背景、面板、顶栏、文字、强调色）跟随系统主题色。
 *
 * - 背景/正文用动态 background / onBackground；
 * - 顶栏、面板、加号底、菜单、工具栏用动态 surfaceContainerHigh（与背景分层）；
 * - 菜单格等填充用动态 surfaceContainerHighest；
 * - 强调色、错误色、描边等均取动态色。
 * Android 12（API 31）以下或开关关闭时回退固定深灰配色。
 */
private fun dynamicColorScheme(context: android.content.Context, enabled: Boolean): ColorScheme? {
    if (!enabled || android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) {
        return null
    }
    val dynamic = dynamicDarkColorScheme(context)
    return dynamic.copy(
        surface = dynamic.surfaceContainerHigh,
        surfaceVariant = dynamic.surfaceContainerHighest,
    )
}

/**
 * 控件/强调色 token。
 *
 * - 动态取色开启：跟随系统主题色（MD3 动态取色）；
 * - 动态取色关闭（或 Android 12 以下）：还原静页经典固定配色
 *   （白色加号、灰白顶栏图标、灰色光标/滚动条、灰色文字等）。
 */
data class StillpageAccent(
    /** 加号/关闭图标：固定白色；动态主题色。 */
    val plusIcon: Color,
    /** 顶栏图标：固定 #C8C8C8；动态主题色。 */
    val topBarIcon: Color,
    /** 顶栏标题：固定 #C8C8C8；动态 onBackground。 */
    val topBarTitle: Color,
    /** 输入法上方工具栏文字：固定 #BBBBBB；动态主题色。 */
    val toolbarText: Color,
    /** 工具栏底色：固定 #1A1A1A；动态 surface。 */
    val toolbarBackground: Color,
    /** 光标 / 选择柄 / 滚动条三角：固定 #D8D8D8；动态主题色。 */
    val cursor: Color,
    /** 选区底色（alpha 由使用处决定）。 */
    val selection: Color,
    /** 搜索跳转后的范围高亮：固定 #E2E2E2（30% 透明）；动态主题色。 */
    val rangeHighlight: Color,
    /** 目录章节标题：固定 #E2E2E2；动态 onBackground。 */
    val directoryTitle: Color,
    /** 工具菜单文字：固定 #9A9A9A；动态 onSurfaceVariant。 */
    val menuText: Color,
    /** 工具菜单格底：固定 #2A2A2A；动态 surfaceVariant。 */
    val menuCell: Color,
    /** 滚动条底：固定 #1F1F1F；动态 surface。 */
    val scrollbarTrack: Color,
    /** 目录当前章节指示条：固定 onBackground(#8D8D8D)；动态主题色。 */
    val currentMark: Color,
    /** 搜索片段高亮文字：固定 #E2E2E2；动态 onBackground。 */
    val highlightText: Color,
    /** 搜索片段高亮底：固定 #4A4A4A；动态主题色（35% 透明）。 */
    val highlightBackground: Color,
    /** 设置开关选中 thumb：固定 onBackground；动态主题色。 */
    val switchThumb: Color,
    /** 设置滑块 thumb：固定 onBackground；动态主题色。 */
    val sliderThumb: Color,
    /** 设置滑块已选轨道：固定 onSurfaceVariant；动态主题色。 */
    val sliderActive: Color,
    /** 字体选项选中文字：固定 onBackground；动态主题色。 */
    val chipSelected: Color,
    /** 字体选项选中背景：固定 surface；动态主题色（18% 透明）。 */
    val chipSelectedBackground: Color,
    /** 热力图色阶（5 档）：固定灰阶；动态主题色渐变。 */
    val heatmap: List<Color>,
)

/** 经典固定配色（动态取色关闭 / Android 12 以下）。 */
private val FixedStillpageAccent = StillpageAccent(
    plusIcon = Color.White,
    topBarIcon = Color(0xFFC8C8C8),
    topBarTitle = Color(0xFFC8C8C8),
    toolbarText = Color(0xFFBBBBBB),
    toolbarBackground = Color(0xFF1A1A1A),
    cursor = Color(0xFFD8D8D8),
    selection = Color(0xFFD8D8D8),
    rangeHighlight = Color(0xFFE2E2E2),
    directoryTitle = Color(0xFFE2E2E2),
    menuText = Color(0xFF9A9A9A),
    menuCell = Color(0xFF2A2A2A),
    scrollbarTrack = Color(0xFF1F1F1F),
    currentMark = Color(0xFF8D8D8D),
    highlightText = Color(0xFFE2E2E2),
    highlightBackground = Color(0xFF4A4A4A),
    switchThumb = Color(0xFF8D8D8D),
    sliderThumb = Color(0xFF8D8D8D),
    sliderActive = Color(0xFF6E6E6E),
    chipSelected = Color(0xFF8D8D8D),
    chipSelectedBackground = Color(0xFF1F1F1F),
    heatmap = listOf(
        Color(0xFF3A3A3A),
        Color(0xFF5A5A5A),
        Color(0xFF7A7A7A),
        Color(0xFF9E9E9E),
        Color(0xFFD8D8D8),
    ),
)

/** 动态取色：控件/强调色 token 跟随系统主题色。 */
private fun dynamicAccent(scheme: ColorScheme): StillpageAccent {
    val primary = scheme.primary
    val surface = scheme.surface
    return StillpageAccent(
        plusIcon = primary,
        topBarIcon = primary,
        topBarTitle = scheme.onBackground,
        toolbarText = primary,
        toolbarBackground = surface,
        cursor = primary,
        selection = primary,
        rangeHighlight = primary,
        directoryTitle = scheme.onBackground,
        menuText = scheme.onSurfaceVariant,
        menuCell = scheme.surfaceVariant,
        scrollbarTrack = surface,
        currentMark = primary,
        highlightText = scheme.onBackground,
        highlightBackground = primary.copy(alpha = 0.35f),
        switchThumb = primary,
        sliderThumb = primary,
        sliderActive = primary,
        chipSelected = primary,
        chipSelectedBackground = primary.copy(alpha = 0.18f),
        heatmap = listOf(
            lerp(surface, primary, 0.25f),
            lerp(surface, primary, 0.40f),
            lerp(surface, primary, 0.55f),
            lerp(surface, primary, 0.72f),
            lerp(surface, primary, 0.92f),
        ),
    )
}

/** 当前控件/强调色 token（动态/固定模式由 [StillpageTheme] 提供）。 */
val LocalStillpageAccent = staticCompositionLocalOf { FixedStillpageAccent }

@Composable
fun StillpageTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dynamicEnabled by AppPreferences.dynamicColorEnabledFlow(context).collectAsState(
        initial = AppPreferences.DYNAMIC_COLOR_DEFAULT,
    )
    val colorScheme = remember(dynamicEnabled) {
        dynamicColorScheme(context, dynamicEnabled) ?: StillpageDarkColors
    }
    val accent = remember(dynamicEnabled, colorScheme) {
        if (dynamicEnabled && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            dynamicAccent(colorScheme)
        } else {
            FixedStillpageAccent
        }
    }
    CompositionLocalProvider(LocalStillpageAccent provides accent) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = StillpageTypography,
            content = content,
        )
    }
}

