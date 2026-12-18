package com.stillpage.app.presentation.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stillpage.app.data.fonts.ImportedFont
import com.stillpage.app.data.fonts.ImportedFonts
import com.stillpage.app.data.library.BookDataStatus
import com.stillpage.app.data.library.BookDataStatusCache
import com.stillpage.app.data.library.BookDataStatusScanner
import com.stillpage.app.data.library.LibraryDataStatus
import com.stillpage.app.data.prefs.AppPreferences
import com.stillpage.app.presentation.home.StillpageTopBar
import com.stillpage.app.presentation.theme.LocalStillpageAccent
import com.stillpage.core.domain.EditorFontFamily
import com.stillpage.core.domain.EditorPreferences
import com.stillpage.core.domain.NumberingMode
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 设置页统一使用打包宋体（思源宋体 SC）。 */
private val SettingsSerif: FontFamily =
    com.stillpage.app.presentation.theme.StillpageSerif

/** 设置分类（概念图：每类一个等大方块 + 名称）。 */
private enum class SettingsCategory(val glyph: String, val title: String) {
    FONT("字", "字体"),
    EDITOR("编", "编辑器"),
    APPEARANCE("观", "外观"),
    STORAGE("存", "存储"),
    ABOUT("关", "关于"),
}

/**
 * 设置页：分类列表 → 分类详情。
 *
 * @param overlayMode 以覆盖层形式显示在编辑器之上（从编辑器进入）；
 *   在「编辑器」分类拖动滑块时整层淡出（露出底层编辑器实时预览字体变化）。
 * @param onPreferencesChanged 偏好变化时通知调用方（编辑器实时应用新排版）。
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    overlayMode: Boolean = false,
    onPreferencesChanged: ((EditorPreferences) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var previewing by remember { mutableStateOf(false) }
    var prefs by remember { mutableStateOf<EditorPreferences?>(null) }
    var showChapterMeta by remember { mutableStateOf(true) }
    var showEditedTime by remember { mutableStateOf(true) }
    var numberingWholeBook by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf<SettingsCategory?>(null) }
    var dynamicColorEnabled by remember { mutableStateOf(AppPreferences.DYNAMIC_COLOR_DEFAULT) }
    var autoIndent by remember { mutableStateOf(true) }
    val dynamicColorSupported =
        android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S

    LaunchedEffect(Unit) {
        prefs = AppPreferences.getEditorPreferences(context)
        showChapterMeta = AppPreferences.getShowChapterMeta(context)
        showEditedTime = AppPreferences.getShowEditedTime(context)
        numberingWholeBook = AppPreferences.getNumberingMode(context) == NumberingMode.WholeBook
        dynamicColorEnabled = AppPreferences.getDynamicColorEnabled(context)
        autoIndent = AppPreferences.getAutoIndent(context)
    }

    // 分类详情页：返回键回到分类列表。
    BackHandler(enabled = selected != null) { selected = null }
    // 覆盖层模式：在分类列表按返回键 = 关闭设置（回到编辑器）。
    if (overlayMode) {
        BackHandler(enabled = selected == null) { onBack() }
    }

    fun update(new: EditorPreferences) {
        prefs = new
        onPreferencesChanged?.invoke(new)
        // NonCancellable：即使立刻离开设置页，偏好写入也不会被取消。
        scope.launch {
            withContext(kotlinx.coroutines.NonCancellable) {
                AppPreferences.setEditorPreferences(context, new)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            // graphicsLayer 必须在 background 之前：整层（含背景色）一起淡出，
            // 否则背景不透明只剩内容淡出，看起来像盖了一层灰蒙层。
            .graphicsLayer {
                // 覆盖层模式下拖动排版滑块时，设置页半透明淡出：露出编辑器实时预览，
                // 同时操作界面仍清晰可见（0.45）。
                alpha = if (overlayMode && previewing) 0.45f else 1f
            }
            .background(MaterialTheme.colorScheme.background),
    ) {
        // 顶栏悬浮在内容之上（内容可滚到顶栏下方；zIndex 保证绘制在最上层）。
        StillpageTopBar(
            title = selected?.title ?: "设置",
            onLeftMenu = {
                if (selected != null) selected = null else onBack()
            },
            onChapterMenu = { /* 占位 */ },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .zIndex(10f),
        )
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            val current = prefs
            if (current == null) {
                Text(
                    text = "读取设置…",
                    fontFamily = SettingsSerif,
                    modifier = Modifier.padding(
                        start = 24.dp, end = 24.dp, top = 88.dp, bottom = 24.dp,
                    ),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val category = selected
                if (category == null) {
                    CategoryList(onSelect = { selected = it })
                } else {
                    when (category) {
                        SettingsCategory.FONT -> FontSettings(current, ::update)
                        SettingsCategory.EDITOR -> EditorSettings(
                            current = current,
                            numberingWholeBook = numberingWholeBook,
                            autoIndent = autoIndent,
                            onUpdate = ::update,
                            onSliderDragging = { dragging ->
                                if (overlayMode) previewing = dragging
                            },
                            onAutoIndentChange = { checked ->
                                autoIndent = checked
                                scope.launch {
                                    AppPreferences.setAutoIndent(context, checked)
                                }
                            },
                            onNumberingChange = { checked ->
                                numberingWholeBook = checked
                                scope.launch {
                                    AppPreferences.setNumberingMode(
                                        context,
                                        if (checked) {
                                            NumberingMode.WholeBook
                                        } else {
                                            NumberingMode.VolumeLocal
                                        },
                                    )
                                }
                            },
                        )
                        SettingsCategory.APPEARANCE -> AppearanceSettings(
                            showChapterMeta = showChapterMeta,
                            showEditedTime = showEditedTime,
                            dynamicColorEnabled = dynamicColorEnabled && dynamicColorSupported,
                            onDynamicColorChange = { checked ->
                                if (dynamicColorSupported) {
                                    dynamicColorEnabled = checked
                                    scope.launch {
                                        AppPreferences.setDynamicColorEnabled(context, checked)
                                    }
                                }
                            },
                            onChapterMetaChange = { checked ->
                                showChapterMeta = checked
                                scope.launch {
                                    AppPreferences.setShowChapterMeta(context, checked)
                                }
                            },
                            onEditedTimeChange = { checked ->
                                showEditedTime = checked
                                scope.launch {
                                    AppPreferences.setShowEditedTime(context, checked)
                                }
                            },
                        )
                        SettingsCategory.STORAGE -> StorageSettings()
                        SettingsCategory.ABOUT -> AboutSettings()
                    }
                }
            }
        }
    }
}

