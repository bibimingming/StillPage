package com.stillpage.app.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stillpage.app.data.prefs.AppPreferences
import com.stillpage.app.presentation.home.StillpageTopBar
import com.stillpage.core.domain.EditorFontFamily
import com.stillpage.core.domain.EditorPreferences
import kotlinx.coroutines.launch

/** 设置页：正文排版偏好（字号、行距、边距、字体）。 */
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var prefs by remember { mutableStateOf<EditorPreferences?>(null) }
    var showChapterMeta by remember { mutableStateOf(true) }
    var showEditedTime by remember { mutableStateOf(true) }
    var numberingWholeBook by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        prefs = AppPreferences.getEditorPreferences(context)
        showChapterMeta = AppPreferences.getShowChapterMeta(context)
        showEditedTime = AppPreferences.getShowEditedTime(context)
        numberingWholeBook = AppPreferences.getNumberingMode(context) ==
            com.stillpage.core.domain.NumberingMode.WholeBook
    }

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
                title = "设置",
                onLeftMenu = onBack,
                onChapterMenu = { /* 占位 */ },
            )

            val current = prefs
            if (current == null) {
                Text(
                    "读取设置…",
                    modifier = Modifier.padding(24.dp),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    SettingSlider(
                        label = "字号",
                        valueLabel = "${current.fontSizeSp.toInt()} sp",
                        value = current.fontSizeSp,
                        range = EditorPreferences.MIN_FONT_SIZE_SP..EditorPreferences.MAX_FONT_SIZE_SP,
                        onChange = { update(current.withFontSize(it)) },
                    )
                    SettingSlider(
                        label = "行距",
                        valueLabel = "%.1f".format(current.lineSpacingMultiplier),
                        value = current.lineSpacingMultiplier,
                        range = EditorPreferences.MIN_LINE_SPACING..EditorPreferences.MAX_LINE_SPACING,
                        onChange = { update(current.withLineSpacing(it)) },
                    )
                    SettingSlider(
                        label = "边距",
                        valueLabel = "${current.horizontalPaddingDp} dp",
                        value = current.horizontalPaddingDp.toFloat(),
                        range = EditorPreferences.MIN_PADDING_DP.toFloat()..EditorPreferences.MAX_PADDING_DP.toFloat(),
                        onChange = { update(current.withHorizontalPadding(it.toInt())) },
                    )

                    // 章节编号方式
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (numberingWholeBook) {
                                "章节编号：全书连续"
                            } else {
                                "章节编号：卷内编号"
                            },
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        androidx.compose.material3.Switch(
                            checked = numberingWholeBook,
                            onCheckedChange = { checked ->
                                numberingWholeBook = checked
                                scope.launch {
                                    AppPreferences.setNumberingMode(
                                        context,
                                        if (checked) {
                                            com.stillpage.core.domain.NumberingMode.WholeBook
                                        } else {
                                            com.stillpage.core.domain.NumberingMode.VolumeLocal
                                        },
                                    )
                                }
                            },
                            colors = androidx.compose.material3.SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onBackground,
                                checkedTrackColor = MaterialTheme.colorScheme.surface,
                                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                uncheckedTrackColor = MaterialTheme.colorScheme.surface,
                                uncheckedBorderColor = MaterialTheme.colorScheme.outline,
                            ),
                        )
                    }

                    // 目录显示开关
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "目录显示章节编号与字数",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        androidx.compose.material3.Switch(
                            checked = showChapterMeta,
                            onCheckedChange = { checked ->
                                showChapterMeta = checked
                                scope.launch {
                                    AppPreferences.setShowChapterMeta(context, checked)
                                }
                            },
                            colors = androidx.compose.material3.SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onBackground,
                                checkedTrackColor = MaterialTheme.colorScheme.surface,
                                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                uncheckedTrackColor = MaterialTheme.colorScheme.surface,
                                uncheckedBorderColor = MaterialTheme.colorScheme.outline,
                            ),
                        )
                    }

                    // 编辑时间显示开关（独立）
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "目录显示最后编辑时间",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        androidx.compose.material3.Switch(
                            checked = showEditedTime,
                            onCheckedChange = { checked ->
                                showEditedTime = checked
                                scope.launch {
                                    AppPreferences.setShowEditedTime(context, checked)
                                }
                            },
                            colors = androidx.compose.material3.SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onBackground,
                                checkedTrackColor = MaterialTheme.colorScheme.surface,
                                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                uncheckedTrackColor = MaterialTheme.colorScheme.surface,
                                uncheckedBorderColor = MaterialTheme.colorScheme.outline,
                            ),
                        )
                    }

                    // 字体
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "字体",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            FontChip(
                                label = "宋体",
                                selected = current.fontFamily == EditorFontFamily.SERIF,
                                onClick = { update(current.withFontFamily(EditorFontFamily.SERIF)) },
                            )
                            FontChip(
                                label = "黑体",
                                selected = current.fontFamily == EditorFontFamily.SANS,
                                onClick = { update(current.withFontFamily(EditorFontFamily.SANS)) },
                            )
                        }
                    }
                }
            }
        }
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
                text = label,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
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
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            fontFamily = if (label == "宋体") FontFamily.Serif else FontFamily.SansSerif,
            fontSize = 14.sp,
            color = if (selected) {
                MaterialTheme.colorScheme.onBackground
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}
