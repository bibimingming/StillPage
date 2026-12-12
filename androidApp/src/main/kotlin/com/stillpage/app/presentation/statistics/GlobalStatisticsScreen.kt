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
            val items = scan.projects.map { project ->
                val metadata = ChapterManager(access).readMetadata(project.folder)
                val wordCount = if (metadata != null) {
                    WordCountRepository(access).countProject(project.folder, metadata).total
                } else {
                    0
                }
                val todaySeconds = AppPreferences.getWritingSeconds(
                    context,
                    project.projectId.value,
                    today,
                )
                ProjectStat(project = project, wordCount = wordCount, todaySeconds = todaySeconds)
            }
            GlobalState.Loaded(items)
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
                "全局统计",
                modifier = Modifier.padding(start = StillpageSpacing.md),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(StillpageSpacing.md),
        verticalArrangement = Arrangement.spacedBy(StillpageSpacing.sm),
    ) {
        if (items.isEmpty()) {
            Text(
                "还没有作品。创建作品后这里会汇总全部字数与写作时长。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return
        }

        val totalWords = items.sumOf { it.wordCount }
        val todayMinutes = items.sumOf { it.todaySeconds } / 60

        Text("全部作品：${items.size} 部", style = MaterialTheme.typography.bodyMedium)
        Text("总字数：$totalWords", style = MaterialTheme.typography.bodyLarge)
        Text(
            "今日写作：$todayMinutes 分钟",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
            "各作品字数",
            modifier = Modifier.padding(top = StillpageSpacing.md),
            style = MaterialTheme.typography.bodyMedium,
        )
        items.sortedByDescending { it.wordCount }.forEach { item ->
            Text(
                "${item.project.title}：${item.wordCount} 字 · 今日 ${item.todaySeconds / 60} 分钟",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            "今日新增字数与趋势数据积累中（暂不显示）",
            modifier = Modifier.padding(top = StillpageSpacing.md),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
