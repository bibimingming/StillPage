package com.stillpage.app.data.library

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.stillpage.core.domain.ProjectMetadata
import com.stillpage.core.domain.ProjectMetadataCodec
import com.stillpage.core.domain.ProjectMetadataError
import com.stillpage.core.domain.ProjectMetadataParser
import com.stillpage.core.domain.ProjectMetadataResult

/**
 * 项目元数据仓库（SP-0402）。
 *
 * 读取：定位 project.json → 交给 [ProjectMetadataParser] 区分缺失/损坏/版本错误。
 * 写入：读原内容 → 写 project.json.bak → 覆盖写 → 读回校验 → 成功删除备份。
 *
 * 数据安全：写入失败不返回成功；失败时保留 .bak 供恢复。
 */
class ProjectMetadataRepository(private val context: Context) {

    private val resolver get() = context.contentResolver

    fun read(rootUri: Uri, folder: String): ProjectMetadataResult {
        val projectJsonUri = locateProjectJson(rootUri, folder)
            ?: return ProjectMetadataResult.Failure(ProjectMetadataError.Missing)

        val text = try {
            resolver.openInputStream(projectJsonUri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            } ?: return ProjectMetadataResult.Failure(ProjectMetadataError.Missing)
        } catch (error: SecurityException) {
            return ProjectMetadataResult.Failure(
                ProjectMetadataError.PermissionDenied(error.message ?: "无读取权限"),
            )
        } catch (error: Exception) {
            return ProjectMetadataResult.Failure(
                ProjectMetadataError.Corrupted("读取 project.json 失败：${error.message}"),
            )
        }

        return ProjectMetadataParser.parse(text)
    }

    fun write(rootUri: Uri, folder: String, metadata: ProjectMetadata): ProjectMetadataResult {
        val projectDirectoryId = SafLibraryDocuments.findChildDirectory(context, rootUri, folder)
            ?: return ProjectMetadataResult.Failure(ProjectMetadataError.Missing)
        val projectJsonId = SafLibraryDocuments.findChildDocument(
            context,
            rootUri,
            projectDirectoryId,
            PROJECT_FILE_NAME,
        ) ?: return ProjectMetadataResult.Failure(ProjectMetadataError.Missing)

        val projectJsonUri = SafLibraryDocuments.documentUri(rootUri, projectJsonId)
        val original = try {
            resolver.openInputStream(projectJsonUri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            } ?: return ProjectMetadataResult.Failure(ProjectMetadataError.Missing)
        } catch (error: SecurityException) {
            return ProjectMetadataResult.Failure(
                ProjectMetadataError.PermissionDenied(error.message ?: "无读取权限"),
            )
        }

        val updated = runCatching { ProjectMetadataCodec.encode(metadata) }.getOrElse { error ->
            return ProjectMetadataResult.Failure(
                ProjectMetadataError.WriteFailed("生成元数据失败：${error.message}"),
            )
        }

        val backupUri = runCatching {
            DocumentsContract.createDocument(
                resolver,
                SafLibraryDocuments.documentUri(rootUri, projectDirectoryId),
                "application/json",
                "$PROJECT_FILE_NAME.bak",
            )
        }.getOrNull() ?: return ProjectMetadataResult.Failure(
            ProjectMetadataError.WriteFailed("无法创建备份文件，已取消写入"),
        )

        try {
            resolver.openOutputStream(backupUri, "wt")?.use { output ->
                output.write(original.toByteArray(Charsets.UTF_8))
                output.flush()
            } ?: error("无法写入备份文件")
        } catch (error: Exception) {
            return ProjectMetadataResult.Failure(
                ProjectMetadataError.WriteFailed("备份写入失败，已取消写入：${error.message}"),
            )
        }

        try {
            resolver.openOutputStream(projectJsonUri, "wt")?.use { output ->
                output.write(updated.toByteArray(Charsets.UTF_8))
                output.flush()
            } ?: error("无法写入 project.json")

            val verify = resolver.openInputStream(projectJsonUri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            } ?: error("写入后无法读取 project.json")
            ProjectMetadataCodec.decode(verify)
        } catch (error: Exception) {
            return ProjectMetadataResult.Failure(
                ProjectMetadataError.WriteFailed(
                    "写入失败，原内容已备份为 $PROJECT_FILE_NAME.bak：${error.message}",
                ),
            )
        }

        runCatching { DocumentsContract.deleteDocument(resolver, backupUri) }
        return ProjectMetadataResult.Success(metadata)
    }

    private fun locateProjectJson(rootUri: Uri, folder: String): Uri? {
        val projectDirectoryId = SafLibraryDocuments.findChildDirectory(context, rootUri, folder)
            ?: return null
        val projectJsonId = SafLibraryDocuments.findChildDocument(
            context,
            rootUri,
            projectDirectoryId,
            PROJECT_FILE_NAME,
        ) ?: return null
        return SafLibraryDocuments.documentUri(rootUri, projectJsonId)
    }

    private companion object {
        const val PROJECT_FILE_NAME = "project.json"
    }
}
