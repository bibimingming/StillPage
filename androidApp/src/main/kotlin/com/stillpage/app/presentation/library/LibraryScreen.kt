package com.stillpage.app.presentation.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import com.stillpage.app.data.library.LibraryRootRepository
import com.stillpage.app.data.prefs.AppPreferences
import com.stillpage.app.data.library.LibraryScanResult
import com.stillpage.app.data.library.LibraryScanner
import com.stillpage.app.data.library.ProjectCreator
import com.stillpage.app.data.library.ProjectDeleter
import com.stillpage.app.data.library.ProjectRenamer
import com.stillpage.app.presentation.theme.StillpageSpacing
import com.stillpage.core.domain.LibraryProject
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 作品库加载状态。 */
private sealed interface ScanState {
    data object Idle : ScanState
    data object Loading : ScanState
    data class Ready(val result: LibraryScanResult) : ScanState
    data class Failed(val message: String) : ScanState
}

private val updatedAtFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault())

/**
 * 作品库页面（SP-0302 / SP-0303）。
 *
 * 当前实现：库根目录选择与记忆、作品列表只读展示、加载与错误状态。
 * 新建/删除作品、字数统计等留到后续任务。
 */
@Composable
fun LibraryScreen(
    onOpenEditor: (String) -> Unit,
    onOpenWorks: () -> Unit,
    onOpenPrototype: () -> Unit,
) {
    val context = LocalContext.current
    val rootRepository = remember { LibraryRootRepository(context) }
    val scope = rememberCoroutineScope()

    var rootUri by remember { mutableStateOf<Uri?>(null) }
    var permissionValid by remember { mutableStateOf(true) }
    var loaded by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var scanState by remember { mutableStateOf<ScanState>(ScanState.Idle) }
    var recentProjectId by remember { mutableStateOf<String?>(null) }
    var scanVersion by remember { mutableStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    var createError by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<LibraryProject?>(null) }
    var renameTitle by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf(false) }
    var renameError by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<LibraryProject?>(null) }
    var deleteConfirmed by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val saved = rootRepository.savedRoot()
        rootUri = saved
        permissionValid = saved?.let { rootRepository.isPermissionValid(it) } ?: true
        recentProjectId = AppPreferences.getRecentProjectId(context)
        loaded = true
    }

    LaunchedEffect(rootUri, permissionValid, scanVersion) {
        val uri = rootUri
        when {
            uri == null -> scanState = ScanState.Idle
            !permissionValid -> scanState = ScanState.Failed("目录授权已失效，请重新选择")
            else -> {
                scanState = ScanState.Loading
                scanState = try {
                    val access = rootRepository.openFileAccess()
                    if (access == null) {
                        ScanState.Failed("尚未选择小说库目录")
                    } else {
                        val result = withContext(Dispatchers.IO) { LibraryScanner(access).scan() }
                        ScanState.Ready(result)
                    }
                } catch (error: CancellationException) {
                    // 页面切换导致的取消不是失败，交给协程正常结束。
                    throw error
                } catch (error: Exception) {
                    ScanState.Failed("读取作品库失败：${error.message ?: "未知错误"}")
                }
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) {
            message = "已取消选择"
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val saved = rootRepository.saveRoot(uri)
            if (saved) {
                rootUri = uri
                permissionValid = true
                message = "已选择小说库目录：${rootRepository.readablePath(uri)}"
            } else {
                message = "无法保存目录授权，请重试或换一个目录"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(StillpageSpacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("静页", style = MaterialTheme.typography.headlineMedium)
            TextButton(onClick = onOpenPrototype) {
                Text(
                    "技术验证",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(StillpageSpacing.xs)) {
            Text(
                "小说库目录",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when {
                !loaded -> Text("正在读取…", style = MaterialTheme.typography.bodySmall)
                rootUri == null -> Text("未选择目录", style = MaterialTheme.typography.bodyLarge)
                !permissionValid -> Text(
                    "目录授权已失效，请重新选择",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                )
                else -> Text(
                    rootRepository.readablePath(rootUri!!),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(StillpageSpacing.sm)) {
                TextButton(onClick = { picker.launch(null) }) {
                    Text(if (rootUri == null) "选择目录" else "重新选择")
                }
                if (rootUri != null && permissionValid) {
                    TextButton(onClick = {
                        newTitle = ""
                        createError = null
                        showCreateDialog = true
                    }) {
                        Text("创建作品")
                    }
                }
            }
            message?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(StillpageSpacing.md))

        Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (val state = scanState) {
                ScanState.Idle -> LibraryHint("请先选择小说库目录")
                ScanState.Loading -> LibraryHint("正在读取作品库…")
                is ScanState.Failed -> Text(
                    state.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                is ScanState.Ready -> LibraryProjectList(
                    result = state.result,
                    recentProjectId = recentProjectId,
                    onRenameProject = { project ->
                        renameTarget = project
                        renameTitle = project.title
                        renameError = null
                    },
                    onDeleteProject = { project ->
                        deleteTarget = project
                        deleteConfirmed = false
                        deleteError = null
                    },
                    onOpenProject = { projectId ->
                        // 点击即视为打开：先记录最近打开，且不因随后快速返回而被取消。
                        scope.launch(NonCancellable) {
                            AppPreferences.setRecentProject(
                                context,
                                projectId.value,
                                Instant.now().toString(),
                            )
                        }
                        recentProjectId = projectId.value
                        onOpenEditor(projectId.value)
                    },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            TextButton(onClick = onOpenWorks) {
                Text("作品管理", style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (showCreateDialog) {
            AlertDialog(
                onDismissRequest = { if (!creating) showCreateDialog = false },
                title = { Text("创建作品") },
                text = {
                    Column {
                        OutlinedTextField(
                            value = newTitle,
                            onValueChange = { newTitle = it },
                            label = { Text("作品名称") },
                            singleLine = true,
                        )
                        createError?.let { reason ->
                            Text(
                                reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !creating,
                        onClick = {
                            rootUri ?: return@TextButton
                            creating = true
                            scope.launch {
                                val access = rootRepository.openFileAccess()
                                if (access == null) {
                                    creating = false
                                    createError = "尚未选择小说库目录"
                                    return@launch
                                }
                                val result = withContext(Dispatchers.IO) { ProjectCreator(access).create(newTitle) }
                                creating = false
                                if (result.isSuccess) {
                                    showCreateDialog = false
                                    newTitle = ""
                                    createError = null
                                    scanVersion += 1
                                } else {
                                    createError = result.exceptionOrNull()?.message ?: "创建失败"
                                }
                            }
                        },
                    ) {
                        Text(if (creating) "创建中…" else "创建")
                    }
                },
                dismissButton = {
                    TextButton(enabled = !creating, onClick = { showCreateDialog = false }) {
                        Text("取消")
                    }
                },
            )
        }

        renameTarget?.let { project ->
            AlertDialog(
                onDismissRequest = { if (!renaming) renameTarget = null },
                title = { Text("重命名作品") },
                text = {
                    Column {
                        OutlinedTextField(
                            value = renameTitle,
                            onValueChange = { renameTitle = it },
                            label = { Text("作品名称") },
                            singleLine = true,
                        )
                        Text(
                            "只修改标题，不会重命名项目文件夹",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        renameError?.let { reason ->
                            Text(
                                reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !renaming,
                        onClick = {
                            rootUri ?: return@TextButton
                            renaming = true
                            scope.launch {
                                val access = rootRepository.openFileAccess()
                                if (access == null) {
                                    renaming = false
                                    renameError = "尚未选择小说库目录"
                                    return@launch
                                }
                                val result = withContext(Dispatchers.IO) {
                                    ProjectRenamer(access).rename(project.folder, renameTitle)
                                }
                                renaming = false
                                if (result.isSuccess) {
                                    renameTarget = null
                                    scanVersion += 1
                                } else {
                                    renameError = result.exceptionOrNull()?.message ?: "重命名失败"
                                }
                            }
                        },
                    ) {
                        Text(if (renaming) "保存中…" else "保存")
                    }
                },
                dismissButton = {
                    TextButton(enabled = !renaming, onClick = { renameTarget = null }) {
                        Text("取消")
                    }
                },
            )
        }

        deleteTarget?.let { project ->
            AlertDialog(
                onDismissRequest = { if (!deleting) deleteTarget = null },
                title = { Text("永久删除作品") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(StillpageSpacing.sm)) {
                        Text(
                            "将永久删除「${project.title}」及其目录「${project.folder}」。",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "这个操作会删除正文文件、备份与快照，且无法恢复。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = deleteConfirmed,
                                onCheckedChange = { deleteConfirmed = it },
                            )
                            Text(
                                "我确认永久删除，不可恢复",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        deleteError?.let { reason ->
                            Text(
                                reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = deleteConfirmed && !deleting,
                        onClick = {
                            rootUri ?: return@TextButton
                            deleting = true
                            scope.launch {
                                val access = rootRepository.openFileAccess()
                                if (access == null) {
                                    deleting = false
                                    deleteError = "尚未选择小说库目录"
                                    return@launch
                                }
                                val result = withContext(Dispatchers.IO) {
                                    ProjectDeleter(access).delete(project.folder)
                                }
                                deleting = false
                                if (result.isSuccess) {
                                    deleteTarget = null
                                    scanVersion += 1
                                } else {
                                    deleteError = result.exceptionOrNull()?.message ?: "删除失败"
                                }
                            }
                        },
                    ) {
                        Text(
                            if (deleting) "删除中…" else "永久删除",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                },
                dismissButton = {
                    TextButton(enabled = !deleting, onClick = { deleteTarget = null }) {
                        Text("取消")
                    }
                },
            )
        }
    }
}

@Composable
private fun LibraryHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun LibraryProjectList(
    result: LibraryScanResult,
    recentProjectId: String?,
    onOpenProject: (com.stillpage.core.domain.ProjectId) -> Unit,
    onRenameProject: (LibraryProject) -> Unit,
    onDeleteProject: (LibraryProject) -> Unit,
) {
    if (result.projects.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(StillpageSpacing.md),
        ) {
            Text("还没有作品", style = MaterialTheme.typography.bodyLarge)
            Text(
                "点击「创建作品」新建一部小说",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(result.projects) { project ->
            ProjectRow(
                project = project,
                isRecent = project.projectId.value == recentProjectId,
                onClick = { onOpenProject(project.projectId) },
                onRename = { onRenameProject(project) },
                onDelete = { onDeleteProject(project) },
            )
        }
        if (result.problems.isNotEmpty()) {
            item {
                Text(
                    "有 ${result.problems.size} 个项目无法读取：${result.problems.first()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun ProjectRow(
    project: LibraryProject,
    isRecent: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = StillpageSpacing.sm),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                project.title.ifBlank { "未命名作品" },
                style = MaterialTheme.typography.bodyLarge,
            )
            if (isRecent) {
                Text(
                    "  最近打开",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (project.folder != project.title) {
            Text(
                "目录：${project.folder}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            project.updatedAt?.let { "更新于 ${updatedAtFormatter.format(it)}" } ?: "无更新时间记录",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(StillpageSpacing.xs)) {
            TextButton(onClick = onRename) {
                Text(
                    "改名",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onDelete) {
                Text(
                    "删除",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