/** 分类列表（概念图样式）：左侧等大方块（单字）+ 右侧分类名。 */
@Composable
private fun CategoryList(onSelect: (SettingsCategory) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 80.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        SettingsCategory.entries.forEach { category ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onSelect(category) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(112.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = category.glyph,
                        fontFamily = SettingsSerif,
                        fontSize = 46.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = category.title,
                    modifier = Modifier.padding(start = 28.dp),
                    fontFamily = SettingsSerif,
                    fontSize = 26.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
    }
}

@Composable
private fun SettingsPage(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 80.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        content = content,
    )
}

@Composable
private fun FontSettings(current: EditorPreferences, onUpdate: (EditorPreferences) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var importedFonts by remember { mutableStateOf(ImportedFonts.list(context)) }
    var fontMessage by remember { mutableStateOf("") }
    val fontPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    ImportedFonts.import(context, uri)
                }
                result.onSuccess { font ->
                    importedFonts = ImportedFonts.list(context)
                    val newPrefs = current.withCustomFont(font.fileName)
                    onUpdate(newPrefs)
                    // 导入后立即落盘，避免离开页面导致选择丢失。
                    runCatching { AppPreferences.setEditorPreferences(context, newPrefs) }
                    fontMessage = "已导入并应用：${font.displayName}"
                }.onFailure { error ->
                    fontMessage = "导入失败：${error.message ?: "未知错误"}"
                }
            }
        }
    }
    val selectedCustom = current.customFontFile
    SettingsPage {
        Text(
            fontFamily = SettingsSerif,
            text = "正文字体",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FontChip(
                label = "宋体",
                selected = selectedCustom == null &&
                    current.fontFamily == EditorFontFamily.SERIF,
                onClick = { onUpdate(current.withBuiltInFont(EditorFontFamily.SERIF)) },
            )
            FontChip(
                label = "黑体",
                selected = selectedCustom == null &&
                    current.fontFamily == EditorFontFamily.SANS,
                onClick = { onUpdate(current.withBuiltInFont(EditorFontFamily.SANS)) },
            )
        }
        if (importedFonts.isNotEmpty()) {
            Text(
                fontFamily = SettingsSerif,
                text = "已导入字体",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            importedFonts.forEach { font ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FontChip(
                        label = font.displayName,
                        selected = selectedCustom == font.fileName,
                        onClick = { onUpdate(current.withCustomFont(font.fileName)) },
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        fontFamily = SettingsSerif,
                        text = "删除",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                scope.launch {
                                    val wasCurrent = current.customFontFile == font.fileName
                                    val deleted = withContext(Dispatchers.IO) {
                                        ImportedFonts.delete(context, font.fileName)
                                    }
                                    if (deleted) {
                                        importedFonts = ImportedFonts.list(context)
                                        if (wasCurrent) {
                                            val fallback = current.withBuiltInFont(
                                                EditorFontFamily.SERIF,
                                            )
                                            onUpdate(fallback)
                                            runCatching {
                                                AppPreferences.setEditorPreferences(
                                                    context, fallback,
                                                )
                                            }
                                        }
                                        fontMessage = "已删除字体：${font.displayName}"
                                    } else {
                                        fontMessage = "删除失败：${font.displayName}"
                                    }
                                }
                            }
                            .padding(6.dp),
                    )
                }
            }
        }
        Text(
            fontFamily = SettingsSerif,
            text = "＋ 导入字体（.ttf / .otf / .ttc）",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { fontPicker.launch(arrayOf("*/*")) }
                .padding(vertical = 4.dp),
        )
        if (fontMessage.isNotBlank()) {
            Text(
                fontFamily = SettingsSerif,
                text = fontMessage,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EditorSettings(
    current: EditorPreferences,
    numberingWholeBook: Boolean,
    autoIndent: Boolean,
    onUpdate: (EditorPreferences) -> Unit,
    onSliderDragging: (Boolean) -> Unit = {},
    onAutoIndentChange: (Boolean) -> Unit,
    onNumberingChange: (Boolean) -> Unit,
) {
    SettingsPage {
        SettingSwitch(
            label = "回车自动缩进",
            checked = autoIndent,
            onChange = onAutoIndentChange,
        )
        SettingSlider(
            label = "字号",
            valueLabel = "${current.fontSizeSp.toInt()} sp",
            value = current.fontSizeSp,
            range = EditorPreferences.MIN_FONT_SIZE_SP..EditorPreferences.MAX_FONT_SIZE_SP,
            onChange = { onUpdate(current.withFontSize(it)) },
            onDragging = onSliderDragging,
        )
        SettingSlider(
            label = "行距",
            valueLabel = "%.1f".format(current.lineSpacingMultiplier),
            value = current.lineSpacingMultiplier,
            range = EditorPreferences.MIN_LINE_SPACING..EditorPreferences.MAX_LINE_SPACING,
            onChange = { onUpdate(current.withLineSpacing(it)) },
            onDragging = onSliderDragging,
        )
        SettingSlider(
            label = "边距",
            valueLabel = "${current.horizontalPaddingDp} dp",
            value = current.horizontalPaddingDp.toFloat(),
            range = EditorPreferences.MIN_PADDING_DP.toFloat()..EditorPreferences.MAX_PADDING_DP.toFloat(),
            onChange = { onUpdate(current.withHorizontalPadding(it.toInt())) },
            onDragging = onSliderDragging,
        )
        SettingSwitch(
            label = if (numberingWholeBook) {
                "章节编号：全书连续"
            } else {
                "章节编号：卷内编号"
            },
            checked = numberingWholeBook,
            onChange = onNumberingChange,
        )
    }
}

@Composable
private fun AppearanceSettings(
    showChapterMeta: Boolean,
    showEditedTime: Boolean,
    dynamicColorEnabled: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    onChapterMetaChange: (Boolean) -> Unit,
    onEditedTimeChange: (Boolean) -> Unit,
) {
    SettingsPage {
        SettingSwitch(
            label = "动态取色",
            checked = dynamicColorEnabled,
            onChange = onDynamicColorChange,
        )
        SettingSwitch(
            label = "目录显示章节编号与字数",
            checked = showChapterMeta,
            onChange = onChapterMetaChange,
        )
        SettingSwitch(
            label = "目录显示最后编辑时间",
            checked = showEditedTime,
            onChange = onEditedTimeChange,
        )
    }
}

@Composable
private fun StorageSettings() {
    val context = LocalContext.current
    // 首次进入直接显示缓存（进程内）；点「重新扫描」才重扫。
    var status by remember { mutableStateOf(BookDataStatusCache.status) }
    var loading by remember { mutableStateOf(status == null) }
    var refreshKey by remember { mutableStateOf(0) }

    LaunchedEffect(refreshKey) {
        if (refreshKey > 0) loading = true
        status = runCatching {
            BookDataStatusScanner(context).scan(force = refreshKey > 0)
        }.getOrNull()
        loading = false
    }

    SettingsPage {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                fontFamily = SettingsSerif,
                text = "小说库目录",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                fontFamily = SettingsSerif,
                text = "重新扫描",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { refreshKey++ }
                    .padding(4.dp),
            )
        }
        Text(
            fontFamily = SettingsSerif,
            text = status?.readableRoot?.takeIf { it.isNotBlank() }
                ?: "尚未选择小说库目录",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (loading) {
            Text(
                fontFamily = SettingsSerif,
                text = "扫描中…",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val data = status
            if (data == null) {
                Text(
                    fontFamily = SettingsSerif,
                    text = "扫描失败，请重试",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.error,
                )
            } else {
                data.problems.forEach { problem ->
                    Text(
                        fontFamily = SettingsSerif,
                        text = "提示：$problem",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (data.books.isNotEmpty()) {
                    Text(
                        fontFamily = SettingsSerif,
                        text = "共 ${data.books.size} 本 · " +
                            "章节 ${data.books.sumOf { it.chapterCount }} · " +
                            "字数 ${data.books.sumOf { it.wordCount }}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    data.books.forEach { book -> BookStatusCard(book) }
                } else if (data.problems.isEmpty()) {
                    Text(
                        fontFamily = SettingsSerif,
                        text = "书库里还没有作品",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun BookStatusCard(book: BookDataStatus) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            fontFamily = SettingsSerif,
            text = book.title,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            fontFamily = SettingsSerif,
            text = "${book.chapterCount} 章 · ${book.wordCount} 字",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            fontFamily = SettingsSerif,
            text = "快照 ${book.snapshotCount} · 自动备份 ${book.autoBackupFiles} · " +
                "更新 ${formatInstant(book.updatedAt)}",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            fontFamily = SettingsSerif,
            text = "数据状态：${book.statusSummary}",
            fontSize = 12.sp,
            color = if (book.hasIssues) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onBackground
            },
        )
    }
}

private fun formatInstant(instant: Instant?): String =
    instant?.atZone(ZoneId.systemDefault())
        ?.format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
        ?: "—"

@Composable
private fun AboutSettings() {
    val context = LocalContext.current
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "—"
    }
    // 关于页排版：大标题居中 + 版本号；信息左对齐；底部引言贴底。
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 28.dp, end = 28.dp, top = 96.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "静页",
            fontFamily = SettingsSerif,
            fontSize = 68.sp,
            lineHeight = 78.sp,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.size(4.dp))
        Text(
            text = versionName,
            fontFamily = SettingsSerif,
            fontSize = 24.sp,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.size(40.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                text = "极简、沉浸式长小说写作软件，你所想的，在这里实现",
                fontFamily = SettingsSerif,
                fontSize = 15.sp,
                lineHeight = 24.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "技术栈：Kotlin · Jetpack Compose · Material 3",
                fontFamily = SettingsSerif,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "开发者：bibimingming · DeepSeek · ChatGPT",
                fontFamily = SettingsSerif,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
            val projectUrl = "https://github.com/bibimingming/StillPage"
            Text(
                text = "项目地址：$projectUrl",
                fontFamily = SettingsSerif,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(projectUrl),
                                ),
                            )
                        }.onFailure {
                            android.widget.Toast.makeText(
                                context,
                                "无法打开链接",
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                    .padding(vertical = 2.dp),
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = "「文字，超脱飞扬」",
            fontFamily = SettingsSerif,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        )
    }
}

@Composable
private fun SettingSwitch(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            fontFamily = SettingsSerif,
            text = label,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = LocalStillpageAccent.current.switchThumb,
                checkedTrackColor = MaterialTheme.colorScheme.surface,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedTrackColor = MaterialTheme.colorScheme.surface,
                uncheckedBorderColor = MaterialTheme.colorScheme.outline,
            ),
        )
    }
}

@Composable
private fun SettingSlider(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    onDragging: (Boolean) -> Unit = {},
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                fontFamily = SettingsSerif,
                text = label,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                fontFamily = SettingsSerif,
                text = valueLabel,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = {
                onDragging(true)
                onChange(it)
            },
            onValueChangeFinished = { onDragging(false) },
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = LocalStillpageAccent.current.sliderThumb,
                activeTrackColor = LocalStillpageAccent.current.sliderActive,
                inactiveTrackColor = MaterialTheme.colorScheme.surface,
            ),
        )
    }
}

@Composable
private fun FontChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) {
                    LocalStillpageAccent.current.chipSelectedBackground
                } else {
                    MaterialTheme.colorScheme.background
                },
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            fontFamily = if (label == "宋体") SettingsSerif else FontFamily.SansSerif,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            color = if (selected) {
                LocalStillpageAccent.current.chipSelected
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}
