package com.stillpage.app.presentation.editor

import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.widget.EditText
import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.debounce
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Menu
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.layout.heightIn
import com.stillpage.core.domain.SearchHit
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.zIndex
import androidx.compose.ui.viewinterop.AndroidView
import com.stillpage.app.data.library.LibraryRootRepository
import com.stillpage.app.data.library.LibraryScanner
import com.stillpage.app.presentation.home.FunctionMenu
import com.stillpage.app.presentation.home.StillpageTopBar
import com.stillpage.app.presentation.home.softShadow
import com.stillpage.app.presentation.theme.LocalStillpageAccent
import com.stillpage.app.presentation.settings.SettingsScreen
import com.stillpage.app.data.prefs.AppPreferences
import com.stillpage.core.domain.EditorFontFamily
import com.stillpage.core.domain.EditorPreferences
import com.stillpage.core.domain.FileAccessResult
import com.stillpage.core.domain.AutoBackupService
import com.stillpage.core.domain.ChapterContentRepository
import com.stillpage.core.domain.ChapterId
import com.stillpage.core.domain.ChapterManager
import com.stillpage.core.domain.ChapterNumbering
import com.stillpage.core.domain.ChapterNumberingPolicy
import com.stillpage.core.domain.ChapterTextResult
import com.stillpage.core.domain.WordCount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 编辑器显示模式：常规（工具栏）/ 全屏（纯正文）/ 呼出（全屏下点击正文后临时显示工具栏与字数）。 */
private enum class EditorMode { Normal, Fullscreen, Revealed }

/** 编辑器加载状态。 */
private sealed interface EditorV2State {
    data object Loading : EditorV2State
    data class Ready(
        val projectId: String = "",
        val projectTitle: String,
        val chapterTitle: String,
        val chapterId: String,
        val folder: String,
        val text: String,
        val totalWords: Int,
        val initialScrollY: Int = 0,
        val initialCursor: Int = 0,
        val volumes: List<com.stillpage.core.domain.VolumeRef> = emptyList(),
    ) : EditorV2State

    data class Failed(val message: String, val folder: String? = null) : EditorV2State
}

/**
 * 编辑器（概念图风格版）。
 *
 * 本步只做 UI 与交互：顶栏、章节标题、正文、右下角加号菜单、全屏模式、呼出菜单、字数。
 * 保存/冲突/搜索等能力后续从旧编辑器迁移。
 */
