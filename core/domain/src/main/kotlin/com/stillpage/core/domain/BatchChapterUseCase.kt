package com.stillpage.core.domain

/** 批量操作结果（SP-0703）。 */
data class BatchResult(
    val succeeded: List<String>,
    val failed: Map<String, String>,
) {
    val isFullySuccessful: Boolean get() = failed.isEmpty()
}

/**
 * 章节批量操作（SP-0703）。
 *
 * - 元数据一次性写入；
 * - 批量删除：文件删除失败只记录该章节，其余继续，不静默丢文件；
 * - 批量移动：跨卷时原卷与目标卷都重排为连续 order。
 */
class BatchChapterUseCase(private val access: ProjectFileAccess) {

    private val safeWrite = SafeWriteStrategy(access)

    fun deleteChapters(folder: String, chapterIds: List<String>): BatchResult =
        synchronized(ChapterManager.metadataLock) {
        if (chapterIds.isEmpty()) return@synchronized BatchResult(emptyList(), emptyMap())
        val metadata = readMetadata(folder)
            ?: return BatchResult(emptyList(), chapterIds.associateWith { "无法读取 project.json" })

        val failed = mutableMapOf<String, String>()
        chapterIds
            .filter { id -> metadata.chapters.none { it.id == id } }
            .forEach { failed[it] = "章节不存在" }
        val existing = metadata.chapters.filter { it.id in chapterIds }
        if (existing.isEmpty()) return BatchResult(emptyList(), failed)

        val updated = metadata.copy(chapters = metadata.chapters.filter { it.id !in chapterIds })
        if (!writeMetadata(folder, updated)) {
            existing.forEach { failed[it.id] = "写入元数据失败" }
            return BatchResult(emptyList(), failed)
        }

        val succeeded = mutableListOf<String>()
        existing.forEach { chapter ->
            when (val deleted = access.delete("$folder/${chapter.file}")) {
                is FileAccessResult.Success -> succeeded += chapter.id
                is FileAccessResult.Failure -> if (deleted.error is FileAccessError.NotFound) {
                    // 文件本来就不存在：删除目标已达成，按成功处理。
                    succeeded += chapter.id
                } else {
                    failed[chapter.id] = "正文删除失败：${describe(deleted.error)}"
                }
            }
        }
        return@synchronized BatchResult(succeeded, failed)
    }

    fun moveChapters(
        folder: String,
        chapterIds: List<String>,
        targetVolumeId: String?,
    ): BatchResult = synchronized(ChapterManager.metadataLock) {
        if (chapterIds.isEmpty()) return@synchronized BatchResult(emptyList(), emptyMap())
        val metadata = readMetadata(folder)
            ?: return BatchResult(emptyList(), chapterIds.associateWith { "无法读取 project.json" })
        if (targetVolumeId != null && metadata.volumes.none { it.id == targetVolumeId }) {
            return BatchResult(emptyList(), chapterIds.associateWith { "目标卷不存在" })
        }

        val failed = mutableMapOf<String, String>()
        chapterIds
            .filter { id -> metadata.chapters.none { it.id == id } }
            .forEach { failed[it] = "章节不存在" }
        val existing = metadata.chapters.filter { it.id in chapterIds }
        if (existing.isEmpty()) return BatchResult(emptyList(), failed)

        val others = metadata.chapters.filter { it.id !in chapterIds }
        val targetOthers = others.filter { it.volumeId == targetVolumeId }.sortedBy { it.order }
        val moved = existing.sortedBy { it.order }.map { it.copy(volumeId = targetVolumeId) }
        val reordered = (targetOthers + moved).mapIndexed { index, ref -> ref.copy(order = index) }

        val oldVolumeIds = existing.mapNotNull { it.volumeId }.filter { it != targetVolumeId }.distinct()
        val renumberedOld = oldVolumeIds.flatMap { volumeId ->
            others.filter { it.volumeId == volumeId }
                .sortedBy { it.order }
                .mapIndexed { index, ref -> ref.copy(order = index) }
        }
        val rest = others.filter { ref ->
            ref.volumeId != targetVolumeId && oldVolumeIds.none { it == ref.volumeId }
        }

        val updated = metadata.copy(chapters = rest + renumberedOld + reordered)
        return@synchronized if (writeMetadata(folder, updated)) {
            BatchResult(existing.map { it.id }, failed)
        } else {
            existing.forEach { failed[it.id] = "写入元数据失败" }
            BatchResult(emptyList(), failed)
        }
    }

    private fun readMetadata(folder: String): ProjectMetadata? {
        val text = (access.readText("$folder/project.json") as? FileAccessResult.Success)?.value
            ?: return null
        return when (val parsed = ProjectMetadataParser.parse(text)) {
            is ProjectMetadataResult.Success -> parsed.metadata
            is ProjectMetadataResult.Failure -> null
        }
    }

    private fun writeMetadata(folder: String, metadata: ProjectMetadata): Boolean {
        val json = runCatching { ProjectMetadataCodec.encode(metadata) }.getOrNull() ?: return false
        return safeWrite.writeText("$folder/project.json", json) is FileAccessResult.Success
    }

    private fun describe(error: FileAccessError): String = when (error) {
        is FileAccessError.NotFound -> "路径不存在：${error.path}"
        is FileAccessError.PermissionDenied -> "权限被拒绝：${error.message}"
        is FileAccessError.Unsupported -> "不支持的操作：${error.operation}"
        is FileAccessError.IoError -> "读写失败：${error.message}"
    }
}
