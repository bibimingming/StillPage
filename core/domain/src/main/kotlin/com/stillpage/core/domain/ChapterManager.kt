package com.stillpage.core.domain

/**
 * 卷与章节的基础 CRUD（SP-0701）。
 *
 * - 稳定 ID：章节/卷创建后 ID 不再变化；
 * - 标题只存在 project.json，不写入正文；
 * - 元数据写入走 SafeWriteStrategy（.bak + 校验）；
 * - 所有「读元数据 → 写元数据」修改由进程级锁串行化，避免并发修改互相覆盖；
 * - 删除章节：先移除元数据，再删正文文件；文件删除失败时恢复原元数据并如实返回。
 */
class ChapterManager(private val access: ProjectFileAccess) {

    private val safeWrite = SafeWriteStrategy(access)

    fun createChapter(folder: String, volumeId: String?, title: String): Result<ChapterRef> =
        synchronized(metadataLock) {
            val trimmed = title.trim()
            if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("章节标题不能为空"))
            val snapshot = readSnapshot(folder)
                ?: return Result.failure(IllegalStateException("无法读取 project.json"))
            val metadata = snapshot.metadata
            if (volumeId != null && metadata.volumes.none { it.id == volumeId }) {
                return Result.failure(IllegalArgumentException("卷不存在"))
            }

            // 先确保章节目录存在，再改元数据：目录创建失败时不留下悬空章节记录。
            try {
                ensureDirectory("$folder/chapters")
            } catch (error: IllegalStateException) {
                return Result.failure(IllegalStateException("创建章节目录失败：${error.message}"))
            }

