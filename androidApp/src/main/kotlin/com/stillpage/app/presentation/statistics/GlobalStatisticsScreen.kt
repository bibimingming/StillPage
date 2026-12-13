package com.stillpage.app.presentation.statistics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.stillpage.core.domain.LibraryProject
import com.stillpage.core.domain.WordCountRepository
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 单部作品在全局统计中的条目。 */
private data class ProjectStat(
    val project: LibraryProject,
    val wordCount: Int,
    val todaySeconds: Long,
    val chapterCount: Int = 0,
    val todayWords: Int = 0,
)

private sealed interface GlobalState {
    data object Loading : GlobalState
    data class Loaded(val items: List<ProjectStat>) : GlobalState
    data class Failed(val message: String) : GlobalState
}

/** 全局统计页（SP-0805）。 */
@Composable
fun GlobalStatisticsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val rootRepository = remember { LibraryRootRepository(context) }
    var state by remember { mutableStateOf<GlobalState>(GlobalState.Loading) }

    LaunchedEffect(Unit) {
        val access = rootRepository.openFileAccess()
        if (access == null) {
            state = GlobalState.Failed("尚未选择小说库目录")
            return@LaunchedEffect
        }
        state = withContext(Dispatchers.IO) {
            val scan = LibraryScanner(access).scan()
            val today = LocalDate.now()
            // 磁盘统计缓存：命中则秒开，避免逐章读正文。
            val cached = AppPreferences.getProjectStatsCacheMap(context)
            val items = scan.projects.map { project ->
                val cachedValue = cached[project.projectId.value]
                if (cachedValue != null) {
                    val parts = cachedValue.split(",")
                    ProjectStat(
                        project = project,
                        wordCount = parts.getOrNull(0)?.toIntOrNull() ?: 0,
                        todaySeconds = AppPreferences.getWritingSeconds(
                            context,
                            project.projectId.value,
                            today,
                        ),
                        chapterCount = parts.getOrNull(1)?.toIntOrNull() ?: 0,
                        todayWords = AppPreferences.getTodayWords(
                            context,
                            project.projectId.value,
                        ),
                    )
                } else {
                    // 缓存缺失：先显示 0（保证秒开），后台回填。
                    ProjectStat(
                        project = project,
                        wordCount = 0,
                        todaySeconds = AppPreferences.getWritingSeconds(
                            context,
                            project.projectId.value,
                            today,
                        ),
                        chapterCount = 0,
                        todayWords = AppPreferences.getTodayWords(
                            context,
                            project.projectId.value,
                        ),
                    )
                }
            }
            GlobalState.Loaded(items)
        }
        // 后台回填缺失缓存，回填后刷新界面。
        val current = state as? GlobalState.Loaded ?: return@LaunchedEffect
        val missing = current.items.filter { it.wordCount == 0 && it.chapterCount == 0 }
        if (missing.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                missing.forEach { stat ->
                    val metadata = runCatching {
                        ChapterManager(access).readMetadata(stat.project.folder)
                    }.getOrNull() ?: return@forEach
                    val wordCount = runCatching {
                        WordCountRepository(access)
                            .countProject(stat.project.folder, metadata).total
                    }.getOrDefault(0)
                    AppPreferences.setProjectStatsCache(
                        context,
                        stat.project.projectId.value,
                        wordCount,
                        metadata.chapters.size,
                        stat.todaySeconds,
                    )
                }
            }
            // 重新读取缓存刷新。
            val refreshed = AppPreferences.getProjectStatsCacheMap(context)
            state = GlobalState.Loaded(
                current.items.map { stat ->
                    val value = refreshed[stat.project.projectId.value] ?: return@map stat
                    val parts = value.split(",")
                    stat.copy(
                        wordCount = parts.getOrNull(0)?.toIntOrNull() ?: stat.wordCount,
                        chapterCount = parts.getOrNull(1)?.toIntOrNull() ?: stat.chapterCount,
                    )
                },
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        when (val current = state) {
            GlobalState.Loading -> Text(
                "正在统计…",
                modifier = Modifier.padding(StillpageSpacing.md),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            is GlobalState.Failed -> Text(
                current.message,
                modifier = Modifier.padding(StillpageSpacing.md),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )

            is GlobalState.Loaded -> GlobalContent(current.items)
        }
    }
}

@Composable
private fun GlobalContent(items: List<ProjectStat>) {
    val context = LocalContext.current
    val totalWords = items.sumOf { it.wordCount }
    val totalChapters = items.sumOf { it.chapterCount }
    val todayMinutes = items.sumOf { it.todaySeconds } / 60
    val todayWords = items.sumOf { it.todayWords }
    val foregroundSeconds = runCatching {
        kotlinx.coroutines.runBlocking { AppPreferences.getForegroundSeconds(context) }
    }.getOrDefault(0L)

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // 顶部：图标 + 信息块
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "静",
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
                        text = "静页",
                        fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                        fontSize = 24.sp,
                        lineHeight = 26.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "全部作品 ${items.size} 部",
                        fontSize = 13.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "共 $totalChapters 章",
                        fontSize = 13.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "$totalWords 字",
                        fontSize = 13.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = "今日写作：$todayMinutes 分钟",
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "今日字数：${formatGlobalWords(todayWords)}",
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "前台时间：${formatGlobalDuration(foregroundSeconds)}",
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )

            // 热力图占位
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface),
            ) {
                Text(
                    text = "热力图",
                    modifier = Modifier.align(Alignment.Center),
                    fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                    fontSize = 28.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                )
                Text(
                    text = java.time.Year.now().value.toString(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(12.dp),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                )
            }
        }
        // 底部标语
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

private fun formatGlobalWords(count: Int): String =
    if (count >= 10000) "%.1f万字".format(count / 10000.0) else "${count}字"

private fun formatGlobalDuration(seconds: Long): String = when {
    seconds >= 3600 -> "${seconds / 3600}小时"
    seconds >= 60 -> "${seconds / 60}分钟"
    seconds > 0 -> "${seconds}秒"
    else -> "0分钟"
}
