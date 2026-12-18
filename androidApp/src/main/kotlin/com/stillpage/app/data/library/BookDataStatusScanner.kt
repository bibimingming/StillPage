package com.stillpage.app.data.library

import android.content.Context
import com.stillpage.app.data.prefs.AppPreferences
import com.stillpage.core.domain.ChapterManager
import com.stillpage.core.domain.FileAccessResult
import com.stillpage.core.domain.LibraryProject
import com.stillpage.core.domain.ProjectFileAccess
import com.stillpage.core.domain.SnapshotRepository
import com.stillpage.core.domain.WordCount
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/** 单本书的数据状态（只读扫描，不修改任何文件）。 */
data class BookDataStatus(
    val folder: String,
    val title: String,
    val chapterCount: Int,
    val wordCount: Int,
    /** 元数据里有、但 chapters 目录中不存在的正文文件数量。 */
    val missingChapterFiles: Int,
    val snapshotCount: Int,
    val corruptedSnapshotCount: Int,
    val autoBackupChapters: Int,
    val autoBackupFiles: Int,
    /** chapters/ 下残留的安全写入备份文件（*.bak.txt）数量。 */
    val residualBackupFiles: Int,
    val updatedAt: Instant?,
    /** 读取该书的元数据失败时的错误信息。 */
    val error: String? = null,
) {
    /** 数据状态是否有需要用户注意的地方。 */
    val hasIssues: Boolean
        get() = error != null || missingChapterFiles > 0 ||
            corruptedSnapshotCount > 0 || residualBackupFiles > 0

    /** 一行数据状态摘要。 */
    val statusSummary: String
        get() {
            error?.let { return "读取失败" }
            val issues = buildList {
                if (missingChapterFiles > 0) add("缺失正文 $missingChapterFiles 个")
                if (corruptedSnapshotCount > 0) add("损坏快照 $corruptedSnapshotCount 个")
                if (residualBackupFiles > 0) add("残留备份文件 $residualBackupFiles 个")
            }
            return if (issues.isEmpty()) "正常" else "注意：${issues.joinToString("、")}"
        }
}

/** 书库整体扫描结果。 */
data class LibraryDataStatus(
    val readableRoot: String,
    val books: List<BookDataStatus>,
    val problems: List<String>,
)

/** 进程内扫描结果缓存：再次进入存储页直接显示，点「重新扫描」才重扫。 */
object BookDataStatusCache {
    @Volatile
    var root: String? = null

    @Volatile
    var status: LibraryDataStatus? = null
}

/**
 * 扫描小说库，汇总每本书的数据状态，供「设置 - 存储」展示。
 *
 * 只读（list / readText），不创建、不修改、不删除任何文件。
 * 速度优化：存在性检查只列一次 chapters 目录；字数优先取章节字数缓存；
 * 各书并行扫描；结果进程内缓存。
 */
class BookDataStatusScanner(private val context: Context) {

    suspend fun scan(force: Boolean = false): LibraryDataStatus {
        val rootRepository = LibraryRootRepository(context)
        val rootUri = rootRepository.savedRoot()
        val readableRoot = rootUri?.let { rootRepository.readablePath(it) } ?: ""
        if (!force) {
            BookDataStatusCache.status?.let { cached ->
                if (BookDataStatusCache.root == readableRoot) return cached
            }
        }
        val access = rootRepository.openFileAccess()
        if (access == null) {
            return LibraryDataStatus(
                readableRoot = readableRoot,
                books = emptyList(),
                problems = listOf("尚未选择小说库目录"),
            ).also {
                BookDataStatusCache.root = readableRoot
                BookDataStatusCache.status = it
            }
        }
        val wordsCache = runCatching {
            AppPreferences.getChapterWordsMap(context)
        }.getOrDefault(emptyMap())
        val result = withContext(Dispatchers.IO) {
            val scan = LibraryScanner(access).scan()
            val books = coroutineScope {
                scan.projects.map { project ->
                    async { scanBook(access, project, wordsCache) }
                }.awaitAll()
            }
            LibraryDataStatus(readableRoot, books, scan.problems)
        }
        BookDataStatusCache.root = readableRoot
        BookDataStatusCache.status = result
        return result
    }

    private fun scanBook(
        access: ProjectFileAccess,
        project: LibraryProject,
        wordsCache: Map<String, Int>,
    ): BookDataStatus {
        val folder = project.folder
        val metadata = runCatching { ChapterManager(access).readMetadata(folder) }.getOrNull()
        val chapters = metadata?.chapters.orEmpty()

        // chapters 目录只列一次：得到存在的正文文件名与残留备份文件数。
        val existingNames = (access.list("$folder/chapters") as? FileAccessResult.Success)?.value
            ?.filter { !it.isDirectory }
            ?.map { it.path.substringAfterLast('/') }
            ?.toSet()
            .orEmpty()
        val missingFiles = chapters.count { chapter ->
            chapter.file.substringAfterLast('/') !in existingNames
        }
        val residual = existingNames.count { it.endsWith(".bak.txt") }

        // 字数：优先用章节字数缓存（秒读）；缓存不全时回退读正文计算。
        val cacheComplete = chapters.isNotEmpty() &&
            chapters.all { wordsCache.containsKey(it.id) }
        val wordCount = when {
            chapters.isEmpty() -> 0
            cacheComplete -> chapters.sumOf { wordsCache[it.id] ?: 0 }
            else -> chapters.sumOf { chapter ->
                if (chapter.file.substringAfterLast('/') !in existingNames) {
                    0
                } else {
                    (access.readText("$folder/${chapter.file}") as? FileAccessResult.Success)
                        ?.value?.let { WordCount.count(it) } ?: 0
                }
            }
        }

        // 手动快照（独立于自动备份）。
        val snapshots = runCatching { SnapshotRepository(access).list(folder) }
            .getOrDefault(emptyList())
        val corruptedSnapshots = snapshots.count { it.corrupted }

        // 自动备份：backups/automatic/<chapterId>/*.txt
        var autoChapters = 0
        var autoFiles = 0
        val autoDir = "$folder/backups/automatic"
        (access.list(autoDir) as? FileAccessResult.Success)?.value
            ?.filter { it.isDirectory }
            ?.forEach { dir ->
                val files = (access.list(dir.path) as? FileAccessResult.Success)
                    ?.value
                    ?.count { !it.isDirectory }
                    ?: 0
                if (files > 0) {
                    autoChapters++
                    autoFiles += files
                }
            }

        return BookDataStatus(
            folder = folder,
            title = project.title,
            chapterCount = chapters.size,
            wordCount = wordCount,
            missingChapterFiles = missingFiles,
            snapshotCount = snapshots.size,
            corruptedSnapshotCount = corruptedSnapshots,
            autoBackupChapters = autoChapters,
            autoBackupFiles = autoFiles,
            residualBackupFiles = residual,
            updatedAt = project.updatedAt,
            error = if (metadata == null) "无法读取 project.json" else null,
        )
    }
}