            val order = metadata.chapters
                .filter { it.volumeId == volumeId }
                .maxOfOrNull { it.order }
                ?.plus(1) ?: 0
            val chapterId = ChapterId.generate().value
            val chapter = ChapterRef(
                id = chapterId,
                title = trimmed,
                volumeId = volumeId,
                order = order,
                file = "chapters/$chapterId.txt",
            )
            val updated = metadata.copy(chapters = metadata.chapters + chapter)
            if (!writeMetadata(folder, updated)) {
                return Result.failure(IllegalStateException("写入元数据失败"))
            }
            // 正文走安全写入（临时文件 + 校验）；失败时回滚元数据，并如实报告回滚结果。
            val created = safeWrite.writeText("$folder/${chapter.file}", "")
            if (created is FileAccessResult.Failure) {
                val rolledBack = restoreMetadata(folder, snapshot)
                // 安全写入失败可能留下不完整的正文文件，尽量清理，避免回滚后残留。
                val cleaned = cleanupFile("$folder/${chapter.file}")
                val reason = describe(created.error)
                return when {
                    rolledBack && cleaned -> Result.failure(
                        IllegalStateException("创建章节文件失败，已回滚章节记录：$reason"),
                    )
                    rolledBack -> Result.failure(
                        IllegalStateException(
                            "创建章节文件失败，已回滚章节记录，但残留不完整正文文件 ${chapter.file}：$reason",
                        ),
                    )
                    else -> Result.failure(
                        IllegalStateException(
                            "创建章节文件失败，且回滚章节记录失败：元数据中仍保留章节 ${chapter.id}，" +
                                "正文文件不可用：$reason",
                        ),
                    )
                }
            }
            return Result.success(chapter)
        }

    fun renameChapter(folder: String, chapterId: String, newTitle: String): Result<Unit> =
        synchronized(metadataLock) {
            val trimmed = newTitle.trim()
            if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("章节标题不能为空"))
            val metadata = readMetadata(folder)
                ?: return Result.failure(IllegalStateException("无法读取 project.json"))
            if (metadata.chapters.none { it.id == chapterId }) {
                return Result.failure(IllegalArgumentException("章节不存在"))
            }
            val updated = metadata.copy(
                chapters = metadata.chapters.map { if (it.id == chapterId) it.copy(title = trimmed) else it },
            )
            return if (writeMetadata(folder, updated)) Result.success(Unit)
            else Result.failure(IllegalStateException("写入元数据失败"))
        }

    fun copyChapter(folder: String, chapterId: String, newTitle: String): Result<ChapterRef> =
        synchronized(metadataLock) {
            val trimmed = newTitle.trim()
            if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("章节标题不能为空"))
            val metadata = readMetadata(folder)
                ?: return Result.failure(IllegalStateException("无法读取 project.json"))
            val source = metadata.chapters.firstOrNull { it.id == chapterId }
                ?: return Result.failure(IllegalArgumentException("章节不存在"))

            val newId = ChapterId.generate().value
            val newFile = "chapters/$newId.txt"
            val content = when (val read = access.readText("$folder/${source.file}")) {
                is FileAccessResult.Success -> read.value
                is FileAccessResult.Failure -> return Result.failure(IllegalStateException("无法读取原章节正文"))
            }
            // 复制正文走安全写入（临时文件 + 校验），避免写到一半留下损坏副本。
            val copied = safeWrite.writeText("$folder/$newFile", content)
            if (copied is FileAccessResult.Failure) {
                val cleaned = cleanupFile("$folder/$newFile")
                val reason = describe(copied.error)
                return Result.failure(
                    IllegalStateException(
                        if (cleaned) {
                            "复制正文失败：$reason"
                        } else {
                            "复制正文失败，且残留不完整副本文件 $newFile：$reason"
                        },
                    ),
                )
            }

            val order = metadata.chapters
                .filter { it.volumeId == source.volumeId }
                .maxOfOrNull { it.order }
                ?.plus(1) ?: 0
            val chapter = ChapterRef(
                id = newId,
                title = trimmed,
                volumeId = source.volumeId,
                order = order,
                file = newFile,
            )
            if (!writeMetadata(folder, metadata.copy(chapters = metadata.chapters + chapter))) {
                // 元数据没写成功：删除刚复制的正文，避免留下孤立文件；清理失败要在错误里说明。
                return if (cleanupFile("$folder/$newFile")) {
                    Result.failure(
                        IllegalStateException("写入元数据失败，已清理副本文件：$newFile"),
                    )
                } else {
                    Result.failure(
                        IllegalStateException(
                            "写入元数据失败，且清理副本文件失败，可能残留孤立文件：$newFile",
                        ),
                    )
                }
            }
            return Result.success(chapter)
        }

    fun deleteChapter(folder: String, chapterId: String): Result<Unit> =
        synchronized(metadataLock) {
            val snapshot = readSnapshot(folder)
                ?: return Result.failure(IllegalStateException("无法读取 project.json"))
            val metadata = snapshot.metadata
            val chapter = metadata.chapters.firstOrNull { it.id == chapterId }
                ?: return Result.failure(IllegalArgumentException("章节不存在"))

            val updated = metadata.copy(chapters = metadata.chapters.filter { it.id != chapterId })
            if (!writeMetadata(folder, updated)) {
                return Result.failure(IllegalStateException("写入元数据失败"))
            }
            when (val deleted = access.delete("$folder/${chapter.file}")) {
                is FileAccessResult.Success -> Unit
                is FileAccessResult.Failure -> {
                    if (deleted.error is FileAccessError.NotFound) {
                        // 正文文件本来就不存在：删除目标已达成，按成功处理（与批量删除一致）。
                        return Result.success(Unit)
                    }
                    // 删文件失败：把原元数据写回，恢复章节引用，避免 UI 与磁盘不一致。
                    return if (restoreMetadata(folder, snapshot)) {
                        Result.failure(
                            IllegalStateException(
                                "正文文件删除失败，已恢复章节记录：${describe(deleted.error)}",
                            ),
                        )
                    } else {
                        Result.failure(
                            IllegalStateException(
                                "正文文件删除失败，且恢复章节记录失败：元数据已移除、文件残留" +
                                    "（${chapter.file}）：${describe(deleted.error)}",
                            ),
                        )
                    }
                }
            }
            return Result.success(Unit)
        }

    fun createVolume(folder: String, title: String): Result<VolumeRef> =
        synchronized(metadataLock) {
            val trimmed = title.trim()
            if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("卷标题不能为空"))
            val metadata = readMetadata(folder)
                ?: return Result.failure(IllegalStateException("无法读取 project.json"))
            val order = metadata.volumes.maxOfOrNull { it.order }?.plus(1) ?: 0
            val volume = VolumeRef(id = VolumeId.generate().value, title = trimmed, order = order)
            return if (writeMetadata(folder, metadata.copy(volumes = metadata.volumes + volume))) {
                Result.success(volume)
            } else {
                Result.failure(IllegalStateException("写入元数据失败"))
            }
        }

    fun renameVolume(folder: String, volumeId: String, newTitle: String): Result<Unit> =
        synchronized(metadataLock) {
            val trimmed = newTitle.trim()
            if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("卷标题不能为空"))
            val metadata = readMetadata(folder)
                ?: return Result.failure(IllegalStateException("无法读取 project.json"))
            if (metadata.volumes.none { it.id == volumeId }) {
                return Result.failure(IllegalArgumentException("卷不存在"))
            }
            val updated = metadata.copy(
                volumes = metadata.volumes.map { if (it.id == volumeId) it.copy(title = trimmed) else it },
            )
            return if (writeMetadata(folder, updated)) Result.success(Unit)
            else Result.failure(IllegalStateException("写入元数据失败"))
        }

    /** 卷上移（与上一个卷交换顺序）。 */
    fun moveVolumeUp(folder: String, volumeId: String): Result<Unit> =
        synchronized(metadataLock) { moveVolume(folder, volumeId, -1) }

    /** 卷下移（与下一个卷交换顺序）。 */
    fun moveVolumeDown(folder: String, volumeId: String): Result<Unit> =
        synchronized(metadataLock) { moveVolume(folder, volumeId, 1) }

    private fun moveVolume(folder: String, volumeId: String, direction: Int): Result<Unit> =
        synchronized(metadataLock) {
            val metadata = readMetadata(folder)
                ?: return Result.failure(IllegalStateException("无法读取 project.json"))
            val sorted = metadata.volumes.sortedBy { it.order }
            val index = sorted.indexOfFirst { it.id == volumeId }
            if (index < 0) return Result.failure(IllegalArgumentException("卷不存在"))
            val target = index + direction
            if (target < 0 || target >= sorted.size) return Result.success(Unit)
            val reordered = sorted.toMutableList()
            val item = reordered.removeAt(index)
            reordered.add(target, item)
            val updatedVolumes = reordered.mapIndexed { i, v -> v.copy(order = i) }
            val updated = metadata.copy(volumes = updatedVolumes)
            return if (writeMetadata(folder, updated)) Result.success(Unit)
            else Result.failure(IllegalStateException("写入元数据失败"))
        }

    /**
     * 确保项目有默认卷：无卷时创建「第一卷」；未分卷章节自动归入第一卷。
     *
     * 用于取消「未分卷」概念（新书直接使用第一卷）。
     */
    fun ensureDefaultVolume(folder: String): Result<ProjectMetadata> =
        synchronized(metadataLock) {
            val metadata = readMetadata(folder)
                ?: return Result.failure(IllegalStateException("无法读取 project.json"))
            val hasVolume = metadata.volumes.isNotEmpty()
            val looseChapters = metadata.chapters.filter { it.volumeId == null }
            if (hasVolume && looseChapters.isEmpty()) {
                return Result.success(metadata)
            }
            val defaultVolume = metadata.volumes.minByOrNull { it.order }
                ?: com.stillpage.core.domain.VolumeRef(
                    id = java.util.UUID.randomUUID().toString(),
                    title = "第一卷",
                    order = 0,
                )
            val volumes = if (hasVolume) metadata.volumes else listOf(defaultVolume)
            val orderedLoose = looseChapters.sortedBy { it.order }
            val nextOrder = metadata.chapters
                .filter { it.volumeId == defaultVolume.id }
                .maxOfOrNull { it.order }
                ?.plus(1) ?: 0
            val renumbered = orderedLoose.mapIndexed { index, ref ->
                ref.copy(volumeId = defaultVolume.id, order = nextOrder + index)
            }
            val updated = metadata.copy(
                volumes = volumes,
                chapters = metadata.chapters.map { ref ->
                    renumbered.firstOrNull { it.id == ref.id } ?: ref
                },
            )
            return if (writeMetadata(folder, updated)) Result.success(updated)
            else Result.failure(IllegalStateException("写入元数据失败"))
        }

    fun deleteVolume(folder: String, volumeId: String): Result<Unit> =
        synchronized(metadataLock) {
            val metadata = readMetadata(folder)
                ?: return Result.failure(IllegalStateException("无法读取 project.json"))
            if (metadata.volumes.none { it.id == volumeId }) {
                return Result.failure(IllegalArgumentException("卷不存在"))
            }
            val updated = metadata.copy(
                volumes = metadata.volumes.filter { it.id != volumeId },
                chapters = metadata.chapters.map {
                    if (it.volumeId == volumeId) it.copy(volumeId = null) else it
                },
            )
            return if (writeMetadata(folder, updated)) Result.success(Unit)
            else Result.failure(IllegalStateException("写入元数据失败"))
        }

    /**
     * 移动章节到目标卷与位置（SP-0702）。
     *
     * 只改元数据：目标卷内按 order 重排为连续编号；跨卷时原卷也重新编号。
     */
    fun moveChapter(
        folder: String,
        chapterId: String,
        targetVolumeId: String?,
        targetOrder: Int,
    ): Result<Unit> = synchronized(metadataLock) {
        val metadata = readMetadata(folder)
            ?: return Result.failure(IllegalStateException("无法读取 project.json"))
        val chapter = metadata.chapters.firstOrNull { it.id == chapterId }
            ?: return Result.failure(IllegalArgumentException("章节不存在"))
        if (targetVolumeId != null && metadata.volumes.none { it.id == targetVolumeId }) {
            return Result.failure(IllegalArgumentException("卷不存在"))
        }

        val others = metadata.chapters.filter { it.id != chapterId }
        val targetSiblings = others
            .filter { it.volumeId == targetVolumeId }
            .sortedBy { it.order }
        val insertAt = targetOrder.coerceIn(0, targetSiblings.size)
        val reorderedTarget = targetSiblings.toMutableList()
        reorderedTarget.add(insertAt, chapter.copy(volumeId = targetVolumeId))
        val renumberedTarget = reorderedTarget.mapIndexed { index, ref -> ref.copy(order = index) }

        val oldVolumeId = chapter.volumeId
        val rest = others.filter { it.volumeId != targetVolumeId && it.volumeId != oldVolumeId }
        val renumberedOld = if (oldVolumeId != targetVolumeId) {
            others.filter { it.volumeId == oldVolumeId }
                .sortedBy { it.order }
                .mapIndexed { index, ref -> ref.copy(order = index) }
        } else {
            emptyList()
        }

        val updated = metadata.copy(chapters = rest + renumberedOld + renumberedTarget)
        return if (writeMetadata(folder, updated)) Result.success(Unit)
        else Result.failure(IllegalStateException("写入元数据失败"))
    }

    /** 上移一位；首位无变化。 */
    fun moveChapterUp(folder: String, chapterId: String): Result<Unit> =
        synchronized(metadataLock) {
            val metadata = readMetadata(folder)
                ?: return Result.failure(IllegalStateException("无法读取 project.json"))
            val chapter = metadata.chapters.firstOrNull { it.id == chapterId }
                ?: return Result.failure(IllegalArgumentException("章节不存在"))
            moveChapter(folder, chapterId, chapter.volumeId, chapter.order - 1)
        }

    /** 下移一位；末位无变化。 */
    fun moveChapterDown(folder: String, chapterId: String): Result<Unit> =
        synchronized(metadataLock) {
            val metadata = readMetadata(folder)
                ?: return Result.failure(IllegalStateException("无法读取 project.json"))
            val chapter = metadata.chapters.firstOrNull { it.id == chapterId }
                ?: return Result.failure(IllegalArgumentException("章节不存在"))
            moveChapter(folder, chapterId, chapter.volumeId, chapter.order + 1)
        }

    fun readMetadata(folder: String): ProjectMetadata? = synchronized(metadataLock) {
        val text = (access.readText("$folder/project.json") as? FileAccessResult.Success)?.value
            ?: return null
        parseMetadata(text)
    }

    private fun writeMetadata(folder: String, metadata: ProjectMetadata): Boolean {
        val json = runCatching { ProjectMetadataCodec.encode(metadata) }.getOrNull() ?: return false
        return safeWrite.writeText("$folder/project.json", json) is FileAccessResult.Success
    }

    /** project.json 的原文快照：回滚时写回原文，避免重编码丢失原始字段。 */
    private data class MetadataSnapshot(val text: String, val metadata: ProjectMetadata)

    private fun readSnapshot(folder: String): MetadataSnapshot? {
        val text = (access.readText("$folder/project.json") as? FileAccessResult.Success)?.value
            ?: return null
        val metadata = parseMetadata(text) ?: return null
        return MetadataSnapshot(text, metadata)
    }

    private fun parseMetadata(text: String): ProjectMetadata? =
        when (val parsed = ProjectMetadataParser.parse(text)) {
            is ProjectMetadataResult.Success -> parsed.metadata
            is ProjectMetadataResult.Failure -> null
        }

    /** 把 project.json 写回修改前的原文；返回是否成功。 */
    private fun restoreMetadata(folder: String, snapshot: MetadataSnapshot): Boolean =
        safeWrite.writeText("$folder/project.json", snapshot.text) is FileAccessResult.Success

    /** 回滚时清理可能残留的文件；文件本就不存在视为已清理。返回是否已清理干净。 */
    private fun cleanupFile(path: String): Boolean =
        when (val deleted = access.delete(path)) {
            is FileAccessResult.Success -> true
            is FileAccessResult.Failure -> deleted.error is FileAccessError.NotFound
        }

    private fun ensureDirectory(path: String) {
        if (access.exists(path)) return
        val parent = path.substringBeforeLast('/', missingDelimiterValue = "")
        if (parent.isNotEmpty()) ensureDirectory(parent)
        when (val created = access.createDirectory(path)) {
            is FileAccessResult.Success -> Unit
            is FileAccessResult.Failure -> if (!access.exists(path)) {
                throw IllegalStateException("无法创建目录：$path")
            }
        }
    }

    private fun describe(error: FileAccessError): String = when (error) {
        is FileAccessError.NotFound -> "路径不存在：${error.path}"
        is FileAccessError.PermissionDenied -> "权限被拒绝：${error.message}"
        is FileAccessError.Unsupported -> "不支持的操作：${error.operation}"
        is FileAccessError.IoError -> "读写失败：${error.message}"
    }

    internal companion object {
        /**
         * 进程级元数据锁：同一进程内所有 [ChapterManager] 实例对 project.json 的
         * 读-改-写在此锁上串行执行，避免并发修改互相覆盖。
         *
         * 锁可重入：moveVolumeUp/Down、moveChapterUp/Down 在持锁状态下调用
         * moveVolume / moveChapter，不会死锁。
         */
        internal val metadataLock = Any()
    }
}
