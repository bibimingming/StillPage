package com.stillpage.app.presentation.editor

import android.app.Activity
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import com.stillpage.app.data.library.LibraryRootRepository
import com.stillpage.app.data.library.LibraryScanner
import com.stillpage.app.data.library.OpenProjectUseCase
import com.stillpage.app.data.library.ProjectMetadataRepository
import com.stillpage.app.data.prefs.AppPreferences
import com.stillpage.app.presentation.theme.StillpageSpacing
import com.stillpage.core.domain.AutoBackupService
import com.stillpage.core.domain.AutoSaveController
import com.stillpage.core.domain.ChapterContentRepository
import com.stillpage.core.domain.BatchChapterUseCase
import com.stillpage.core.domain.ChapterNumbering
import com.stillpage.core.domain.ChapterNumberingPolicy
import com.stillpage.core.domain.NumberingMode
import com.stillpage.core.domain.ProjectWordCount
import com.stillpage.core.domain.WordCountRepository
import com.stillpage.core.domain.WritingSessionTracker
import com.stillpage.core.domain.ChapterManager
import com.stillpage.core.domain.ChapterRef
import com.stillpage.core.domain.ChapterId
import com.stillpage.core.domain.ChapterTextError
import com.stillpage.core.domain.ChapterTextResult
import com.stillpage.core.domain.EditorEvent
import com.stillpage.core.domain.EditorPosition
import com.stillpage.core.domain.EditorExperience
import com.stillpage.core.domain.EditorFontFamily
import com.stillpage.core.domain.EditorPreferences
import com.stillpage.core.domain.EditorState
import com.stillpage.core.domain.EditorStatus
import com.stillpage.core.domain.ProjectMetadata
import com.stillpage.core.domain.VolumeRef
import com.stillpage.core.domain.FileFingerprint
import com.stillpage.core.domain.SaveCoordinator
import com.stillpage.core.domain.SaveResult
import com.stillpage.core.domain.SearchHit
import com.stillpage.core.domain.SearchRepository
import com.stillpage.core.domain.SnapshotInfo
import com.stillpage.core.domain.SnapshotRepository
import com.stillpage.core.domain.SnapshotResult
import com.stillpage.core.domain.RestoreResult
import com.stillpage.core.domain.RestoreUseCase
import com.stillpage.core.domain.reduceEditorState
import com.stillpage.core.domain.LibraryProject
import com.stillpage.core.domain.ProjectFileAccess
import com.stillpage.core.domain.ProjectId
import com.stillpage.core.domain.ProjectMetadataError
import com.stillpage.core.domain.ProjectMetadataResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale

/** 加载结果（SP-0501/SP-0502）。 */
private sealed interface EditorLoadResult {
    data class Loaded(
        val project: LibraryProject,
        val chapterTitle: String,
        val chapterId: ChapterId,
        val text: String,
    ) : EditorLoadResult

    data class Failed(val message: String) : EditorLoadResult
}

/**
 * 正文编辑器页面（SP-0501）。
 *
 * 打开作品 → 读取第一个章节正文 → 用原生 EditText 显示与编辑。
 * 不做自动保存（SP-0603）、不保存旋转状态（SP-0502）。
 */
