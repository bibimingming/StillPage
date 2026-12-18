package com.stillpage.app.presentation.statistics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 近 12 个月写作热力图（灰白色阶 + 固定周标签/色标）。 */
/** 近 12 个月写作热力图：绿色色阶 + 月份/周标签 + 图例（纯纯写作风格）。 */
@Composable
internal fun WriteHeatmap(
    dayCounts: Map<java.time.LocalDate, Int>,
    modifier: Modifier = Modifier,
    year: Int = java.time.LocalDate.now().year,
) {
    val textMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
    val labelStyle = androidx.compose.ui.text.TextStyle(
        fontSize = 10.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val cell = 10.dp
    val gap = 2.dp
    val startDate = remember(year) {
        java.time.LocalDate.of(year, 1, 1)
            .with(java.time.DayOfWeek.MONDAY)
    }
    val endDate = remember(year) {
        val lastDay = java.time.LocalDate.of(year, 12, 31)
        val today = java.time.LocalDate.now()
        if (lastDay.isAfter(today)) today else lastDay
    }
    val weekCount = remember {
        var weeks = 1
        var d = startDate
        while (d <= endDate) {
            if (d.dayOfWeek == java.time.DayOfWeek.MONDAY) weeks++
            d = d.plusDays(1)
        }
        weeks
    }
    // 动态主题色阶：由主色（动态取色）与深灰 surface 插值，随主题色变化。
    val heatAccent = MaterialTheme.colorScheme.primary
    val heatBase = MaterialTheme.colorScheme.surface
    val whites = listOf(
        androidx.compose.ui.graphics.lerp(heatBase, heatAccent, 0.25f),
        androidx.compose.ui.graphics.lerp(heatBase, heatAccent, 0.40f),
        androidx.compose.ui.graphics.lerp(heatBase, heatAccent, 0.55f),
        androidx.compose.ui.graphics.lerp(heatBase, heatAccent, 0.72f),
        androidx.compose.ui.graphics.lerp(heatBase, heatAccent, 0.92f),
    )
    val emptyColor = MaterialTheme.colorScheme.surface
    val scrollState = rememberScrollState()
    // 默认滚动到最右（今天），让用户直接看到最近的写作。
    LaunchedEffect(weekCount) {
        scrollState.scrollTo(scrollState.maxValue.coerceAtLeast(0))
    }
    Row(modifier = modifier) {
    // 左侧固定周标签（Canvas 精确对齐网格行）
    val rowHeightPx = with(androidx.compose.ui.platform.LocalDensity.current) {
        (cell + gap).toPx()
    }
    val topPadPx = with(androidx.compose.ui.platform.LocalDensity.current) { 18.dp.toPx() }
    Canvas(
        modifier = Modifier
            .width(20.dp)
            .height((18 + 7 * 12 + 8).dp),
    ) {
        val dayLabels = listOf(0 to "一", 2 to "三", 4 to "五")
        dayLabels.forEach { (idx, label) ->
            drawText(
                textMeasurer,
                label,
                topLeft = androidx.compose.ui.geometry.Offset(
                    x = 0f,
                    y = topPadPx + idx * rowHeightPx,
                ),
                style = labelStyle,
            )
        }
    }
    Box(modifier = Modifier.weight(1f).horizontalScroll(scrollState)) {
        Canvas(
            modifier = Modifier
                .width((weekCount * (cell.value + gap.value) + 44.dp.value).dp)
                .height((7 * (cell.value + gap.value) + 30.dp.value + 18.dp.value).dp),
        ) {
            val cellPx = cell.toPx()
            val gapPx = gap.toPx()
            val leftPad = 0f
            val topPad = 18.dp.toPx()
            // 月份标签：每列开始新月份时绘制
            var date = startDate
            var weekIndex = 0
            var lastMonth = -1
            while (date <= endDate) {
                if (date.dayOfWeek == java.time.DayOfWeek.MONDAY) {
                    // 只在目标年份内绘制月份标签：避免起始周落入上一年 12 月时
                    // 出现 "12月" 与 "1月" 标签重叠。
                    if (date.year == year && date.monthValue != lastMonth) {
                        lastMonth = date.monthValue
                        val label = "${date.monthValue}月"
                        drawText(
                            textMeasurer,
                            label,
                            topLeft = androidx.compose.ui.geometry.Offset(
                                leftPad + weekIndex * (cellPx + gapPx),
                                topPad - 16.dp.toPx(),
                            ),
                            style = labelStyle,
                        )
                    }
                    weekIndex++
                }
                date = date.plusDays(1)
            }

            // 网格
            date = startDate
            weekIndex = 0
            while (date <= endDate) {
                val dayIndex = date.dayOfWeek.value - 1
                val words = dayCounts[date] ?: 0
                val color = when {
                    words <= 0 -> emptyColor
                    words < 200 -> whites[0]
                    words < 500 -> whites[1]
                    words < 1200 -> whites[2]
                    words < 2500 -> whites[3]
                    else -> whites[4]
                }
                drawRoundRect(
                    color = color,
                    topLeft = androidx.compose.ui.geometry.Offset(
                        x = leftPad + weekIndex * (cellPx + gapPx),
                        y = topPad + dayIndex * (cellPx + gapPx),
                    ),
                    size = androidx.compose.ui.geometry.Size(cellPx, cellPx),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                        cellPx * 0.18f,
                        cellPx * 0.18f,
                    ),
                )
                if (date.dayOfWeek == java.time.DayOfWeek.MONDAY) weekIndex++
                date = date.plusDays(1)
            }
        }
    }
    // 右侧固定色标（不随热力图滚动）
    Column(
        modifier = Modifier.padding(start = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("2000+", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        whites.reversed().forEach { color ->
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color),
            )
        }
        Text("1", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    }
}
