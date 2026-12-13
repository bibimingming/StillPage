package com.stillpage.app.presentation.statistics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.drawText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.stillpage.app.data.library.LibraryRootRepository
import com.stillpage.app.data.library.LibraryScanner
import com.stillpage.app.data.prefs.AppPreferences
import com.stillpage.app.presentation.theme.StillpageSpacing
import com.stillpage.core.domain.ChapterManager
import com.stillpage.core.domain.ChapterNumbering
import com.stillpage.core.domain.ChapterNumberingPolicy
import com.stillpage.core.domain.LibraryProject
import com.stillpage.core.domain.ProjectMetadata
import com.stillpage.core.domain.ProjectWordCount
import com.stillpage.core.domain.ProjectId
import com.stillpage.core.domain.WordCountRepository
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 单部小说统计页（SP-0804）。 */
private sealed interface StatisticsState {
    data object Loading : StatisticsState

    data class Loaded(
        val project: LibraryProject,
        val metadata: ProjectMetadata,
        val counts: ProjectWordCount,
        val todaySeconds: Long,
        val todayWords: Int = 0,
        val foregroundSeconds: Long = 0,
    ) : StatisticsState

    data class Failed(val message: String) : StatisticsState
}

@Composable
fun ProjectStatisticsScreen(
    projectId: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val rootRepository = remember { LibraryRootRepository(context) }
    var state by remember { mutableStateOf<StatisticsState>(StatisticsState.Loading) }

    // 前台时间实时刷新（每 3 秒）。
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(3000)
            val current = state
            if (current is StatisticsState.Loaded) {
                val fg = AppPreferences.getForegroundSeconds(context)
                val words = AppPreferences.getTodayWords(context, projectId)
                if (fg != current.foregroundSeconds || words != current.todayWords) {
                    state = current.copy(foregroundSeconds = fg, todayWords = words)
                }
            }
        }
    }

    LaunchedEffect(projectId) {
        val id = runCatching { ProjectId.fromPersisted(projectId) }.getOrNull()
        if (id == null) {
            state = StatisticsState.Failed("项目标识非法")
            return@LaunchedEffect
        }
        val access = rootRepository.openFileAccess()
        if (access == null) {
            state = StatisticsState.Failed("尚未选择小说库目录")
            return@LaunchedEffect
        }
        state = withContext(Dispatchers.IO) {
            // 优先用最近打开目录定位，避免全库扫描。
            val recentFolder = runCatching {
                AppPreferences.getRecentProjectFolder(context)
            }.getOrNull()
            val quick = recentFolder?.let { folder ->
                runCatching {
                    val json = (access.readText("$folder/project.json")
                        as? com.stillpage.core.domain.FileAccessResult.Success)?.value
                        ?: return@runCatching null
                    val decoded = com.stillpage.core.domain.ProjectMetadataCodec.decode(json)
                    if (decoded.metadata.projectId == id.value) {
                        com.stillpage.core.domain.LibraryProject(
                            folder = folder,
                            projectId = id,
                            title = decoded.metadata.title,
                            updatedAt = null,
                        )
                    } else {
                        null
                    }
                }.getOrNull()
            }
            val project = quick
                ?: LibraryScanner(access).scan().projects.firstOrNull { it.projectId == id }
                ?: return@withContext StatisticsState.Failed("未找到该作品")
            val metadata = ChapterManager(access).readMetadata(project.folder)
                ?: return@withContext StatisticsState.Failed("无法读取 project.json")
            // 秒开路径：优先用章节字数缓存求和，避免读全部正文。
            val cachedWords = AppPreferences.getChapterWordsMap(context)
            val cachedTotal = metadata.chapters.sumOf { cachedWords[it.id] ?: -1 }
            val counts = if (metadata.chapters.isNotEmpty() &&
                metadata.chapters.all { cachedWords.containsKey(it.id) }
            ) {
                ProjectWordCount(
                    total = cachedTotal,
                    byChapter = metadata.chapters.associate { it.id to (cachedWords[it.id] ?: 0) },
                    byVolume = emptyMap(),
                )
            } else {
                WordCountRepository(access).also { it.invalidate() }
                    .countProject(project.folder, metadata)
                    .also { computed ->
                        // 回填缓存，下一次秒开。
                        runCatching {
                            computed.byChapter.forEach { (chapterKey, words) ->
                                AppPreferences.setChapterWords(context, chapterKey, words)
                            }
                        }
                    }
            }
            val todaySeconds = AppPreferences.getWritingSeconds(
                context,
                projectId,
                LocalDate.now(),
            )
            val todayWords = AppPreferences.getTodayWords(context, projectId)
            val foregroundSeconds = AppPreferences.getForegroundSeconds(context)
            StatisticsState.Loaded(
                project = project,
                metadata = metadata,
                counts = counts,
                todaySeconds = todaySeconds,
                todayWords = todayWords,
                foregroundSeconds = foregroundSeconds,
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        when (val current = state) {
            StatisticsState.Loading -> Text(
                "正在统计…",
                modifier = Modifier.padding(StillpageSpacing.md),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            is StatisticsState.Failed -> Text(
                current.message,
                modifier = Modifier.padding(StillpageSpacing.md),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )

            is StatisticsState.Loaded -> StatisticsContent(current)
        }
    }
}

@Composable
private fun StatisticsContent(state: StatisticsState.Loaded) {
    val context = LocalContext.current
    val createdDays = runCatching {
        java.time.Instant.parse(state.metadata.createdAt)
    }.getOrNull()?.let {
        java.time.Duration.between(it, java.time.Instant.now()).toDays()
    } ?: 0L
    val todayMinutes = state.todaySeconds / 60
    val dayCounts = remember { mutableStateMapOf<java.time.LocalDate, Int>() }
    LaunchedEffect(state.project.projectId.value) {
        val counts = AppPreferences.getDailyWordCounts(context, state.project.projectId.value)
        android.util.Log.d(
            "StillpagePerf",
            "heatmap counts=${counts.size} keys=${counts.keys} today=${java.time.LocalDate.now()}",
        )
        dayCounts.clear()
        dayCounts.putAll(counts)
    }

    Column(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // 顶部：封面 + 信息块（与封面同高、四行均匀分布，和书库卡片一致）
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = state.project.title.take(1),
                    fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                    fontSize = 40.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            Column(
                modifier = Modifier
                    .padding(start = 16.dp)
                    .height(88.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = state.project.title,
                    fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                    fontSize = 24.sp,
                    lineHeight = 26.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "共${state.metadata.chapters.size}章",
                    fontSize = 13.sp,
                    lineHeight = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${state.counts.total}字",
                    fontSize = 13.sp,
                    lineHeight = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "创建${createdDays}天",
                    fontSize = 13.sp,
                    lineHeight = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 今日统计
        Text(
            text = "今日写作：${todayMinutes} 分钟",
            fontSize = 20.sp,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "今日字数：${formatWords(state.todayWords)}",
            fontSize = 20.sp,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "前台时间：${formatDuration(state.foregroundSeconds)}",
            fontSize = 20.sp,
            color = MaterialTheme.colorScheme.onBackground,
        )

        // 年度写作热力图（近 12 个月）
        Text(
            text = "写作热力图",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        WriteHeatmap(
            dayCounts = dayCounts,
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
        )
    }
    // 底部标语（固定最下方）
    Text(
        text = "文字，超脱飞扬",
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        fontSize = 13.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
    )
    }
}

/** 字数格式化：1.2万 / 12345。 */
private fun formatWords(count: Int): String =
    if (count >= 10000) {
        "%.1f万字".format(count / 10000.0)
    } else {
        "${count}字"
    }

/** 时长格式化：2小时 / 25分钟 / 30秒。 */
private fun formatDuration(seconds: Long): String = when {
    seconds >= 3600 -> "${seconds / 3600}小时"
    seconds >= 60 -> "${seconds / 60}分钟"
    seconds > 0 -> "${seconds}秒"
    else -> "0分钟"
}

/** 近 12 个月写作热力图：绿色色阶 + 月份/周标签 + 图例（纯纯写作风格）。 */
@Composable
private fun WriteHeatmap(
    dayCounts: Map<java.time.LocalDate, Int>,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
    val labelStyle = androidx.compose.ui.text.TextStyle(
        fontSize = 10.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val cell = 10.dp
    val gap = 2.dp
    val startDate = remember {
        java.time.LocalDate.now()
            .minusMonths(11)
            .with(java.time.DayOfWeek.MONDAY)
    }
    val endDate = remember { java.time.LocalDate.now() }
    val weekCount = remember {
        var weeks = 1
        var d = startDate
        while (d <= endDate) {
            if (d.dayOfWeek == java.time.DayOfWeek.MONDAY) weeks++
            d = d.plusDays(1)
        }
        weeks
    }
    // 绿色色阶（深→亮）
    val greens = listOf(
        androidx.compose.ui.graphics.Color(0xFF123D1A),
        androidx.compose.ui.graphics.Color(0xFF1E5E28),
        androidx.compose.ui.graphics.Color(0xFF2E7D32),
        androidx.compose.ui.graphics.Color(0xFF4CAF50),
        androidx.compose.ui.graphics.Color(0xFF7CFC8C),
    )
    val emptyColor = MaterialTheme.colorScheme.surface
    val scrollState = rememberScrollState()
    // 默认滚动到最右（今天），让用户直接看到最近的写作。
    LaunchedEffect(weekCount) {
        scrollState.scrollTo(scrollState.maxValue.coerceAtLeast(0))
    }
    Box(modifier = modifier.horizontalScroll(scrollState)) {
        Canvas(
            modifier = Modifier
                .width((weekCount * (cell.value + gap.value) + 44.dp.value).dp)
                .height((7 * (cell.value + gap.value) + 30.dp.value + 18.dp.value).dp),
        ) {
            val cellPx = cell.toPx()
            val gapPx = gap.toPx()
            val leftPad = 32.dp.toPx()
            val topPad = 18.dp.toPx()
            // 月份标签：每列开始新月份时绘制
            var date = startDate
            var weekIndex = 0
            var lastMonth = -1
            while (date <= endDate) {
                if (date.dayOfWeek == java.time.DayOfWeek.MONDAY) {
                    if (date.monthValue != lastMonth) {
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
            // 周标签：周一、三、五
            val dayLabels = listOf(0 to "一", 2 to "三", 4 to "五")
            dayLabels.forEach { (idx, label) ->
                drawText(
                    textMeasurer,
                    label,
                    topLeft = androidx.compose.ui.geometry.Offset(
                        0f,
                        topPad + idx * (cellPx + gapPx),
                    ),
                    style = labelStyle,
                )
            }
            // 网格
            date = startDate
            weekIndex = 0
            while (date <= endDate) {
                val dayIndex = date.dayOfWeek.value - 1
                val words = dayCounts[date] ?: 0
                val color = when {
                    words <= 0 -> emptyColor
                    words < 200 -> greens[0]
                    words < 500 -> greens[1]
                    words < 1200 -> greens[2]
                    words < 2500 -> greens[3]
                    else -> greens[4]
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
            // 图例
            val legendY = topPad + 7 * (cellPx + gapPx) + 6.dp.toPx()
            var legendX = leftPad
            drawText(
                textMeasurer,
                "1",
                topLeft = androidx.compose.ui.geometry.Offset(legendX, legendY),
                style = labelStyle,
            )
            legendX += 12.dp.toPx()
            greens.forEach { c ->
                drawRoundRect(
                    color = c,
                    topLeft = androidx.compose.ui.geometry.Offset(legendX, legendY - 6.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(cellPx, cellPx),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                        cellPx * 0.18f,
                        cellPx * 0.18f,
                    ),
                )
                legendX += cellPx + gapPx
            }
            drawText(
                textMeasurer,
                "2000+",
                topLeft = androidx.compose.ui.geometry.Offset(legendX + 2.dp.toPx(), legendY),
                style = labelStyle,
            )
        }
    }
}
