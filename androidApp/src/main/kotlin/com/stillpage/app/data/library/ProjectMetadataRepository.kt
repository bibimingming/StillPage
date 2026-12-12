package com.stillpage.app.data.library

import com.stillpage.app.data.file.describeFileAccessError
import com.stillpage.core.domain.FileAccessError
import com.stillpage.core.domain.FileAccessResult
import com.stillpage.core.domain.ProjectFileAccess
import com.stillpage.core.domain.ProjectMetadata
import com.stillpage.core.domain.ProjectMetadataCodec
import com.stillpage.core.domain.ProjectMetadataError
import com.stillpage.core.domain.ProjectMetadataParser
import com.stillpage.core.domain.ProjectMetadataResult

/**
 * 项目元数据仓库（SP-0402，SP-0403 改为接口访问）。
 *
 * 读取：区分缺失/损坏/版本错误。
 * 写入：读原内容 → 写 project.json.bak → 覆盖写 → 读回校验 → 成功删除备份。
 */
class ProjectMetadataRepository(private val access: ProjectFileAccess) {

    fun read(folder: String): ProjectMetadataResult {
        val path = "$folder/$PROJECT_FILE_NAME"
        val text = when (val result = access.readText(path)) {
            is FileAccessResult.Success -> result.value
            is FileAccessResult.Failure -> return mapError(result.error)
        }
        return ProjectMetadataParser.parse(text)
    }

    fun write(folder: String, metadata: ProjectMetadata): ProjectMetadataResult {
        val path = "$folder/$PROJECT_FILE_NAME"

        val original = when (val result = access.readText(path)) {
            is FileAccessResult.Success -> result.value
            is FileAccessResult.Failure -> return mapError(result.error)
        }

        val updated = runCatching { ProjectMetadataCodec.encode(metadata) }.getOrElse { error ->
            return ProjectMetadataResult.Failure(
                ProjectMetadataError.WriteFailed("生成元数据失败：${error.message}"),
            )
        }

        val backupPath = "$folder/$PROJECT_FILE_NAME.bak"
        when (val backup = access.writeText(backupPath, original)) {
            is FileAccessResult.Failure -> return ProjectMetadataResult.Failure(
                ProjectMetadataError.WriteFailed(
                    "无法创建备份文件，已取消写入：${describeFileAccessError(backup.error)}",
                ),
            )
            is FileAccessResult.Success -> Unit
        }

        try {
            when (val write = access.writeText(path, updated)) {
                is FileAccessResult.Failure -> error("写入失败：${describeFileAccessError(write.error)}")
                is FileAccessResult.Success -> Unit
            }
            val verify = when (val read = access.readText(path)) {
                is FileAccessResult.Success -> read.value
                is FileAccessResult.Failure -> error("写入后无法读取：${describeFileAccessError(read.error)}")
            }
            ProjectMetadataCodec.decode(verify)
        } catch (error: Exception) {
            return ProjectMetadataResult.Failure(
                ProjectMetadataError.WriteFailed(
                    "写入失败，原内容已备份为 $PROJECT_FILE_NAME.bak：${error.message}",
                ),
            )
        }

        runCatching { access.delete(backupPath) }
        return ProjectMetadataResult.Success(metadata)
    }

    private fun mapError(error: FileAccessError): ProjectMetadataResult =
        when (error) {
            is FileAccessError.NotFound -> ProjectMetadataResult.Failure(ProjectMetadataError.Missing)
            is FileAccessError.PermissionDenied -> ProjectMetadataResult.Failure(
                ProjectMetadataError.PermissionDenied(error.message),
            )
            is FileAccessError.Unsupported -> ProjectMetadataResult.Failure(
                ProjectMetadataError.Corrupted("不支持的操作：${error.operation}"),
            )
            is FileAccessError.IoError -> ProjectMetadataResult.Failure(
                ProjectMetadataError.Corrupted("读取失败：${error.message}"),
            )
        }

    private companion object {
        const val PROJECT_FILE_NAME = "project.json"
    }
}
