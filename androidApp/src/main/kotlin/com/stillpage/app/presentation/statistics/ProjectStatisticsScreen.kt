package com.stillpage.app.presentation.statistics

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
            val scan = LibraryScanner(access).scan()
            val project = scan.projects.firstOrNull { it.projectId == id }
                ?: return@withContext StatisticsState.Failed("未找到该作品")
            val metadata = ChapterManager(access).readMetadata(project.folder)
                ?: return@withContext StatisticsState.Failed("无法读取 project.json")
            val counts = WordCountRepository(access).also { it.invalidate() }
                .countProject(project.folder, metadata)
            val todaySeconds = AppPreferences.getWritingSeconds(
                context,
                projectId,
                LocalDate.now(),
            )
            StatisticsState.Loaded(project, metadata, counts, todaySeconds)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = StillpageSpacing.sm),
        ) {
            TextButton(onClick = onBack) {
                Text("返回", style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                "统计",
                modifier = Modifier.padding(start = StillpageSpacing.md),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(StillpageSpacing.md),
        verticalArrangement = Arrangement.spacedBy(StillpageSpacing.sm),
    ) {
        Text(state.project.title, style = MaterialTheme.typography.bodyLarge)

        Text(
            "总字数：${state.counts.total}",
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            "今日写作：${state.todaySeconds / 60} 分钟",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
            "各卷字数",
            modifier = Modifier.padding(top = StillpageSpacing.md),
            style = MaterialTheme.typography.bodyMedium,
        )
        val volumeTitles = state.metadata.volumes.associate { it.id to it.title }
        state.metadata.volumes.sortedBy { it.order }.forEach { volume ->
            val count = state.counts.byVolume[volume.id] ?: 0
            Text(
                "卷 · ${volume.title}：$count 字",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val noVolumeCount = state.counts.byVolume[null] ?: 0
        Text(
            "无卷章节：$noVolumeCount 字",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
            "各章节字数",
            modifier = Modifier.padding(top = StillpageSpacing.md),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (state.metadata.chapters.isEmpty()) {
            Text(
                "还没有章节",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val numbers = ChapterNumbering.numbers(state.metadata, ChapterNumberingPolicy())
            state.metadata.chapters
                .sortedWith(compareBy({ it.volumeId == null }, { it.order }))
                .forEach { chapter ->
                    val number = numbers[chapter.id]
                    val count = state.counts.byChapter[chapter.id] ?: 0
                    val volumeTitle = chapter.volumeId?.let { volumeTitles[it] }
                    Text(
                        buildString {
                            if (number != null) append("${ChapterNumbering.label(number)} · ")
                            append(chapter.title)
                            append("：$count 字")
                            if (volumeTitle != null) append("（$volumeTitle）")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
        }

        Text(
            "趋势数据积累中（暂不显示曲线）",
            modifier = Modifier.padding(top = StillpageSpacing.md),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
