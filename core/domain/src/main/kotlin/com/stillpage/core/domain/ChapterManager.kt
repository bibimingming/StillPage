package com.stillpage.core.domain

/**
 * 卷与章节的基础 CRUD（SP-0701）。
 *
 * - 稳定 ID：章节/卷创建后 ID 不再变化；
 * - 标题只存在 project.json，不写入正文；
 * - 元数据写入走 SafeWriteStrategy（.bak + 校验）；
 * - 删除章节：先移除元数据，再删正文文件；文件删除失败如实返回。
 */
class ChapterManager(private val access: ProjectFileAccess) {

    private val safeWrite = SafeWriteStrategy(access)

    fun createChapter(folder: String, volumeId: String?, title: String): Result<ChapterRef> {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("章节标题不能为空"))
        val metadata = readMetadata(folder)
            ?: return Result.failure(IllegalStateException("无法读取 project.json"))
        if (volumeId != null && metadata.volumes.none { it.id == volumeId }) {
            return Result.failure(IllegalArgumentException("卷不存在"))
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
        ensureDirectory("$folder/chapters")
        val created = access.writeText("$folder/${chapter.file}", "")
        if (created is FileAccessResult.Failure) {
            writeMetadata(folder, metadata)
            return Result.failure(IllegalStateException("创建章节文件失败"))
        }
        return Result.success(chapter)
    }

    fun renameChapter(folder: String, chapterId: String, newTitle: String): Result<Unit> {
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

    fun copyChapter(folder: String, chapterId: String, newTitle: String): Result<ChapterRef> {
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
        val copied = access.writeText("$folder/$newFile", content)
        if (copied is FileAccessResult.Failure) {
            return Result.failure(IllegalStateException("复制正文失败"))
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
            runCatching { access.delete("$folder/$newFile") }
            return Result.failure(IllegalStateException("写入元数据失败"))
        }
        return Result.success(chapter)
    }

    fun deleteChapter(folder: String, chapterId: String): Result<Unit> {
        val metadata = readMetadata(folder)
            ?: return Result.failure(IllegalStateException("无法读取 project.json"))
        val chapter = metadata.chapters.firstOrNull { it.id == chapterId }
            ?: return Result.failure(IllegalArgumentException("章节不存在"))

        val updated = metadata.copy(chapters = metadata.chapters.filter { it.id != chapterId })
        if (!writeMetadata(folder, updated)) {
            return Result.failure(IllegalStateException("写入元数据失败"))
        }
        when (val deleted = access.delete("$folder/${chapter.file}")) {
            is FileAccessResult.Success -> Unit
            is FileAccessResult.Failure -> {
                // 元数据已移除；文件残留会成为孤立文件，由诊断发现。
                return Result.failure(
                    IllegalStateException("正文文件删除失败，已保留文件：${describe(deleted.error)}"),
                )
            }
        }
        return Result.success(Unit)
    }

    fun createVolume(folder: String, title: String): Result<VolumeRef> {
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

    fun renameVolume(folder: String, volumeId: String, newTitle: String): Result<Unit> {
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
        moveVolume(folder, volumeId, -1)

    /** 卷下移（与下一个卷交换顺序）。 */
    fun moveVolumeDown(folder: String, volumeId: String): Result<Unit> =
        moveVolume(folder, volumeId, 1)

    private fun moveVolume(folder: String, volumeId: String, direction: Int): Result<Unit> {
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
    fun ensureDefaultVolume(folder: String): Result<ProjectMetadata> {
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

    fun deleteVolume(folder: String, volumeId: String): Result<Unit> {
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
    ): Result<Unit> {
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
    fun moveChapterUp(folder: String, chapterId: String): Result<Unit> {
        val metadata = readMetadata(folder)
            ?: return Result.failure(IllegalStateException("无法读取 project.json"))
        val chapter = metadata.chapters.firstOrNull { it.id == chapterId }
            ?: return Result.failure(IllegalArgumentException("章节不存在"))
        return moveChapter(folder, chapterId, chapter.volumeId, chapter.order - 1)
    }

    /** 下移一位；末位无变化。 */
    fun moveChapterDown(folder: String, chapterId: String): Result<Unit> {
        val metadata = readMetadata(folder)
            ?: return Result.failure(IllegalStateException("无法读取 project.json"))
        val chapter = metadata.chapters.firstOrNull { it.id == chapterId }
            ?: return Result.failure(IllegalArgumentException("章节不存在"))
        return moveChapter(folder, chapterId, chapter.volumeId, chapter.order + 1)
    }

    fun readMetadata(folder: String): ProjectMetadata? {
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
}
