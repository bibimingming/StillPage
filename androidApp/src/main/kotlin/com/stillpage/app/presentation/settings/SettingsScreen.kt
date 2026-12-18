package com.stillpage.app.presentation.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stillpage.app.data.prefs.AppPreferences
import com.stillpage.app.presentation.home.StillpageTopBar
import com.stillpage.core.domain.EditorFontFamily
import com.stillpage.core.domain.EditorPreferences
import com.stillpage.core.domain.NumberingMode
import kotlinx.coroutines.launch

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

/** 设置页：分类列表 → 分类详情。 */
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var prefs by remember { mutableStateOf<EditorPreferences?>(null) }
    var showChapterMeta by remember { mutableStateOf(true) }
    var showEditedTime by remember { mutableStateOf(true) }
    var numberingWholeBook by remember { mutableStateOf(true) }
    var libraryRootUri by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<SettingsCategory?>(null) }

    LaunchedEffect(Unit) {
        prefs = AppPreferences.getEditorPreferences(context)
        showChapterMeta = AppPreferences.getShowChapterMeta(context)
        showEditedTime = AppPreferences.getShowEditedTime(context)
        numberingWholeBook = AppPreferences.getNumberingMode(context) == NumberingMode.WholeBook
        libraryRootUri = AppPreferences.getLibraryRootUri(context)
    }

    // 分类详情页：返回键回到分类列表。
    BackHandler(enabled = selected != null) { selected = null }

    fun update(new: EditorPreferences) {
        prefs = new
        scope.launch { AppPreferences.setEditorPreferences(context, new) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            StillpageTopBar(
                title = selected?.title ?: "设置",
                onLeftMenu = {
                    if (selected != null) selected = null else onBack()
                },
                onChapterMenu = { /* 占位 */ },
            )

            val current = prefs
            if (current == null) {
                Text(
                    text = "读取设置…",
                    fontFamily = SettingsSerif,
                    modifier = Modifier.padding(24.dp),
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
                            onUpdate = ::update,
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
                        SettingsCategory.STORAGE -> StorageSettings(libraryRootUri)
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
            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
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
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        content = content,
    )
}

@Composable
private fun FontSettings(current: EditorPreferences, onUpdate: (EditorPreferences) -> Unit) {
    SettingsPage {
        Text(
            fontFamily = SettingsSerif,
            text = "字体",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FontChip(
                label = "宋体",
                selected = current.fontFamily == EditorFontFamily.SERIF,
                onClick = { onUpdate(current.withFontFamily(EditorFontFamily.SERIF)) },
            )
            FontChip(
                label = "黑体",
                selected = current.fontFamily == EditorFontFamily.SANS,
                onClick = { onUpdate(current.withFontFamily(EditorFontFamily.SANS)) },
            )
        }
    }
}

@Composable
private fun EditorSettings(
    current: EditorPreferences,
    numberingWholeBook: Boolean,
    onUpdate: (EditorPreferences) -> Unit,
    onNumberingChange: (Boolean) -> Unit,
) {
    SettingsPage {
        SettingSlider(
            label = "字号",
            valueLabel = "${current.fontSizeSp.toInt()} sp",
            value = current.fontSizeSp,
            range = EditorPreferences.MIN_FONT_SIZE_SP..EditorPreferences.MAX_FONT_SIZE_SP,
            onChange = { onUpdate(current.withFontSize(it)) },
        )
        SettingSlider(
            label = "行距",
            valueLabel = "%.1f".format(current.lineSpacingMultiplier),
            value = current.lineSpacingMultiplier,
            range = EditorPreferences.MIN_LINE_SPACING..EditorPreferences.MAX_LINE_SPACING,
            onChange = { onUpdate(current.withLineSpacing(it)) },
        )
        SettingSlider(
            label = "边距",
            valueLabel = "${current.horizontalPaddingDp} dp",
            value = current.horizontalPaddingDp.toFloat(),
            range = EditorPreferences.MIN_PADDING_DP.toFloat()..EditorPreferences.MAX_PADDING_DP.toFloat(),
            onChange = { onUpdate(current.withHorizontalPadding(it.toInt())) },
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
    onChapterMetaChange: (Boolean) -> Unit,
    onEditedTimeChange: (Boolean) -> Unit,
) {
    SettingsPage {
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
private fun StorageSettings(libraryRootUri: String?) {
    SettingsPage {
        Text(
            fontFamily = SettingsSerif,
            text = "小说库目录",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            fontFamily = SettingsSerif,
            text = libraryRootUri ?: "尚未选择小说库目录",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            fontFamily = SettingsSerif,
            text = "正文与备份保存在你选择的目录中；应用仅保存统计、目录缓存等派生数据，可随时重建。",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
        )
    }
}

@Composable
private fun AboutSettings() {
    val context = LocalContext.current
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "—"
    }
    SettingsPage {
        Text(
            text = "静页 Stillpage",
            fontFamily = SettingsSerif,
            fontSize = 22.sp,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            fontFamily = SettingsSerif,
            text = "版本 $versionName",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            fontFamily = SettingsSerif,
            text = "本地优先、专注长篇小说创作。正文以普通 TXT 文件保存，离线可用。",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                checkedThumbColor = MaterialTheme.colorScheme.onBackground,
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
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.onBackground,
                activeTrackColor = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    MaterialTheme.colorScheme.surface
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
            color = if (selected) {
                MaterialTheme.colorScheme.onBackground
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}