@Composable
fun EditorScreenV2(
    projectId: String,
    onBack: () -> Unit,
    chapterIdParam: String? = null,
    onOpenLibrary: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenStatistics: () -> Unit = {},
    onOpenSnapshots: () -> Unit = {},
    onOpenChapter: (String) -> Unit = {},
    onOpenLibraryWithCreate: () -> Unit = {},
    initialCursorParam: Int = 0,
    initialSearchQuery: String? = null,
    onOpenChapterAt: (String, Int, String) -> Unit = { chapterId, _, _ ->
        onOpenChapter(chapterId)
    },
) {
    val context = LocalContext.current
    val rootRepository = remember { LibraryRootRepository(context) }
    var state by remember { mutableStateOf<EditorV2State>(EditorV2State.Loading) }
    var mode by remember { mutableStateOf(EditorMode.Normal) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showCatalog by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showReplace by remember { mutableStateOf(false) }
    var showScratchpad by remember { mutableStateOf(false) }
    var showSettingsOverlay by remember { mutableStateOf(false) }
    var showDividerPanel by remember { mutableStateOf(false) }
    var showFormatPanel by remember { mutableStateOf(false) }
    var formatPending by remember { mutableStateOf<Pair<String, String>?>(null) }
    var customDividerInput by remember { mutableStateOf("") }
    var customDividers by remember { mutableStateOf<List<String>>(emptyList()) }
    var scratchpadText by remember { mutableStateOf("") }
    var scratchpadLoaded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchGroups by remember {
        mutableStateOf<List<com.stillpage.core.domain.SearchChapterGroup>>(emptyList())
    }
    var expandedSearchChapters by remember { mutableStateOf<Set<String>>(emptySet()) }
    var searchRunning by remember { mutableStateOf(false) }
    var replaceQuery by remember { mutableStateOf("") }
    var replaceWholeBook by remember { mutableStateOf(false) }
    var showReplaceConfirm by remember { mutableStateOf(false) }
    var replaceRunning by remember { mutableStateOf(false) }
    var replaceProgressDone by remember { mutableStateOf(0) }
    var replaceProgressTotal by remember { mutableStateOf(0) }
    var searchRefreshToken by remember { mutableStateOf(0) }
    // 目录源数据：目录项（编号/顺序/字数/摘要/时间）全部由它们派生，任何变化立即重绘。
    var catalogMeta by remember {
        mutableStateOf<com.stillpage.core.domain.ProjectMetadata?>(null)
    }
    var catalogWords by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var catalogExcerpts by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var catalogEdited by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    // 拖拽排序：写盘串行化（避免并发读改写导致回退），序号用于防止旧结果覆盖新状态。
    val reorderMutex = remember { kotlinx.coroutines.sync.Mutex() }
    var reorderSeq by remember { mutableStateOf(0) }
    var showChapterMeta by remember { mutableStateOf(true) }
    var showEditedTime by remember { mutableStateOf(true) }
    var autoIndent by remember { mutableStateOf(true) }
    var numberingMode by remember {
        mutableStateOf(com.stillpage.core.domain.NumberingMode.WholeBook)
    }
    val catalogItems: List<CatalogItem> = remember(
        catalogMeta,
        catalogWords,
        catalogExcerpts,
        catalogEdited,
        numberingMode,
        chapterIdParam,
    ) {
        buildCatalogFromSources(
            meta = catalogMeta,
            words = catalogWords,
            excerpts = catalogExcerpts,
            edited = catalogEdited,
            numberingMode = numberingMode,
            currentChapterId = chapterIdParam.orEmpty(),
        )
    }
    val catalogVolumes: List<com.stillpage.core.domain.VolumeRef> =
        catalogMeta?.volumes.orEmpty()
    var showCreateChapterDialog by remember { mutableStateOf(false) }
    var showToolMenu by remember { mutableStateOf(false) }
    var currentFolderForExport by remember { mutableStateOf("") }
    var showExportDialog by remember { mutableStateOf(false) }
    var exportKeepNumber by remember { mutableStateOf(true) }
    var exportByVolumeOrder by remember { mutableStateOf(true) }
    var currentWords by remember { mutableStateOf(0) }
    var skipAvoidScroll by remember { mutableStateOf(false) }
    var cursorWords by remember { mutableStateOf(0) }
    var scrollPx by remember { mutableStateOf(0f) }
    var topBarVisible by remember { mutableStateOf(true) }
    val density = androidx.compose.ui.platform.LocalDensity.current

    LaunchedEffect(Unit) {
        showChapterMeta = AppPreferences.getShowChapterMeta(context)
        showEditedTime = AppPreferences.getShowEditedTime(context)
        numberingMode = AppPreferences.getNumberingMode(context)
        autoIndent = AppPreferences.getAutoIndent(context)
    }
    // 打开目录 / 关闭设置覆盖层时重新读取显示开关，
    // 让「外观」里的「目录显示章节编号与字数」「目录显示最后编辑时间」改动立即生效。
    LaunchedEffect(showCatalog, showSettingsOverlay) {
        if (showCatalog || !showSettingsOverlay) {
            showChapterMeta = AppPreferences.getShowChapterMeta(context)
            showEditedTime = AppPreferences.getShowEditedTime(context)
            numberingMode = AppPreferences.getNumberingMode(context)
            autoIndent = AppPreferences.getAutoIndent(context)
        }
    }
    // 稿纸：打开时读取（按项目），内容变化时自动保存；关闭时立即保存一次。
    LaunchedEffect(showScratchpad) {
        if (showScratchpad) {
            scratchpadText = runCatching {
                AppPreferences.getScratchpad(context, projectId)
            }.getOrDefault("")
            scratchpadLoaded = true
        } else if (scratchpadLoaded) {
            runCatching {
                AppPreferences.setScratchpad(context, projectId, scratchpadText)
            }
            scratchpadLoaded = false
        }
    }
    LaunchedEffect(showScratchpad, scratchpadText) {
        if (showScratchpad && scratchpadLoaded) {
            kotlinx.coroutines.delay(400)
            runCatching {
                AppPreferences.setScratchpad(context, projectId, scratchpadText)
            }
        }
    }
    // 分隔线面板：打开时读取自定义分隔线列表。
    LaunchedEffect(showDividerPanel) {
        if (showDividerPanel) {
            customDividers = runCatching {
                AppPreferences.getCustomDividers(context)
            }.getOrDefault(emptyList())
            customDividerInput = ""
        }
    }
    // 当前章节 id（替换面板选「本章」时搜索结果只显示本章）。
    val searchScopeChapterId = (state as? EditorV2State.Ready)?.chapterId.orEmpty()
    // 全书搜索：输入防抖 300ms；IO 线程；优先内存缓存文本。
    LaunchedEffect(
        showSearch || showReplace,
        searchQuery,
        searchRefreshToken,
        showReplace,
        replaceWholeBook,
        searchScopeChapterId,
    ) {
        if (!showSearch && !showReplace) return@LaunchedEffect
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            searchGroups = emptyList()
            expandedSearchChapters = emptySet()
            searchRunning = false
            return@LaunchedEffect
        }
        searchRunning = true
        kotlinx.coroutines.delay(300)
        val found = withContext(Dispatchers.IO) {
            runCatching {
                val access = rootRepository.openFileAccess()
                    ?: return@withContext emptyList()
                val meta = EditorCache.metadata?.takeIf { EditorCache.isFor(projectId) }
                    ?: return@withContext emptyList()
                val folder = EditorCache.folder ?: return@withContext emptyList()
                val provider: (String) -> String? = { id ->
                    EditorCache.getText(id) ?: run {
                        val cid = runCatching { ChapterId.fromPersisted(id) }.getOrNull()
                        val text = if (cid != null) {
                            (ChapterContentRepository(access).read(folder, cid)
                                as? ChapterTextResult.Success)?.text
                        } else {
                            null
                        }
                        if (text != null) EditorCache.putText(id, text)
                        text
                    }
                }
                com.stillpage.core.domain.SearchRepository(access)
                    .searchGrouped(folder, meta, q, textProvider = provider)
            }.getOrDefault(emptyList())
        }
        // 替换面板选择「本章」时，只显示当前章节的命中。
        searchGroups = if (showReplace && !replaceWholeBook) {
            found.filter { it.chapterId == searchScopeChapterId }
        } else {
            found
        }
        expandedSearchChapters = emptySet()
        searchRunning = false
    }
    LaunchedEffect(showSearch || showReplace) {
        if (!showSearch && !showReplace) {
            // 等淡出动画（120ms）结束再清空，避免淡出时面板内容突变。
            kotlinx.coroutines.delay(200)
            searchQuery = ""
            replaceQuery = ""
            searchGroups = emptyList()
            expandedSearchChapters = emptySet()
            searchRunning = false
        }
    }
    // 打开目录时刷新章节编辑时间。
    LaunchedEffect(showCatalog) {
        if (showCatalog) {
            if (catalogItems.isNotEmpty()) {
                val editedMap = withContext(Dispatchers.IO) {
                    AppPreferences.getChapterEditedMap(context)
                }
                catalogEdited = editedMap
            }
        }
    }
    LaunchedEffect(projectId, chapterIdParam) {
        // 切换项目时先重置状态（避免显示上一个项目内容）。
        val loadStartMs = System.currentTimeMillis()
        state = EditorV2State.Loading
        val id = runCatching { com.stillpage.core.domain.ProjectId.fromPersisted(projectId) }.getOrNull()
        if (id == null) {
            state = EditorV2State.Failed("项目标识非法")
            return@LaunchedEffect
        }
        val access = rootRepository.openFileAccess()
        if (access == null) {
            state = EditorV2State.Failed("尚未选择小说库目录")
            return@LaunchedEffect
        }
        state = withContext(Dispatchers.IO) {
            var folder: String? = null
            var metadata: com.stillpage.core.domain.ProjectMetadata? = null
            var projectTitle: String? = null

            // 1) 内存缓存命中（且能找到目标章节）：完全免读盘。
            if (EditorCache.isFor(projectId)) {
                val cachedMeta = EditorCache.metadata
                val targetExists = chapterIdParam == null ||
                    cachedMeta?.chapters?.any { it.id == chapterIdParam } == true
                if (targetExists) {
                    folder = EditorCache.folder
                    metadata = cachedMeta
                    projectTitle = cachedMeta?.title
                }
            }

            // 2) 缓存未命中：优先用最近打开目录，读一次 project.json 同时得到 metadata。
            if (folder == null || metadata == null) {
                val recentFolder = runCatching {
                    AppPreferences.getRecentProjectFolder(context)
                }.getOrNull()
                var json: String? = null
                if (recentFolder != null) {
                    val candidate = (access.readText("$recentFolder/project.json")
                        as? FileAccessResult.Success)?.value
                    // 校验：最近目录的项目必须就是目标项目（否则会读到别的书）。
                    if (candidate != null) {
                        val decodedCandidate = runCatching {
                            com.stillpage.core.domain.ProjectMetadataCodec.decode(candidate)
                        }.getOrNull()
                        if (decodedCandidate?.metadata?.projectId == id.value) {
                            json = candidate
                        }
                    }
                }
                if (json == null) {
                    // 回退：扫描全库定位。
                    val scan = LibraryScanner(access).scan()
                    val found = scan.projects.firstOrNull { it.projectId == id }
                        ?: return@withContext EditorV2State.Failed("未找到该作品")
                    json = (access.readText("${found.folder}/project.json")
                        as? FileAccessResult.Success)?.value
                    folder = found.folder
                }
                if (json == null) {
                    return@withContext EditorV2State.Failed("无法读取 project.json")
                }
                val decoded = runCatching {
                    com.stillpage.core.domain.ProjectMetadataCodec.decode(json)
                }.getOrNull() ?: return@withContext EditorV2State.Failed("无法读取 project.json")
                metadata = decoded.metadata
                projectTitle = decoded.metadata.title
                val folderName = folder ?: recentFolder
                if (folderName != null) {
                    EditorCache.remember(projectId, folderName, decoded.metadata)
                }
                folder = folderName
            }

            val resolvedFolder = folder ?: return@withContext EditorV2State.Failed("未找到该作品")
            val resolvedMetadata = metadata ?: return@withContext EditorV2State.Failed("无法读取 project.json")
            val requestedChapter = chapterIdParam?.let { id ->
                resolvedMetadata.chapters.firstOrNull { it.id == id }
            }
            val chapter = requestedChapter ?: run {
                // 未指定章节，或指定章节已不存在：恢复上次编辑章节，否则回退第一章。
                val lastId = runCatching {
                    AppPreferences.getLastChapterId(context, projectId)
                }.getOrNull()
                resolvedMetadata.chapters.firstOrNull { it.id == lastId }
                    ?: resolvedMetadata.chapters.sortedBy { it.order }.firstOrNull()
            }
                ?: return@withContext EditorV2State.Failed(
                    "这个作品还没有章节",
                    folder = resolvedFolder,
                )
            val chapterId = runCatching { ChapterId.fromPersisted(chapter.id) }.getOrNull()
                ?: return@withContext EditorV2State.Failed("章节 ID 非法")
            // 3) 正文：缓存优先，未命中才读文件（并写入缓存）。
            // 读取失败绝不能当空正文（否则用户输入后保存会覆盖原文件）。
            val cachedText = EditorCache.getText(chapter.id)
            val text = if (cachedText != null) {
                cachedText
            } else {
                when (
                    val read = ChapterContentRepository(access).read(resolvedFolder, chapterId)
                ) {
                    is ChapterTextResult.Success -> read.text.also {
                        EditorCache.putText(chapter.id, it)
                    }
                    is ChapterTextResult.Failure -> {
                        val reason = when (val e = read.error) {
                            is com.stillpage.core.domain.ChapterTextError.NotFound ->
                                "章节文件不存在（可能被外部删除/移动）"
                            is com.stillpage.core.domain.ChapterTextError.PermissionDenied ->
                                "没有读取权限"
                            is com.stillpage.core.domain.ChapterTextError.EncodingError ->
                                "文件编码无法识别"
                            is com.stillpage.core.domain.ChapterTextError.IoError ->
                                "读取失败：${e.message}"
                            is com.stillpage.core.domain.ChapterTextError.WriteFailed ->
                                "读取失败"
                        }
                        return@withContext EditorV2State.Failed(
                            "无法读取章节内容：$reason（已阻断编辑，避免覆盖原文件）",
                            folder = resolvedFolder,
                        )
                    }
                }
            }
            // 全书字数不在这里计算（避免打开时遍历所有章节正文），后台异步补齐。
            val totalWords = 0
            val savedPosition = runCatching {
                AppPreferences.getEditorPosition(context, chapter.id)
            }.getOrNull()
            EditorV2State.Ready(
                projectId = id.value,
                projectTitle = projectTitle ?: resolvedMetadata.title,
                chapterTitle = chapter.title,
                chapterId = chapter.id,
                folder = resolvedFolder,
                text = text,
                totalWords = totalWords,
                initialScrollY = if (initialCursorParam > 0) {
                    0
                } else {
                    savedPosition?.scrollY ?: 0
                },
                initialCursor = if (initialCursorParam > 0) {
                    initialCursorParam
                } else {
                    savedPosition?.cursor ?: 0
                },
                volumes = resolvedMetadata.volumes,
            )
        }
        currentWords = (state as? EditorV2State.Ready)?.let { WordCount.count(it.text) } ?: 0
        // 记录最后编辑章节（下次启动/从书库打开时恢复）。
        (state as? EditorV2State.Ready)?.let { readyState ->
            runCatching {
                AppPreferences.setLastChapterId(context, projectId, readyState.chapterId)
            }
        }

        // 后台预加载：一次遍历所有章节，产出目录数据与全书字数（不阻塞打开）。
        val ready = state as? EditorV2State.Ready ?: return@LaunchedEffect
        val loadStartAt = System.currentTimeMillis()
        val loaded = withContext(Dispatchers.IO) {
            // 优先复用加载阶段已读到的 metadata，避免重复读 project.json。
            val metadata = EditorCache.metadata?.takeIf { EditorCache.isFor(projectId) }
                ?: ChapterManager(access).readMetadata(ready.folder)
                ?: return@withContext null
            // 目录缓存命中：直接复用（切换章节秒开目录）。
            val cachedCatalog = EditorCache.catalogFor(projectId)
            if (cachedCatalog != null && cachedCatalog.isNotEmpty() &&
                EditorCache.isFor(projectId)
            ) {
                // 编号按当前模式重算（缓存可能来自旧的编号设置）。
                val cacheMetadata = EditorCache.metadata
                val cacheNumbering = if (cacheMetadata != null) {
                    ChapterNumbering.numbers(
                        cacheMetadata,
                        ChapterNumberingPolicy(mode = AppPreferences.getNumberingMode(context)),
                    )
                } else {
                    emptyMap()
                }
                val items = cachedCatalog.map { c ->
                    CatalogItem(
                        chapterId = c.chapterId,
                        title = c.title,
                        excerpt = c.excerpt,
                        words = c.words,
                        current = c.chapterId == ready.chapterId,
                        volumeId = c.volumeId,
                        numberLabel = cacheNumbering[c.chapterId]
                            ?.let { ChapterNumbering.label(it) } ?: c.numberLabel,
                        editedAtMillis = c.editedAtMillis,
                    )
                }
                // 内存缓存命中：仅当磁盘缓存缺失时才补齐（避免每次加载都写盘）。
                runCatching {
                    if (AppPreferences.getCatalogCache(context, projectId).isNullOrEmpty()) {
                        AppPreferences.setCatalogCache(
                            context,
                            projectId,
                            kotlinx.serialization.json.Json.encodeToString(
                                cachedCatalog,
                            ),
                        )
                    }
                }
                return@withContext items to ready.totalWords
            }
            // 冷启动：磁盘目录缓存优先（免逐章读正文，体感即时）。
            val diskJson = runCatching {
                AppPreferences.getCatalogCache(context, projectId)
            }.getOrNull()
            if (diskJson != null) {
                val diskItems = runCatching {
                    kotlinx.serialization.json.Json.decodeFromString<List<CatalogCacheItem>>(
                        diskJson,
                    )
                }.getOrNull()
                if (diskItems != null && diskItems.isNotEmpty()) {
                    val items = diskItems.map { c ->
                        CatalogItem(
                            chapterId = c.chapterId,
                            title = c.title,
                            excerpt = c.excerpt,
                            words = c.words,
                            current = c.chapterId == ready.chapterId,
                            volumeId = c.volumeId,
                            numberLabel = c.numberLabel,
                            editedAtMillis = c.editedAtMillis,
                        )
                    }
                    EditorCache.rememberCatalog(projectId, diskItems)
                    return@withContext items to ready.totalWords
                }
            }
            val numberingMode = AppPreferences.getNumberingMode(context)
            val numbering = ChapterNumbering.numbers(
                metadata,
                ChapterNumberingPolicy(mode = numberingMode),
            )
            val editedMap = runCatching { AppPreferences.getChapterEditedMap(context) }
                .getOrDefault(emptyMap())
            val wordsMap = runCatching { AppPreferences.getChapterWordsMap(context) }
                .getOrDefault(emptyMap())
            // 并发读取章节正文（首次无缓存时提速）。
            val items = kotlinx.coroutines.coroutineScope {
                val sem = Semaphore(4)
                orderedChapters(metadata).map { ref ->
                    async(Dispatchers.IO) {
                        sem.withPermit {
                            val cid = runCatching { ChapterId.fromPersisted(ref.id) }.getOrNull()
                            val chapterText = if (cid != null) {
                                (ChapterContentRepository(access).read(ready.folder, cid)
                                    as? ChapterTextResult.Success)?.text.orEmpty()
                            } else {
                                ""
                            }
                            CatalogItem(
                                chapterId = ref.id,
                                title = stripChapterNumber(ref.title),
                                excerpt = chapterText.replace("\n", " ").trim().take(60),
                                words = wordsMap[ref.id] ?: WordCount.count(chapterText),
                                current = ref.id == ready.chapterId,
                                volumeId = ref.volumeId,
                                numberLabel = numbering[ref.id]?.let {
                                    ChapterNumbering.label(it)
                                } ?: "",
                                editedAtMillis = editedMap[ref.id] ?: 0L,
                            )
                        }
                    }
                }.awaitAll()
            }
            // 写入目录缓存（内存 + 磁盘）。
            val cacheItems = items.map { i ->
                CatalogCacheItem(
                    chapterId = i.chapterId,
                    title = i.title,
                    excerpt = i.excerpt,
                    words = i.words,
                    volumeId = i.volumeId,
                    numberLabel = i.numberLabel,
                    editedAtMillis = i.editedAtMillis,
                )
            }
            EditorCache.rememberCatalog(
                projectId,
                cacheItems,
            )
            // 同步写磁盘目录缓存（之前漏写，导致每次切书都要重新扫描正文）。
            runCatching {
                AppPreferences.setCatalogCache(
                    context,
                    projectId,
                    kotlinx.serialization.json.Json.encodeToString(cacheItems),
                )
            }.onSuccess {
            }.onFailure {
                android.util.Log.w("Stillpage", "目录缓存写盘失败", it)
            }
            items to items.sumOf { it.words }
        }
        // 数据健康检测：孤儿章节文件 / 残留 .bak（仅记录日志，不自动删除）。
        runCatching {
            val scanAccess = rootRepository.openFileAccess()
            val scanMeta = EditorCache.metadata
            if (scanAccess != null && scanMeta != null && ready.folder.isNotBlank()) {
                val known = scanMeta.chapters
                    .map { it.file.substringAfterLast('/') }
                    .toSet()
                val chapterList = scanAccess.list("${ready.folder}/chapters")
                if (chapterList is FileAccessResult.Success) {
                    val orphans = chapterList.value
                        .filter { !it.isDirectory }
                        .map { it.path.substringAfterLast('/') }
                        .filter { it !in known && !it.endsWith(".bak.txt") && !it.endsWith(".tmp.txt") }
                    if (orphans.isNotEmpty()) {
                        android.util.Log.w("Stillpage", "数据健康：发现 ${orphans.size} 个孤儿章节文件: $orphans")
                    }
                }
                if (scanAccess.exists("${ready.folder}/project.json.bak.txt")) {
                    android.util.Log.w("Stillpage", "数据健康：存在残留 project.json.bak.txt")
                }
            }
        }
        if (loaded != null) {
            // 取消「未分卷」：把未分卷章节迁入第一卷（无卷则创建），然后重读最新元数据。
            val freshMeta = runCatching {
                val migrateAccess = rootRepository.openFileAccess()
                if (migrateAccess != null && ready.folder.isNotBlank()) {
                    val manager = ChapterManager(migrateAccess)
                    val currentMeta = EditorCache.metadata
                    val needsMigration = currentMeta == null ||
                        currentMeta.volumes.isEmpty() ||
                        currentMeta.chapters.any { it.volumeId == null }
                    if (needsMigration) {
                        manager.ensureDefaultVolume(ready.folder)
                        manager.readMetadata(ready.folder)
                    } else {
                        currentMeta
                    }
                } else {
                    null
                }
            }.getOrNull()
            if (freshMeta != null) {
                EditorCache.remember(projectId, ready.folder, freshMeta)
            }
            catalogMeta = freshMeta ?: EditorCache.metadata
            catalogWords = loaded.first.associate { it.chapterId to it.words }
            catalogExcerpts = loaded.first.associate { it.chapterId to it.excerpt }
            catalogEdited = loaded.first.associate { it.chapterId to it.editedAtMillis }
            state = ready.copy(totalWords = loaded.second)
        }
    }

    var editorPrefs by remember { mutableStateOf(EditorPreferences()) }
    LaunchedEffect(Unit) {
        editorPrefs = AppPreferences.getEditorPreferences(context)
    }

    val plusRotation by animateFloatAsState(
        targetValue = if (menuExpanded) 45f else 0f,
        animationSpec = tween(200),
        label = "plusRotation",
    )

    val exportScope = rememberCoroutineScope()
    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) {
            exportScope.launch {
                val access = rootRepository.openFileAccess() ?: return@launch
                val merged = withContext(Dispatchers.IO) {
                    runCatching {
                        val metadata = ChapterManager(access).readMetadata(currentFolderForExport)
                            ?: return@runCatching ""
                        val repository = ChapterContentRepository(access)
                        val builder = StringBuilder()
                        orderedChapters(metadata).forEach { ref ->
                            val cid = runCatching { ChapterId.fromPersisted(ref.id) }.getOrNull()
                                ?: return@forEach
                            val body = (repository.read(currentFolderForExport, cid)
                                as? ChapterTextResult.Success)?.text.orEmpty()
                            builder.appendLine(
                                if (exportKeepNumber) ref.title else stripChapterNumber(ref.title),
                            )
                            builder.appendLine(body)
                            builder.appendLine()
                        }
                        builder.toString()
                    }.getOrDefault("")
                }
                withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(merged.toByteArray(Charsets.UTF_8))
                        }
                    }
                }
                android.widget.Toast.makeText(
                    context,
                    "已导出 ${merged.length} 字符",
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    SelectionToolbarHost {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val currentState = state
        if (currentState is EditorV2State.Ready && currentState.projectId != projectId) {
            // 状态属于其他项目（导航复用残留）：强制重新加载。
            state = EditorV2State.Loading
        }
        when (val current = state) {
            EditorV2State.Loading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text("正在打开…", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            is EditorV2State.Failed -> {
                // 无章节（如新建书籍）时显示欢迎页样式，而不是空白错误页。
                val scope = rememberCoroutineScope()
                Column(modifier = Modifier.fillMaxSize()) {
                    StillpageTopBar(
                        title = "",
                        onLeftMenu = onBack,
                        onChapterMenu = {
                            android.widget.Toast.makeText(
                                context, "这个作品还没有章节", android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        },
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            modifier = Modifier.offset(y = (-60).dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "「静页」思",
                                fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                                fontSize = 50.sp,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "从这里开始",
                                fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                                fontSize = 28.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (current.message.isNotBlank()) {
                                Text(
                                    text = current.message,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                )
                            }
                        }
                    }
                }
                // 加号菜单（与正常编辑器一致）
                AnimatedVisibility(
                    visible = menuExpanded,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 32.dp, bottom = 108.dp),
                    enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.95f),
                    exit = fadeOut(tween(120)),
                ) {
                    FunctionMenu(
                        modifier = Modifier.softShadow(cornerRadius = 10.dp),
                        // 编辑器专用菜单：在通用 6 项基础上增加「导出」。
                        items = listOf(
                            "创建新章", "设置", "书库", "统计", "快照", "导出", "创建新书",
                        ),
                        onLongSelect = { label ->
                            if (label == "创建新章") {
                                menuExpanded = false
                                showCreateChapterDialog = true
                            }
                        },
                        onSelect = { label ->
                            menuExpanded = false
                            when (label) {
                                "创建新章" -> {
                                    val failedFolder = current.folder
                                    if (failedFolder == null) {
                                        android.widget.Toast.makeText(
                                            context, "无法创建章节", android.widget.Toast.LENGTH_SHORT,
                                        ).show()
                                    } else {
                                        scope.launch {
                                            val access = rootRepository.openFileAccess() ?: return@launch
                                            val result = withContext(Dispatchers.IO) {
                                                ChapterManager(access).createChapter(
                                                    failedFolder, null, "新章节",
                                                )
                                            }
                                            val newId = result.getOrNull()?.id
                                            if (newId != null) onOpenChapter(newId)
                                        }
                                    }
                                }
                                "设置" -> onOpenSettings()
                                "书库" -> onOpenLibrary()
                                "统计" -> onOpenStatistics()
                                "快照" -> onOpenSnapshots()
                                "创建新书" -> onOpenLibrary()
                                else -> Unit
                            }
                        },
                    )
                }

                // 加号按钮
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 32.dp, bottom = 36.dp)
                        .size(64.dp)
                        .softShadow(cornerRadius = 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { menuExpanded = !menuExpanded },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = if (menuExpanded) "关闭" else "功能菜单",
                        tint = LocalStillpageAccent.current.plusIcon,
                        modifier = Modifier
                            .size(28.dp)
                            .rotate(plusRotation),
                    )
                }
            }

            is EditorV2State.Ready -> {
                // 编辑器焦点（正文输入框），供分隔线插入后恢复输入焦点。
                val editorFocusRequester = remember {
                    androidx.compose.ui.focus.FocusRequester()
                }
                // state-based 文本输入：光标由 TextFieldState 内部管理，点击位置定位准确。
                val textSelectionColors = androidx.compose.foundation.text.selection.TextSelectionColors(
                    // 系统选择柄是独立 Popup 窗口（无法被工具栏/目录覆盖），改为透明并由自绘手柄替代。
                    handleColor = androidx.compose.ui.graphics.Color.Transparent,
                    // 系统选区底色透明：改由屏幕级覆盖层自绘可见行，避免选区导致文本层每帧重绘。
                    backgroundColor = androidx.compose.ui.graphics.Color.Transparent,
                )
                // 正文文本 Box 在屏幕中的位置（选择高亮覆盖层用于坐标换算）。
                var textBoxPosInRoot by remember { mutableStateOf(Offset.Zero) }
                val textState = remember(current.chapterId) {
                    androidx.compose.foundation.text.input.TextFieldState(
                        initialText = current.text,
                        initialSelection = androidx.compose.ui.text.TextRange(
                            current.initialCursor.coerceIn(0, current.text.length),
                        ),
                    )
                }
                // 新章（空正文）且开启自动缩进：行首补两个全角空格，光标置于其后。
                LaunchedEffect(current.chapterId) {
                    val enabled = runCatching {
                        AppPreferences.getAutoIndent(context)
                    }.getOrDefault(true)
                    val indent = com.stillpage.core.domain.AutoIndent
                        .initialIndentText(current.text, enabled)
                    if (indent != null && textState.text.isEmpty()) {
                        textState.edit {
                            replace(0, 0, indent)
                            selection = androidx.compose.ui.text.TextRange(indent.length)
                        }
                    }
                }
                // 朗读：系统 TTS 状态（逐句朗读，灰色色块跟踪当前句）。
                var showReadPanel by remember { mutableStateOf(false) }
                var speaking by remember { mutableStateOf(false) }
                var paused by remember { mutableStateOf(false) }
                var ttsReady by remember { mutableStateOf(false) }
                var speechSegments by remember {
                    mutableStateOf<List<com.stillpage.core.domain.SpeechSegment>>(emptyList())
                }
                var speechIndex by remember { mutableStateOf(-1) }
                val ttsHolder = remember { arrayOfNulls<android.speech.tts.TextToSpeech>(1) }
                DisposableEffect(Unit) {
                    val tts = android.speech.tts.TextToSpeech(context) { status ->
                        ttsReady = status == android.speech.tts.TextToSpeech.SUCCESS
                    }
                    ttsHolder[0] = tts
                    tts.setOnUtteranceProgressListener(
                        object : android.speech.tts.UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                val index = utteranceId?.removePrefix("seg-")?.toIntOrNull()
                                    ?: return
                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                    speechIndex = index
                                }
                            }

                            override fun onDone(utteranceId: String?) {
                                val index = utteranceId?.removePrefix("seg-")?.toIntOrNull()
                                    ?: return
                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                    if (!paused && index >= speechSegments.lastIndex) {
                                        speaking = false
                                        speechIndex = -1
                                    }
                                }
                            }

                            override fun onError(utteranceId: String?) {
                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                    if (!paused) {
                                        speaking = false
                                        speechIndex = -1
                                    }
                                }
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                onError(utteranceId)
                            }
                        },
                    )
                    onDispose {
                        runCatching { tts.stop() }
                        runCatching { tts.shutdown() }
                        ttsHolder[0] = null
                    }
                }
                // TTS 就绪后设置中文（不支持则回退系统默认语言）。
                LaunchedEffect(ttsReady) {
                    if (ttsReady) {
                        val tts = ttsHolder[0] ?: return@LaunchedEffect
                        val result = runCatching {
                            tts.setLanguage(java.util.Locale.SIMPLIFIED_CHINESE)
                        }.getOrNull()
                        if (result == android.speech.tts.TextToSpeech.LANG_MISSING_DATA ||
                            result == android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            runCatching { tts.setLanguage(java.util.Locale.getDefault()) }
                        }
                    }
                }
                var layoutResult by remember {
                    mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null)
                }
                // 目录卷折叠状态：跨「关闭/重新打开目录」保持（按项目隔离）。
                val catalogCollapsed = remember(projectId) {
                    mutableStateMapOf<String, Boolean>()
                }
                // 折叠状态持久化：恢复上次状态，变化时写盘（跨应用重启保持）。
                LaunchedEffect(projectId) {
                    val saved = runCatching {
                        AppPreferences.getCollapsedVolumes(context, projectId)
                    }.getOrNull().orEmpty()
                    if (saved.isNotEmpty()) {
                        saved.forEach { catalogCollapsed[it] = true }
                    }
                    androidx.compose.runtime.snapshotFlow {
                        catalogCollapsed.entries
                            .filter { it.value }
                            .map { it.key }
                            .toSet()
                    }.collect { ids ->
                        runCatching {
                            AppPreferences.setCollapsedVolumes(context, projectId, ids)
                        }
                    }
                }
                // 正在被删除的当前章节：跳过保存，避免内容写回已删文件。
                var suppressSaveChapterId by remember { mutableStateOf<String?>(null) }
                // 目录打开时折叠文本选择（隐藏系统选择柄，避免穿透目录显示）。
                LaunchedEffect(showCatalog) {
                    if (showCatalog) {
                        val selection = textState.selection
                        if (selection.start != selection.end) {
                            textState.edit {
                                this.selection = androidx.compose.ui.text.TextRange(
                                    selection.end,
                                )
                            }
                        }
                    }
                }
                // 自绘光标（移动动画）：单一 Offset 动画（x/y 同步）。
                // 插值器对齐 Mwriter：OvershootInterpolator(1.3) 轻微回弹。
                val overshootEasing = androidx.compose.animation.core.Easing { fraction ->
                    val s = fraction - 1f
                    s * s * ((1.3f + 1f) * s + 1.3f) + 1f
                }
                val cursorPosAnim = remember {
                    androidx.compose.animation.core.Animatable(
                        androidx.compose.ui.geometry.Offset.Zero,
                        Offset.VectorConverter,
                    )
                }
                var cursorHeightPx by remember { mutableStateOf(0f) }
                var cursorAnimating by remember { mutableStateOf(false) }
                var cursorBlinkVisible by remember { mutableStateOf(true) }
                val cursorBlinkAlpha = remember {
                    androidx.compose.animation.core.Animatable(1f)
                }
                LaunchedEffect(textState) {
                    androidx.compose.runtime.snapshotFlow {
                        val layout = layoutResult
                        val textNow = textState.text.toString()
                        // 布局与文本必须一致：输入后 onTextLayout 尚未更新时，
                        // 用旧布局计算新光标位置会得到错误坐标（行尾输入时跳到下一行再回）。
                        if (layout == null || layout.layoutInput.text.text != textNow) {
                            null
                        } else {
                            val selection = textState.selection
                            // 选择文本时不更新光标位置与动画（光标已隐藏，避免每帧重绘整层）。
                            if (selection.start != selection.end) {
                                null
                            } else {
                                val cursor = selection.start
                                    .coerceIn(0, textNow.length)
                                layout.getCursorRect(cursor)
                            }
                        }
                    }.collect { rect ->
                        if (rect == null) return@collect
                        val from = cursorPosAnim.value
                        // 光标高度按字号。
                        val fontSizePx = with(density) {
                            editorPrefs.fontSizeSp.sp.toPx()
                        }
                        cursorHeightPx = fontSizePx * 1.15f
                        val alignedTop = rect.top + (rect.height - cursorHeightPx) / 2f
                        val target = androidx.compose.ui.geometry.Offset(
                            rect.left,
                            alignedTop,
                        )
                        val dist = (target - from).getDistance()
                        if (dist < 2f && cursorHeightPx > 0f) {
                            cursorPosAnim.snapTo(target)
                            return@collect
                        }
                        val duration = (120 + (dist * 0.3f).toInt()).coerceIn(120, 400)
                        cursorAnimating = true
                        cursorPosAnim.animateTo(
                            target,
                            androidx.compose.animation.core.tween(
                                duration,
                                easing = overshootEasing,
                            ),
                        )
                        cursorAnimating = false
                    }
                }
                // 光标呼吸闪烁（alpha 渐变，动画中保持可见）。
                // 选择文本时隐藏光标并暂停动画（手柄自绘在小 Canvas 上），避免每帧重绘整层。
                LaunchedEffect(Unit) {
                    while (true) {
                        val sel = textState.selection
                        if (sel.start != sel.end) {
                            cursorBlinkAlpha.snapTo(0f)
                            androidx.compose.runtime.snapshotFlow {
                                val s = textState.selection
                                s.start == s.end
                            }.first { it }
                            cursorBlinkAlpha.snapTo(1f)
                            continue
                        }
                        if (cursorAnimating) {
                            cursorBlinkAlpha.animateTo(
                                1f,
                                androidx.compose.animation.core.tween(200),
                            )
                        } else {
                            cursorBlinkAlpha.animateTo(
                                0.25f,
                                androidx.compose.animation.core.tween(900,
                                    easing = androidx.compose.animation.core.FastOutSlowInEasing),
                            )
                            cursorBlinkAlpha.animateTo(
                                1f,
                                androidx.compose.animation.core.tween(900,
                                    easing = androidx.compose.animation.core.FastOutSlowInEasing),
                            )
                        }
                    }
                }
                // 撤销点：文本 + 当时光标位置（撤销后光标回到该点）。
                val undoStack = remember { mutableStateListOf<Pair<String, Int>>() }
                var saveRetryCount by remember { mutableStateOf(0) }
                var saveCount by remember { mutableStateOf(0) }

                fun insertAtSelection(insert: String) {
                    // 撤销点由「文本变化监听」统一记录（避免与下方记录重复）。
                    textState.edit {
                        val start = selection.start
                        val end = selection.end
                        replace(start, end, insert)
                        selection = androidx.compose.ui.text.TextRange(start + insert.length)
                    }
                }

                fun copySelection() {
                    val sel = textState.selection
                    val toCopy = if (sel.start != sel.end) {
                        textState.text.toString().substring(sel.start, sel.end)
                    } else {
                        textState.text.toString()
                    }
                    val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("stillpage", toCopy))
                }

                fun pasteFromClipboard() {
                    val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                    val pasted = clipboard?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                    if (pasted.isNotEmpty()) {
                        insertAtSelection(pasted)
                    }
                }
                var chapterTitle by remember(current.chapterId) {
                    mutableStateOf(stripChapterNumber(current.chapterTitle))
                }
                val scope = rememberCoroutineScope()
                val saveMutex = remember { Mutex() }
                var lastSavedText by remember { mutableStateOf(current.text) }
                var conflictExternal by remember { mutableStateOf(false) }

                suspend fun doSave(force: Boolean = false) {
                    // 正在删除的当前章节：跳过保存，避免把内容写回已删文件。
                    if (suppressSaveChapterId == current.chapterId) return
                    val t0 = System.currentTimeMillis()
                    var saveFailed = false
                    saveMutex.withLock {
                        val access = rootRepository.openFileAccess()
                        if (access == null) {
                            saveFailed = true
                            return@withLock
                        }
                        val contentRepository = ChapterContentRepository(access)
                        val chapterIdValue = runCatching {
                            ChapterId.fromPersisted(current.chapterId)
                        }.getOrNull() ?: return
                        val snapshot = textState.text.toString()
                        if (!force) {
                            val diskRead = withContext(Dispatchers.IO) {
                                contentRepository.read(current.folder, chapterIdValue)
                            }
                            when (diskRead) {
                                is ChapterTextResult.Success -> {
                                    val onDisk = diskRead.text
                                    if (onDisk == snapshot) {
                                        // 磁盘已与当前编辑内容一致（并发保存的中间态），直接更新基线。
                                        lastSavedText = snapshot
                                        return
                                    }
                                    if (onDisk != lastSavedText) {
                                        conflictExternal = true
                                        return
                                    }
                                }
                                is ChapterTextResult.Failure -> {
                                    // 只有「文件不存在」允许按新文件继续写；
                                    // 其他读取失败必须中止保存（否则会覆盖磁盘上读不到的原文件）。
                                    if (diskRead.error !is
                                        com.stillpage.core.domain.ChapterTextError.NotFound
                                    ) {
                                        android.util.Log.w(
                                            "Stillpage",
                                            "保存中止：读取磁盘章节失败 $diskRead",
                                        )
                                        saveFailed = true
                                        return@withLock
                                    }
                                }
                            }
                        }
                        val result = withContext(Dispatchers.IO) {
                            contentRepository.write(current.folder, chapterIdValue, snapshot)
                        }
                        if (result is ChapterTextResult.Success) {
                            saveRetryCount = 0
                        }
                        if (result !is ChapterTextResult.Success) {
                            saveFailed = true
                            return@withLock
                        }
                        if (result is ChapterTextResult.Success) {
                            lastSavedText = snapshot
                            // 同步内存正文缓存（否则切章回来会读到旧文本、与磁盘不一致）。
                            EditorCache.putText(current.chapterId, snapshot)
                            // 记录章节最后编辑时间。
                            runCatching {
                                AppPreferences.setChapterEditedAt(
                                    context,
                                    current.chapterId,
                                    System.currentTimeMillis(),
                                )
                                val now = System.currentTimeMillis()
                                catalogEdited = catalogEdited + (current.chapterId to now)
                                // 更新项目统计缓存（全局统计秒开）。
                                runCatching {
                                    val cacheAccess = rootRepository.openFileAccess()
                                    if (cacheAccess != null) {
                                        val meta = withContext(Dispatchers.IO) {
                                            ChapterManager(cacheAccess)
                                                .readMetadata(current.folder)
                                        }
                                        if (meta != null) {
                                            val wordsMap = AppPreferences.getChapterWordsMap(
                                                context,
                                            )
                                            val total = meta.chapters
                                                .sumOf { wordsMap[it.id] ?: 0 }
                                            AppPreferences.setProjectStatsCache(
                                                context,
                                                projectId,
                                                total,
                                                meta.chapters.size,
                                                AppPreferences.getWritingSeconds(
                                                    context,
                                                    projectId,
                                                    java.time.LocalDate.now(),
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                            // 更新章节字数缓存 + 今日新增字数。
                            runCatching {
                                val newWords = WordCount.count(snapshot)
                                val oldWords = AppPreferences.getChapterWordsMap(context)
                                    .entries.firstOrNull { it.key == current.chapterId }?.value
                                AppPreferences.setChapterWords(
                                    context,
                                    current.chapterId,
                                    newWords,
                                )
                                if (oldWords != null && newWords > oldWords) {
                                    AppPreferences.addTodayWords(
                                        context,
                                        projectId,
                                        newWords - oldWords,
                                    )
                                }
                            }
                            // 同步目录源数据：正文变化后更新摘要与字数。
                            catalogWords = catalogWords + (
                                current.chapterId to WordCount.count(snapshot)
                            )
                            catalogExcerpts = catalogExcerpts + (
                                current.chapterId to snapshot.replace("\n", " ").trim().take(60)
                            )
                            // 自动备份：每 5 次保存备份一次（减少频繁写盘）。
                            saveCount += 1
                            if (saveCount % 2 == 0) {
                                runCatching {
                                    AutoBackupService(access).backup(
                                        current.folder, chapterIdValue, snapshot,
                                    )
                                }.onFailure {
                                    android.util.Log.w("Stillpage", "自动备份失败", it)
                                }.onSuccess { backup ->
                                    if (backup is com.stillpage.core.domain.BackupResult.Failed) {
                                        android.util.Log.w(
                                            "Stillpage",
                                            "自动备份失败：${backup.message}",
                                        )
                                    }
                                }
                            }
                        }
                    }
                    // 保存失败：在锁外提示并重试（避免锁重入死锁）。
                    if (saveFailed) {
                        android.util.Log.w(
                            "Stillpage",
                            "保存失败，稍后重试（第 ${saveRetryCount + 1} 次）",
                        )
                        withContext(Dispatchers.Main) {
                            android.widget.Toast.makeText(
                                context,
                                "保存失败，正在重试…",
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        }
                        if (saveRetryCount < 3) {
                            saveRetryCount += 1
                            kotlinx.coroutines.delay(2000)
                            // 重试保留冲突检测（不要把 force 用在这里）。
                            doSave(force = false)
                        } else {
                            withContext(Dispatchers.Main) {
                                android.widget.Toast.makeText(
                                    context,
                                    "保存失败，请检查存储空间",
                                    android.widget.Toast.LENGTH_LONG,
                                ).show()
                            }
                        }
                    }
                }

                // 导航/退出前先保存（避免 800ms 防抖窗口内丢字）。
                fun navigateAfterSave(action: () -> Unit) {
                    if (textState.text.toString() != lastSavedText) {
                        scope.launch {
                            withContext(kotlinx.coroutines.NonCancellable) { doSave() }
                            // 冲突或保存失败时留在当前章节（冲突对话框会引导用户选择）。
                            if (!conflictExternal &&
                                textState.text.toString() == lastSavedText
                            ) {
                                action()
                            } else if (!conflictExternal) {
                                android.widget.Toast.makeText(
                                    context,
                                    "保存失败，已留在当前章节",
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    } else {
                        action()
                    }
                }
                BackHandler { navigateAfterSave { onBack() } }
                // 稿纸打开时，返回键只关闭稿纸。
                BackHandler(enabled = showScratchpad) { showScratchpad = false }
                // 分隔线面板打开时，返回键关闭面板。
                BackHandler(enabled = showDividerPanel) { showDividerPanel = false }
                // 整理面板打开时，返回键关闭面板（确认弹窗打开时由弹窗处理）。
                BackHandler(enabled = showFormatPanel && formatPending == null) {
                    showFormatPanel = false
                }
                // 朗读面板打开时，返回键关闭面板（朗读继续，面板可再次打开关闭开关）。
                BackHandler(enabled = showReadPanel) { showReadPanel = false }
                // 快速保存（在 IO 协程中调用）：读盘校验 + 单次覆盖写，尽快落盘。
                // 注意：不在主线程调用（SAF 读写不可在主线程/onPause 中阻塞）。
                suspend fun flushPendingFast() {
                    if (suppressSaveChapterId == current.chapterId) return
                    if (textState.text.toString() == lastSavedText) return
                    saveMutex.withLock {
                        val snapshot = textState.text.toString()
                        if (snapshot == lastSavedText) return@withLock
                        val access = rootRepository.openFileAccess() ?: return@withLock
                        val cid = runCatching {
                            ChapterId.fromPersisted(current.chapterId)
                        }.getOrNull() ?: return@withLock
                        val chapterPath = ChapterContentRepository(access)
                            .chapterPath(current.folder, cid)
                        val disk = (access.readText(chapterPath)
                            as? FileAccessResult.Success)?.value
                        // 磁盘与上次保存基线不同 → 外部修改，跳过（交给冲突流程）。
                        if (disk != null && disk != lastSavedText) return@withLock
                        if (!disk.isNullOrEmpty()) {
                            runCatching { access.writeText("$chapterPath.bak.txt", disk) }
                        }
                        when (val res = access.writeText(chapterPath, snapshot)) {
                            is FileAccessResult.Success -> {
                                lastSavedText = snapshot
                                EditorCache.putText(current.chapterId, snapshot)
                            }
                            is FileAccessResult.Failure -> {
                                android.util.Log.w(
                                    "Stillpage",
                                    "flushFast 失败：${res.error}",
                                )
                            }
                        }
                    }
                }
                // 使用 Activity 的生命周期（NavBackStackEntry 的 ON_STOP 未必随宿主触发）。
                val lifecycleOwnerForSave = LocalLifecycleOwner.current
                val saveLifecycle = (context as? androidx.lifecycle.LifecycleOwner)?.lifecycle
                    ?: lifecycleOwnerForSave.lifecycle
                DisposableEffect(saveLifecycle, textState, current.chapterId) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_PAUSE ||
                            event == Lifecycle.Event.ON_STOP
                        ) {
                            val pending = textState.text.toString()
                            if (pending != lastSavedText) {
                                // 异步快速保存（不阻塞主线程；SAF 在 onPause 主线程阻塞会卡死）。
                                scope.launch(Dispatchers.IO) {
                                    withContext(kotlinx.coroutines.NonCancellable) {
                                        flushPendingFast()
                                    }
                                }
                            }
                            // 粘贴/输入可能还在主线程队列中未进入 textState：
                            // onPause 返回后让队列先处理完，再补一次保存。
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                scope.launch(Dispatchers.IO) {
                                    withContext(kotlinx.coroutines.NonCancellable) {
                                        flushPendingFast()
                                    }
                                }
                            }
                            // 标题兜底保存（异步）。
                            val titleNow = chapterTitle.trim()
                            if (titleNow.isNotEmpty() &&
                                titleNow != stripChapterNumber(current.chapterTitle)
                            ) {
                                scope.launch(Dispatchers.IO) {
                                    withContext(kotlinx.coroutines.NonCancellable) {
                                        runCatching {
                                            val a = rootRepository.openFileAccess()
                                            if (a != null) {
                                                ChapterManager(a).renameChapter(
                                                    current.folder, current.chapterId, titleNow,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    saveLifecycle.addObserver(observer)
                    onDispose { saveLifecycle.removeObserver(observer) }
                }
                // 替换：本章或全书（确认弹窗后调用）。
                fun performReplace(wholeBook: Boolean, old: String, new: String) {
                    if (old.isEmpty()) return
                    replaceRunning = true
                    replaceProgressDone = 0
                    replaceProgressTotal = 0
                    scope.launch {
                        var total = 0
                        var failedChapters = 0
                        var snapshotFailed = false
                        try {
                            if (!wholeBook) {
                                // 本章：直接在当前编辑文本上替换。
                                val text = textState.text.toString()
                                val res = com.stillpage.core.domain.TextReplacement
                                    .replaceAll(text, old, new)
                                if (res.count > 0) {
                                    textState.edit {
                                        replace(0, length, res.text)
                                        selection = androidx.compose.ui.text.TextRange(
                                            res.text.length,
                                        )
                                    }
                                    total = res.count
                                }
                            } else {
                                // 先保存当前章节，保证全书替换基于最新内容。
                                withContext(kotlinx.coroutines.NonCancellable) { doSave() }
                                val access = rootRepository.openFileAccess()
                                val meta = EditorCache.metadata
                                    ?.takeIf { EditorCache.isFor(projectId) } ?: catalogMeta
                                if (access != null && meta != null) {
                                    val folder = current.folder
                                    // 替换前创建保护快照（与快照页一致的手动快照）。
                                    withContext(Dispatchers.IO) {
                                        val r = runCatching {
                                            com.stillpage.core.domain.SnapshotRepository(access)
                                                .create(folder, "替换前保护")
                                        }.getOrNull()
                                        if (r !is com.stillpage.core.domain.SnapshotResult.Created) {
                                            snapshotFailed = true
                                        }
                                    }
                                    if (snapshotFailed) {
                                        android.util.Log.w(
                                            "Stillpage", "替换前快照创建失败，已取消全书替换",
                                        )
                                    }
                                    val chapterRefs = orderedChapters(meta)
                                    replaceProgressTotal = if (snapshotFailed) {
                                        0
                                    } else {
                                        chapterRefs.size
                                    }
                                    replaceProgressDone = 0
                                    for (ref in if (snapshotFailed) {
                                        emptyList()
                                    } else {
                                        chapterRefs
                                    }) {
                                        if (ref.id == current.chapterId) {
                                            // 当前章：用内存编辑文本替换。
                                            val text = textState.text.toString()
                                            val res = com.stillpage.core.domain.TextReplacement
                                                .replaceAll(text, old, new)
                                            if (res.count > 0) {
                                                textState.edit {
                                                    replace(0, length, res.text)
                                                    selection =
                                                        androidx.compose.ui.text.TextRange(
                                                            res.text.length,
                                                        )
                                                }
                                                total += res.count
                                            }
                                        } else {
                                            // 其他章：读盘 → 替换 → 安全写盘。
                                            val cid = runCatching {
                                                ChapterId.fromPersisted(ref.id)
                                            }.getOrNull()
                                            if (cid != null) {
                                                val read = withContext(Dispatchers.IO) {
                                                    ChapterContentRepository(access)
                                                        .read(folder, cid)
                                                }
                                                if (read !is ChapterTextResult.Success) {
                                                    failedChapters++
                                                } else {
                                                    val res =
                                                        com.stillpage.core.domain.TextReplacement
                                                            .replaceAll(read.text, old, new)
                                                    if (res.count > 0) {
                                                        val write = withContext(Dispatchers.IO) {
                                                            ChapterContentRepository(access)
                                                                .write(folder, cid, res.text)
                                                        }
                                                        if (write is ChapterTextResult.Success) {
                                                            total += res.count
                                                            val words = WordCount.count(res.text)
                                                            EditorCache.putText(ref.id, res.text)
                                                            catalogWords =
                                                                catalogWords + (ref.id to words)
                                                            catalogExcerpts = catalogExcerpts + (
                                                                ref.id to res.text
                                                                    .replace("\n", " ")
                                                                    .trim().take(60)
                                                            )
                                                            runCatching {
                                                                AppPreferences.setChapterWords(
                                                                    context, ref.id, words,
                                                                )
                                                            }
                                                        } else {
                                                            failedChapters++
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        replaceProgressDone += 1
                                    }
                                    // 当前章替换后立即保存。
                                    if (total > 0) {
                                        withContext(kotlinx.coroutines.NonCancellable) { doSave() }
                                    }
                                }
                            }
                        } finally {
                            replaceRunning = false
                        }
                        val message = if (wholeBook && snapshotFailed) {
                            "替换前保护快照创建失败，已取消替换"
                        } else {
                            buildString {
                                append("已替换 $total 处")
                                if (failedChapters > 0) append("（失败 $failedChapters 章）")
                            }
                        }
                        android.widget.Toast.makeText(
                            context, message, android.widget.Toast.LENGTH_SHORT,
                        ).show()
                        searchRefreshToken += 1
                    }
                }

                // 单条替换（搜索结果片段右侧「替换」按钮）。
                fun replaceOneHit(hit: SearchHit) {
                    val old = searchQuery.trim()
                    val new = replaceQuery
                    if (old.isEmpty()) return
                    scope.launch {
                        var ok = false
                        if (hit.chapterId == current.chapterId) {
                            val text = textState.text.toString()
                            val res = com.stillpage.core.domain.TextReplacement
                                .replaceAt(text, old, new, hit.offset)
                            if (res != null) {
                                textState.edit {
                                    replace(0, length, res.text)
                                    selection = androidx.compose.ui.text.TextRange(
                                        res.text.length,
                                    )
                                }
                                ok = true
                            }
                        } else {
                            val access = rootRepository.openFileAccess()
                            val cid = runCatching {
                                ChapterId.fromPersisted(hit.chapterId)
                            }.getOrNull()
                            if (access != null && cid != null) {
                                val folder = current.folder
                                val read = withContext(Dispatchers.IO) {
                                    ChapterContentRepository(access).read(folder, cid)
                                }
                                if (read is ChapterTextResult.Success) {
                                    val res = com.stillpage.core.domain.TextReplacement
                                        .replaceAt(read.text, old, new, hit.offset)
                                    if (res != null) {
                                        val write = withContext(Dispatchers.IO) {
                                            ChapterContentRepository(access)
                                                .write(folder, cid, res.text)
                                        }
                                        if (write is ChapterTextResult.Success) {
                                            ok = true
                                            val words = WordCount.count(res.text)
                                            EditorCache.putText(hit.chapterId, res.text)
                                            catalogWords = catalogWords + (hit.chapterId to words)
                                            catalogExcerpts = catalogExcerpts + (
                                                hit.chapterId to
                                                    res.text.replace("\n", " ").trim().take(60)
                                            )
                                            runCatching {
                                                AppPreferences.setChapterWords(
                                                    context, hit.chapterId, words,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        android.widget.Toast.makeText(
                            context,
                            if (ok) "已替换 1 处" else "替换失败：内容可能已变化，请重新搜索",
                            android.widget.Toast.LENGTH_SHORT,
                        ).show()
                        if (ok) searchRefreshToken += 1
                    }
                }

                // 章节标题自动保存（600ms 防抖；标题是章节元数据，必须持久化到 project.json）。
                LaunchedEffect(chapterTitle, current.chapterId) {
                    val title = chapterTitle.trim()
                    if (title.isEmpty()) return@LaunchedEffect
                    if (title == stripChapterNumber(current.chapterTitle)) return@LaunchedEffect
                    kotlinx.coroutines.delay(600)
                    val a = rootRepository.openFileAccess() ?: return@LaunchedEffect
                    withContext(Dispatchers.IO) {
                        runCatching {
                            ChapterManager(a).renameChapter(
                                current.folder, current.chapterId, title,
                            )
                        }.onFailure {
                            android.util.Log.w("Stillpage", "章节标题保存失败", it)
                        }
                    }
                }
                // 光标位置字数（光标前累计字数）：防抖 120ms；选择文本时跳过。
                LaunchedEffect(textState) {
                    androidx.compose.runtime.snapshotFlow {
                        val sel = textState.selection
                        if (sel.start != sel.end) return@snapshotFlow null
                        val text = textState.text.toString()
                        val cursor = sel.start.coerceIn(0, text.length)
                        text.substring(0, cursor)
                    }.collectLatest { before ->
                        if (before == null) return@collectLatest
                        kotlinx.coroutines.delay(120)
                        cursorWords = WordCount.count(before)
                    }
                }

                // 即时反馈：输入停止 150ms 就更新字数与目录项（不等保存写盘）。
                var lastUndoText by remember { mutableStateOf(current.text) }
                LaunchedEffect(textState) {
                    var lastObservedText = textState.text.toString()
                    // 撤销点：每次文本变化立即记录（不防抖，避免撤销吞字）。
                    androidx.compose.runtime.snapshotFlow { textState.text.toString() }
                        .collect { value ->
                            val previousObserved = lastObservedText
                            lastObservedText = value
                            if (value != lastUndoText) {
                                undoStack.add(lastUndoText to textState.selection.start)
                                if (undoStack.size > 100) undoStack.removeAt(0)
                                lastUndoText = value
                            }
                            // 回车自动缩进：用户输入单个换行时，在新段行首补两个全角空格。
                            if (autoIndent) {
                                val insertAt = com.stillpage.core.domain.AutoIndent
                                    .indentInsertPosition(previousObserved, value)
                                if (insertAt != null) {
                                    val indent = com.stillpage.core.domain.AutoIndent.INDENT
                                    val newText = value.substring(0, insertAt) + indent +
                                        value.substring(insertAt)
                                    // 换行+缩进算一次撤销：抑制第二次撤销点。
                                    lastUndoText = newText
                                    lastObservedText = newText
                                    textState.edit {
                                        replace(insertAt, insertAt, indent)
                                        selection = androidx.compose.ui.text.TextRange(
                                            (insertAt + indent.length).coerceIn(0, length),
                                        )
                                    }
                                    return@collect
                                }
                            }
                        }
                }

                // 字数与目录摘要：输入停止 150ms 后再计算（避免每字符扫描全文、重建目录与缓存）。
                LaunchedEffect(textState) {
                    androidx.compose.runtime.snapshotFlow { textState.text.toString() }
                        .collectLatest { value ->
                            kotlinx.coroutines.delay(150)
                            val words = WordCount.count(value)
                            currentWords = words
                            val excerpt = value.take(200).replace('\n', ' ').trim().take(60)
                            catalogWords = catalogWords + (current.chapterId to words)
                            catalogExcerpts = catalogExcerpts + (current.chapterId to excerpt)
                            // 仅在元数据已加载时同步目录缓存；否则会把初始空目录写进缓存。
                            val meta = catalogMeta ?: return@collectLatest
                            EditorCache.rememberCatalog(
                                projectId,
                                buildCatalogFromSources(
                                    meta = meta,
                                    words = catalogWords,
                                    excerpts = catalogExcerpts,
                                    edited = catalogEdited,
                                    numberingMode = numberingMode,
                                    currentChapterId = chapterIdParam.orEmpty(),
                                ).map { i ->
                                    CatalogCacheItem(i.chapterId, i.title, i.excerpt, i.words,
                                        i.volumeId, i.numberLabel, i.editedAtMillis)
                                },
                            )
                        }
                }

                // 输入/粘贴后尽快落盘：先快速保存（单次覆盖写），再做完整安全保存（校验/备份）。
                // 普通输入防抖 150ms；大段粘贴立即快速保存。
                LaunchedEffect(textState) {
                    androidx.compose.runtime.snapshotFlow { textState.text.toString() }
                        .collectLatest { value ->
                            if (value == lastSavedText) return@collectLatest
                            val largeChange =
                                kotlin.math.abs(value.length - lastSavedText.length) > 200
                            if (largeChange) {
                            } else {
                                kotlinx.coroutines.delay(150)
                            }
                            withContext(Dispatchers.IO) {
                                withContext(kotlinx.coroutines.NonCancellable) {
                                    flushPendingFast()
                                }
                            }
                            withContext(kotlinx.coroutines.NonCancellable) { doSave() }
                        }
                }

                // 搜索跳转后的关键词高亮：初始显示，用户操作屏幕/输入后淡出。
                var searchHighlightDismissed by remember(initialSearchQuery) {
                    mutableStateOf(false)
                }
                val searchHighlightAlpha = remember(initialSearchQuery) {
                    androidx.compose.animation.core.Animatable(
                        if (initialSearchQuery.isNullOrBlank()) 0f else 1f,
                    )
                }
                LaunchedEffect(searchHighlightDismissed) {
                    if (searchHighlightDismissed) {
                        searchHighlightAlpha.animateTo(
                            0f,
                            androidx.compose.animation.core.tween(600),
                        )
                    }
                }
                LaunchedEffect(textState) {
                    var highlightFirstEmission = true
                    androidx.compose.runtime.snapshotFlow {
                        textState.text.toString()
                    }.collect {
                        if (highlightFirstEmission) {
                            // 初始发射不算"用户操作"（否则高亮一出现就消失）。
                            highlightFirstEmission = false
                        } else if (!initialSearchQuery.isNullOrBlank() &&
                            searchHighlightAlpha.value > 0f
                        ) {
                            searchHighlightDismissed = true
                        }
                    }
                }
                val scrollState = rememberScrollState(initial = current.initialScrollY.coerceAtLeast(0))
                // 后台预热全书章节正文缓存（搜索更快；分批并发、不阻塞编辑）。
                LaunchedEffect(projectId, current.chapterId) {
                    withContext(Dispatchers.IO) {
                        val access = rootRepository.openFileAccess() ?: return@withContext
                        val meta = EditorCache.metadata?.takeIf { EditorCache.isFor(projectId) }
                            ?: return@withContext
                        val folder = EditorCache.folder ?: return@withContext
                        kotlinx.coroutines.coroutineScope {
                            val sem = Semaphore(3)
                            orderedChapters(meta).forEach { ref ->
                                launch {
                                    sem.withPermit {
                                        if (EditorCache.getText(ref.id) == null) {
                                            val cid = runCatching {
                                                ChapterId.fromPersisted(ref.id)
                                            }.getOrNull() ?: return@launch
                                            val text = (ChapterContentRepository(access)
                                                .read(folder, cid)
                                                as? ChapterTextResult.Success)?.text
                                            if (text != null) EditorCache.putText(ref.id, text)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                // 搜索跳转：等布局就绪后滚动到目标光标位置（只执行一次）。
                LaunchedEffect(current.chapterId, initialCursorParam) {
                    if (initialCursorParam <= 0) return@LaunchedEffect
                    var scrolled = false
                    androidx.compose.runtime.snapshotFlow { layoutResult }
                        .collect { layout ->
                            if (!scrolled && layout != null) {
                                scrolled = true
                                val textLen = textState.text.toString().length
                                val cursor = initialCursorParam.coerceIn(0, textLen)
                                val rect = layout.getCursorRect(cursor)
                                val target = (rect.top - 100 * density.density)
                                    .toInt().coerceAtLeast(0)
                                scrollState.scrollTo(target)
                            }
                        }
                }
                // 保存阅读位置（光标 + 滚动）：停止操作 500ms 后写入。
                LaunchedEffect(scrollState, textState, current.chapterId) {
                    androidx.compose.runtime.snapshotFlow {
                        scrollState.value to textState.selection.start
                    }.collectLatest { (scrollY, cursor) ->
                        kotlinx.coroutines.delay(500)
                        runCatching {
                            AppPreferences.setEditorPosition(
                                context,
                                current.chapterId,
                                com.stillpage.core.domain.EditorPosition(
                                    cursor = cursor,
                                    scrollY = scrollY,
                                ),
                            )
                        }
                    }
                }
                // 离开章节/退出时立即保存位置 + 兜底保存正文/标题（避免防抖窗口丢字）。
                DisposableEffect(current.chapterId) {
                    onDispose {
                        val savedScrollY = scrollState.value
                        val savedCursor = textState.selection.start
                        val savedChapter = current.chapterId
                        val savedText = textState.text.toString()
                        val savedTitle = chapterTitle.trim()
                        val savedFolder = current.folder
                        val initialTitle = stripChapterNumber(current.chapterTitle)
                        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                            runCatching {
                                AppPreferences.setEditorPosition(
                                    context,
                                    savedChapter,
                                    com.stillpage.core.domain.EditorPosition(
                                        cursor = savedCursor,
                                        scrollY = savedScrollY,
                                    ),
                                )
                            }
                            val a = runCatching { rootRepository.openFileAccess() }.getOrNull()
                            val cid = runCatching {
                                com.stillpage.core.domain.ChapterId.fromPersisted(savedChapter)
                            }.getOrNull()
                            if (a != null && cid != null) {
                                // 正文兜底保存（仅当磁盘与上次保存基线一致，避免覆盖外部修改）。
                                val repo = ChapterContentRepository(a)
                                val onDiskNow = runCatching {
                                    (repo.read(savedFolder, cid)
                                        as? ChapterTextResult.Success)?.text
                                }.getOrNull()
                                if (savedText != lastSavedText &&
                                    (onDiskNow == null || onDiskNow == lastSavedText)
                                ) {
                                    runCatching { repo.write(savedFolder, cid, savedText) }
                                }
                                // 标题兜底保存。
                                if (savedTitle.isNotEmpty() && savedTitle != initialTitle) {
                                    runCatching {
                                        ChapterManager(a).renameChapter(
                                            savedFolder, savedChapter, savedTitle,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                // 顶栏/加号随滚动收缩：向下滚动隐藏，向上滚动或顶部时显示。
                LaunchedEffect(scrollState) {
                    var lastScroll = scrollState.value
                    androidx.compose.runtime.snapshotFlow { scrollState.value }
                        .collect { now ->
                            topBarVisible = when {
                                now <= (24 * density.density).toInt() -> true
                                now < lastScroll - 8 -> true
                                now > lastScroll + 24 -> false
                                else -> topBarVisible
                            }
                            lastScroll = now
                        }
                }
                var dragStartScroll by remember { mutableStateOf(0) }
                var dragAccum by remember { mutableStateOf(0f) }
                // 匀速滑动：松手立即停止（无惯性、无加减速），拖动时 1:1 跟手。
                val dampedFling = remember {
                    object : androidx.compose.foundation.gestures.FlingBehavior {
                        override suspend fun androidx.compose.foundation.gestures.ScrollScope.performFling(
                            initialVelocity: Float,
                        ): Float = 0f
                    }
                }
                val keyboardHeightPx = (220 * density.density).toInt()
                val imeBottomPx = WindowInsets.ime.getBottom(density)
                val statusBarTopPx = WindowInsets.statusBars.getTop(density)
                val screenHeightPx = context.resources.displayMetrics.heightPixels

                // 记录键盘高度（用于点击时预估，保证滚动与键盘呼出同时进行）。
                var estimatedKeyboardPx by remember {
                    mutableStateOf((440 * density.density).toInt())
                }
                LaunchedEffect(imeBottomPx) {
                    if (imeBottomPx > 0) estimatedKeyboardPx = imeBottomPx
                }

                // 光标键盘避让（简单版）：键盘弹出且布局稳定后，把光标行滚到工具栏上方。
                LaunchedEffect(imeBottomPx) {
                    if (imeBottomPx <= 0) return@LaunchedEffect
                    kotlinx.coroutines.delay(350)
                    val layout = layoutResult ?: return@LaunchedEffect
                    val cursor = textState.selection.start.coerceIn(0, textState.text.toString().length)
                    val cursorRect = layout.getCursorRect(cursor)
                    val bodyOffset = statusBarTopPx + 140 * density.density
                    val cursorAbsoluteBottom = bodyOffset + cursorRect.bottom
                    val toolbarTop = screenHeightPx - imeBottomPx - 40 * density.density
                    val desiredScroll = (cursorAbsoluteBottom - (toolbarTop - 80)).toInt().coerceAtLeast(0)
                    if (desiredScroll > scrollState.value) {
                        scrollState.animateScrollTo(desiredScroll)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        // 可见区域限制在键盘上方：光标/选择柄不会进入键盘区域。
                        .height(
                            with(density) {
                                (screenHeightPx - imeBottomPx).toDp()
                            },
                        )
                        .nestedScroll(
                            remember {
                                object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                                    override fun onPreScroll(
                                        available: androidx.compose.ui.geometry.Offset,
                                        source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
                                    ): androidx.compose.ui.geometry.Offset {
                                        // 消费 60% 滚动量：只让剩余 40% 传给滚动容器（降速）。
                                        return if (available.y != 0f) {
                                            androidx.compose.ui.geometry.Offset(0f, available.y * 0.6f)
                                        } else {
                                            androidx.compose.ui.geometry.Offset.Zero
                                        }
                                    }
                                }
                            },
                        )
                        .verticalScroll(scrollState, flingBehavior = dampedFling)
                        .padding(
                            // 左右边距跟随设置「编辑器 → 边距」。
                            start = editorPrefs.horizontalPaddingDp.dp,
                            end = editorPrefs.horizontalPaddingDp.dp,
                            top = 88.dp,
                            // 底部留白：工具栏高度 + 余量（色块本身提供滚动空间，
                            // 内容不再延伸到键盘下方，避免选择柄透过键盘显示）。
                            bottom = 56.dp,
                        ),
                ) {
                    // 章节标题：就地编辑，与正文同色；空白时用占位色。
                    BasicTextField(
                        value = chapterTitle,
                        onValueChange = { value ->
                            chapterTitle = value
                            // 即时反馈：目录标题立刻更新（保存仍走防抖）。
                            catalogMeta = catalogMeta?.let { meta ->
                                meta.copy(
                                    chapters = meta.chapters.map { ref ->
                                        if (ref.id == current.chapterId) {
                                            ref.copy(title = value)
                                        } else {
                                            ref
                                        }
                                    },
                                )
                            }
                        },
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                            fontSize = 28.sp,
                            lineHeight = 36.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            color = if (chapterTitle.isBlank()) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onBackground
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(
                            MaterialTheme.colorScheme.onBackground,
                        ),
                    )
                    Spacer(modifier = Modifier.size(16.dp))
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.foundation.text.selection.LocalTextSelectionColors
                            provides textSelectionColors,
                    ) {
                    val bodyFontFamily = remember(editorPrefs.customFontFile, editorPrefs.fontFamily) {
                        resolveEditorFontFamily(context, editorPrefs)
                    }
                    val bodyTextColor = MaterialTheme.colorScheme.onBackground
                    val bodyTextStyle = remember(
                        bodyFontFamily,
                        editorPrefs.fontSizeSp,
                        editorPrefs.lineSpacingMultiplier,
                        bodyTextColor,
                    ) {
                        androidx.compose.ui.text.TextStyle(
                            fontFamily = bodyFontFamily,
                            fontSize = editorPrefs.fontSizeSp.sp,
                            lineHeight = (editorPrefs.fontSizeSp * editorPrefs.lineSpacingMultiplier).sp,
                            color = bodyTextColor,
                        )
                    }
                    Box(
                        modifier = Modifier.onGloballyPositioned { coords ->
                            textBoxPosInRoot = coords.positionInRoot()
                        },
                    ) {
                    BasicTextField(
                        state = textState,
                        textStyle = bodyTextStyle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(editorFocusRequester)
                            .pointerInput(initialSearchQuery) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent(
                                            androidx.compose.ui.input.pointer
                                                .PointerEventPass.Initial,
                                        )
                                        if (event.type ==
                                            androidx.compose.ui.input.pointer
                                                .PointerEventType.Press
                                        ) {
                                            if (searchHighlightAlpha.value > 0f) {
                                                searchHighlightDismissed = true
                                            }
                                        }
                                    }
                                }
                            },
                        onTextLayout = { getResult -> layoutResult = getResult() },
                        // 隐藏系统光标（由自绘光标替代）。
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(
                            androidx.compose.ui.graphics.Color.Transparent,
                        ),
                    )
                    // 自绘光标 + 选择手柄：独立绘制层，位于应用内（会被工具栏/目录覆盖）。
                    val accentColor = LocalStillpageAccent.current.cursor
                    val rangeAccent = LocalStillpageAccent.current.rangeHighlight
                    Canvas(modifier = Modifier.matchParentSize()) {
                        // 搜索跳转后的关键词高亮（用户触摸后淡出）。
                        val hlQuery = initialSearchQuery?.trim().orEmpty()
                        if (hlQuery.isNotEmpty() && searchHighlightAlpha.value > 0.01f) {
                            val hlLayout = layoutResult
                            if (hlLayout != null) {
                                val hlText = textState.text.toString()
                                val lowerText = hlText.lowercase()
                                val lowerQuery = hlQuery.lowercase()
                                var idx = lowerText.indexOf(lowerQuery)
                                var guard = 0
                                while (idx >= 0 && guard < 100) {
                                    val end = (idx + hlQuery.length)
                                        .coerceAtMost(hlText.length)
                                    if (end > idx) {
                                        val path = hlLayout.getPathForRange(idx, end)
                                        drawPath(
                                            path = path,
                                            color = rangeAccent.copy(
                                                alpha = 0.30f * searchHighlightAlpha.value,
                                            ),
                                        )
                                    }
                                    idx = lowerText.indexOf(
                                        lowerQuery,
                                        idx + hlQuery.length.coerceAtLeast(1),
                                    )
                                    guard++
                                }
                            }
                        }
                        // 朗读句子灰色色块（实时跟踪当前朗读句）。
                        if (speaking && speechIndex >= 0) {
                            val seg = speechSegments.getOrNull(speechIndex)
                            val layout = layoutResult
                            if (seg != null && layout != null) {
                                val len = layout.layoutInput.text.length
                                val s = seg.start.coerceIn(0, len)
                                val e = seg.end.coerceIn(0, len)
                                if (e > s) {
                                    drawPath(
                                        path = layout.getPathForRange(s, e),
                                        color = androidx.compose.ui.graphics.Color(0xFF9A9A9A)
                                            .copy(alpha = 0.32f),
                                    )
                                }
                            }
                        }
                        if (cursorHeightPx > 0f && !showCatalog) {
                            val alpha = if (cursorAnimating) 1f else cursorBlinkAlpha.value
                            if (alpha > 0f) {
                                val pos = cursorPosAnim.value
                                drawRoundRect(
                                    color = accentColor.copy(alpha = alpha),
                                    topLeft = pos,
                                    size = androidx.compose.ui.geometry.Size(
                                        2.5.dp.toPx(),
                                        cursorHeightPx,
                                    ),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                                        1.dp.toPx(),
                                        1.dp.toPx(),
                                    ),
                                )
                            }
                        }
                    }
                    // 手柄圆点 + 拖动热区：位于文本 Box 内（与正文同坐标系）。
                    if (!showCatalog) {
                        SelectionHandleLayer(
                            textState = textState,
                            layoutProvider = { layoutResult },
                        )
                    }
                    }
                    }
                    // 底部色块：永久预留的键盘空间，点击可呼出输入法（无按压反馈）。
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(with(density) { keyboardHeightPx.toDp() })
                            .pointerInput(Unit) {
                                detectTapGestures {
                                    textState.edit {
                                        val end = length
                                        selection = androidx.compose.ui.text.TextRange(end)
                                    }
                                    editorFocusRequester.requestFocus()
                                }
                            },
                    )
                }
                // 选择高亮覆盖层：系统选区底色透明，这里只画屏幕内可见行；
                // 滚动/拖动时只重绘屏幕大小的层，不牵动文本层与整个编辑器。
                SelectionHighlightOverlay(
                    textState = textState,
                    layoutProvider = { layoutResult },
                    textBoxPosProvider = { textBoxPosInRoot },
                    color = LocalStillpageAccent.current.selection.copy(alpha = 0.25f),
                )

                // 侧边滚动条（纯纯写作风格小块）：滚动时淡入、停止 0.1s 淡出。
                var showScrollBar by remember { mutableStateOf(false) }
                var scrollBarDragging by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    // 轮询显示状态：有滚动/拖动活动就显示；静止 1.5s 后隐藏。
                    var lastActivityAt = 0L
                    var lastValue = scrollState.value
                    while (true) {
                        val now = System.currentTimeMillis()
                        val valueChanged = scrollState.value != lastValue
                        val active = scrollState.isScrollInProgress || scrollBarDragging ||
                            valueChanged
                        if (active) {
                            showScrollBar = true
                            lastActivityAt = now
                        } else if (showScrollBar && now - lastActivityAt > 1500) {
                            showScrollBar = false
                        }
                        lastValue = scrollState.value
                        kotlinx.coroutines.delay(100)
                    }
                }
                // 滚动条水平滑入/滑出（手动动画，保证滑出动画可见）。
                val scrollBarX = remember { androidx.compose.animation.core.Animatable(320f) }
                LaunchedEffect(showScrollBar) {
                    if (showScrollBar) {
                        scrollBarX.animateTo(
                            0f,
                            androidx.compose.animation.core.tween(
                                400,
                                easing = androidx.compose.animation.core.FastOutSlowInEasing,
                            ),
                        )
                    } else {
                        scrollBarX.animateTo(
                            320f,
                            androidx.compose.animation.core.tween(
                                350,
                                easing = androidx.compose.animation.core.FastOutSlowInEasing,
                            ),
                        )
                    }
                }
                EditorScrollBar(
                    scrollState = scrollState,
                    showScrollBar = showScrollBar,
                    onShowScrollBar = { showScrollBar = it },
                    onDraggingChange = { scrollBarDragging = it },
                    scrollBarX = scrollBarX,
                    screenHeightPx = screenHeightPx,
                    modifier = Modifier.align(Alignment.TopEnd),
                )

                // 底部工具栏：全宽、高度减半；仅键盘弹出时显示，随键盘同步出现/消失。
                AnimatedVisibility(
                    visible = mode != EditorMode.Fullscreen && imeBottomPx > 0 &&
                        !showCatalog,
                    modifier = Modifier
                        // 工具栏始终位于悬浮菜单（搜索/替换/稿纸）之上。
                        .zIndex(100f)
                        .align(Alignment.BottomCenter)
                        .offset(y = with(density) { (-imeBottomPx).toDp() }),
                    enter = fadeIn(tween(120)),
                    exit = fadeOut(tween(120)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(LocalStillpageAccent.current.toolbarBackground)
                            .zIndex(10f)
                            .pointerInput(Unit) {
                                // 工具栏拦截点击，避免穿透到下方输入区。
                                detectTapGestures { }
                            }
                            .height(40.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 5 个等宽块：整块可点击，视觉与触控一致。
                        listOf(
                            "↩" to {
                                val previous = undoStack.removeLastOrNull()
                                if (previous != null) {
                                    val (prevText, _) = previous
                                    val current = textState.text.toString()
                                    // 计算撤销影响的位置（第一个不同处）。
                                    val limit = minOf(prevText.length, current.length)
                                    var diff = 0
                                    while (diff < limit && prevText[diff] == current[diff]) {
                                        diff++
                                    }
                                    val cursorAfterUndo = (diff + 1)
                                        .coerceIn(0, prevText.length)
                                    textState.edit {
                                        replace(0, length, prevText)
                                        selection = androidx.compose.ui.text.TextRange(
                                            cursorAfterUndo,
                                        )
                                    }
                                    lastUndoText = prevText
                                }
                            },
                            "“”" to { insertAtSelection("“”") },
                            "「」" to { insertAtSelection("「」") },
                            "复制" to { copySelection() },
                            "粘贴" to { pasteFromClipboard() },
                        ).forEach { (label, action) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable(
                                        interactionSource = remember {
                                            androidx.compose.foundation.interaction
                                                .MutableInteractionSource()
                                        },
                                        indication = null,
                                    ) { action() },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 13.sp,
                                    lineHeight = 15.sp,
                                    color = LocalStillpageAccent.current.toolbarText,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                // 顶栏：悬浮覆盖，检测到滚动时自动收缩隐藏。
                AnimatedVisibility(
                    visible = topBarVisible && mode != EditorMode.Fullscreen,
                    modifier = Modifier
                        .zIndex(1f)
                        .align(Alignment.TopCenter),
                    enter = fadeIn(tween(200)) + slideInVertically(tween(200)) { -it },
                    exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it },
                ) {
                    StillpageTopBar(
                        title = current.projectTitle,
                        onLeftMenu = { showToolMenu = true },
                        onChapterMenu = {
                            showCatalog = true
                        },
                    )
                }

                // 右上角字数（全屏呼出时显示）。
                // 字数：紧贴字体的半透明小标签，配色与加号按钮一致。
                Text(
                    text = "$cursorWords/$currentWords",
                    modifier = Modifier
                        .zIndex(1f)
                        .align(Alignment.TopEnd)
                        .padding(top = 64.dp, end = 24.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
                        .padding(horizontal = 2.dp, vertical = 0.dp),
                    fontSize = 8.sp,
                    lineHeight = 8.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )

                // 加号与菜单：全屏呼出时显示。
                AnimatedVisibility(
                    visible = mode != EditorMode.Fullscreen && topBarVisible,
                    modifier = Modifier
                        .zIndex(1f)
                        .align(Alignment.BottomEnd)
                        .padding(end = 32.dp, bottom = 36.dp),
                    enter = fadeIn(tween(200)) + slideInVertically(tween(200)) { it },
                    exit = fadeOut(tween(150)) + slideOutVertically(tween(150)) { it },
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .softShadow(cornerRadius = 8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { menuExpanded = !menuExpanded },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (menuExpanded) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "关闭",
                                tint = LocalStillpageAccent.current.plusIcon,
                                modifier = Modifier.size(26.dp),
                            )
                        } else {
                            Box(modifier = Modifier.rotate(plusRotation)) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "功能菜单",
                                    tint = LocalStillpageAccent.current.plusIcon,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                    }
                }

                if (menuExpanded) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember {
                                    androidx.compose.foundation.interaction.MutableInteractionSource()
                                },
                                indication = null,
                            ) { menuExpanded = false },
                    )
                }

                // 导出选项对话框
                if (showExportDialog) {
                    androidx.compose.material3.AlertDialog(
                        containerColor = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        onDismissRequest = { showExportDialog = false },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                showExportDialog = false
                                val ready = state as? EditorV2State.Ready
                                if (ready != null) {
                                    scope.launch {
                                        // 导出前先保存当前章节，确保导出的全书内容是最新的。
                                        withContext(kotlinx.coroutines.NonCancellable) {
                                            runCatching { doSave() }
                                        }
                                        exportLauncher.launch(
                                            "${stripChapterNumber(ready.projectTitle)}.txt",
                                        )
                                    }
                                }
                            }) { Text("导出") }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(
                                onClick = { showExportDialog = false },
                            ) { Text("取消") }
                        },
                        title = { Text("导出 TXT") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("章节名样式", fontSize = 13.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "保留「第X章」",
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                if (exportKeepNumber) {
                                                    MaterialTheme.colorScheme.onBackground
                                                        .copy(alpha = 0.15f)
                                                } else {
                                                    MaterialTheme.colorScheme.surface
                                                },
                                            )
                                            .clickable { exportKeepNumber = true }
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        fontSize = 12.sp,
                                    )
                                    Text(
                                        text = "仅标题",
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                if (!exportKeepNumber) {
                                                    MaterialTheme.colorScheme.onBackground
                                                        .copy(alpha = 0.15f)
                                                } else {
                                                    MaterialTheme.colorScheme.surface
                                                },
                                            )
                                            .clickable { exportKeepNumber = false }
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        },
                    )
                }

                // 工具菜单（概念图网格）：3 列 × 2 行方格；未滚动时铺满面板宽度；可横向滑动扩展。
                AnimatedVisibility(
                    visible = showToolMenu,
                    enter = fadeIn(tween(160)),
                    exit = fadeOut(tween(120)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember {
                                    androidx.compose.foundation.interaction.MutableInteractionSource()
                                },
                                indication = null,
                            ) { showToolMenu = false },
                    )
                    androidx.compose.foundation.layout.BoxWithConstraints(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            // 与顶栏同宽（顶栏左右各 20dp 内边距）。
                            .padding(start = 20.dp, end = 20.dp, top = 80.dp)
                            .fillMaxWidth(),
                    ) {
                        // 每屏 3 列；格子宽度自适应铺满（未来加列可横向滑动）。
                        val cellWidth = (maxWidth - 32.dp) / 3
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .softShadow(cornerRadius = 16.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .horizontalScroll(rememberScrollState())
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                listOf("搜索", "稿纸"),
                                listOf("替换", "分隔"),
                                listOf("整理", "朗读"),
                            ).forEach { gridColumn ->
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    gridColumn.forEach { label ->
                                        Box(
                                            modifier = Modifier
                                                .size(width = cellWidth, height = 88.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(LocalStillpageAccent.current.menuCell)
                                                .clickable(
                                                    interactionSource = remember {
                                                        androidx.compose.foundation.interaction
                                                            .MutableInteractionSource()
                                                    },
                                                    indication = null,
                                                ) {
                                                    if (label == "搜索") {
                                                        showToolMenu = false
                                                        showSearch = true
                                                    } else if (label == "替换") {
                                                        showToolMenu = false
                                                        showReplace = true
                                                    } else if (label == "稿纸") {
                                                        showToolMenu = false
                                                        showScratchpad = true
                                                    } else if (label == "分隔") {
                                                        showToolMenu = false
                                                        showDividerPanel = true
                                                    } else if (label == "整理") {
                                                        showToolMenu = false
                                                        showFormatPanel = true
                                                    } else if (label == "朗读") {
                                                        showToolMenu = false
                                                        showReadPanel = true
                                                    }
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (label != null) {
                                                Text(
                                                    text = label,
                                                    fontSize = 20.sp,
                                                    color = LocalStillpageAccent.current.menuText,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 长按「创建新章」：选择卷后再创建。
                if (showCreateChapterDialog) {
                    androidx.compose.material3.AlertDialog(
                        containerColor = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        onDismissRequest = { showCreateChapterDialog = false },
                        confirmButton = {},
                        dismissButton = {
                            androidx.compose.material3.TextButton(
                                onClick = { showCreateChapterDialog = false },
                            ) { Text("取消") }
                        },
                        title = { Text("选择要创建章节的卷") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                // 取消未分卷：只显示现有卷。
                                val volumeOptions = catalogVolumes.sortedBy { it.order }
                                    .map { it.id to it.title }
                                volumeOptions.forEach { (volumeId, label) ->
                                    Text(
                                        text = label,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                MaterialTheme.colorScheme.surface
                                                    .copy(alpha = 0.6f),
                                            )
                                            .clickable {
                                                showCreateChapterDialog = false
                                                scope.launch {
                                                    val access = rootRepository
                                                        .openFileAccess() ?: return@launch
                                                    val result = withContext(Dispatchers.IO) {
                                                        ChapterManager(access).createChapter(
                                                            current.folder,
                                                            volumeId,
                                                            "新章节",
                                                        )
                                                    }
                                                    if (result.isSuccess) {
                                                        AppPreferences.setLastCreatedVolume(
                                                            context,
                                                            projectId,
                                                            volumeId,
                                                        )
                                                        val newId = result.getOrNull()?.id
                                                        val refreshed = withContext(Dispatchers.IO) {
                                                            ChapterManager(access)
                                                                .readMetadata(current.folder)
                                                        }
                                                        if (refreshed != null) {
                                                            EditorCache.remember(
                                                                projectId,
                                                                current.folder,
                                                                refreshed,
                                                            )
                                                            catalogMeta = refreshed
                                                            EditorCache.rememberCatalog(
                                                                projectId,
                                                                catalogItems.map { i ->
                                                                    CatalogCacheItem(
                                                                        i.chapterId, i.title,
                                                                        i.excerpt, i.words,
                                                                        i.volumeId, i.numberLabel,
                                                                        i.editedAtMillis,
                                                                    )
                                                                },
                                                            )
                                                        }
                                                        if (newId != null) navigateAfterSave { onOpenChapter(newId) }
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                                        fontSize = 16.sp,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                }
                            }
                        },
                    )
                }

                AnimatedVisibility(
                    visible = showCatalog,
                    modifier = Modifier.zIndex(30f),
                    enter = fadeIn(tween(180)) + slideInHorizontally(tween(220)) { it },
                    exit = fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { it },
                ) {
                    CatalogOverlay(
                        items = catalogItems,
                        volumes = catalogVolumes,
                        collapsed = catalogCollapsed,
                        showMeta = showChapterMeta,
                        showEditedTime = showEditedTime,
                        onRenameVolume = { volumeId, newTitle ->
                            scope.launch {
                                val access = rootRepository.openFileAccess() ?: return@launch
                                withContext(Dispatchers.IO) {
                                    ChapterManager(access).renameVolume(current.folder, volumeId, newTitle)
                                }
                                withContext(Dispatchers.IO) {
                                    ChapterManager(access).readMetadata(current.folder)
                                }?.let { catalogMeta = it }
                            }
                        },
                        onMoveVolumeUp = { volumeId ->
                            scope.launch {
                                val access = rootRepository.openFileAccess() ?: return@launch
                                withContext(Dispatchers.IO) {
                                    ChapterManager(access).moveVolumeUp(current.folder, volumeId)
                                }
                                withContext(Dispatchers.IO) {
                                    ChapterManager(access).readMetadata(current.folder)
                                }?.let { catalogMeta = it }
                            }
                        },
                        onMoveVolumeDown = { volumeId ->
                            scope.launch {
                                val access = rootRepository.openFileAccess() ?: return@launch
                                withContext(Dispatchers.IO) {
                                    ChapterManager(access).moveVolumeDown(current.folder, volumeId)
                                }
                                withContext(Dispatchers.IO) {
                                    ChapterManager(access).readMetadata(current.folder)
                                }?.let { catalogMeta = it }
                            }
                        },
                        onDeleteVolume = { volumeId ->
                            scope.launch {
                                val access = rootRepository.openFileAccess() ?: return@launch
                                withContext(Dispatchers.IO) {
                                    ChapterManager(access).deleteVolume(current.folder, volumeId)
                                }
                                val metadata = withContext(Dispatchers.IO) {
                                    ChapterManager(access).readMetadata(current.folder)
                                }
                                if (metadata != null) {
                                    // 章节已移出该卷：更新元数据即可，派生目录自动刷新。
                                    catalogMeta = metadata
                                }
                            }
                        },
                        onDragChapter = { chapterId, steps ->
                            // 1) 立即本地重排（用最新状态现算，避免快速连续拖拽用到过期目录）。
                            val latestCatalog = buildCatalogFromSources(
                                meta = catalogMeta,
                                words = catalogWords,
                                excerpts = catalogExcerpts,
                                edited = catalogEdited,
                                numberingMode = numberingMode,
                                currentChapterId = chapterIdParam.orEmpty(),
                            )
                            val moved = latestCatalog.firstOrNull { it.chapterId == chapterId }
                            if (moved != null) {
                                val group = latestCatalog.filter { it.volumeId == moved.volumeId }
                                val idx = group.indexOfFirst { it.chapterId == chapterId }
                                if (idx >= 0) {
                                    val target = (idx + steps).coerceIn(0, group.size - 1)
                                    val reordered = group.toMutableList().apply {
                                        removeAt(idx)
                                        add(target, moved)
                                    }
                                    val baseMeta = catalogMeta
                                    if (baseMeta != null) {
                                        val newOrder = reordered.mapIndexed { index, item ->
                                            item.chapterId to index
                                        }.toMap()
                                        catalogMeta = baseMeta.copy(
                                            chapters = baseMeta.chapters.map { ref ->
                                                if (ref.volumeId == moved.volumeId) {
                                                    ref.copy(order = newOrder[ref.id] ?: ref.order)
                                                } else {
                                                    ref
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                            // 2) 写盘：串行 + 一次 moveChapter 到位（不再循环 steps 次读写）。
                            val mySeq = ++reorderSeq
                            scope.launch {
                                reorderMutex.withLock {
                                    val access = rootRepository.openFileAccess()
                                        ?: return@withLock
                                    val newMeta = withContext(Dispatchers.IO) {
                                        val manager = ChapterManager(access)
                                        val meta = manager.readMetadata(current.folder)
                                            ?: return@withContext null
                                        val chapter = meta.chapters.firstOrNull {
                                            it.id == chapterId
                                        } ?: return@withContext null
                                        val siblings = meta.chapters
                                            .filter { it.volumeId == chapter.volumeId }
                                            .sortedBy { it.order }
                                        val idx = siblings.indexOfFirst { it.id == chapterId }
                                        if (idx < 0) return@withContext null
                                        val target = (idx + steps)
                                            .coerceIn(0, siblings.size - 1)
                                        val result = manager.moveChapter(
                                            current.folder,
                                            chapterId,
                                            chapter.volumeId,
                                            target,
                                        )
                                        if (result.isSuccess) {
                                            manager.readMetadata(current.folder)
                                        } else {
                                            null
                                        }
                                    }
                                    if (newMeta != null) {
                                        EditorCache.remember(projectId, current.folder, newMeta)
                                        // 仅当期间没有新的拖拽时用磁盘结果更新状态（避免回退）。
                                        if (reorderSeq == mySeq) {
                                            catalogMeta = newMeta
                                        }
                                        // 目录缓存按最新状态重建（顺序与磁盘一致）。
                                        val latestItems = buildCatalogFromSources(
                                            meta = catalogMeta,
                                            words = catalogWords,
                                            excerpts = catalogExcerpts,
                                            edited = catalogEdited,
                                            numberingMode = numberingMode,
                                            currentChapterId = chapterIdParam.orEmpty(),
                                        )
                                        val cacheItems = latestItems.map { i ->
                                            CatalogCacheItem(
                                                i.chapterId, i.title, i.excerpt, i.words,
                                                i.volumeId, i.numberLabel, i.editedAtMillis,
                                            )
                                        }
                                        EditorCache.rememberCatalog(projectId, cacheItems)
                                        runCatching {
                                            AppPreferences.setCatalogCache(
                                                context,
                                                projectId,
                                                kotlinx.serialization.json.Json
                                                    .encodeToString(cacheItems),
                                            )
                                        }
                                    } else if (reorderSeq == mySeq) {
                                        // 写盘失败：从磁盘恢复本地状态（保持一致）。
                                        val fallbackMeta = withContext(Dispatchers.IO) {
                                            ChapterManager(access).readMetadata(current.folder)
                                        }
                                        if (fallbackMeta != null) {
                                            catalogMeta = fallbackMeta
                                        }
                                        android.util.Log.w(
                                            "StillpagePerf",
                                            "moveChapter 失败，已回读元数据",
                                        )
                                    }
                                }
                            }
                        },
                        onDeleteChapter = { chapterId ->
                            // 先本地立即移除（章节马上消失，其他章节字数保持不变）。
                            val beforeMeta = catalogMeta
                            val beforeWords = catalogWords
                            val beforeExcerpts = catalogExcerpts
                            val beforeEdited = catalogEdited
                            val wasCurrent = chapterId == current.chapterId
                            if (wasCurrent) suppressSaveChapterId = chapterId
                            if (beforeMeta != null) {
                                catalogMeta = beforeMeta.copy(
                                    chapters = beforeMeta.chapters.filterNot { it.id == chapterId },
                                )
                            }
                            catalogWords = catalogWords - chapterId
                            catalogExcerpts = catalogExcerpts - chapterId
                            catalogEdited = catalogEdited - chapterId
                            scope.launch {
                                val access = rootRepository.openFileAccess()
                                if (access == null) {
                                    catalogMeta = beforeMeta
                                    catalogWords = beforeWords
                                    catalogExcerpts = beforeExcerpts
                                    catalogEdited = beforeEdited
                                    return@launch
                                }
                                // 保护：只备份被删章节正文（单文件，不再复制整本书）。
                                withContext(Dispatchers.IO) {
                                    runCatching {
                                        val cid = com.stillpage.core.domain.ChapterId
                                            .fromPersisted(chapterId)
                                        if (cid != null) {
                                            val body = (ChapterContentRepository(access)
                                                .read(current.folder, cid)
                                                as? ChapterTextResult.Success)?.text
                                            if (body != null) {
                                                val ts = java.time.format.DateTimeFormatter
                                                    .ofPattern("yyyy-MM-dd'T'HH-mm-ss-SSS")
                                                    .withZone(java.time.ZoneOffset.UTC)
                                                    .format(java.time.Instant.now())
                                                access.writeText(
                                                    "${current.folder}/backups/deleted/" +
                                                        "$chapterId-$ts.txt",
                                                    body,
                                                )
                                            }
                                        }
                                    }
                                }
                                val result = withContext(Dispatchers.IO) {
                                    ChapterManager(access).deleteChapter(current.folder, chapterId)
                                }
                                if (result.isSuccess) {
                                    val remaining = withContext(Dispatchers.IO) {
                                        ChapterManager(access).readMetadata(current.folder)
                                    }
                                    if (remaining != null) {
                                        catalogMeta = remaining
                                        EditorCache.remember(projectId, current.folder, remaining)
                                        // 同步目录缓存（内存 + 磁盘），切章重建后字数不归零。
                                        val newItems = catalogItems
                                            .filterNot { it.chapterId == chapterId }
                                        val cacheItems = newItems.map { i ->
                                            CatalogCacheItem(
                                                i.chapterId, i.title, i.excerpt, i.words,
                                                i.volumeId, i.numberLabel, i.editedAtMillis,
                                            )
                                        }
                                        EditorCache.rememberCatalog(projectId, cacheItems)
                                        runCatching {
                                            AppPreferences.setCatalogCache(
                                                context,
                                                projectId,
                                                kotlinx.serialization.json.Json
                                                    .encodeToString(cacheItems),
                                            )
                                        }
                                    }
                                    // 更新 lastChapter：删除的若是上次章节，改记为剩余第一章。
                                    runCatching {
                                        val last = AppPreferences.getLastChapterId(
                                            context, projectId,
                                        )
                                        if (last == chapterId) {
                                            val next = remaining?.chapters
                                                ?.sortedBy { it.order }
                                                ?.firstOrNull()
                                            if (next != null) {
                                                AppPreferences.setLastChapterId(
                                                    context, projectId, next.id,
                                                )
                                            }
                                        }
                                    }
                                    if (wasCurrent) {
                                        val first = remaining?.chapters?.firstOrNull()
                                        if (first != null) {
                                            navigateAfterSave { onOpenChapter(first.id) }
                                        } else {
                                            onBack()
                                        }
                                    }
                                } else {
                                    // 回滚本地状态。
                                    catalogMeta = beforeMeta
                                    catalogWords = beforeWords
                                    catalogExcerpts = beforeExcerpts
                                    catalogEdited = beforeEdited
                                    android.widget.Toast.makeText(
                                        context,
                                        "删除章节失败：${result.exceptionOrNull()?.message}",
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        },
                        onDragVolume = { volumeId, steps ->
                            scope.launch {
                                val access = rootRepository.openFileAccess() ?: return@launch
                                withContext(Dispatchers.IO) {
                                    repeat(kotlin.math.abs(steps)) {
                                        if (steps > 0) {
                                            ChapterManager(access)
                                                .moveVolumeDown(current.folder, volumeId)
                                        } else {
                                            ChapterManager(access)
                                                .moveVolumeUp(current.folder, volumeId)
                                        }
                                    }
                                }
                                withContext(Dispatchers.IO) {
                                    ChapterManager(access).readMetadata(current.folder)
                                }?.let { catalogMeta = it }
                            }
                        },
                        onCreateVolume = {
                            scope.launch {
                                val access = rootRepository.openFileAccess() ?: return@launch
                                val result = withContext(Dispatchers.IO) {
                                    ChapterManager(access).createVolume(current.folder, "新卷")
                                }
                                if (result.isSuccess) {
                                    // 刷新目录
                                    val metadata = withContext(Dispatchers.IO) {
                                        ChapterManager(access).readMetadata(current.folder)
                                    }
                                    if (metadata != null) {
                                        catalogMeta = metadata
                                        catalogItemsUnused@ withContext(Dispatchers.IO) {
                                            orderedChapters(metadata).map { ref ->
                                                val cid = runCatching {
                                                    ChapterId.fromPersisted(ref.id)
                                                }.getOrNull()
                                                val text = if (cid != null) {
                                                    (ChapterContentRepository(access)
                                                        .read(current.folder, cid)
                                                        as? ChapterTextResult.Success)?.text.orEmpty()
                                                } else ""
                                                CatalogItem(
                                                    chapterId = ref.id,
                                                    title = stripChapterNumber(ref.title),
                                                    excerpt = text.replace("\n", " ").trim().take(60),
                                                    words = WordCount.count(text),
                                                    current = ref.id == current.chapterId,
                                                    volumeId = ref.volumeId,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        onSelect = { chapterId ->
                            showCatalog = false
                            navigateAfterSave { onOpenChapter(chapterId) }
                        },
                        onClose = { showCatalog = false },
                    )
                }

                // 设置覆盖层：从编辑器进入设置（覆盖在编辑器之上）；
                // 在「编辑器」分类拖动滑块时设置页淡出，露出编辑器实时预览排版变化。
                if (showSettingsOverlay) {
                    Box(modifier = Modifier.fillMaxSize().zIndex(60f)) {
                        SettingsScreen(
                            onBack = { showSettingsOverlay = false },
                            overlayMode = true,
                            onPreferencesChanged = { newPrefs -> editorPrefs = newPrefs },
                        )
                    }
                }

                // 场景分隔线：预设或自定义（自定义加入列表），插入到光标处（前后各留空行）。
                fun insertSectionDivider(rawText: String) {
                    val content = rawText.trim()
                    val insert = if (content.isEmpty()) "\n\n" else "\n\n$content\n\n"
                    textState.edit {
                        val start = selection.start.coerceIn(0, length)
                        val end = selection.end.coerceIn(0, length)
                        replace(start, end, insert)
                        selection = androidx.compose.ui.text.TextRange(
                            (start + insert.length).coerceIn(0, length),
                        )
                    }
                    showDividerPanel = false
                    editorFocusRequester.requestFocus()
                }
                fun addCustomDivider() {
                    val content = customDividerInput.trim()
                    if (content.isEmpty()) return
                    if (content !in customDividers) {
                        val updated = customDividers + content
                        customDividers = updated
                        scope.launch {
                            runCatching { AppPreferences.setCustomDividers(context, updated) }
                        }
                    }
                    customDividerInput = ""
                }
                fun removeCustomDivider(value: String) {
                    val updated = customDividers - value
                    customDividers = updated
                    scope.launch {
                        runCatching { AppPreferences.setCustomDividers(context, updated) }
                    }
                }
                AnimatedVisibility(
                    visible = showDividerPanel,
                    modifier = Modifier.fillMaxSize().zIndex(45f),
                    enter = fadeIn(tween(160)),
                    exit = fadeOut(tween(120)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember {
                                    androidx.compose.foundation.interaction.MutableInteractionSource()
                                },
                                indication = null,
                            ) { showDividerPanel = false },
                    ) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 20.dp, end = 20.dp, top = 80.dp)
                                .fillMaxWidth()
                                .softShadow(cornerRadius = 14.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable(
                                    interactionSource = remember {
                                        androidx.compose.foundation.interaction
                                            .MutableInteractionSource()
                                    },
                                    indication = null,
                                ) { }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(0.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 340.dp)
                                    .verticalScroll(rememberScrollState()),
                            ) {
                                val presets = listOf(
                                    "＊ ＊ ＊ ＊ ＊",
                                    "— — — — —",
                                    "※ ※ ※ ※ ※",
                                    "◇ ◇ ◇ ◇ ◇",
                                    "…… …… ……",
                                    "────────────",
                                    "",
                                )
                                (presets + customDividers).forEach { preset ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = if (preset.isEmpty()) "（空行）" else preset,
                                            fontFamily = com.stillpage.app.presentation.theme
                                                .StillpageSerif,
                                            fontSize = 15.sp,
                                            lineHeight = 20.sp,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable(
                                                    interactionSource = remember {
                                                        androidx.compose.foundation.interaction
                                                            .MutableInteractionSource()
                                                    },
                                                    indication = null,
                                                ) { insertSectionDivider(preset) }
                                                .padding(vertical = 3.dp),
                                        )
                                        if (preset in customDividers) {
                                            Text(
                                                text = "×",
                                                fontFamily = com.stillpage.app.presentation.theme
                                                    .StillpageSerif,
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme
                                                    .onSurfaceVariant,
                                                modifier = Modifier
                                                    .clickable(
                                                        interactionSource = remember {
                                                            androidx.compose.foundation
                                                                .interaction
                                                                .MutableInteractionSource()
                                                        },
                                                        indication = null,
                                                    ) { removeCustomDivider(preset) }
                                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                androidx.compose.material3.OutlinedTextField(
                                    value = customDividerInput,
                                    onValueChange = { customDividerInput = it },
                                    singleLine = true,
                                    placeholder = { Text("自定义分隔线") },
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "添加",
                                    fontFamily =
                                        com.stillpage.app.presentation.theme.StillpageSerif,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clickable(
                                            interactionSource = remember {
                                                androidx.compose.foundation.interaction
                                                    .MutableInteractionSource()
                                            },
                                            indication = null,
                                        ) { addCustomDivider() }
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }

                // 整理：文本排版整理（段首缩进/空行/取消段首空格等），确认后应用到当前章节。
                fun applyFormat(label: String, transform: (String) -> String) {
                    val before = textState.text.toString()
                    val after = transform(before)
                    if (after == before) {
                        android.widget.Toast.makeText(
                            context, "无需整理", android.widget.Toast.LENGTH_SHORT,
                        ).show()
                        return
                    }
                    formatPending = label to after
                }
                AnimatedVisibility(
                    visible = showFormatPanel,
                    modifier = Modifier.fillMaxSize().zIndex(45f),
                    enter = fadeIn(tween(160)),
                    exit = fadeOut(tween(120)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember {
                                    androidx.compose.foundation.interaction.MutableInteractionSource()
                                },
                                indication = null,
                            ) { showFormatPanel = false },
                    ) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 20.dp, end = 20.dp, top = 80.dp)
                                .fillMaxWidth()
                                .softShadow(cornerRadius = 14.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable(
                                    interactionSource = remember {
                                        androidx.compose.foundation.interaction
                                            .MutableInteractionSource()
                                    },
                                    indication = null,
                                ) { }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(0.dp),
                        ) {
                            val ops = listOf<Pair<String, (String) -> String>>(
                                "自动排版" to { text: String ->
                                    com.stillpage.core.domain.TextFormatter.autoFormat(text)
                                },
                                "段首缩进" to { text: String ->
                                    com.stillpage.core.domain.TextFormatter
                                        .indentParagraphs(text)
                                },
                                "取消段首空格" to { text: String ->
                                    com.stillpage.core.domain.TextFormatter
                                        .removeParagraphIndent(text)
                                },
                                "段间空行" to { text: String ->
                                    com.stillpage.core.domain.TextFormatter
                                        .blankLineBetweenParagraphs(text)
                                },
                                "取消段间空行" to { text: String ->
                                    com.stillpage.core.domain.TextFormatter
                                        .removeBlankLines(text)
                                },
                                "清理行尾空白" to { text: String ->
                                    com.stillpage.core.domain.TextFormatter.trimLineEnds(text)
                                },
                            )
                            ops.forEach { (label, transform) ->
                                Text(
                                    text = label,
                                    fontFamily =
                                        com.stillpage.app.presentation.theme.StillpageSerif,
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(
                                            interactionSource = remember {
                                                androidx.compose.foundation.interaction
                                                    .MutableInteractionSource()
                                            },
                                            indication = null,
                                        ) { applyFormat(label, transform) }
                                        .padding(vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
                val pendingFormat = formatPending
                if (pendingFormat != null) {
                    androidx.compose.material3.AlertDialog(
                        containerColor = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        onDismissRequest = { formatPending = null },
                        confirmButton = {
                            TextButton(onClick = {
                                val (_, newText) = pendingFormat
                                formatPending = null
                                val cursor = textState.selection.start
                                textState.edit {
                                    replace(0, length, newText)
                                    selection = androidx.compose.ui.text.TextRange(
                                        cursor.coerceIn(0, newText.length),
                                    )
                                }
                                showFormatPanel = false
                                editorFocusRequester.requestFocus()
                                android.widget.Toast.makeText(
                                    context, "已整理", android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            }) { Text("整理") }
                        },
                        dismissButton = {
                            TextButton(onClick = { formatPending = null }) { Text("取消") }
                        },
                        title = { Text("确认整理") },
                        text = { Text(pendingFormat.first) },
                    )
                }

                // 朗读：逐句朗读当前章节，灰色色块跟踪当前句并随朗读滚动。
                fun startSpeaking() {
                    val tts = ttsHolder[0]
                    if (tts == null || !ttsReady) {
                        android.widget.Toast.makeText(
                            context, "朗读不可用", android.widget.Toast.LENGTH_SHORT,
                        ).show()
                        return
                    }
                    val text = textState.text.toString()
                    val segments = com.stillpage.core.domain.SpeechSegmenter.split(text)
                    if (segments.isEmpty()) {
                        android.widget.Toast.makeText(
                            context, "没有可朗读的内容", android.widget.Toast.LENGTH_SHORT,
                        ).show()
                        return
                    }
                    runCatching { tts.stop() }
                    speechSegments = segments
                    speechIndex = -1
                    paused = false
                    speaking = true
                    segments.forEachIndexed { index, segment ->
                        val params = android.os.Bundle()
                        val mode = if (index == 0) {
                            android.speech.tts.TextToSpeech.QUEUE_FLUSH
                        } else {
                            android.speech.tts.TextToSpeech.QUEUE_ADD
                        }
                        tts.speak(segment.text, mode, params, "seg-$index")
                    }
                }
                // 暂停：停止当前朗读但保留位置（当前句索引与句子列表）。
                fun pauseSpeaking() {
                    if (!speaking) return
                    paused = true
                    runCatching { ttsHolder[0]?.stop() }
                }
                // 继续：从暂停时的当前句继续往下读（不从头开始）。
                fun resumeSpeaking() {
                    val tts = ttsHolder[0]
                    if (tts == null || !ttsReady) {
                        android.widget.Toast.makeText(
                            context, "朗读不可用", android.widget.Toast.LENGTH_SHORT,
                        ).show()
                        return
                    }
                    if (!speaking) {
                        startSpeaking()
                        return
                    }
                    if (speechSegments.isEmpty()) return
                    val from = speechIndex.coerceIn(0, speechSegments.lastIndex)
                    paused = false
                    runCatching { tts.stop() }
                    for (index in from..speechSegments.lastIndex) {
                        val params = android.os.Bundle()
                        val mode = if (index == from) {
                            android.speech.tts.TextToSpeech.QUEUE_FLUSH
                        } else {
                            android.speech.tts.TextToSpeech.QUEUE_ADD
                        }
                        tts.speak(speechSegments[index].text, mode, params, "seg-$index")
                    }
                }
                fun stopSpeaking() {
                    speaking = false
                    paused = false
                    speechIndex = -1
                    speechSegments = emptyList()
                    runCatching { ttsHolder[0]?.stop() }
                }
                // 朗读跟随：当前句子滚动到可视区域上部。
                LaunchedEffect(speechIndex) {
                    val index = speechIndex
                    if (index < 0) return@LaunchedEffect
                    val segment = speechSegments.getOrNull(index) ?: return@LaunchedEffect
                    val layout = layoutResult ?: return@LaunchedEffect
                    val textLen = layout.layoutInput.text.length
                    val rect = layout.getCursorRect(segment.start.coerceIn(0, textLen))
                    val target = (rect.top - 100 * density.density).toInt().coerceAtLeast(0)
                    if (kotlin.math.abs(target - scrollState.value) > 40) {
                        scrollState.animateScrollTo(
                            target.coerceAtMost(scrollState.maxValue.coerceAtLeast(0)),
                        )
                    }
                }
                AnimatedVisibility(
                    visible = showReadPanel,
                    modifier = Modifier.fillMaxSize().zIndex(45f),
                    enter = fadeIn(tween(160)),
                    exit = fadeOut(tween(120)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember {
                                    androidx.compose.foundation.interaction.MutableInteractionSource()
                                },
                                indication = null,
                            ) { showReadPanel = false },
                    ) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 20.dp, end = 20.dp, top = 80.dp)
                                .fillMaxWidth()
                                .softShadow(cornerRadius = 14.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable(
                                    interactionSource = remember {
                                        androidx.compose.foundation.interaction
                                            .MutableInteractionSource()
                                    },
                                    indication = null,
                                ) { }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            // 与设置页开关一致：固定模式灰白滑块（switchThumb），动态模式跟随主题色。
                            val switchColors = androidx.compose.material3.SwitchDefaults.colors(
                                checkedThumbColor = LocalStillpageAccent.current.switchThumb,
                                checkedTrackColor = MaterialTheme.colorScheme.surface,
                                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                uncheckedTrackColor = MaterialTheme.colorScheme.surface,
                                uncheckedBorderColor = MaterialTheme.colorScheme.outline,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "朗读",
                                    fontFamily =
                                        com.stillpage.app.presentation.theme.StillpageSerif,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                androidx.compose.material3.Switch(
                                    checked = speaking,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            if (paused) resumeSpeaking() else startSpeaking()
                                        } else {
                                            stopSpeaking()
                                        }
                                    },
                                    colors = switchColors,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "暂停",
                                    fontFamily =
                                        com.stillpage.app.presentation.theme.StillpageSerif,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                androidx.compose.material3.Switch(
                                    checked = paused,
                                    enabled = speaking,
                                    onCheckedChange = { checked ->
                                        if (checked) pauseSpeaking() else resumeSpeaking()
                                    },
                                    colors = switchColors,
                                )
                            }
                        }
                    }
                }

                // 稿纸：与搜索/替换相同的悬浮面板（自动保存，按项目持久化）。                // 稿纸：与搜索/替换相同的悬浮面板（自动保存，按项目持久化）。                // 稿纸：与搜索/替换相同的悬浮面板（自动保存，按项目持久化）。                // 稿纸：与搜索/替换相同的悬浮面板（自动保存，按项目持久化）。
                AnimatedVisibility(
                    visible = showScratchpad,
                    modifier = Modifier.fillMaxSize().zIndex(50f),
                    enter = fadeIn(tween(160)),
                    exit = fadeOut(tween(120)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember {
                                    androidx.compose.foundation.interaction.MutableInteractionSource()
                                },
                                indication = null,
                            ) { showScratchpad = false },
                    ) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 20.dp, end = 20.dp, top = 80.dp)
                                .fillMaxWidth()
                                .softShadow(cornerRadius = 14.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(8.dp),
                        ) {
                            androidx.compose.foundation.text.BasicTextField(
                                value = scratchpadText,
                                onValueChange = { scratchpadText = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(
                                        min = minOf(
                                            200.dp,
                                            with(density) {
                                                ((screenHeightPx - imeBottomPx).toDp() -
                                                    80.dp - 48.dp)
                                            }.coerceAtLeast(120.dp),
                                        ),
                                        max = with(density) {
                                            ((screenHeightPx - imeBottomPx).toDp() -
                                                80.dp - 48.dp)
                                        }.coerceAtLeast(120.dp),
                                    )
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                textStyle = androidx.compose.ui.text.TextStyle(
                                    fontFamily =
                                        com.stillpage.app.presentation.theme.StillpageSerif,
                                    fontSize = editorPrefs.fontSizeSp.sp,
                                    lineHeight = (editorPrefs.fontSizeSp *
                                        editorPrefs.lineSpacingMultiplier).sp,
                                    color = MaterialTheme.colorScheme.onBackground,
                                ),
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(
                                    MaterialTheme.colorScheme.onBackground,
                                ),
                                decorationBox = { inner ->
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        if (scratchpadText.isEmpty()) {
                                            Text(
                                                text = "在此记录灵感…",
                                                fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                                                fontSize = editorPrefs.fontSizeSp.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        inner()
                                    }
                                },
                            )
                        }
                    }
                }

                // 搜索 / 替换面板（工具菜单「搜索」「替换」打开）：淡入淡出（与工具菜单一致）。
                AnimatedVisibility(
                    visible = showSearch || showReplace,
                    modifier = Modifier.fillMaxSize().zIndex(40f),
                    enter = fadeIn(tween(160)),
                    exit = fadeOut(tween(120)),
                ) {
                    val replaceMode = showReplace
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember {
                                    androidx.compose.foundation.interaction.MutableInteractionSource()
                                },
                                indication = null,
                            ) {
                                showSearch = false
                                showReplace = false
                            },
                    ) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 20.dp, end = 20.dp, top = 80.dp)
                                .fillMaxWidth()
                                .softShadow(cornerRadius = 14.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(8.dp),
                        ) {
                            androidx.compose.material3.OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                placeholder = { Text("搜索全书关键词") },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (replaceMode) {
                            androidx.compose.material3.OutlinedTextField(
                                value = replaceQuery,
                                onValueChange = { replaceQuery = it },
                                singleLine = true,
                                placeholder = { Text("替换为") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // 范围选择：本章 / 全书
                                Text(
                                    text = "本章",
                                    fontSize = 13.sp,
                                    color = if (!replaceWholeBook) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier
                                        .clickable(
                                            interactionSource = remember {
                                                androidx.compose.foundation.interaction
                                                    .MutableInteractionSource()
                                            },
                                            indication = null,
                                        ) { replaceWholeBook = false }
                                        .padding(6.dp),
                                )
                                Text(
                                    text = "全书",
                                    fontSize = 13.sp,
                                    color = if (replaceWholeBook) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier
                                        .clickable(
                                            interactionSource = remember {
                                                androidx.compose.foundation.interaction
                                                    .MutableInteractionSource()
                                            },
                                            indication = null,
                                        ) { replaceWholeBook = true }
                                        .padding(6.dp),
                                )
                                Box(modifier = Modifier.weight(1f))
                                // 全部替换（按所选范围，弹确认框）
                                Text(
                                    text = if (replaceRunning) "替换中…" else "全部替换",
                                    fontSize = 14.sp,
                                    color = if (searchQuery.isNotBlank() &&
                                        searchGroups.isNotEmpty() && !replaceRunning
                                    ) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                            .copy(alpha = 0.5f)
                                    },
                                    modifier = Modifier
                                        .clickable(
                                            interactionSource = remember {
                                                androidx.compose.foundation.interaction
                                                    .MutableInteractionSource()
                                            },
                                            indication = null,
                                        ) {
                                            if (searchQuery.isNotBlank() &&
                                                searchGroups.isNotEmpty() && !replaceRunning
                                            ) {
                                                showReplaceConfirm = true
                                            }
                                        }
                                        .padding(6.dp),
                                )
                            }
                            }
                            if (replaceMode && replaceRunning) {
                                val ratio = if (replaceProgressTotal > 0) {
                                    replaceProgressDone.toFloat() / replaceProgressTotal
                                } else {
                                    0f
                                }
                                Text(
                                    text = if (replaceProgressTotal > 0) {
                                        "替换中：${replaceProgressDone}/${replaceProgressTotal} 章"
                                    } else {
                                        "替换中…"
                                    },
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                )
                                androidx.compose.material3.LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                )
                            }
                            Text(
                                text = when {
                                    searchRunning -> "搜索中…"
                                    searchQuery.isBlank() -> "输入关键词搜索全书章节"
                                    searchGroups.isEmpty() -> "未找到匹配"
                                    else -> "找到 ${searchGroups.sumOf { it.totalCount }} 处结果" +
                                        "（${searchGroups.size} 章）"
                                },
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                            )
                            if (searchGroups.isNotEmpty()) {
                                // LazyColumn：结果多时只组合可见项；每组折叠状态在 item 内读取
                                //（可观察，保留展开/收起动画）。
                                androidx.compose.foundation.lazy.LazyColumn(
                                    modifier = Modifier.heightIn(max = 400.dp),
                                ) {
                                    items(
                                        items = searchGroups,
                                        key = { it.chapterId },
                                    ) { group ->
                                        val expanded = group.chapterId in expandedSearchChapters
                                        val firstTwo = group.hits.take(2)
                                        val restHits = group.hits.drop(2)
                                        val canCollapse = group.totalCount > 2
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(
                                                    interactionSource = remember {
                                                        androidx.compose.foundation.interaction
                                                            .MutableInteractionSource()
                                                    },
                                                    indication = null,
                                                ) {
                                                    if (canCollapse) {
                                                        expandedSearchChapters =
                                                            if (expanded) {
                                                                expandedSearchChapters -
                                                                    group.chapterId
                                                            } else {
                                                                expandedSearchChapters +
                                                                    group.chapterId
                                                            }
                                                    }
                                                }
                                                .padding(horizontal = 4.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = if (canCollapse) {
                                                    if (expanded) "▾" else "▸"
                                                } else {
                                                    ""
                                                },
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = stripChapterNumber(group.chapterTitle),
                                                fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                                                fontSize = 14.sp,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(start = 6.dp),
                                            )
                                            Text(
                                                text = "${group.totalCount} 处",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        firstTwo.forEach { hit ->
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable(
                                                        interactionSource = remember {
                                                            androidx.compose.foundation.interaction
                                                                .MutableInteractionSource()
                                                        },
                                                        indication = null,
                                                    ) {
                                                        showSearch = false
                                                        onOpenChapterAt(
                                                            hit.chapterId, hit.offset,
                                                            searchQuery.trim(),
                                                        )
                                                    }
                                                    .padding(horizontal = 4.dp, vertical = 6.dp),
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = highlightSearchContext(
                                                            hit.context,
                                                            searchQuery.trim(),
                                                            LocalStillpageAccent.current.highlightText,
                                                            LocalStillpageAccent.current.highlightBackground,
                                                        ),
                                                        fontSize = 12.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    if (replaceMode) {
                                                    Text(
                                                        text = "替换",
                                                        fontSize = 12.sp,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier
                                                            .clickable(
                                                                interactionSource = remember {
                                                                    androidx.compose.foundation.interaction
                                                                        .MutableInteractionSource()
                                                                },
                                                                indication = null,
                                                            ) { replaceOneHit(hit) }
                                                            .padding(6.dp),
                                                    )
                                                    }
                                                }
                                            }
                                        }
                                        AnimatedVisibility(
                                            visible = expanded,
                                            enter = androidx.compose.animation.expandVertically(
                                                animationSpec = androidx.compose.animation.core
                                                    .tween(220),
                                            ) + fadeIn(tween(200)),
                                            exit = androidx.compose.animation.shrinkVertically(
                                                animationSpec = androidx.compose.animation.core
                                                    .tween(200),
                                            ) + fadeOut(tween(150)),
                                        ) {
                                            Column {
                                                restHits.forEach { hit ->
                                                    Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable(
                                                            interactionSource = remember {
                                                                androidx.compose.foundation.interaction
                                                                    .MutableInteractionSource()
                                                            },
                                                            indication = null,
                                                        ) {
                                                            showSearch = false
                                                            onOpenChapterAt(
                                                                hit.chapterId, hit.offset,
                                                                searchQuery.trim(),
                                                            )
                                                        }
                                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(
                                                            text = highlightSearchContext(
                                                                hit.context,
                                                                searchQuery.trim(),
                                                                LocalStillpageAccent.current.highlightText,
                                                                LocalStillpageAccent.current.highlightBackground,
                                                            ),
                                                            fontSize = 12.sp,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 2,
                                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f),
                                                        )
                                                        if (replaceMode) {
                                                            Text(
                                                                text = "替换",
                                                                fontSize = 12.sp,
                                                                color = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier
                                                                    .clickable(
                                                                        interactionSource = remember {
                                                                            androidx.compose.foundation.interaction
                                                                                .MutableInteractionSource()
                                                                        },
                                                                        indication = null,
                                                                    ) { replaceOneHit(hit) }
                                                                    .padding(6.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 替换确认弹窗（范围：本章/全书）。
                if (showReplaceConfirm) {
                    val oldWord = searchQuery.trim()
                    val newWord = replaceQuery
                    val targetGroups = if (replaceWholeBook) {
                        searchGroups
                    } else {
                        searchGroups.filter { it.chapterId == current.chapterId }
                    }
                    val totalCount = targetGroups.sumOf { it.totalCount }
                    androidx.compose.material3.AlertDialog(
                        containerColor = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        onDismissRequest = { showReplaceConfirm = false },
                        confirmButton = {
                            TextButton(onClick = {
                                showReplaceConfirm = false
                                performReplace(replaceWholeBook, oldWord, newWord)
                            }) { Text("替换") }
                        },
                        dismissButton = {
                            TextButton(onClick = { showReplaceConfirm = false }) {
                                Text("取消")
                            }
                        },
                        title = {
                            Text(if (replaceWholeBook) "确认全书替换" else "确认本章替换")
                        },
                        text = {
                            Text(
                                buildString {
                                    append("范围：")
                                    append(if (replaceWholeBook) "全书" else "本章")
                                    append("\n查找：「")
                                    append(oldWord)
                                    append("」\n替换为：「")
                                    append(if (newWord.isEmpty()) "（删除）" else newWord)
                                    append("」\n预计 ")
                                    append(totalCount)
                                    append(" 处")
                                    if (replaceWholeBook) {
                                        append("（")
                                        append(targetGroups.size)
                                        append(" 章）\n替换前会自动创建保护快照。")
                                    }
                                },
                            )
                        },
                    )
                }

                if (conflictExternal) {
                    androidx.compose.material3.AlertDialog(
                        containerColor = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        onDismissRequest = { },
                        confirmButton = {
                            TextButton(onClick = {
                                scope.launch {
                                    // 覆盖外部版本前先创建保护快照（对方内容可恢复）。
                                    val protectAccess = rootRepository.openFileAccess()
                                    if (protectAccess != null) {
                                        withContext(Dispatchers.IO) {
                                            runCatching {
                                                com.stillpage.core.domain.SnapshotRepository(
                                                    protectAccess,
                                                ).create(current.folder, "冲突保护：外部版本")
                                            }
                                        }
                                    }
                                    doSave(force = true)
                                    conflictExternal = false
                                }
                            }) { Text("保留我的版本") }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                scope.launch {
                                    val access = rootRepository.openFileAccess()
                                    val chapterIdValue = runCatching {
                                        ChapterId.fromPersisted(current.chapterId)
                                    }.getOrNull()
                                    if (access != null && chapterIdValue != null) {
                                        val onDisk = withContext(Dispatchers.IO) {
                                            ChapterContentRepository(access).read(current.folder, chapterIdValue)
                                        }
                                        if (onDisk is ChapterTextResult.Success) {
                                            textState.edit {
                                                replace(0, length, onDisk.text)
                                                selection = androidx.compose.ui.text.TextRange(onDisk.text.length)
                                            }
                                            lastSavedText = onDisk.text
                                            // 重新加载后同步目录字数/摘要与文本缓存。
                                            catalogWords = catalogWords + (
                                                current.chapterId to WordCount.count(onDisk.text)
                                            )
                                            catalogExcerpts = catalogExcerpts + (
                                                current.chapterId to
                                                    onDisk.text.replace("\n", " ").trim().take(60)
                                            )
                                            EditorCache.putText(current.chapterId, onDisk.text)
                                        }
                                    }
                                    conflictExternal = false
                                }
                            }) { Text("重新加载") }
                        },
                        title = { Text("检测到外部修改") },
                        text = { Text("文件在外部被修改。重新加载会丢弃当前编辑内容；保留我的版本会覆盖文件。") },
                    )
                }

                AnimatedVisibility(
                    visible = menuExpanded,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 32.dp, bottom = 108.dp),
                    enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.95f),
                    exit = fadeOut(tween(120)),
                ) {
                    FunctionMenu(
                        modifier = Modifier.softShadow(cornerRadius = 10.dp),
                        onLongSelect = { label ->
                            if (label == "创建新章") {
                                menuExpanded = false
                                showCreateChapterDialog = true
                            }
                        },
                        onSelect = { label ->
                            menuExpanded = false
                            when (label) {
                                "创建新章" -> scope.launch {
                                    val access = rootRepository.openFileAccess() ?: return@launch
                                    val lastVolume = AppPreferences
                                        .getLastCreatedVolume(context, projectId)
                                    val volumeId = withContext(Dispatchers.IO) {
                                        val manager = ChapterManager(access)
                                        val meta = manager.ensureDefaultVolume(current.folder)
                                            .getOrNull()
                                        lastVolume
                                            ?: meta?.volumes
                                                ?.minByOrNull { it.order }?.id
                                    }
                                    val result = withContext(Dispatchers.IO) {
                                        ChapterManager(access).createChapter(
                                            current.folder,
                                            volumeId,
                                            "新章节",
                                        )
                                    }
                                    if (result.isSuccess) {
                                        AppPreferences.setLastCreatedVolume(
                                            context,
                                            projectId,
                                            lastVolume,
                                        )
                                        val newId = result.getOrNull()?.id
                                        val refreshed = withContext(Dispatchers.IO) {
                                            ChapterManager(access).readMetadata(current.folder)
                                        }
                                        if (refreshed != null) {
                                            EditorCache.remember(projectId, current.folder, refreshed)
                                            catalogMeta = refreshed
                                            // 同步目录缓存，新编辑器实例打开目录时立即包含新章节。
                                            EditorCache.rememberCatalog(
                                                projectId,
                                                catalogItems.map { i ->
                                                    CatalogCacheItem(
                                                        i.chapterId, i.title, i.excerpt,
                                                        i.words, i.volumeId, i.numberLabel,
                                                        i.editedAtMillis,
                                                    )
                                                },
                                            )
                                        }
                                        if (newId != null) navigateAfterSave { onOpenChapter(newId) }
                                    } else {
                                        android.widget.Toast.makeText(
                                            context,
                                            "创建章节失败",
                                            android.widget.Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                                "设置" -> {
                                    // 设置覆盖层显示在编辑器之上（滑动排版滑块时隐去预览）。
                                    showSettingsOverlay = true
                                }
                                "书库", "统计", "快照" -> {
                                    val action = when (label) {
                                        "书库" -> onOpenLibrary
                                        "统计" -> onOpenStatistics
                                        else -> onOpenSnapshots
                                    }
                                    if (textState.text.toString() != lastSavedText) {
                                        scope.launch {
                                            withContext(kotlinx.coroutines.NonCancellable) { doSave() }
                                            action()
                                        }
                                    } else {
                                        action()
                                    }
                                }
                                "导出" -> {
                                    // 导出整本 TXT：先弹确认/选项框，确认时保存当前章后再合并导出。
                                    showExportDialog = true
                                }
                                "创建新书" -> navigateAfterSave { onOpenLibraryWithCreate() }
                                else -> Unit
                            }
                        },
                    )
                }

            }
        }
    }
    }
}


/** 去掉标题里的「第 X 章」编号，只显示标题本身。 */
/** 用最新元数据重建目录项（卷顺序、编号、字数缓存），保证创建/拖拽后立即显示。 */
private suspend fun buildCatalogItems(
    context: android.content.Context,
    metadata: com.stillpage.core.domain.ProjectMetadata,
    currentChapterId: String,
    existing: List<CatalogItem> = emptyList(),
): List<CatalogItem> {
    val numbering = ChapterNumbering.numbers(
        metadata,
        ChapterNumberingPolicy(mode = AppPreferences.getNumberingMode(context)),
    )
    val wordsMap = runCatching { AppPreferences.getChapterWordsMap(context) }
        .getOrDefault(emptyMap())
    val editedMap = runCatching { AppPreferences.getChapterEditedMap(context) }
        .getOrDefault(emptyMap())
    val volumeOrder = metadata.volumes.associate { it.id to it.order }
    return metadata.chapters
        .sortedWith(
            compareBy(
                { ref -> ref.volumeId?.let { volumeOrder[it] } ?: Int.MAX_VALUE },
                { ref -> ref.order },
            ),
        )
        .map { ref ->
            val previous = existing.firstOrNull { it.chapterId == ref.id }
            CatalogItem(
                chapterId = ref.id,
                title = stripChapterNumber(ref.title),
                excerpt = previous?.excerpt ?: "",
                words = wordsMap[ref.id] ?: previous?.words ?: 0,
                current = ref.id == currentChapterId,
                volumeId = ref.volumeId,
                numberLabel = numbering[ref.id]?.let { ChapterNumbering.label(it) } ?: "",
                editedAtMillis = editedMap[ref.id] ?: 0L,
            )
        }
}

private fun orderedChapters(
    metadata: com.stillpage.core.domain.ProjectMetadata,
): List<com.stillpage.core.domain.ChapterRef> {
    val volumeOrder = metadata.volumes.associate { it.id to it.order }
    return metadata.chapters.sortedWith(
        compareBy(
            { ref -> ref.volumeId?.let { volumeOrder[it] } ?: Int.MAX_VALUE },
            { ref -> ref.order },
        ),
    )
}

/** 从源数据派生目录项（编号/顺序/字数/摘要/编辑时间全部自动计算）。 */
private fun buildCatalogFromSources(
    meta: com.stillpage.core.domain.ProjectMetadata?,
    words: Map<String, Int>,
    excerpts: Map<String, String>,
    edited: Map<String, Long>,
    numberingMode: com.stillpage.core.domain.NumberingMode,
    currentChapterId: String,
): List<CatalogItem> {
    val metadata = meta ?: return emptyList()
    val numbering = ChapterNumbering.numbers(
        metadata,
        ChapterNumberingPolicy(mode = numberingMode),
    )
    val volumeOrder = metadata.volumes.associate { it.id to it.order }
    return metadata.chapters
        .sortedWith(
            compareBy(
                { ref -> ref.volumeId?.let { volumeOrder[it] } ?: Int.MAX_VALUE },
                { ref -> ref.order },
            ),
        )
        .map { ref ->
            CatalogItem(
                chapterId = ref.id,
                title = stripChapterNumber(ref.title),
                excerpt = excerpts[ref.id] ?: "",
                words = words[ref.id] ?: 0,
                current = ref.id == currentChapterId,
                volumeId = ref.volumeId,
                numberLabel = numbering[ref.id]?.let { ChapterNumbering.label(it) } ?: "",
                editedAtMillis = edited[ref.id] ?: 0L,
            )
        }
}

private fun stripChapterNumber(title: String): String =
    title.replace(
        Regex(
            "^(?:第[0-9零一二三四五六七八九十百千两]+[章节回卷篇部]" +
                "|Chapter\\s+[0-9IVXLCivxlc]+" +
                "|CHAPTER\\s+[0-9IVXLCivxlc]+)" +
                "[\\s\\-—–－_、:：.·~～]*",
        ),
        "",
    ).ifBlank { title }


private data class SelectionMenu(
    val rect: Rect,
    val onCopy: (() -> Unit)?,
    val onPaste: (() -> Unit)?,
    val onCut: (() -> Unit)?,
    val onSelectAll: (() -> Unit)?,
)

/** 自定义文本选择工具栏：菜单显示在选中区域/光标下方。 */
@Composable
private fun SelectionToolbarHost(content: @Composable () -> Unit) {
    var menu by remember { mutableStateOf<SelectionMenu?>(null) }
    val toolbar = remember {
        object : TextToolbar {
            override val status: TextToolbarStatus
                get() = TextToolbarStatus.Shown

            override fun hide() {
                menu = null
            }

            override fun showMenu(
                rect: Rect,
                onCopyRequested: (() -> Unit)?,
                onPasteRequested: (() -> Unit)?,
                onCutRequested: (() -> Unit)?,
                onSelectAllRequested: (() -> Unit)?,
            ) {
                menu = SelectionMenu(rect, onCopyRequested, onPasteRequested, onCutRequested, onSelectAllRequested)
            }
        }
    }
    CompositionLocalProvider(LocalTextToolbar provides toolbar) {
        content()
        menu?.let { state ->
            Popup(
                offset = IntOffset(
                    state.rect.center.x.roundToInt(),
                    state.rect.bottom.roundToInt() + 12,
                ),
                onDismissRequest = { menu = null },
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                ) {
                    state.onCopy?.let {
                        TextButton(onClick = { it(); menu = null }) { Text("复制", fontSize = 13.sp) }
                    }
                    state.onCut?.let {
                        TextButton(onClick = { it(); menu = null }) { Text("剪切", fontSize = 13.sp) }
                    }
                    state.onPaste?.let {
                        TextButton(onClick = { it(); menu = null }) { Text("粘贴", fontSize = 13.sp) }
                    }
                    state.onSelectAll?.let {
                        TextButton(onClick = { it(); menu = null }) { Text("全选", fontSize = 13.sp) }
                    }
                }
            }
        }
    }
}


/** 目录项。 */
private data class CatalogItem(
    val chapterId: String,
    val title: String,
    val excerpt: String,
    val words: Int,
    val current: Boolean,
    val volumeId: String? = null,
    val numberLabel: String = "",
    val editedAtMillis: Long = 0L,
)

/** 章节目录侧边抽屉（样式参考纯纯写作：标题 + 摘要 + 字数，当前章节高亮）。 */
@Composable
private fun CatalogOverlay(
    items: List<CatalogItem>,
    volumes: List<com.stillpage.core.domain.VolumeRef>,
    collapsed: MutableMap<String, Boolean>,
    showMeta: Boolean,
    showEditedTime: Boolean,
    onRenameVolume: (String, String) -> Unit,
    onMoveVolumeUp: (String) -> Unit = {},
    onMoveVolumeDown: (String) -> Unit = {},
    onDeleteVolume: (String) -> Unit = {},
    onDragChapter: (String, Int) -> Unit = { _, _ -> },
    onDragVolume: (String, Int) -> Unit = { _, _ -> },
    onDeleteChapter: (String) -> Unit = {},
    onCreateVolume: () -> Unit,
    onSelect: (String) -> Unit,
    onClose: () -> Unit,
) {
    var renameTarget by remember {
        mutableStateOf<com.stillpage.core.domain.VolumeRef?>(null)
    }
    var menuVolume by remember {
        mutableStateOf<com.stillpage.core.domain.VolumeRef?>(null)
    }
    var renameDraft by remember { mutableStateOf("") }
    var volumeDragOffset by remember { mutableStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var deleteChapterTarget by remember { mutableStateOf<CatalogItem?>(null) }
    // 拖动排序状态（同卷内）：拖拽章节、起始索引、当前偏移。
    var dragChapterId by remember { mutableStateOf<String?>(null) }
    var dragStartIndex by remember { mutableStateOf(-1) }
    var dragOffsetPx by remember { mutableStateOf(0f) }
    // 实际行高（首次测量后使用；兜底 96dp）。行高不准会导致拖拽目标错位。
    val fallbackRowHeightPx = with(androidx.compose.ui.platform.LocalDensity.current) {
        96.dp.toPx()
    }
    var measuredRowHeightPx by remember { mutableStateOf(0f) }
    val dragRowHeightPx = if (measuredRowHeightPx > 0f) measuredRowHeightPx else fallbackRowHeightPx

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.35f))
                .clickable(
                    interactionSource = remember {
                        androidx.compose.foundation.interaction.MutableInteractionSource()
                    },
                    indication = null,
                    onClick = onClose,
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .fillMaxWidth(0.88f)
                .clip(RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp))
                .background(MaterialTheme.colorScheme.background),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "篇章（${items.size}）",
                        fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                        fontSize = 22.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // 创建卷：加号图标
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "创建卷",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .size(22.dp)
                        .clickable(onClick = onCreateVolume),
                )
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "关闭目录",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(24.dp)
                        .clickable(onClick = onClose),
                )
            }
            val listState = androidx.compose.foundation.lazy.rememberLazyListState()
            LaunchedEffect(Unit) {
                // 打开目录时定位到当前章节。
                var targetIndex = 0
                var found = false
                volumes.sortedBy { it.order }.forEach { volume ->
                    val group = items.filter { it.volumeId == volume.id }
                    if (group.isNotEmpty() && !found) {
                        val currentIndex = group.indexOfFirst { it.current }
                        if (currentIndex >= 0) {
                            targetIndex += 1 + currentIndex
                            found = true
                        } else {
                            targetIndex += 1 + group.size
                        }
                    }
                }
                if (!found) {
                    val loose = items.filter { it.volumeId == null }
                    val currentIndex = loose.indexOfFirst { it.current }
                    if (currentIndex >= 0) {
                        targetIndex += 1 + currentIndex
                    }
                }
                if (found || targetIndex > 0) {
                    listState.scrollToItem(targetIndex.coerceAtLeast(0))
                }
            }
            androidx.compose.foundation.lazy.LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                userScrollEnabled = !isDragging,
            ) {
                // 所有卷（含空卷）
                volumes.sortedBy { it.order }.forEach { volume ->
                    val volumeChapters = items.filter { it.volumeId == volume.id }
                    val isCollapsed = collapsed[volume.id] == true
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { collapsed[volume.id] = !isCollapsed },
                                    onLongClick = {
                                        menuVolume = volume
                                    },
                                )
                                .pointerInput(volume.id) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            volumeDragOffset = 0f
                                            isDragging = true
                                        },
                                        onDrag = { change, amount ->
                                            volumeDragOffset += amount.y
                                            change.consume()
                                        },
                                        onDragEnd = {
                                            val steps = kotlin.math.round(
                                                volumeDragOffset / (120.dp.toPx() * 0.6f),
                                            ).toInt()
                                            if (steps != 0) onDragVolume(volume.id, steps)
                                            volumeDragOffset = 0f
                                        },
                                        onDragCancel = { volumeDragOffset = 0f },
                                    )
                                }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (isCollapsed) "▸" else "▾",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = volume.title,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 8.dp),
                                fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (showMeta) {
                                Text(
                                    text = "${volumeChapters.sumOf { it.words }} 字",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                )
                            }
                        }
                    }
                    if (!isCollapsed) {
                        itemsIndexed(
                            items = volumeChapters,
                            key = { _, chapter -> chapter.chapterId },
                        ) { index, chapter ->
                            val isDragItem = dragChapterId == chapter.chapterId
                            val targetIndex = if (isDragItem) {
                                (dragStartIndex + kotlin.math.round(
                                    dragOffsetPx / dragRowHeightPx,
                                ).toInt()).coerceIn(0, volumeChapters.size - 1)
                            } else {
                                null
                            }
                            // 拖动项跟随手指；其余项实时让位。
                            val shift = when {
                                isDragItem -> dragOffsetPx
                                targetIndex != null && dragStartIndex >= 0 &&
                                    index > dragStartIndex && index <= targetIndex ->
                                    -dragRowHeightPx
                                targetIndex != null && dragStartIndex >= 0 &&
                                    index < dragStartIndex && index >= targetIndex ->
                                    dragRowHeightPx
                                else -> 0f
                            }
                            CatalogRow(
                                item = chapter,
                                indent = true,
                                showMeta = showMeta,
                                showEditedTime = showEditedTime,
                                onSelect = onSelect,
                                modifier = Modifier
                                    .onSizeChanged { size ->
                                        if (size.height > 0 &&
                                            measuredRowHeightPx == 0f
                                        ) {
                                            measuredRowHeightPx = size.height.toFloat()
                                        }
                                    }
                                    .graphicsLayer { translationY = shift },
                                onDragStart = {
                                    dragChapterId = chapter.chapterId
                                    dragStartIndex = index
                                    dragOffsetPx = 0f
                                    isDragging = true
                                },
                                onDragMove = { delta ->
                                    dragOffsetPx += delta
                                },
                                onDragEnd = {
                                    val target = (dragStartIndex + kotlin.math.round(
                                        dragOffsetPx / dragRowHeightPx,
                                    ).toInt()).coerceIn(0, volumeChapters.size - 1)
                                    if (target != dragStartIndex) {
                                        onDragChapter(chapter.chapterId, target - dragStartIndex)
                                    }
                                    dragChapterId = null
                                    dragStartIndex = -1
                                    dragOffsetPx = 0f
                                    isDragging = false
                                },
                                onLongPress = { deleteChapterTarget = chapter },
                            )
                        }
                    }
                }
                // 无卷章节
                val looseChapters = items.filter { it.volumeId == null }
                if (looseChapters.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    collapsed["__loose__"] = collapsed["__loose__"] != true
                                }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (collapsed["__loose__"] == true) "▸" else "▾",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "未分卷",
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 8.dp),
                                fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (showMeta) {
                                Text(
                                    text = "${looseChapters.sumOf { it.words }} 字",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                )
                            }
                        }
                    }
                    if (collapsed["__loose__"] != true) {
                        itemsIndexed(
                            items = looseChapters,
                            key = { _, chapter -> chapter.chapterId },
                        ) { index, chapter ->
                            val isDragItem = dragChapterId == chapter.chapterId
                            val targetIndex = if (isDragItem) {
                                (dragStartIndex + kotlin.math.round(
                                    dragOffsetPx / dragRowHeightPx,
                                ).toInt()).coerceIn(0, looseChapters.size - 1)
                            } else {
                                null
                            }
                            val shift = when {
                                isDragItem -> dragOffsetPx
                                targetIndex != null && dragStartIndex >= 0 &&
                                    index > dragStartIndex && index <= targetIndex ->
                                    -dragRowHeightPx
                                targetIndex != null && dragStartIndex >= 0 &&
                                    index < dragStartIndex && index >= targetIndex ->
                                    dragRowHeightPx
                                else -> 0f
                            }
                            CatalogRow(
                                item = chapter,
                                indent = false,
                                showMeta = showMeta,
                                showEditedTime = showEditedTime,
                                onSelect = onSelect,
                                modifier = Modifier
                                    .onSizeChanged { size ->
                                        if (size.height > 0 &&
                                            measuredRowHeightPx == 0f
                                        ) {
                                            measuredRowHeightPx = size.height.toFloat()
                                        }
                                    }
                                    .graphicsLayer { translationY = shift },
                                onDragStart = {
                                    dragChapterId = chapter.chapterId
                                    dragStartIndex = index
                                    dragOffsetPx = 0f
                                    isDragging = true
                                },
                                onDragMove = { delta ->
                                    dragOffsetPx += delta
                                },
                                onDragEnd = {
                                    val target = (dragStartIndex + kotlin.math.round(
                                        dragOffsetPx / dragRowHeightPx,
                                    ).toInt()).coerceIn(0, looseChapters.size - 1)
                                    if (target != dragStartIndex) {
                                        onDragChapter(chapter.chapterId, target - dragStartIndex)
                                    }
                                    dragChapterId = null
                                    dragStartIndex = -1
                                    dragOffsetPx = 0f
                                    isDragging = false
                                },
                                onLongPress = { deleteChapterTarget = chapter },
                            )
                        }
                    }
                }
            }
        }
    }

    // 删除章节确认
    deleteChapterTarget?.let { target ->
        androidx.compose.material3.AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            onDismissRequest = { deleteChapterTarget = null },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    onDeleteChapter(target.chapterId)
                    deleteChapterTarget = null
                }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { deleteChapterTarget = null }) {
                    Text("取消")
                }
            },
            title = { Text("删除章节") },
            text = { Text("确定删除「${target.title}」？该操作会删除章节文件。") },
        )
    }

    // 卷操作菜单
    menuVolume?.let { volume ->
        androidx.compose.material3.AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            onDismissRequest = { menuVolume = null },
            confirmButton = {},
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { menuVolume = null }) {
                    Text("取消")
                }
            },
            title = { Text(volume.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        "重命名" to {
                            renameTarget = volume
                            renameDraft = volume.title
                            menuVolume = null
                        },
                        "上移" to {
                            onMoveVolumeUp(volume.id)
                            menuVolume = null
                        },
                        "下移" to {
                            onMoveVolumeDown(volume.id)
                            menuVolume = null
                        },
                        "删除卷（章节移到未分卷）" to {
                            onDeleteVolume(volume.id)
                            menuVolume = null
                        },
                    ).forEach { (label, action) ->
                        Text(
                            text = label,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
                                .clickable { action() }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            fontSize = 15.sp,
                            color = if (label.startsWith("删除")) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onBackground
                            },
                        )
                    }
                }
            },
        )
    }

    // 重命名卷对话框
    renameTarget?.let { volume ->
        androidx.compose.material3.AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            titleContentColor = MaterialTheme.colorScheme.onBackground,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            onDismissRequest = { renameTarget = null },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    val newTitle = renameDraft.trim()
                    if (newTitle.isNotEmpty()) {
                        onRenameVolume(volume.id, newTitle)
                        renameTarget = null
                    }
                }) { Text("保存") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { renameTarget = null }) {
                    Text("取消")
                }
            },
            title = { Text("重命名卷") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                )
            },
        )
    }
}

/** 章节行：宽度统一；编号/编辑时间可开关；右侧把手拖动排序（外部控制让位）。 */
@Composable
private fun CatalogRow(
    item: CatalogItem,
    indent: Boolean,
    showMeta: Boolean,
    showEditedTime: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    onDragStart: () -> Unit = {},
    onDragMove: (Float) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onLongPress: () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = remember {
                    androidx.compose.foundation.interaction.MutableInteractionSource()
                },
                indication = null,
                onClick = { onSelect(item.chapterId) },
                onLongClick = onLongPress,
            )
            .background(
                if (item.current) {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
                } else {
                    Color.Transparent
                },
            )
            .padding(start = if (indent) 16.dp else 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(36.dp)
                .background(
                    if (item.current) LocalStillpageAccent.current.currentMark else Color.Transparent,
                ),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // 标题完整显示（自动换行，不省略）；点击标题与点击行一致 → 进入章节。
            val titleText = if (showMeta && item.numberLabel.isNotEmpty()) {
                "${item.numberLabel} ${item.title}"
            } else {
                item.title
            }
            Text(
                text = titleText,
                fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                fontSize = 18.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Medium,
                // 标题完整显示（自动换行，不省略）。
                color = LocalStillpageAccent.current.directoryTitle,
            )
            if (item.excerpt.isNotBlank()) {
                Text(
                    text = item.excerpt,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f),
                )
            }
            if (showEditedTime || showMeta) {
                val datePart = if (showEditedTime) {
                    if (item.editedAtMillis > 0) {
                        "更新于 ${formatEditedTime(item.editedAtMillis)}"
                    } else {
                        "未记录编辑时间"
                    }
                } else {
                    null
                }
                val wordsPart = if (showMeta) "${item.words} 字" else null
                Text(
                    text = listOfNotNull(datePart, wordsPart).joinToString(", "),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                )
            }
        }
        // 拖动把手：按住把手拖动，其他章节实时让位。
        Box(
            modifier = Modifier
                .padding(start = 8.dp)
                .size(32.dp)
                .pointerInput(item.chapterId) {
                    detectDragGestures(
                        onDragStart = { onDragStart() },
                        onDrag = { change, amount ->
                            onDragMove(amount.y)
                            change.consume()
                        },
                        onDragEnd = { onDragEnd() },
                        onDragCancel = { onDragEnd() },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Menu,
                contentDescription = "拖动排序",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** 编辑时间格式化：今天显示时间，否则显示日期。 */
private fun formatEditedTime(millis: Long): String {
    val zone = java.time.ZoneId.systemDefault()
    val time = java.time.Instant.ofEpochMilli(millis).atZone(zone)
    return "%02d-%02d %02d:%02d".format(
        time.monthValue, time.dayOfMonth, time.hour, time.minute,
    )
}


/** 自绘选择手柄的拖动热区（24dp 命中区域，中心为手柄圆心；坐标相对正文 Box）。 */
@Composable
private fun SelectionHandleDragBox(
    center: androidx.compose.ui.geometry.Offset,
    layout: androidx.compose.ui.text.TextLayoutResult,
    isStart: Boolean,
    selectionStart: Int,
    selectionEnd: Int,
    textLength: Int,
    onSelection: (Int, Int) -> Unit,
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val half = with(density) { 12.dp.toPx() }
    // 拖动中选区每帧变化：用 rememberUpdatedState 读取最新值，pointerInput 保持稳定不重启。
    val currentCenter by rememberUpdatedState(center)
    val currentLayout by rememberUpdatedState(layout)
    val currentStart by rememberUpdatedState(selectionStart)
    val currentEnd by rememberUpdatedState(selectionEnd)
    val currentLength by rememberUpdatedState(textLength)
    val currentOnSelection by rememberUpdatedState(onSelection)
    var dragOffset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (center.x - half).roundToInt(),
                    (center.y - half).roundToInt(),
                )
            }
            .size(24.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = {
                        dragOffset = androidx.compose.ui.geometry.Offset.Zero
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        dragOffset += amount
                        val c = currentCenter
                        val pos = androidx.compose.ui.geometry.Offset(
                            c.x + dragOffset.x,
                            c.y + dragOffset.y,
                        )
                        val newOffset = currentLayout.getOffsetForPosition(pos)
                            .coerceIn(0, currentLength)
                        if (isStart) {
                            currentOnSelection(
                                newOffset.coerceAtMost(currentEnd), currentEnd,
                            )
                        } else {
                            currentOnSelection(
                                currentStart, newOffset.coerceAtLeast(currentStart),
                            )
                        }
                        // 下一帧以新位置为基准，避免偏移累积。
                        dragOffset = androidx.compose.ui.geometry.Offset.Zero
                    },
                )
            },
    )
}


/** 搜索结果上下文高亮（大小写不敏感的简单子串匹配）。 */
private fun highlightSearchContext(
    context: String,
    query: String,
    highlightText: Color,
    highlightBackground: Color,
): AnnotatedString {
    val needle = query.trim()
    if (needle.isEmpty()) return AnnotatedString(context)
    return buildAnnotatedString {
        val lowerContext = context.lowercase()
        val lowerNeedle = needle.lowercase()
        var start = 0
        while (start < context.length) {
            val i = lowerContext.indexOf(lowerNeedle, start)
            if (i < 0) {
                append(context.substring(start))
                break
            }
            if (i > start) append(context.substring(start, i))
            withStyle(
                SpanStyle(
                    color = highlightText,
                    background = highlightBackground,
                    fontWeight = FontWeight.Medium,
                ),
            ) {
                append(context.substring(i, (i + needle.length).coerceAtMost(context.length)))
            }
            start = i + needle.length.coerceAtLeast(1)
        }
    }
}


/** 侧边滚动条（独立子组件）：滚动/动画时只重组本组件，避免牵动整个编辑器。 */
@Composable
private fun EditorScrollBar(
    scrollState: androidx.compose.foundation.ScrollState,
    showScrollBar: Boolean,
    onShowScrollBar: (Boolean) -> Unit,
    onDraggingChange: (Boolean) -> Unit,
    scrollBarX: androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    screenHeightPx: Int,
    modifier: Modifier = Modifier,
) {
    if (!(showScrollBar || scrollBarX.value < 319f)) return
    val density = androidx.compose.ui.platform.LocalDensity.current
    val scope = rememberCoroutineScope()
    var dragAccum by remember { mutableStateOf(0f) }
    val containerH = screenHeightPx.toFloat()
    val blockH = 56.dp
    val blockHPx = with(density) { blockH.toPx() }
    Box(
        modifier = modifier
            .offset {
                val max = scrollState.maxValue
                val ratio = if (max > 0) {
                    (scrollState.value / max.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                IntOffset(
                    scrollBarX.value.dp.roundToPx(),
                    (ratio * (containerH - blockHPx).coerceAtLeast(0f)).toInt(),
                )
            }
            .padding(end = 2.dp)
            .width(28.dp)
            .height(blockH)
            .clip(RoundedCornerShape(10.dp))
            .background(LocalStillpageAccent.current.scrollbarTrack)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = {
                        dragAccum = 0f
                        onDraggingChange(true)
                        onShowScrollBar(true)
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        dragAccum += amount.y
                        val max = scrollState.maxValue
                        if (max > 0) {
                            val trackH = (containerH - blockHPx).coerceAtLeast(1f)
                            val delta = (dragAccum / trackH * max).toInt()
                            scope.launch {
                                scrollState.scrollTo(
                                    (scrollState.value + delta).coerceIn(0, max),
                                )
                            }
                            dragAccum = 0f
                        }
                    },
                    onDragEnd = { onDraggingChange(false) },
                    onDragCancel = { onDraggingChange(false) },
                )
            },
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "\u25B2",
                fontSize = 10.sp,
                color = LocalStillpageAccent.current.cursor,
                modifier = Modifier.clickable {
                    scope.launch {
                        scrollState.animateScrollTo(
                            (scrollState.value - 600).coerceAtLeast(0),
                        )
                    }
                },
            )
            Text(
                text = "\u25BC",
                fontSize = 10.sp,
                color = LocalStillpageAccent.current.cursor,
                modifier = Modifier.clickable {
                    scope.launch {
                        scrollState.animateScrollTo(
                            (scrollState.value + 600).coerceAtMost(scrollState.maxValue),
                        )
                    }
                },
            )
        }
    }
}


/** 自绘选择手柄拖动热区：独立读取布局与选区状态，避免牵动整个编辑器重组。 */
@Composable
private fun SelectionHandleLayer(
    textState: androidx.compose.foundation.text.input.TextFieldState,
    layoutProvider: () -> androidx.compose.ui.text.TextLayoutResult?,
) {
    val layoutNow = layoutProvider() ?: return
    val selNow = textState.selection
    val textLenNow = layoutNow.layoutInput.text.length
    val sStartNow = minOf(selNow.start, selNow.end).coerceIn(0, textLenNow)
    val sEndNow = maxOf(selNow.start, selNow.end).coerceIn(0, textLenNow)
    if (sEndNow <= sStartNow) return
    val density = androidx.compose.ui.platform.LocalDensity.current
    val r = with(density) { 8.dp.toPx() }
    val gap = with(density) { 2.dp.toPx() }
    val sr = layoutNow.getCursorRect(sStartNow)
    val er = layoutNow.getCursorRect(sEndNow)
    val startCenter = androidx.compose.ui.geometry.Offset(
        sr.left, sr.bottom + gap + r,
    )
    val endCenter = androidx.compose.ui.geometry.Offset(
        er.left, er.bottom + gap + r,
    )
    // 手柄自绘：每个手柄一个小 Canvas（仅小手柄区域重绘，不牵动整层大 Canvas）。
    val handleColor = LocalStillpageAccent.current.cursor
    HandleDot(center = startCenter, r = r, gap = gap, color = handleColor)
    HandleDot(center = endCenter, r = r, gap = gap, color = handleColor)
    SelectionHandleDragBox(
        center = startCenter,
        layout = layoutNow,
        isStart = true,
        selectionStart = sStartNow,
        selectionEnd = sEndNow,
        textLength = textLenNow,
        onSelection = { a, b ->
            textState.edit {
                this.selection = androidx.compose.ui.text.TextRange(a, b)
            }
        },
    )
    SelectionHandleDragBox(
        center = endCenter,
        layout = layoutNow,
        isStart = false,
        selectionStart = sStartNow,
        selectionEnd = sEndNow,
        textLength = textLenNow,
        onSelection = { a, b ->
            textState.edit {
                this.selection = androidx.compose.ui.text.TextRange(a, b)
            }
        },
    )
}


/** 选择手柄圆点（小手柄 Canvas，仅重绘自身小区域）。 */
@Composable
private fun HandleDot(
    center: androidx.compose.ui.geometry.Offset,
    r: Float,
    gap: Float,
    color: androidx.compose.ui.graphics.Color,
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    Canvas(
        modifier = Modifier
            .offset {
                IntOffset(
                    (center.x - r).roundToInt(),
                    (center.y - r - gap).roundToInt(),
                )
            }
            .size(
                width = with(density) { (2 * r).toDp() },
                height = with(density) { (2 * r + gap).toDp() },
            ),
    ) {
        drawLine(
            color = color,
            start = androidx.compose.ui.geometry.Offset(r, 0f),
            end = androidx.compose.ui.geometry.Offset(r, gap),
            strokeWidth = 2.dp.toPx(),
        )
        drawCircle(
            color = color,
            radius = r,
            center = androidx.compose.ui.geometry.Offset(r, gap + r),
        )
    }
}


/** 选择高亮覆盖层：屏幕级绘制，仅画可见行选区（选区滚出屏幕不绘制）。 */
@Composable
private fun SelectionHighlightOverlay(
    textState: androidx.compose.foundation.text.input.TextFieldState,
    layoutProvider: () -> androidx.compose.ui.text.TextLayoutResult?,
    textBoxPosProvider: () -> Offset,
    color: Color,
) {
    var overlayPos by remember { mutableStateOf(Offset.Zero) }
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords -> overlayPos = coords.positionInRoot() },
    ) {
        val sel = textState.selection
        val s = minOf(sel.start, sel.end)
        val e = maxOf(sel.start, sel.end)
        if (e <= s) return@Canvas
        val layout = layoutProvider() ?: return@Canvas
        val textPos = textBoxPosProvider()
        val relLeft = textPos.x - overlayPos.x
        val relTop = textPos.y - overlayPos.y
        val textLen = layout.layoutInput.text.length
        val ss = s.coerceIn(0, textLen)
        val ee = e.coerceIn(0, textLen)
        if (ee <= ss) return@Canvas
        val maxLine = (layout.lineCount - 1).coerceAtLeast(0)
        val firstLine = layout.getLineForVerticalPosition(
            (-relTop).coerceAtLeast(0f),
        ).coerceIn(0, maxLine)
        val lastLine = layout.getLineForVerticalPosition(
            size.height - relTop,
        ).coerceIn(firstLine, maxLine)
        val visStart = maxOf(ss, layout.getLineStart(firstLine))
        val visEnd = minOf(ee, layout.getLineEnd(lastLine))
        if (visEnd <= visStart) return@Canvas
        val path = layout.getPathForRange(visStart, visEnd)
        translate(left = relLeft, top = relTop) {
            drawPath(path = path, color = color)
        }
    }
}
