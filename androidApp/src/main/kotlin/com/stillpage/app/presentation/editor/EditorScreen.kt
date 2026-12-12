package com.stillpage.app.presentation.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import com.stillpage.app.data.library.LibraryRootRepository
import com.stillpage.app.data.library.LibraryScanner
import com.stillpage.app.data.library.OpenProjectUseCase
import com.stillpage.app.presentation.theme.StillpageSpacing
import com.stillpage.core.domain.LibraryProject
import com.stillpage.core.domain.ProjectId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 打开项目的状态。 */
private sealed interface EditorOpenState {
    data object Loading : EditorOpenState
    data class Opened(val project: LibraryProject) : EditorOpenState
    data class Failed(val message: String) : EditorOpenState
}

/**
 * 正文编辑器页面（SP-0203 骨架 / SP-0305 打开项目）。
 *
 * 根据稳定项目 ID 打开作品并显示标题；正文编辑在 P05 实现。
 * 打开失败时显示可诊断原因与返回入口（失效修复路径）。
 */
@Composable
fun EditorScreen(
    projectId: String,
    onBack: () -> Unit,
    onOpenWorks: () -> Unit,
) {
    val context = LocalContext.current
    val rootRepository = remember { LibraryRootRepository(context) }
    var state by remember { mutableStateOf<EditorOpenState>(EditorOpenState.Loading) }
    var showChapters by remember { mutableStateOf(false) }

    LaunchedEffect(projectId) {
        val id = runCatching { ProjectId.fromPersisted(projectId) }.getOrNull()
        if (id == null) {
            state = EditorOpenState.Failed("项目标识非法：$projectId")
            return@LaunchedEffect
        }

        val access = rootRepository.openFileAccess()
        if (access == null) {
            state = EditorOpenState.Failed("尚未选择小说库目录，请返回作品库重新选择")
            return@LaunchedEffect
        }

        val result = try {
            withContext(Dispatchers.IO) { OpenProjectUseCase(LibraryScanner(access)).open(id) }
        } catch (error: CancellationException) {
            // 页面切换导致的取消不是打开失败。
            throw error
        } catch (error: Exception) {
            Result.failure(error)
        }
        state = result.fold(
            onSuccess = { project -> EditorOpenState.Opened(project) },
            onFailure = { error -> EditorOpenState.Failed(error.message ?: "无法打开作品") },
        )
    }

    val title = when (val current = state) {
        EditorOpenState.Loading -> "正在打开…"
        is EditorOpenState.Opened -> current.project.title.ifBlank { "未命名作品" }
        is EditorOpenState.Failed -> "无法打开"
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = StillpageSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = onBack) {
                    Text("返回", style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    enabled = state is EditorOpenState.Opened,
                    onClick = { showChapters = true },
                ) {
                    Text("目录", style = MaterialTheme.typography.bodyMedium)
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = StillpageSpacing.lg),
                contentAlignment = Alignment.Center,
            ) {
                when (val current = state) {
                    EditorOpenState.Loading -> Text(
                        "正在打开作品…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    is EditorOpenState.Failed -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(StillpageSpacing.md),
                    ) {
                        Text(
                            current.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            "作品可能被移动或删除；返回作品库重新扫描，或检查小说库目录授权。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    is EditorOpenState.Opened -> Text(
                        "正文编辑区\n\n编辑器在 P05 实现，这里只验证打开与标题",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = StillpageSpacing.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = onOpenWorks) {
                    Text("作品管理", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        if (showChapters) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(StillpageSpacing.md),
                ) {
                    Text("章节目录（占位）", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "卷章管理在 P07 实现",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = { showChapters = false }) {
                        Text("关闭目录", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
