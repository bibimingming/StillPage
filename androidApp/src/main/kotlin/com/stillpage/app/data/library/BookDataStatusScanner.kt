package com.stillpage.app.data.library

import android.content.Context
import com.stillpage.core.domain.ChapterManager
import com.stillpage.core.domain.FileAccessError
import com.stillpage.core.domain.FileAccessResult
import com.stillpage.core.domain.LibraryProject
import com.stillpage.core.domain.ProjectFileAccess
import com.stillpage.core.domain.SnapshotRepository
import com.stillpage.core.domain.WordCount
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 单本书的数据状态（只读扫描，不修改任何文件）。 */
data class BookDataStatus(
    val folder: String,
    val title: String,
    val chapterCount: Int,
    val wordCount: Int,
    /** 正文文件实际存在的数量（含空文件）。 */
    val chapterFileCount: Int,
    val missingChapterFiles: Int,
    val emptyChapterFiles: Int,
    val chapterBytes: Long,
    val snapshotCount: Int,
    val corruptedSnapshotCount: Int,
    val recentSnapshotAt: Instant?,
    /** 有自动备份的章节数。 */
    val autoBackupChapters: Int,
    /** 自动备份文件总数。 */
    val autoBackupFiles: Int,
    /** 最近一次自动备份的显示时间（如 12-15 15:30），无则为 null。 */
    val recentAutoBackupLabel: String?,
    /** chapters/ 下残留的安全写入备份文件（*.bak.txt）数量。 */
    val residualBackupFiles: Int,
    val updatedAt: Instant?,
    /** 读取该书的元数据失败时的错误信息。 */
    val error: String? = null,
) {
    /** 数据状态是否有需要用户注意的地方。 */
    val hasIssues: Boolean
        get() = error != null || missingChapterFiles > 0 || emptyChapterFiles > 0 ||
            corruptedSnapshotCount > 0 || residualBackupFiles > 0

    /** 一行数据状态摘要。 */
    val statusSummary: String
        get() {
            error?.let { return "读取失败：$it" }
            val issues = buildList {
                if (missingChapterFiles > 0) add("缺失正文 $missingChapterFiles 个")
                if (emptyChapterFiles > 0) add("空章节 $emptyChapterFiles 个")
                if (corruptedSnapshotCount > 0) add("损坏快照 $corruptedSnapshotCount 个")
                if (residualBackupFiles > 0) add("残留备份文件 $residualBackupFiles 个")
            }
            return if (issues.isEmpty()) "正常" else "需注意（${issues.joinToString("、")}）"
        }
}

/** 书库整体扫描结果。 */
data class LibraryDataStatus(
    val readableRoot: String,
    val books: List<BookDataStatus>,
    val problems: List<String>,
)

/**
 * 扫描小说库，汇总每本书的数据状态，供「设置 - 存储」展示。
 *
 * 只读（list / readBytes / readText），不创建、不修改、不删除任何文件。
 * 单本书读取失败不影响其他书。
 */
class BookDataStatusScanner(private val context: Context) {

    suspend fun scan(): LibraryDataStatus {
        val rootRepository = LibraryRootRepository(context)
        val rootUri = rootRepository.savedRoot()
        val readableRoot = rootUri?.let { rootRepository.readablePath(it) } ?: ""
        val access = rootRepository.openFileAccess()
            ?: return LibraryDataStatus(
                readableRoot = readableRoot,
                books = emptyList(),
                problems = listOf("尚未选择小说库目录"),
            )
        return withContext(Dispatchers.IO) {
            val scan = LibraryScanner(access).scan()
            val books = scan.projects.map { project -> scanBook(access, project) }
            LibraryDataStatus(readableRoot, books, scan.problems)
        }
    }

    private fun scanBook(access: ProjectFileAccess, project: LibraryProject): BookDataStatus {
        val folder = project.folder
        val metadata = runCatching { ChapterManager(access).readMetadata(folder) }.getOrNull()
        val chapters = metadata?.chapters.orEmpty()

        var wordCount = 0
        var existingFiles = 0
        var missingFiles = 0
        var emptyFiles = 0
        var chapterBytes = 0L
        for (chapter in chapters) {
            val path = "$folder/${chapter.file}"
            when (val read = access.readBytes(path)) {
                is FileAccessResult.Success -> {
                    existingFiles++
                    val bytes = read.value
                    chapterBytes += bytes.size
                    if (bytes.isEmpty()) {
                        emptyFiles++
                    } else {
                        val text = runCatching {
                            bytes.toString(Charsets.UTF_8)
                        }.getOrDefault("")
                        wordCount += WordCount.count(text)
                    }
                }
                is FileAccessResult.Failure -> {
                    if (read.error is FileAccessError.NotFound) {
                        missingFiles++
                    } else {
                        missingFiles++
                    }
                }
            }
        }

        // 手动快照（独立于自动备份）。
        val snapshots = runCatching { SnapshotRepository(access).list(folder) }
            .getOrDefault(emptyList())
        val corruptedSnapshots = snapshots.count { it.corrupted }
        val recentSnapshot = snapshots.mapNotNull { it.createdAt }.maxOrNull()

        // 自动备份：backups/automatic/<chapterId>/<timestamp>.txt
        var autoChapters = 0
        var autoFiles = 0
        var recentAuto: String? = null
        var recentAutoSort: String? = null
        val autoDir = "$folder/backups/automatic"
        (access.list(autoDir) as? FileAccessResult.Success)?.value
            ?.filter { it.isDirectory }
            ?.forEach { dir ->
                val files = (access.list(dir.path) as? FileAccessResult.Success)
                    ?.value
                    ?.filter { !it.isDirectory }
                    .orEmpty()
                if (files.isNotEmpty()) {
                    autoChapters++
                    autoFiles += files.size
                    files.forEach { file ->
                        val base = file.path.substringAfterLast('/').removeSuffix(".txt")
                        if (base.length >= 16 && (recentAutoSort == null || base > recentAutoSort!!)) {
                            recentAutoSort = base
                            recentAuto = autoBackupLabel(base + ".txt")
                        }
                    }
                }
            }

        // 安全写入残留备份（*.bak.txt）。
        var residual = 0
        (access.list("$folder/chapters") as? FileAccessResult.Success)?.value
            ?.forEach { entry ->
                if (!entry.isDirectory && entry.path.endsWith(".bak.txt")) residual++
            }

        return BookDataStatus(
            folder = folder,
            title = project.title,
            chapterCount = chapters.size,
            wordCount = wordCount,
            chapterFileCount = existingFiles,
            missingChapterFiles = missingFiles,
            emptyChapterFiles = emptyFiles,
            chapterBytes = chapterBytes,
            snapshotCount = snapshots.size,
            corruptedSnapshotCount = corruptedSnapshots,
            recentSnapshotAt = recentSnapshot,
            autoBackupChapters = autoChapters,
            autoBackupFiles = autoFiles,
            recentAutoBackupLabel = recentAuto,
            residualBackupFiles = residual,
            updatedAt = project.updatedAt,
            error = if (metadata == null) "无法读取 project.json" else null,
        )
    }

    /** 从 `2026-12-15T15-30-14-299.txt` 提取 `12-15 15:30`。 */
    private fun autoBackupLabel(fileName: String): String? {
        val base = fileName.removeSuffix(".txt")
        if (base.length < 16) return null
        val date = base.substring(0, 10)
        val time = base.substring(11, 16).replace('-', ':')
        if (date.length != 10 || time.length != 5) return null
        return "${date.substring(5)} $time"
    }
}
