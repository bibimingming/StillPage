package com.stillpage.app.presentation.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stillpage.app.data.library.LibraryRootRepository
import com.stillpage.app.data.library.LibraryScanner
import com.stillpage.core.domain.ChapterManager
import com.stillpage.app.presentation.home.FunctionMenu
import com.stillpage.app.presentation.home.StillpageTopBar
import com.stillpage.app.presentation.home.softShadow
import com.stillpage.core.domain.LibraryProject
import com.stillpage.core.domain.WordCountRepository
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 书库页卡片数据。 */
private data class LibraryCard(
    val project: LibraryProject,
    val wordCount: Int,
    val chapterCount: Int,
    val createdDays: Long,
)

/** 书库页：概念图中的作品卡片列表（含入场动画）。 */
@Composable
fun LibraryScreenV2(
    onOpenEditor: (String) -> Unit,
    onOpenHome: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenStatistics: () -> Unit = {},
    onOpenSnapshots: () -> Unit = {},
    initialCreateDialog: Boolean = false,
    onOpenChapter: (String, String) -> Unit = { _, _ -> },
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val rootRepository = remember { LibraryRootRepository(context) }
    val scope = rememberCoroutineScope()

    var cards by remember { mutableStateOf<List<LibraryCard>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var importDone by remember { mutableStateOf(0) }
    var importTotal by remember { mutableStateOf(0) }
    var newBookTitle by remember { mutableStateOf("") }
    var actionCard by remember { mutableStateOf<LibraryCard?>(null) }

    // 来自编辑器「创建新书」时自动打开创建对话框。
    LaunchedEffect(initialCreateDialog) {
        if (initialCreateDialog) showCreateDialog = true
    }
    var renameCard by remember { mutableStateOf<LibraryCard?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deleteCard by remember { mutableStateOf<LibraryCard?>(null) }
    var visibleCount by remember { mutableStateOf(0) }
    var hasRoot by remember { mutableStateOf(true) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        android.util.Log.d("Stillpage", "导入: launcher 回调 uri=$uri")
        if (uri == null) {
            android.widget.Toast.makeText(
                context, "未选择文件", android.widget.Toast.LENGTH_SHORT,
            ).show()
        } else {
            scope.launch {
                val access = rootRepository.openFileAccess() ?: return@launch
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)
                            ?.bufferedReader()?.use { it.readText() }
                    }.onFailure {
                        android.util.Log.w("Stillpage", "导入: 读取失败", it)
                    }.getOrNull()
                }
                if (text == null) {
                    android.widget.Toast.makeText(
                        context, "无法读取文件", android.widget.Toast.LENGTH_SHORT,
                    ).show()
                    return@launch
                }
                android.util.Log.d("Stillpage", "导入: 读取 ${text.length} 字符")
                val chapters = withContext(Dispatchers.IO) {
                    com.stillpage.core.domain.TxtChapterParser.parse(text)
                }
                importTotal = chapters.size
                importDone = 0
                importing = true
                android.util.Log.d("Stillpage", "导入: 解析 ${chapters.size} 章")
                if (chapters.isEmpty()) {
                    android.widget.Toast.makeText(
                        context, "未识别到章节内容", android.widget.Toast.LENGTH_SHORT,
                    ).show()
                    return@launch
                }
                val name = withContext(Dispatchers.IO) {
                    runCatching {
                        val index = context.contentResolver
                            .query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                        var displayName = "导入的书"
                        index?.use {
                            if (it.moveToFirst()) {
                                displayName = it.getString(0)
                            }
                        }
                        displayName.substringBeforeLast('.')
                    }.getOrDefault("导入的书")
                }
                // 同名允许导入：目录名冲突时 ProjectCreator 会自动加序号。
                val created = withContext(Dispatchers.IO) {
                    com.stillpage.app.data.library.ProjectCreator(access).create(name)
                }.getOrNull()
                if (created == null) {
                    android.widget.Toast.makeText(
                        context, "创建项目失败", android.widget.Toast.LENGTH_SHORT,
                    ).show()
                    return@launch
                }
                val folder = created.folder
                withContext(Dispatchers.IO) {
                    val manager = com.stillpage.core.domain.ChapterManager(access)
                    val contentRepository = com.stillpage.core.domain.ChapterContentRepository(access)
                    val metadata = manager.readMetadata(folder) ?: return@withContext
                    // 批量构建章节（一次写 project.json，避免逐章读写）。
                    val refs = chapters.mapIndexed { index, chapter ->
                        val id = java.util.UUID.randomUUID().toString()
                        com.stillpage.core.domain.ChapterRef(
                            id = id,
                            title = chapter.title,
                            order = index,
                            file = "chapters/$id.txt",
                        )
                    }
                    val updated = metadata.copy(chapters = refs)
                    // 确保 chapters 目录存在（否则正文写入失败）。
                    val chaptersDir = "$folder/chapters"
                    if (!access.exists(chaptersDir)) {
                        access.createDirectory(chaptersDir)
                    }
                    val metaWrite = access.writeText(
                        "$folder/project.json",
                        com.stillpage.core.domain.ProjectMetadataCodec.encode(updated),
                    )
                    if (metaWrite is com.stillpage.core.domain.FileAccessResult.Failure) {
                        android.util.Log.w("Stillpage", "导入写入元数据失败")
                    }
                    // 并行写正文（限制并发 4，SAF 写盘提速）。
                    val ioDispatcher = Dispatchers.IO.limitedParallelism(4)
                    val writeResults = kotlinx.coroutines.withContext(ioDispatcher) {
                        kotlinx.coroutines.coroutineScope {
                            chapters.mapIndexed { index, chapter ->
                                async {
                                    val ref = refs[index]
                                    val cid = com.stillpage.core.domain.ChapterId
                                        .fromPersisted(ref.id)
                                    val ok = if (cid != null) {
                                        (contentRepository.write(folder, cid, chapter.content)
                                            is com.stillpage.core.domain.ChapterTextResult.Success)
                                    } else {
                                        false
                                    }
                                    withContext(Dispatchers.Main) {
                                        importDone = index + 1
                                    }
                                    Triple(ok, ref.id, chapter.content)
                                }
                            }.awaitAll()
                        }
                    }
                    // 任一章节写入失败：回滚（删除半成品项目）并明确报错。
                    if (writeResults.any { !it.first }) {
                        // 回滚结果必须检查：删除失败时半成品项目仍残留在书库，不能提示「已回滚」。
                        val rollback = runCatching { access.delete(folder) }
                        val rolledBack = when (rollback.getOrNull()) {
                            is com.stillpage.core.domain.FileAccessResult.Success -> true
                            else -> false
                        }
                        if (!rolledBack) {
                            android.util.Log.w(
                                "Stillpage",
                                "导入: 回滚删除半成品项目失败 folder=$folder result=$rollback",
                            )
                        }
                        withContext(Dispatchers.Main) {
                            importing = false
                            android.widget.Toast.makeText(
                                context,
                                if (rolledBack) {
                                    "导入失败：部分章节写入失败，已回滚"
                                } else {
                                    "导入失败，回滚未完成：半成品项目仍残留，请在文件管理中手动删除「$folder」"
                                },
                                android.widget.Toast.LENGTH_LONG,
                            ).show()
                        }
                        return@withContext
                    }
                    val wordsList = writeResults.map { (_, id, content) ->
                        id to com.stillpage.core.domain.WordCount.count(content)
                    }
                    var totalWords = 0
                    val wordsBatch = mutableMapOf<String, Int>()
                    wordsList.forEach { (id, words) ->
                        totalWords += words
                        wordsBatch[id] = words
                    }
                    // 一次 DataStore 写入全部章节字数（避免逐章写）。
                    runCatching {
                        com.stillpage.app.data.prefs.AppPreferences.setChapterWordsBatch(
                            context, wordsBatch,
                        )
                    }
                    runCatching {
                        com.stillpage.app.data.prefs.AppPreferences.setProjectStatsCache(
                            context, created.projectId.value, totalWords, refs.size, 0,
                        )
                    }
                    // 新项目目录缓存（避免打开旧项目缓存）。
                    com.stillpage.app.presentation.editor.EditorCache.remember(created.projectId.value, folder, updated)
                }
                runCatching {
                    com.stillpage.app.data.prefs.AppPreferences.setRecentProject(
                        context,
                        created.projectId.value,
                        java.time.Instant.now().toString(),
                        folder,
                    )
                    val firstId = withContext(Dispatchers.IO) {
                        com.stillpage.core.domain.ChapterManager(access)
                            .readMetadata(folder)?.chapters?.firstOrNull()?.id
                    }
                    if (firstId != null) {
                        com.stillpage.app.data.prefs.AppPreferences.setLastChapterId(
                            context, created.projectId.value, firstId,
                        )
                    }
                }
                importing = false
                android.util.Log.d("Stillpage", "导入: 完成 folder=${created.folder}")
                cards = loadCards(context, rootRepository)
                android.widget.Toast.makeText(
                    context,
                    "已导入「$name」（${chapters.size} 章）",
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
                onOpenEditor(created.projectId.value)
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            scope.launch {
                rootRepository.saveRoot(uri)
                loadCards(context, rootRepository).also {
                    cards = it
                    hasRoot = true
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val access = rootRepository.openFileAccess()
        if (access == null) {
            hasRoot = false
            loading = false
            return@LaunchedEffect
        }
        val loaded = loadCards(context, rootRepository)
        // 按「最近打开」降序；从未打开过的排在后面（按更新时间）。
        val opened = com.stillpage.app.data.prefs.AppPreferences.getProjectOpenedMap(context)
        cards = loaded.sortedWith(
            compareByDescending<LibraryCard> { opened[it.project.projectId.value] ?: "" }
                .thenByDescending { it.project.updatedAt },
        )
        loading = false
        // 字数后台填充：优先读章节字数缓存（快），缺失才计算并回填。
        val wordsCache = withContext(Dispatchers.IO) {
            runCatching {
                com.stillpage.app.data.prefs.AppPreferences.getChapterWordsMap(context)
            }.getOrDefault(emptyMap<kotlin.String, kotlin.Int>())
        }
        android.util.Log.d("Stillpage", "书库加载: cards=${cards.size}")
        // 快照当前列表：后台填充期间列表可能被删除/重排，更新时按项目 ID 匹配。
        val initialCards = cards
        for (card in initialCards) {
            val computed = withContext(Dispatchers.IO) {
                val metadata = ChapterManager(access).readMetadata(card.project.folder)
                    ?: return@withContext 0
                if (metadata.chapters.isNotEmpty() &&
                    metadata.chapters.all { wordsCache.containsKey(it.id) }
                ) {
                    metadata.chapters.sumOf { wordsCache[it.id] ?: 0 }
                } else {
                    val counted = WordCountRepository(access)
                        .countProject(card.project.folder, metadata)
                    runCatching {
                        counted.byChapter.forEach { (cid, words) ->
                            com.stillpage.app.data.prefs.AppPreferences
                                .setChapterWords(context, cid, words)
                        }
                    }
                    counted.total
                }
            }
            val targetId = card.project.projectId.value
            cards = cards.map { item ->
                if (item.project.projectId.value == targetId) {
                    item.copy(wordCount = computed)
                } else {
                    item
                }
            }
        }
    }

    // 卡片逐个淡入：只在数量变化时执行（字数填充、排序不重复播放）。
    var lastCardCount by remember { mutableStateOf(0) }
    LaunchedEffect(cards.size) {
        val newSize = cards.size
        if (newSize < lastCardCount) {
            // 删除（数量减少）：不重播渐显，立即全部可见（无论当时渐显到第几张）。
            visibleCount = newSize
            lastCardCount = newSize
            return@LaunchedEffect
        }
        lastCardCount = newSize
        // 首次加载或新增：逐条渐显。
        repeat(newSize) { index ->
            delay(45)
            visibleCount = index + 1
        }
    }

    val plusRotation by animateFloatAsState(
        targetValue = if (menuExpanded) 45f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "plusRotation",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            StillpageTopBar(
                onLeftMenu = { onOpenHome() },
                onChapterMenu = { /* 章节目录占位 */ },
            )

            when {
                loading -> Text(
                    "正在读取书库…",
                    modifier = Modifier.padding(24.dp),
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                !hasRoot -> Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            "还没有选择小说库目录",
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            "点击选择目录",
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { picker.launch(null) }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }

                else -> LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 24.dp,
                        end = 24.dp,
                        top = 8.dp,
                        bottom = 120.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (cards.isEmpty()) {
                        item {
                            Text(
                                "还没有作品，点击右下角加号创建",
                                modifier = Modifier.padding(top = 48.dp),
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(cards) { card ->
                        AnimatedVisibility(
                            visible = cards.indexOf(card) < visibleCount,
                            enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 6 },
                        ) {
                            LibraryCardRow(
                                card = card,
                                onClick = {
                                    val now = java.time.Instant.now().toString()
                                    scope.launch {
                                        com.stillpage.app.data.prefs.AppPreferences.setRecentProject(
                                            context,
                                            card.project.projectId.value,
                                            now,
                                            card.project.folder,
                                        )
                                        com.stillpage.app.data.prefs.AppPreferences.setProjectOpened(
                                            context,
                                            card.project.projectId.value,
                                            now,
                                        )
                                    }
                                    android.util.Log.d(
                                        "Stillpage",
                                        "书库点击: title=${card.project.title} id=${card.project.projectId.value}",
                                    )
                                    onOpenEditor(card.project.projectId.value)
                                },
                                onLongClick = { actionCard = card },
                            )
                        }
                    }
                }
            }
        }

        if (menuExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { menuExpanded = false },
            )
        }

        if (menuExpanded) {
            FunctionMenu(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 32.dp, bottom = 108.dp)
                    .softShadow(cornerRadius = 10.dp),
                onSelect = { label ->
                    menuExpanded = false
                    when (label) {
                        "设置" -> onOpenSettings()
                        "统计" -> onOpenStatistics()
                        "快照" -> onOpenSnapshots()
                        "创建新章" -> scope.launch {
                            val access = rootRepository.openFileAccess() ?: return@launch
                            val recentId = com.stillpage.app.data.prefs.AppPreferences
                                .getRecentProjectId(context)
                            val target = cards.firstOrNull {
                                it.project.projectId.value == recentId
                            }
                            if (target == null) {
                                android.widget.Toast.makeText(
                                    context, "请先在编辑器中打开一本书", android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            } else {
                                val result = withContext(Dispatchers.IO) {
                                    ChapterManager(access).createChapter(
                                        target.project.folder,
                                        null,
                                        "新章节",
                                    )
                                }
                                if (result.isSuccess) {
                                    val newChapterId = result.getOrNull()?.id
                                    if (newChapterId != null) {
                                        onOpenChapter(target.project.projectId.value, newChapterId)
                                    } else {
                                        cards = loadCards(context, rootRepository)
                                    }
                                } else {
                                    android.widget.Toast.makeText(
                                        context, "创建章节失败", android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        }
                        "创建新书" -> showCreateDialog = true
                        "导入 TXT" -> importLauncher.launch(arrayOf("text/plain"))
                        else -> Unit
                    }
                },
            )
        }

        // 卡片操作菜单
        actionCard?.let { card ->
            androidx.compose.material3.AlertDialog(
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                titleContentColor = MaterialTheme.colorScheme.onBackground,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                onDismissRequest = { actionCard = null },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        renameCard = card
                        renameDraft = card.project.title
                        actionCard = null
                    }) { Text("重命名") }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        deleteCard = card
                        actionCard = null
                    }) { Text("删除") }
                },
                title = { Text(card.project.title) },
                text = { Text("选择要执行的操作") },
            )
        }

        // 重命名对话框
        renameCard?.let { card ->
            androidx.compose.material3.AlertDialog(
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                titleContentColor = MaterialTheme.colorScheme.onBackground,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                onDismissRequest = { renameCard = null },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        val newTitle = renameDraft.trim()
                        if (newTitle.isEmpty()) return@TextButton
                        scope.launch {
                            val access = rootRepository.openFileAccess() ?: return@launch
                            val result = withContext(Dispatchers.IO) {
                                com.stillpage.app.data.library.ProjectRenamer(access)
                                    .rename(card.project.folder, newTitle)
                            }
                            if (result.isSuccess) {
                                renameCard = null
                                cards = loadCards(context, rootRepository)
                                android.widget.Toast.makeText(
                                    context, "已重命名为「$newTitle」", android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            } else {
                                android.util.Log.w("Stillpage", "重命名失败", result.exceptionOrNull())
                                android.widget.Toast.makeText(
                                    context,
                                    result.exceptionOrNull()?.message ?: "重命名失败",
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    }) { Text("保存") }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { renameCard = null }) {
                        Text("取消")
                    }
                },
                title = { Text("重命名作品") },
                text = {
                    androidx.compose.material3.OutlinedTextField(
                        value = renameDraft,
                        onValueChange = { renameDraft = it },
                        singleLine = true,
                    )
                },
            )
        }

        // 删除确认对话框
        deleteCard?.let { card ->
            androidx.compose.material3.AlertDialog(
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                titleContentColor = MaterialTheme.colorScheme.onBackground,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                onDismissRequest = { deleteCard = null },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        scope.launch {
                            val access = rootRepository.openFileAccess() ?: return@launch
                            // 删除前读取章节 ID：删除后用于清理章节级缓存（读取失败不阻断删除，缓存可重建）。
                            val chapterIds = withContext(Dispatchers.IO) {
                                runCatching {
                                    ChapterManager(access).readMetadata(card.project.folder)
                                        ?.chapters?.map { it.id }.orEmpty()
                                }.getOrDefault(emptyList())
                            }
                            // 删除前先创建保护快照（误删可恢复）；创建失败必须中止删除，不能无保护地删。
                            val protectionError = withContext(Dispatchers.IO) {
                                val protection = runCatching {
                                    com.stillpage.core.domain.SnapshotRepository(access)
                                        .create(card.project.folder, "删除前保护")
                                }
                                when (val snapshot = protection.getOrNull()) {
                                    is com.stillpage.core.domain.SnapshotResult.Created -> null
                                    is com.stillpage.core.domain.SnapshotResult.Failed ->
                                        snapshot.message
                                    null -> protection.exceptionOrNull()?.message ?: "创建快照失败"
                                }
                            }
                            if (protectionError != null) {
                                android.util.Log.w(
                                    "Stillpage",
                                    "删除前保护快照失败，已取消删除：$protectionError",
                                )
                                android.widget.Toast.makeText(
                                    context,
                                    "删除前保护快照失败，已取消删除：$protectionError",
                                    android.widget.Toast.LENGTH_LONG,
                                ).show()
                                return@launch
                            }
                            val result = withContext(Dispatchers.IO) {
                                com.stillpage.app.data.library.ProjectDeleter(access)
                                    .delete(card.project.folder)
                            }
                            if (result.isSuccess) {
                                deleteCard = null
                                // 本地移除（不重新加载：保留其他作品字数、避免列表动画重播）。
                                val deletedId = card.project.projectId.value
                                cards = cards.filterNot { it.project.projectId.value == deletedId }
                                // 清理内存缓存（避免命中已删作品的旧缓存）。
                                com.stillpage.app.presentation.editor.EditorCache.invalidate(deletedId)
                                // 作品已删除：清理派生缓存（正文文件是权威，缓存可重建）。
                                runCatching {
                                    com.stillpage.app.data.prefs.AppPreferences.clearProjectCaches(
                                        context,
                                        deletedId,
                                        chapterIds,
                                    )
                                }.onFailure {
                                    android.util.Log.w("Stillpage", "删除后清理项目缓存失败", it)
                                }
                                android.util.Log.d(
                                    "Stillpage",
                                    "书库删除: 本地移除后 cards=${cards.size} 字数=${cards.map { it.wordCount }}",
                                )
                                android.widget.Toast.makeText(
                                    context, "已删除", android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            } else {
                                android.util.Log.w("Stillpage", "删除失败", result.exceptionOrNull())
                                android.widget.Toast.makeText(
                                    context,
                                    result.exceptionOrNull()?.message ?: "删除失败",
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    }) { Text("删除") }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { deleteCard = null }) {
                        Text("取消")
                    }
                },
                title = { Text("删除作品") },
                text = { Text("「${card.project.title}」将被永久删除，无法恢复。确定吗？") },
            )
        }

        if (importing) {
            androidx.compose.material3.AlertDialog(
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                onDismissRequest = {},
                confirmButton = {},
                title = { Text("正在导入", color = MaterialTheme.colorScheme.onBackground) },
                text = {
                    Text(
                        text = "章节 $importDone / $importTotal",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }

        if (showCreateDialog) {
            androidx.compose.material3.AlertDialog(
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                titleContentColor = MaterialTheme.colorScheme.onBackground,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                onDismissRequest = { showCreateDialog = false },
                confirmButton = {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            val title = newBookTitle.trim()
                            if (title.isEmpty()) return@TextButton
                            scope.launch {
                                val access = rootRepository.openFileAccess() ?: return@launch
                                val result = withContext(Dispatchers.IO) {
                                    com.stillpage.app.data.library.ProjectCreator(access).create(title)
                                }
                                if (result.isSuccess) {
                                    showCreateDialog = false
                                    newBookTitle = ""
                                    cards = loadCards(context, rootRepository)
                                    android.widget.Toast.makeText(
                                        context, "已创建作品「$title」", android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                } else {
                                    android.widget.Toast.makeText(
                                        context,
                                        result.exceptionOrNull()?.message ?: "创建失败",
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        },
                    ) { Text("创建") }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            showCreateDialog = false
                            android.util.Log.d("Stillpage", "导入: 打开文件选择器")
                            importLauncher.launch(arrayOf("text/plain"))
                        },
                    ) { Text("导入 TXT") }
                },
                title = { Text("创建新书") },
                text = {
                    androidx.compose.material3.OutlinedTextField(
                        value = newBookTitle,
                        onValueChange = { newBookTitle = it },
                        singleLine = true,
                        label = { Text("书名") },
                    )
                },
            )
        }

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
            if (menuExpanded) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "关闭",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            } else {
                Box(modifier = Modifier.rotate(plusRotation)) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "功能菜单",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun LibraryCardRow(
    card: LibraryCard,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = card.project.title.take(1),
                fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                fontSize = 34.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        // 文字块与封面方块同高（72dp），四行紧凑均分、行间不留空隙。
        Column(
            modifier = Modifier
                .padding(start = 16.dp)
                .height(72.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = card.project.title,
                fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                fontSize = 18.sp,
                lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "${formatWords(card.wordCount)}字",
                fontSize = 11.sp,
                lineHeight = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "共${card.chapterCount}章",
                fontSize = 11.sp,
                lineHeight = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "已创建${card.createdDays}天",
                fontSize = 11.sp,
                lineHeight = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun formatWords(count: Int): String =
    if (count >= 10000) {
        val wan = count / 10000
        val rest = (count % 10000) / 1000
        if (rest > 0) "${wan}万${rest}千" else "${wan}万"
    } else {
        count.toString()
    }

private suspend fun loadCards(
    context: android.content.Context,
    rootRepository: LibraryRootRepository,
): List<LibraryCard> {
    val access = rootRepository.openFileAccess() ?: return emptyList()
    // 字数缓存预先读取：命中则直接显示，避免列表加载瞬间字数为 0。
    val wordsCache = runCatching {
        com.stillpage.app.data.prefs.AppPreferences.getChapterWordsMap(context)
    }.getOrDefault(emptyMap<kotlin.String, kotlin.Int>())
    return withContext(Dispatchers.IO) {
        val scan = LibraryScanner(access).scan()
        val now = Instant.now()
        val deferred = scan.projects.map { project ->
            async {
                val metadata = ChapterManager(access).readMetadata(project.folder)
                val createdDays = metadata?.createdAt
                    ?.let { runCatching { Instant.parse(it) }.getOrNull() }
                    ?.let { Duration.between(it, now).toDays() }
                    ?: 0L
                val chapters = metadata?.chapters.orEmpty()
                val cachedWords = if (chapters.isNotEmpty() &&
                    chapters.all { wordsCache.containsKey(it.id) }
                ) {
                    chapters.sumOf { wordsCache[it.id] ?: 0 }
                } else {
                    0
                }
                LibraryCard(
                    project = project,
                    wordCount = cachedWords,
                    chapterCount = chapters.size,
                    createdDays = createdDays,
                )
            }
        }
        deferred.awaitAll()
    }
}
