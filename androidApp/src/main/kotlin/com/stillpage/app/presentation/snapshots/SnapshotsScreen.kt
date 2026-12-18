package com.stillpage.app.presentation.snapshots

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.zIndex
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stillpage.app.data.library.LibraryRootRepository
import com.stillpage.app.data.prefs.AppPreferences
import com.stillpage.app.presentation.home.StillpageTopBar
import com.stillpage.core.domain.RestoreResult
import com.stillpage.core.domain.RestoreUseCase
import com.stillpage.core.domain.SnapshotInfo
import com.stillpage.core.domain.SnapshotRepository
import com.stillpage.core.domain.SnapshotResult
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 快照页：快照列表 + 手动创建 + 恢复。 */
@Composable
fun SnapshotsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val rootRepository = remember { LibraryRootRepository(context) }
    val scope = rememberCoroutineScope()
    var folder by remember { mutableStateOf<String?>(null) }
    var snapshots by remember { mutableStateOf<List<SnapshotInfo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var noteDraft by remember { mutableStateOf("") }
    var restoreTarget by remember { mutableStateOf<SnapshotInfo?>(null) }
    var message by remember { mutableStateOf("") }
    var bookTitle by remember { mutableStateOf("") }

    fun refresh() {
        scope.launch {
            val access = rootRepository.openFileAccess() ?: return@launch
            val f = folder ?: return@launch
            snapshots = withContext(Dispatchers.IO) {
                SnapshotRepository(access).list(f)
            }
        }
    }

    LaunchedEffect(Unit) {
        // 每次进入都按「当前最近打开的书籍」加载，保证各书快照独立显示。
        folder = AppPreferences.getRecentProjectFolder(context)
        loading = false
        refresh()
        // 显示当前书籍名（快照按书籍独立）。
        folder?.let { f ->
            val access = rootRepository.openFileAccess()
            if (access != null) {
                bookTitle = withContext(Dispatchers.IO) {
                    runCatching {
                        val json = (
                            access.readText("$f/project.json")
                                as? com.stillpage.core.domain.FileAccessResult.Success
                            )?.value
                        if (json != null) {
                            val meta = com.stillpage.core.domain.ProjectMetadataParser.parse(json)
                            (meta as? com.stillpage.core.domain.ProjectMetadataResult.Success)
                                ?.metadata?.title.orEmpty()
                        } else {
                            ""
                        }
                    }.getOrDefault("")
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // 顶栏悬浮在内容之上（内容可滚到顶栏下方）。
        StillpageTopBar(
            title = "快照",
            onLeftMenu = onBack,
            onChapterMenu = {},
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .zIndex(10f),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 80.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (bookTitle.isNotBlank()) {
                    "《$bookTitle》· 手动快照（与自动备份相互独立）"
                } else {
                    "手动快照（与自动备份相互独立）"
                },
                modifier = Modifier.weight(1f),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "创建快照",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(22.dp)
                    .clickable {
                        noteDraft = ""
                        showCreateDialog = true
                    },
            )
        }
        if (message.isNotBlank()) {
            Text(
                text = message,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (loading) {
            Text(
                text = "正在加载…",
                modifier = Modifier.padding(24.dp),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (snapshots.isEmpty()) {
            Text(
                text = if (folder == null) {
                    "请先在编辑器中打开一本书"
                } else {
                    "还没有快照，点右上角 + 创建"
                },
                modifier = Modifier.padding(24.dp),
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(snapshots, key = { it.path }) { snapshot ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { restoreTarget = snapshot }
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = formatSnapshotTime(snapshot),
                                fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            if (snapshot.note.isNotBlank()) {
                                Text(
                                    text = snapshot.note,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (snapshot.corrupted) {
                                Text(
                                    text = "快照已损坏，无法恢复",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }

                    }
                }
            }
        }
    }

    // 创建快照
    if (showCreateDialog) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            onDismissRequest = { showCreateDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    showCreateDialog = false
                    scope.launch {
                        val access = rootRepository.openFileAccess() ?: return@launch
                        val f = folder ?: return@launch
                        val result = withContext(Dispatchers.IO) {
                            SnapshotRepository(access).create(f, noteDraft.trim())
                        }
                        message = when (result) {
                            is SnapshotResult.Created -> {
                                // 立即插入列表（不等重新读取），符合实时反馈原则。
                                snapshots = listOf(result.info) + snapshots
                                "快照已创建"
                            }
                            is SnapshotResult.Failed -> "创建失败：${result.message}"
                        }
                        refresh()
                    }
                }) { Text("创建") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("取消") }
            },
            title = { Text("创建快照") },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    singleLine = true,
                    label = { Text("备注（可选）") },
                )
            },
        )
    }

    // 恢复确认
    restoreTarget?.let { target ->
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            onDismissRequest = { restoreTarget = null },
            confirmButton = {
                TextButton(onClick = {
                    restoreTarget = null
                    scope.launch {
                        val access = rootRepository.openFileAccess() ?: return@launch
                        val f = folder ?: return@launch
                        val result = withContext(Dispatchers.IO) {
                            RestoreUseCase(access, SnapshotRepository(access))
                                .restore(f, target.path)
                        }
                        message = when (result) {
                            is RestoreResult.Restored -> {
                                // 恢复成功：清理派生缓存（正文文件是权威，缓存按恢复后的文件重建）。
                                // 保留历史统计与最近打开记录：它们不能从正文重建，恢复快照不应丢失。
                                runCatching {
                                    val metadata = withContext(Dispatchers.IO) {
                                        com.stillpage.core.domain.ChapterManager(access)
                                            .readMetadata(f)
                                    }
                                    val restoredProjectId = metadata?.projectId
                                        ?.takeIf { it.isNotBlank() }
                                        ?: AppPreferences.getRecentProjectId(context)
                                    if (restoredProjectId != null) {
                                        AppPreferences.clearProjectCaches(
                                            context,
                                            restoredProjectId,
                                            metadata?.chapters?.map { it.id }.orEmpty(),
                                            keepHistory = true,
                                            clearRecent = false,
                                        )
                                    }
                                }.onFailure {
                                    android.util.Log.w("Stillpage", "恢复后清理项目缓存失败", it)
                                }
                                // 恢复后内存缓存一律作废（否则会继续显示恢复前内容）。
                                com.stillpage.app.presentation.editor.EditorCache.invalidate()
                                "已恢复（当前版本已保护为快照）"
                            }
                            is RestoreResult.Failed -> "恢复失败：${result.message}"
                        }
                        refresh()
                    }
                }) {
                    Text("恢复", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { restoreTarget = null }) { Text("取消") }
            },
            title = { Text("恢复快照") },
            text = {
                Text("将用该快照覆盖当前项目（恢复前会自动保护当前版本）。确定继续？")
            },
        )
        }
    }
}

private fun formatSnapshotTime(snapshot: SnapshotInfo): String {
    val time = snapshot.createdAt ?: return "未知时间"
    val local = time.atZone(ZoneId.systemDefault())
    return DateTimeFormatter.ofPattern("yyyy年MM月dd日 HH:mm").format(local)
}
