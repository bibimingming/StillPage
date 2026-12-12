package com.stillpage.app.data.library

import com.stillpage.app.data.file.describeFileAccessError
import com.stillpage.core.domain.FileAccessResult
import com.stillpage.core.domain.ProjectFileAccess
import com.stillpage.core.domain.ProjectMetadataCodec
import com.stillpage.core.domain.ProjectName

/**
 * 项目重命名（SP-0306，SP-0403 改为接口访问）。
 *
 * 只修改 `project.json` 的 `title`，不重命名目录。
 * 数据安全：写入前备份 `project.json.bak`；覆盖后读回校验；成功才删除备份。
 */
class ProjectRenamer(private val access: ProjectFileAccess) {

    fun rename(folder: String, newTitle: String): Result<String> {
        val title = newTitle.trim()
        ProjectName.validate(title)?.let { reason ->
            return Result.failure(IllegalArgumentException(reason))
        }

        val projectJsonPath = "$folder/project.json"
        val original = when (val read = access.readText(projectJsonPath)) {
            is FileAccessResult.Success -> read.value
            is FileAccessResult.Failure -> return Result.failure(
                IllegalStateException("无法读取 project.json：${describeFileAccessError(read.error)}"),
            )
        }

        val decoded = runCatching { ProjectMetadataCodec.decode(original) }.getOrElse { error ->
            return Result.failure(IllegalStateException("project.json 无法解析，已取消修改：${error.message}"))
        }
        val updated = runCatching {
            ProjectMetadataCodec.encode(decoded.metadata.copy(title = title), decoded.originalTree)
        }.getOrElse { error ->
            return Result.failure(IllegalStateException("生成新元数据失败：${error.message}"))
        }

        val backupPath = "$folder/project.json.bak"
        when (val backup = access.writeText(backupPath, original)) {
            is FileAccessResult.Failure -> return Result.failure(
                IllegalStateException("无法创建备份文件，已取消修改：${describeFileAccessError(backup.error)}"),
            )
            is FileAccessResult.Success -> Unit
        }

        try {
            when (val write = access.writeText(projectJsonPath, updated)) {
                is FileAccessResult.Failure -> error("写入失败：${describeFileAccessError(write.error)}")
                is FileAccessResult.Success -> Unit
            }
            val verify = when (val read = access.readText(projectJsonPath)) {
                is FileAccessResult.Success -> read.value
                is FileAccessResult.Failure -> error("写入后无法读取：${describeFileAccessError(read.error)}")
            }
            ProjectMetadataCodec.decode(verify)
        } catch (error: Exception) {
            return Result.failure(
                IllegalStateException(
                    "重命名失败，原内容已备份为 project.json.bak：${error.message}",
                    error,
                ),
            )
        }

        runCatching { access.delete(backupPath) }
        return Result.success(title)
    }
}