@Composable
fun EditorScreen(
    projectId: String,
    onBack: () -> Unit,
    onOpenWorks: () -> Unit,
    onOpenStatistics: () -> Unit,
    chapterIdParam: String? = null,
    cursorParam: Int? = null,
    onOpenChapter: (String, Int) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val rootRepository = remember { LibraryRootRepository(context) }

    var editorState by remember { mutableStateOf(EditorState()) }
    var projectTitle by remember { mutableStateOf("") }
    var chapterTitle by remember { mutableStateOf("") }
    var loadError by remember { mutableStateOf<String?>(null) }
    var showChapters by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var preferences by remember { mutableStateOf(EditorPreferences()) }
    var experience by remember { mutableStateOf(EditorExperience()) }
    var restorePosition by remember { mutableStateOf<EditorPosition?>(null) }
    var latestPosition by remember { mutableStateOf(EditorPosition.START) }
    var projectFolder by remember { mutableStateOf<String?>(null) }
    var showSnapshots by remember { mutableStateOf(false) }
    var snapshots by remember { mutableStateOf<List<SnapshotInfo>>(emptyList()) }
    var snapshotNote by remember { mutableStateOf("") }
    var snapshotCreating by remember { mutableStateOf(false) }
    var snapshotError by remember { mutableStateOf<String?>(null) }
    var restoreTarget by remember { mutableStateOf<SnapshotInfo?>(null) }
    var restoring by remember { mutableStateOf(false) }
    var restoreMessage by remember { mutableStateOf<String?>(null) }
    var baseline by remember { mutableStateOf<FileFingerprint?>(null) }
    var chaptersMetadata by remember { mutableStateOf<ProjectMetadata?>(null) }
    var chaptersBusy by remember { mutableStateOf(false) }
    var chaptersError by remember { mutableStateOf<String?>(null) }
    var newChapterTitle by remember { mutableStateOf("") }
    var newVolumeTitle by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<ChapterRef?>(null) }
    var renameVolumeTarget by remember { mutableStateOf<VolumeRef?>(null) }
    var renameText by remember { mutableStateOf("") }
    var copyTarget by remember { mutableStateOf<ChapterRef?>(null) }
    var copyText by remember { mutableStateOf("") }
    var deleteChapterTarget by remember { mutableStateOf<ChapterRef?>(null) }
    var deleteVolumeTarget by remember { mutableStateOf<VolumeRef?>(null) }
    var chapterMenuTarget by remember { mutableStateOf<ChapterRef?>(null) }
    var moveTarget by remember { mutableStateOf<ChapterRef?>(null) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedChapterIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var batchDeleteConfirm by remember { mutableStateOf(false) }
    var batchMoveConfirm by remember { mutableStateOf(false) }
    var numberingMode by remember { mutableStateOf(NumberingMode.VolumeLocal) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchHits by remember { mutableStateOf<List<SearchHit>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var wordCounts by remember { mutableStateOf<ProjectWordCount?>(null) }
    var todaySeconds by remember { mutableStateOf(0L) }
    val sessionTracker = remember { WritingSessionTracker() }
    val saveMutex = remember { Mutex() }
    var reloadToken by remember { mutableStateOf(0) }
    val autoSave = remember { AutoSaveController() }
    val lifecycleOwner = LocalLifecycleOwner.current

    val scope = rememberCoroutineScope()

    suspend fun performSave(text: String) {
        val chapterId = editorState.chapterId ?: return
        val folder = projectFolder ?: run {
            editorState = reduceEditorState(editorState, EditorEvent.SaveFailed("尚未打开作品"))
            return
        }

        // 串行化「冲突检测 + 写入」，避免并发保存误报冲突（SP-0607 修复）。
        saveMutex.withLock {
        val access = rootRepository.openFileAccess() ?: run {
            editorState = reduceEditorState(editorState, EditorEvent.SaveFailed("尚未选择小说库目录"))
            return
        }

        val currentContent = withContext(Dispatchers.IO) {
            ChapterContentRepository(access).read(folder, chapterId)
        }
        val currentText = when (currentContent) {
            is ChapterTextResult.Success -> currentContent.text
            is ChapterTextResult.Failure -> {
                editorState = reduceEditorState(editorState, EditorEvent.ExternalChangeDetected(""))
                return
            }
        }
        val knownBaseline = baseline
        if (knownBaseline != null && FileFingerprint.of(currentText) != knownBaseline) {
            editorState = reduceEditorState(editorState, EditorEvent.ExternalChangeDetected(currentText))
            return
        }

        editorState = reduceEditorState(editorState, EditorEvent.SaveStarted)
        val coordinator = SaveCoordinator { _, toSave ->
            withContext(Dispatchers.IO) {
                ChapterContentRepository(access).write(folder, chapterId, toSave)
            }
        }
        val result = coordinator.save(chapterId, text)
        editorState = when (result) {
            is SaveResult.Saved -> {
                baseline = FileFingerprint.of(text)
                reduceEditorState(editorState, EditorEvent.SaveSucceeded(text)).also {
                    // 备份基于刚成功保存的文本；备份失败不影响正文与保存状态（SP-0604）。
                    runCatching {
                        rootRepository.openFileAccess()?.let { backupAccess ->
                            when (val backupResult = AutoBackupService(backupAccess).backup(folder, chapterId, text)) {
                                is com.stillpage.core.domain.BackupResult.Failed ->
                                    android.util.Log.w("Stillpage", "备份失败: ${backupResult.message}")
                                is com.stillpage.core.domain.BackupResult.Created -> Unit
                            }
                        }
                    }.onFailure { android.util.Log.w("Stillpage", "备份异常", it) }
                }
            }
            is SaveResult.Failed -> reduceEditorState(editorState, EditorEvent.SaveFailed(result.message))
        }
        }
    }

    suspend fun loadSnapshots() {
        val access = rootRepository.openFileAccess() ?: return
        val folder = projectFolder ?: return
        snapshots = withContext(Dispatchers.IO) { SnapshotRepository(access).list(folder) }
    }

    suspend fun createSnapshot(note: String) {
        val access = rootRepository.openFileAccess()
        val folder = projectFolder
        if (access == null || folder == null) {
            snapshotError = "尚未打开作品"
            return
        }
        snapshotCreating = true
        snapshotError = null
        val result = withContext(Dispatchers.IO) { SnapshotRepository(access).create(folder, note) }
        snapshotCreating = false
        when (result) {
            is SnapshotResult.Created -> {
                snapshotNote = ""
                loadSnapshots()
            }
            is SnapshotResult.Failed -> snapshotError = result.message
        }
    }

    suspend fun restoreSnapshot(snapshot: SnapshotInfo) {
        val access = rootRepository.openFileAccess()
        val folder = projectFolder
        if (access == null || folder == null) {
            restoreMessage = "尚未打开作品"
            return
        }
        restoring = true
        restoreMessage = null
        val result = withContext(Dispatchers.IO) {
            RestoreUseCase(access, SnapshotRepository(access)).restore(folder, snapshot.path)
        }
        restoring = false
        when (result) {
            is RestoreResult.Restored -> {
                restoreTarget = null
                restoreMessage = "恢复成功，请返回作品库后重新打开作品查看"
                loadSnapshots()
            }
            is RestoreResult.Failed -> restoreMessage = result.message
        }
    }

    suspend fun runSearch(query: String) {
        val access = rootRepository.openFileAccess() ?: return
        val folder = projectFolder ?: return
        searching = true
        val hits = withContext(Dispatchers.IO) {
            val metadata = chaptersMetadata
                ?: ChapterManager(access).readMetadata(folder)
            if (metadata == null) {
                emptyList()
            } else {
                SearchRepository(access).search(folder, metadata, query)
            }
        }
        searchHits = hits
        searching = false
    }

    suspend fun loadChapters() {
        val access = rootRepository.openFileAccess() ?: return
        val folder = projectFolder ?: return
        val metadata = withContext(Dispatchers.IO) { ChapterManager(access).readMetadata(folder) }
        chaptersMetadata = metadata
        wordCounts = if (metadata == null) {
            null
        } else {
            withContext(Dispatchers.IO) {
                WordCountRepository(access).also { it.invalidate() }.countProject(folder, metadata)
            }
        }
    }

    suspend fun runChapterAction(action: String, block: suspend (access: com.stillpage.core.domain.ProjectFileAccess, folder: String) -> Result<*>) {
        val access = rootRepository.openFileAccess()
        val folder = projectFolder
        if (access == null || folder == null) {
            chaptersError = "尚未打开作品"
            return
        }
        chaptersBusy = true
        chaptersError = null
        val result = withContext(Dispatchers.IO) { block(access, folder) }
        chaptersBusy = false
        if (result.isFailure) {
            chaptersError = "${action}失败：${result.exceptionOrNull()?.message ?: "未知错误"}"
        }
        loadChapters()
    }

    fun reloadExternal() {
        val external = editorState.externalText ?: return
        val chapterId = editorState.chapterId ?: return
        editorState = EditorState(
            chapterId = chapterId,
            savedText = external,
            editingText = external,
            status = EditorStatus.Loaded,
        )
        baseline = FileFingerprint.of(external)
        reloadToken += 1
    }

    fun keepMine() {
        val text = editorState.editingText
        val chapterId = editorState.chapterId
        if (chapterId == null) return
        scope.launch {
            saveMutex.withLock {
            val folder = projectFolder ?: return@launch
            val access = rootRepository.openFileAccess() ?: return@launch
            editorState = reduceEditorState(editorState, EditorEvent.SaveStarted)
            val result = withContext(Dispatchers.IO) {
                ChapterContentRepository(access).write(folder, chapterId, text)
            }
            editorState = when (result) {
                is ChapterTextResult.Success -> {
                    baseline = FileFingerprint.of(text)
                    reduceEditorState(editorState, EditorEvent.SaveSucceeded(text))
                }
                is ChapterTextResult.Failure -> reduceEditorState(
                    editorState,
                    EditorEvent.SaveFailed(describeChapterError(result.error)),
                )
            }
            }
        }
    }

    LaunchedEffect(Unit) {
        preferences = AppPreferences.getEditorPreferences(context)
        experience = AppPreferences.getEditorExperience(context)
        numberingMode = AppPreferences.getNumberingMode(context)
        todaySeconds = AppPreferences.getWritingSeconds(context, projectId, LocalDate.now())
    }

    // 全屏时系统返回键先退出全屏（SP-0505）。
    BackHandler(enabled = experience.fullscreen) {
        val updated = experience.copy(fullscreen = false)
        experience = updated
        scope.launch { AppPreferences.setEditorExperience(context, updated) }
    }

    // 屏幕常亮（SP-0505）。
    LaunchedEffect(experience.keepScreenOn) {
        val activity = context.findActivity() ?: return@LaunchedEffect
        if (experience.keepScreenOn) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // 进入后台时保存未保存内容（SP-0603）。
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    scope.launch { autoSave.flush { text -> performSave(text) } }
                    sessionTracker.onAppBackground()
                    val seconds = sessionTracker.currentTotal().seconds
                    sessionTracker.reset()
                    if (seconds > 0) {
                        scope.launch {
                            AppPreferences.addWritingSeconds(
                                context,
                                projectId,
                                LocalDate.now(),
                                seconds,
                            )
                            todaySeconds = AppPreferences.getWritingSeconds(
                                context,
                                projectId,
                                LocalDate.now(),
                            )
                        }
                    }
                }
                Lifecycle.Event.ON_RESUME -> sessionTracker.onAppForeground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }


    LaunchedEffect(projectId) {
        val id = runCatching { ProjectId.fromPersisted(projectId) }.getOrNull()
        if (id == null) {
            loadError = "项目标识非法：$projectId"
            return@LaunchedEffect
        }
        val access = rootRepository.openFileAccess()
        if (access == null) {
            loadError = "尚未选择小说库目录，请返回作品库重新选择"
            return@LaunchedEffect
        }
        val loaded = try {
            withContext(Dispatchers.IO) { loadEditorContent(access, id, chapterIdParam) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            EditorLoadResult.Failed(error.message ?: "打开作品失败")
        }
        when (loaded) {
            is EditorLoadResult.Loaded -> {
                projectTitle = loaded.project.title
                chapterTitle = loaded.chapterTitle
                projectFolder = loaded.project.folder
                baseline = FileFingerprint.of(loaded.text)
                loadError = null
                restorePosition = if (cursorParam != null) {
                    EditorPosition(cursor = cursorParam, scrollY = 0)
                } else {
                    AppPreferences.getEditorPosition(context, loaded.chapterId.value)
                }
                editorState = reduceEditorState(
                    editorState,
                    EditorEvent.ContentLoaded(loaded.chapterId, loaded.text),
                )
            }
            is EditorLoadResult.Failed -> loadError = loaded.message
        }
    }

    val title = when {
        loadError != null -> "无法打开"
        editorState.status == EditorStatus.Loading -> "正在打开…"
        else -> projectTitle.ifBlank { "未命名作品" }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!experience.fullscreen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = StillpageSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(
                        onClick = {
                        editorState.chapterId?.let { chapterId ->
                            scope.launch {
                                AppPreferences.setEditorPosition(context, chapterId.value, latestPosition)
                            }
                        }
                        onBack()
                    },
                ) {
                    Text("返回", style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                    Row {
                        TextButton(
                            enabled = editorState.status != EditorStatus.Loading && loadError == null,
                            onClick = {
                                showChapters = true
                                scope.launch { loadChapters() }
                            },
                        ) {
                            Text("目录", style = MaterialTheme.typography.bodyMedium)
                        }
                        TextButton(
                            onClick = {
                                showSearch = true
                                searchHits = emptyList()
                                searchQuery = ""
                            },
                        ) {
                            Text("搜索", style = MaterialTheme.typography.bodyMedium)
                        }
                        TextButton(
                            enabled = projectFolder != null,
                            onClick = {
                                showSnapshots = true
                                scope.launch { loadSnapshots() }
                            },
                        ) {
                            Text("快照", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when {
                    loadError != null -> CenteredError(loadError!!)
                    editorState.status == EditorStatus.Loading -> CenteredHint("正在读取章节…")
                    else -> key(reloadToken) {
                        EditorHost(
                        initialText = editorState.savedText,
                        preferences = preferences,
                        initialPosition = restorePosition,
                        typewriterMode = experience.typewriterMode,
                        onTextChanged = { text ->
                            sessionTracker.onActivity()
                            editorState = reduceEditorState(editorState, EditorEvent.TextChanged(text))
                            autoSave.onTextChanged(scope, text) { pending -> performSave(pending) }
                        },
                        onPositionChanged = { position ->
                            sessionTracker.onActivity()
                            latestPosition = position
                        },
                        )
                    }
                }
            }

            if (!experience.fullscreen) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = StillpageSpacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton(onClick = onOpenWorks) {
                    Text("作品管理", style = MaterialTheme.typography.bodyMedium)
                }
                TextButton(onClick = onOpenStatistics) {
                    Text("统计", style = MaterialTheme.typography.bodyMedium)
                }
                TextButton(onClick = { showSettings = true }) {
                    Text("设置", style = MaterialTheme.typography.bodyMedium)
                }
                    Row(horizontalArrangement = Arrangement.spacedBy(StillpageSpacing.md)) {
                        Text(
                            editorState.errorMessage ?: statusLabel(editorState.status),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (editorState.status == EditorStatus.Error) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Text(
                            "今日 ${(todaySeconds + sessionTracker.currentTotal().seconds) / 60} 分钟",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            chapterTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (editorState.status == EditorStatus.Conflict) {
            AlertDialog(
                onDismissRequest = {},
                title = { Text("检测到外部修改") },
                text = {
                    Text(
                        "正文在应用外被修改。请选择保留哪个版本：重新加载外部版本，或保留我的版本（覆盖外部）。",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                confirmButton = {
                    TextButton(onClick = { keepMine() }) {
                        Text("保留我的版本", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { reloadExternal() }) {
                        Text("重新加载外部版本")
                    }
                },
            )
        }

        renameTarget?.let { chapter ->
            AlertDialog(
                onDismissRequest = { renameTarget = null },
                title = { Text("重命名章节") },
                text = {
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        label = { Text("章节标题") },
                        singleLine = true,
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val target = chapter
                        val title = renameText
                        renameTarget = null
                        scope.launch {
                            runChapterAction("重命名章节") { access, folder ->
                                ChapterManager(access).renameChapter(folder, target.id, title)
                            }
                        }
                    }) { Text("保存") }
                },
                dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("取消") } },
            )
        }

        renameVolumeTarget?.let { volume ->
            AlertDialog(
                onDismissRequest = { renameVolumeTarget = null },
                title = { Text("重命名卷") },
                text = {
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        label = { Text("卷标题") },
                        singleLine = true,
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val target = volume
                        val title = renameText
                        renameVolumeTarget = null
                        scope.launch {
                            runChapterAction("重命名卷") { access, folder ->
                                ChapterManager(access).renameVolume(folder, target.id, title)
                            }
                        }
                    }) { Text("保存") }
                },
                dismissButton = { TextButton(onClick = { renameVolumeTarget = null }) { Text("取消") } },
            )
        }

        copyTarget?.let { chapter ->
            AlertDialog(
                onDismissRequest = { copyTarget = null },
                title = { Text("复制章节") },
                text = {
                    OutlinedTextField(
                        value = copyText,
                        onValueChange = { copyText = it },
                        label = { Text("副本标题") },
                        singleLine = true,
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val target = chapter
                        val title = copyText
                        copyTarget = null
                        scope.launch {
                            runChapterAction("复制章节") { access, folder ->
                                ChapterManager(access).copyChapter(folder, target.id, title)
                            }
                        }
                    }) { Text("复制") }
                },
                dismissButton = { TextButton(onClick = { copyTarget = null }) { Text("取消") } },
            )
        }

        moveTarget?.let { chapter ->
            AlertDialog(
                onDismissRequest = { moveTarget = null },
                title = { Text("移动章节到卷") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(StillpageSpacing.xs)) {
                        Text(
                            "选择「${chapter.title}」的目标卷：",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(
                            enabled = !chaptersBusy,
                            onClick = {
                                val target = chapter
                                moveTarget = null
                                scope.launch {
                                    runChapterAction("移动章节") { access, folder ->
                                        ChapterManager(access).moveChapter(folder, target.id, null, 0)
                                    }
                                }
                            },
                        ) { Text("无卷") }
                        chaptersMetadata?.volumes?.forEach { volume ->
                            TextButton(
                                enabled = !chaptersBusy,
                                onClick = {
                                    val target = chapter
                                    moveTarget = null
                                    scope.launch {
                                        runChapterAction("移动章节") { access, folder ->
                                            ChapterManager(access).moveChapter(folder, target.id, volume.id, 0)
                                        }
                                    }
                                },
                            ) { Text(volume.title) }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { moveTarget = null }) { Text("取消") }
                },
            )
        }

        deleteChapterTarget?.let { chapter ->
            AlertDialog(
                onDismissRequest = { deleteChapterTarget = null },
                title = { Text("删除章节") },
                text = {
                    Text(
                        "将删除「${chapter.title}」的正文文件，无法恢复。确定删除？",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val target = chapter
                        deleteChapterTarget = null
                        scope.launch {
                            runChapterAction("删除章节") { access, folder ->
                                ChapterManager(access).deleteChapter(folder, target.id)
                            }
                        }
                    }) {
                        Text("删除", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = { TextButton(onClick = { deleteChapterTarget = null }) { Text("取消") } },
            )
        }

        deleteVolumeTarget?.let { volume ->
            AlertDialog(
                onDismissRequest = { deleteVolumeTarget = null },
                title = { Text("删除卷") },
                text = {
                    Text(
                        "将删除卷「${volume.title}」，卷内章节会移到无卷，正文保留。确定删除？",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val target = volume
                        deleteVolumeTarget = null
                        scope.launch {
                            runChapterAction("删除卷") { access, folder ->
                                ChapterManager(access).deleteVolume(folder, target.id)
                            }
                        }
                    }) {
                        Text("删除", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = { TextButton(onClick = { deleteVolumeTarget = null }) { Text("取消") } },
            )
        }

        if (showSearch) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.97f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(StillpageSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(StillpageSpacing.xs),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("搜索", style = MaterialTheme.typography.bodyLarge)
                        TextButton(onClick = { showSearch = false }) {
                            Text("关闭", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { value ->
                            searchQuery = value
                            if (value.isNotBlank()) {
                                scope.launch { runSearch(value) }
                            } else {
                                searchHits = emptyList()
                            }
                        },
                        label = { Text("搜索关键词") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (searching) {
                        Text(
                            "搜索中…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else if (searchQuery.isNotBlank() && searchHits.isEmpty()) {
                        Text(
                            "没有找到匹配内容",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    searchHits.forEach { hit ->
                        TextButton(
                            onClick = {
                                showSearch = false
                                val currentChapterId = editorState.chapterId?.value
                                if (hit.chapterId == currentChapterId) {
                                    restorePosition = EditorPosition(cursor = hit.offset, scrollY = 0)
                                    reloadToken += 1
                                } else {
                                    onOpenChapter(hit.chapterId, hit.offset)
                                }
                            },
                        ) {
                            Column {
                                Text(
                                    hit.chapterTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    hit.context,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showSnapshots) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.97f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(StillpageSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(StillpageSpacing.sm),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("手动快照", style = MaterialTheme.typography.bodyLarge)
                        TextButton(onClick = { showSnapshots = false }) {
                            Text("关闭", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (snapshots.isEmpty()) {
                        Text(
                            "还没有快照。快照用于保留重要创作节点，不会被自动清理。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(StillpageSpacing.xs)) {
                            snapshots.forEach { snapshot ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = buildString {
                                            append(if (snapshot.corrupted) "⚠ 损坏 · " else "")
                                            append(snapshot.createdAt?.toString() ?: "未知时间")
                                            if (snapshot.note.isNotBlank()) append(" · ${snapshot.note}")
                                        },
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (snapshot.corrupted) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                    TextButton(
                                        enabled = !snapshot.corrupted,
                                        onClick = { restoreTarget = snapshot },
                                    ) {
                                        Text("恢复", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = snapshotNote,
                        onValueChange = { snapshotNote = it },
                        label = { Text("备注（可选）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        enabled = !snapshotCreating,
                        onClick = { scope.launch { createSnapshot(snapshotNote) } },
                    ) {
                        Text(if (snapshotCreating) "创建中…" else "创建快照")
                    }
                    snapshotError?.let { message ->
                        Text(
                            message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    restoreMessage?.let { message ->
                        Text(
                            message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        restoreTarget?.let { snapshot ->
            AlertDialog(
                onDismissRequest = { if (!restoring) restoreTarget = null },
                title = { Text("恢复快照") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(StillpageSpacing.sm)) {
                        Text(
                            "即将用「${snapshot.note.ifBlank { "无备注" }}」覆盖整个作品。",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "恢复前会自动保存当前版本为保护副本。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        restoreMessage?.let { message ->
                            Text(
                                message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = !restoring,
                        onClick = { scope.launch { restoreSnapshot(snapshot) } },
                    ) {
                        Text(
                            if (restoring) "恢复中…" else "确认恢复",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                },
                dismissButton = {
                    TextButton(enabled = !restoring, onClick = { restoreTarget = null }) {
                        Text("取消")
                    }
                },
            )
        }

        if (showSettings) {
            SettingsOverlay(
                preferences = preferences,
                experience = experience,
                numberingMode = numberingMode,
                onChange = { updated ->
                    preferences = updated
                    scope.launch { AppPreferences.setEditorPreferences(context, updated) }
                },
                onExperienceChange = { updated ->
                    experience = updated
                    scope.launch { AppPreferences.setEditorExperience(context, updated) }
                },
                onNumberingChange = { mode ->
                    numberingMode = mode
                    scope.launch { AppPreferences.setNumberingMode(context, mode) }
                },
                onClose = { showSettings = false },
            )
        }

        if (showChapters) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.97f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(StillpageSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(StillpageSpacing.xs),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("章节目录", style = MaterialTheme.typography.bodyLarge)
                        Row {
                            TextButton(
                                onClick = {
                                    selectionMode = !selectionMode
                                    selectedChapterIds = emptySet()
                                },
                            ) {
                                Text(
                                    if (selectionMode) "退出多选" else "多选",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            TextButton(onClick = { showChapters = false }) {
                                Text("关闭", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    wordCounts?.let { counts ->
                        Text(
                            "总字数：${counts.total}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    chaptersError?.let { message ->
                        Text(
                            message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    chaptersMetadata?.let { metadata ->
                        metadata.volumes.forEach { volume ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "卷 · ${volume.title}",
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                TextButton(
                                    onClick = {
                                        renameVolumeTarget = volume
                                        renameText = volume.title
                                    },
                                ) { Text("改名", style = MaterialTheme.typography.bodySmall) }
                                TextButton(onClick = { deleteVolumeTarget = volume }) {
                                    Text("删除", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        metadata.chapters
                            .sortedWith(compareBy({ it.volumeId == null }, { it.order }))
                            .forEach { chapter ->
                                val volumeName = metadata.volumes
                                    .firstOrNull { it.id == chapter.volumeId }
                                    ?.title
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (selectionMode) {
                                        Checkbox(
                                            checked = chapter.id in selectedChapterIds,
                                            onCheckedChange = { checked ->
                                                selectedChapterIds = if (checked) {
                                                    selectedChapterIds + chapter.id
                                                } else {
                                                    selectedChapterIds - chapter.id
                                                }
                                            },
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        val number = chaptersMetadata?.let { metadata ->
                                            ChapterNumbering.numbers(
                                                metadata,
                                                ChapterNumberingPolicy(mode = numberingMode),
                                            )[chapter.id]
                                        }
                                        val wordCount = wordCounts?.byChapter?.get(chapter.id)
                                        Text(
                                            buildString {
                                                if (number != null) {
                                                    append("${ChapterNumbering.label(number)} · ")
                                                }
                                                append(chapter.title)
                                                if (wordCount != null) {
                                                    append(" · ${wordCount} 字")
                                                }
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                        if (volumeName != null) {
                                            Text(
                                                volumeName,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Box {
                                        TextButton(onClick = { chapterMenuTarget = chapter }) {
                                            Text("操作", style = MaterialTheme.typography.bodySmall)
                                        }
                                        DropdownMenu(
                                            expanded = chapterMenuTarget?.id == chapter.id,
                                            onDismissRequest = { chapterMenuTarget = null },
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("上移") },
                                                onClick = {
                                                    chapterMenuTarget = null
                                                    scope.launch {
                                                        runChapterAction("上移") { access, folder ->
                                                            ChapterManager(access).moveChapterUp(folder, chapter.id)
                                                        }
                                                    }
                                                },
                                            )
                                            DropdownMenuItem(
                                                text = { Text("下移") },
                                                onClick = {
                                                    chapterMenuTarget = null
                                                    scope.launch {
                                                        runChapterAction("下移") { access, folder ->
                                                            ChapterManager(access).moveChapterDown(folder, chapter.id)
                                                        }
                                                    }
                                                },
                                            )
                                            DropdownMenuItem(
                                                text = { Text("移动到卷…") },
                                                onClick = {
                                                    chapterMenuTarget = null
                                                    moveTarget = chapter
                                                },
                                            )
                                            DropdownMenuItem(
                                                text = { Text("改名") },
                                                onClick = {
                                                    chapterMenuTarget = null
                                                    renameTarget = chapter
                                                    renameText = chapter.title
                                                },
                                            )
                                            DropdownMenuItem(
                                                text = { Text("复制") },
                                                onClick = {
                                                    chapterMenuTarget = null
                                                    copyTarget = chapter
                                                    copyText = "${chapter.title} 副本"
                                                },
                                            )
                                            DropdownMenuItem(
                                                text = { Text("删除") },
                                                onClick = {
                                                    chapterMenuTarget = null
                                                    deleteChapterTarget = chapter
                                                },
                                            )
                                        }
                                    }
                                }
                            }

                        OutlinedTextField(
                            value = newChapterTitle,
                            onValueChange = { newChapterTitle = it },
                            label = { Text("新章节标题") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(
                            enabled = !chaptersBusy,
                            onClick = {
                                scope.launch {
                                    runChapterAction("创建章节") { access, folder ->
                                        ChapterManager(access).createChapter(folder, null, newChapterTitle)
                                    }
                                    if (chaptersError == null) newChapterTitle = ""
                                }
                            },
                        ) { Text("新建章节（无卷）") }

                        OutlinedTextField(
                            value = newVolumeTitle,
                            onValueChange = { newVolumeTitle = it },
                            label = { Text("新卷标题") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        TextButton(
                            enabled = !chaptersBusy,
                            onClick = {
                                scope.launch {
                                    runChapterAction("创建卷") { access, folder ->
                                        ChapterManager(access).createVolume(folder, newVolumeTitle)
                                    }
                                    if (chaptersError == null) newVolumeTitle = ""
                                }
                            },
                        ) { Text("新建卷") }

                        if (selectionMode) {
                            Text(
                                "已选 ${selectedChapterIds.size} 个章节",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(StillpageSpacing.sm)) {
                                TextButton(
                                    enabled = selectedChapterIds.isNotEmpty() && !chaptersBusy,
                                    onClick = { batchDeleteConfirm = true },
                                ) {
                                    Text(
                                        "批量删除",
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                TextButton(
                                    enabled = selectedChapterIds.isNotEmpty() && !chaptersBusy,
                                    onClick = { batchMoveConfirm = true },
                                ) {
                                    Text("批量移动", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (batchDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { batchDeleteConfirm = false },
                title = { Text("批量删除章节") },
                text = {
                    Text(
                        "将删除 ${selectedChapterIds.size} 个章节的正文文件，无法恢复。确定删除？",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        val ids = selectedChapterIds.toList()
                        batchDeleteConfirm = false
                        scope.launch {
                            runChapterAction("批量删除") { access, folder ->
                                val result = BatchChapterUseCase(access).deleteChapters(folder, ids)
                                if (result.isFullySuccessful) {
                                    Result.success(Unit)
                                } else {
                                    Result.failure<Unit>(
                                        IllegalStateException(
                                            "成功 ${result.succeeded.size} 个，失败 ${result.failed.size} 个：" +
                                                result.failed.entries.joinToString("；") { "${it.key}: ${it.value}" },
                                        ),
                                    )
                                }
                            }
                            selectedChapterIds = emptySet()
                        }
                    }) {
                        Text("删除", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = { TextButton(onClick = { batchDeleteConfirm = false }) { Text("取消") } },
            )
        }

        if (batchMoveConfirm) {
            AlertDialog(
                onDismissRequest = { batchMoveConfirm = false },
                title = { Text("批量移动章节") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(StillpageSpacing.xs)) {
                        Text(
                            "将 ${selectedChapterIds.size} 个章节移动到：",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TextButton(
                            enabled = !chaptersBusy,
                            onClick = {
                                val ids = selectedChapterIds.toList()
                                batchMoveConfirm = false
                                scope.launch {
                                    runChapterAction("批量移动") { access, folder ->
                                        val result = BatchChapterUseCase(access).moveChapters(folder, ids, null)
                                        if (result.isFullySuccessful) {
                                            Result.success(Unit)
                                        } else {
                                            Result.failure<Unit>(IllegalStateException("有 ${result.failed.size} 个章节移动失败"))
                                        }
                                    }
                                    selectedChapterIds = emptySet()
                                }
                            },
                        ) { Text("无卷") }
                        chaptersMetadata?.volumes?.forEach { volume ->
                            TextButton(
                                enabled = !chaptersBusy,
                                onClick = {
                                    val ids = selectedChapterIds.toList()
                                    batchMoveConfirm = false
                                    scope.launch {
                                        runChapterAction("批量移动") { access, folder ->
                                            val result = BatchChapterUseCase(access)
                                                .moveChapters(folder, ids, volume.id)
                                            if (result.isFullySuccessful) {
                                                Result.success(Unit)
                                            } else {
                                                Result.failure<Unit>(IllegalStateException("有 ${result.failed.size} 个章节移动失败"))
                                            }
                                        }
                                        selectedChapterIds = emptySet()
                                    }
                                },
                            ) { Text(volume.title) }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = { TextButton(onClick = { batchMoveConfirm = false }) { Text("取消") } },
            )
        }
    }
}

private fun loadEditorContent(
    access: ProjectFileAccess,
    projectId: ProjectId,
    chapterIdParam: String?,
): EditorLoadResult {
    val project = OpenProjectUseCase(LibraryScanner(access)).open(projectId).getOrElse { error ->
        return EditorLoadResult.Failed(error.message ?: "无法打开作品")
    }

    val metadata = when (val read = ProjectMetadataRepository(access).read(project.folder)) {
        is ProjectMetadataResult.Success -> read.metadata
        is ProjectMetadataResult.Failure -> return EditorLoadResult.Failed(
            describeMetadataError(read.error),
        )
    }

    val chapter = if (chapterIdParam != null) {
        metadata.chapters.firstOrNull { it.id == chapterIdParam }
            ?: return EditorLoadResult.Failed("未找到指定章节")
    } else {
        metadata.chapters.firstOrNull()
            ?: return EditorLoadResult.Failed("这个作品还没有章节，章节创建将在后续任务实现")
    }

    val chapterId = runCatching { ChapterId.fromPersisted(chapter.id) }.getOrNull()
        ?: return EditorLoadResult.Failed("章节 ID 非法：${chapter.id}")

    val text = when (val read = ChapterContentRepository(access).read(project.folder, chapterId)) {
        is ChapterTextResult.Success -> read.text
        is ChapterTextResult.Failure -> return EditorLoadResult.Failed(
            describeChapterError(read.error),
        )
    }

    return EditorLoadResult.Loaded(
        project = project,
        chapterTitle = chapter.title,
        chapterId = chapterId,
        text = text,
    )
}

/** 状态标签（SP-0502）。 */
private fun statusLabel(status: EditorStatus): String = when (status) {
    EditorStatus.Loading -> "读取中"
    EditorStatus.Loaded -> "已保存"
    EditorStatus.Dirty -> "未保存"
    EditorStatus.Saving -> "保存中…"
    EditorStatus.Saved -> "已保存"
    EditorStatus.Error -> "保存失败"
    EditorStatus.Conflict -> "外部修改"
}

private fun describeMetadataError(error: ProjectMetadataError): String = when (error) {
    ProjectMetadataError.Missing -> "项目缺少 project.json"
    is ProjectMetadataError.Corrupted -> "元数据损坏：${error.message}"
    is ProjectMetadataError.UnsupportedVersion -> "不支持的格式版本：${error.version}"
    is ProjectMetadataError.PermissionDenied -> "权限被拒绝：${error.message}"
    is ProjectMetadataError.WriteFailed -> "写入失败：${error.message}"
}

private fun describeChapterError(error: ChapterTextError): String = when (error) {
    is ChapterTextError.NotFound -> "章节正文缺失：${error.path}"
    is ChapterTextError.EncodingError -> "编码错误：${error.message}"
    is ChapterTextError.PermissionDenied -> "权限被拒绝：${error.message}"
    is ChapterTextError.IoError -> "读取失败：${error.message}"
    is ChapterTextError.WriteFailed -> "写入失败：${error.message}"
}

@Composable
private fun CenteredHint(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CenteredError(message: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(StillpageSpacing.md),
        ) {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
            Text(
                "返回作品库检查小说库目录与项目结构",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}


@Composable
private fun SettingsOverlay(
    preferences: EditorPreferences,
    experience: EditorExperience,
    numberingMode: NumberingMode,
    onChange: (EditorPreferences) -> Unit,
    onExperienceChange: (EditorExperience) -> Unit,
    onNumberingChange: (NumberingMode) -> Unit,
    onClose: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(StillpageSpacing.sm),
        ) {
            Text("排版设置", style = MaterialTheme.typography.bodyLarge)

            SettingStepper(
                label = "字号",
                value = "${preferences.fontSizeSp.toInt()}sp",
                onDecrease = { onChange(preferences.withFontSize(preferences.fontSizeSp - 1f)) },
                onIncrease = { onChange(preferences.withFontSize(preferences.fontSizeSp + 1f)) },
            )
            SettingStepper(
                label = "行距",
                value = String.format(Locale.US, "%.1f", preferences.lineSpacingMultiplier),
                onDecrease = {
                    onChange(preferences.withLineSpacing(preferences.lineSpacingMultiplier - 0.1f))
                },
                onIncrease = {
                    onChange(preferences.withLineSpacing(preferences.lineSpacingMultiplier + 0.1f))
                },
            )
            SettingStepper(
                label = "边距",
                value = "${preferences.horizontalPaddingDp}dp",
                onDecrease = {
                    onChange(preferences.withHorizontalPadding(preferences.horizontalPaddingDp - 4))
                },
                onIncrease = {
                    onChange(preferences.withHorizontalPadding(preferences.horizontalPaddingDp + 4))
                },
            )
            TextButton(
                onClick = {
                    onChange(
                        preferences.withFontFamily(
                            if (preferences.fontFamily == EditorFontFamily.SANS) {
                                EditorFontFamily.SERIF
                            } else {
                                EditorFontFamily.SANS
                            },
                        ),
                    )
                },
            ) {
                Text(
                    "字体：${if (preferences.fontFamily == EditorFontFamily.SANS) "系统默认" else "系统衬线"}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            ToggleRow(
                label = "打字机模式",
                checked = experience.typewriterMode,
                onToggle = {
                    onExperienceChange(experience.copy(typewriterMode = !experience.typewriterMode))
                },
            )
            ToggleRow(
                label = "全屏",
                checked = experience.fullscreen,
                onToggle = {
                    onExperienceChange(experience.copy(fullscreen = !experience.fullscreen))
                },
            )
            ToggleRow(
                label = "屏幕常亮",
                checked = experience.keepScreenOn,
                onToggle = {
                    onExperienceChange(experience.copy(keepScreenOn = !experience.keepScreenOn))
                },
            )

            ToggleRow(
                label = if (numberingMode == NumberingMode.VolumeLocal) "编号：卷内连续" else "编号：全书连续",
                checked = numberingMode == NumberingMode.WholeBook,
                onToggle = {
                    onNumberingChange(
                        if (numberingMode == NumberingMode.VolumeLocal) {
                            NumberingMode.WholeBook
                        } else {
                            NumberingMode.VolumeLocal
                        },
                    )
                },
            )

            Text(
                "段距与首行缩进将在后续任务加入",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onClose) {
                Text("关闭", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun SettingStepper(
    label: String,
    value: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StillpageSpacing.sm),
    ) {
        TextButton(onClick = onDecrease) {
            Text("−", style = MaterialTheme.typography.bodyLarge)
        }
        Text(
            "$label：$value",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onIncrease) {
            Text("＋", style = MaterialTheme.typography.bodyLarge)
        }
    }
}


@Composable
private fun ToggleRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    TextButton(onClick = onToggle) {
        Text(
            "$label：${if (checked) "开" else "关"}",
            style = MaterialTheme.typography.bodyMedium,
            color = if (checked) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

private fun android.content.Context.findActivity(): Activity? {
    var current: android.content.Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
