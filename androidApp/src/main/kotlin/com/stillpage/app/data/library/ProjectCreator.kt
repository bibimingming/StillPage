package com.stillpage.app.data.library

import com.stillpage.app.data.file.describeFileAccessError
import com.stillpage.core.domain.FileAccessResult
import com.stillpage.core.domain.LibraryProject
import com.stillpage.core.domain.ProjectFileAccess
import com.stillpage.core.domain.ProjectId
import com.stillpage.core.domain.ProjectMetadata
import com.stillpage.core.domain.ProjectMetadataCodec
import com.stillpage.core.domain.ProjectName
import java.time.Instant

/**
 * 在小说库根目录下创建项目（SP-0304，SP-0403 改为接口访问）。
 *
 * - 名称非法时直接拒绝，不触碰磁盘；
 * - 同名目录自动追加 ` (N)` 后缀（与格式规范「同名允许、目录后缀区分」一致）；
 * - 写入失败时删除刚创建的目录，避免留下半成品。
 */
class ProjectCreator(private val access: ProjectFileAccess) {

    fun create(rawTitle: String): Result<LibraryProject> {
        val title = rawTitle.trim()
        ProjectName.validate(title)?.let { reason ->
            return Result.failure(IllegalArgumentException(reason))
        }

        val folder = uniqueFolderName(title)
            ?: return Result.failure(IllegalStateException("同名目录过多，请换一个名称"))

        when (val created = access.createDirectory(folder)) {
            is FileAccessResult.Failure -> return Result.failure(
                IllegalStateException("无法创建项目目录：${describeFileAccessError(created.error)}"),
            )
            is FileAccessResult.Success -> Unit
        }

        val now = Instant.now()
        val metadata = ProjectMetadata(
            formatVersion = 1,
            projectId = ProjectId.generate().value,
            title = title,
            createdAt = now.toString(),
            updatedAt = now.toString(),
        )

        val writeResult = runCatching { ProjectMetadataCodec.encode(metadata) }
            .mapCatching { json -> access.writeText("$folder/project.json", json) }
        val writeError = writeResult.getOrNull()
        if (writeError is FileAccessResult.Failure) {
            // 回滚：删除刚创建的目录。
            runCatching { access.delete(folder) }
            return Result.failure(
                IllegalStateException("写入 project.json 失败：${describeFileAccessError(writeError.error)}"),
            )
        }
        if (writeResult.isFailure) {
            runCatching { access.delete(folder) }
            return Result.failure(IllegalStateException("生成元数据失败：${writeResult.exceptionOrNull()?.message}"))
        }

        return Result.success(
            LibraryProject(
                folder = folder,
                projectId = ProjectId.fromPersisted(metadata.projectId),
                title = title,
                updatedAt = now,
            ),
        )
    }

    private fun uniqueFolderName(title: String): String? {
        var folder = title
        var suffix = 1
        while (access.exists(folder)) {
            folder = "$title ($suffix)"
            suffix += 1
            if (suffix > MAX_SUFFIX) return null
        }
        return folder
    }

    private companion object {
        const val MAX_SUFFIX = 100
    }
}
