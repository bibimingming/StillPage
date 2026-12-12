package com.stillpage.core.domain

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** 自动备份保留策略（SP-0604）。 */
data class BackupRetentionPolicy(
    val maxPerChapter: Int = DEFAULT_MAX_PER_CHAPTER,
    val maxTotalBytes: Long = DEFAULT_MAX_TOTAL_BYTES,
) {
    companion object {
        const val DEFAULT_MAX_PER_CHAPTER = 10
        const val DEFAULT_MAX_TOTAL_BYTES = 50L * 1024 * 1024
    }
}

/** 自动备份结果。 */
sealed interface BackupResult {
    data class Created(val path: String) : BackupResult
    data class Failed(val message: String) : BackupResult
}

/**
 * 自动备份服务（SP-0604）。
 *
 * 保存成功后把版本写入 `backups/automatic/<chapter_id>/<timestamp>.txt`；
 * 按数量与空间上限清理最旧备份；备份失败只返回失败，不影响正文保存。
 */
class AutoBackupService(
    private val access: ProjectFileAccess,
    private val policy: BackupRetentionPolicy = BackupRetentionPolicy(),
) {
    private val timestampFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH-mm-ss-SSS").withZone(ZoneOffset.UTC)

    fun backup(
        folder: String,
        chapterId: ChapterId,
        content: String,
        now: Instant = Instant.now(),
    ): BackupResult {
        val directory = "$folder/backups/automatic/${chapterId.value}"
        return try {
            ensureDirectory(directory)
            val path = "$directory/${timestampFormatter.format(now)}.txt"
            when (val written = access.writeText(path, content)) {
                is FileAccessResult.Failure -> BackupResult.Failed(describe(written.error))
                is FileAccessResult.Success -> {
                    trim(directory)
                    BackupResult.Created(path)
                }
            }
        } catch (error: Exception) {
            BackupResult.Failed(error.message ?: "备份失败")
        }
    }

    private fun ensureDirectory(path: String) {
        if (access.exists(path)) return
        val parent = path.substringBeforeLast('/', missingDelimiterValue = "")
        if (parent.isNotEmpty()) ensureDirectory(parent)
        when (val created = access.createDirectory(path)) {
            is FileAccessResult.Success -> Unit
            is FileAccessResult.Failure -> {
                // 并发创建时已存在可接受，其余失败上抛。
                if (!access.exists(path)) {
                    throw IllegalStateException(describe(created.error))
                }
            }
        }
    }

    private fun trim(directory: String) {
        val entries = when (val listed = access.list(directory)) {
            is FileAccessResult.Success -> listed.value.filter { !it.isDirectory }.sortedBy { it.path }
            is FileAccessResult.Failure -> return
        }
        if (entries.isEmpty()) return

        val overflow = entries.dropLast(policy.maxPerChapter).toMutableList()
        var kept = entries.takeLast(policy.maxPerChapter)
        var totalBytes = kept.sumOf { sizeOf(it.path) }
        while (totalBytes > policy.maxTotalBytes && kept.isNotEmpty()) {
            val oldest = kept.first()
            overflow += oldest
            totalBytes -= sizeOf(oldest.path)
            kept = kept.drop(1)
        }
        overflow.forEach { access.delete(it.path) }
    }

    private fun sizeOf(path: String): Long =
        (access.readBytes(path) as? FileAccessResult.Success)?.value?.size?.toLong() ?: 0L

    private fun describe(error: FileAccessError): String = when (error) {
        is FileAccessError.NotFound -> "路径不存在：${error.path}"
        is FileAccessError.PermissionDenied -> "权限被拒绝：${error.message}"
        is FileAccessError.Unsupported -> "不支持的操作：${error.operation}"
        is FileAccessError.IoError -> "读写失败：${error.message}"
    }
}
