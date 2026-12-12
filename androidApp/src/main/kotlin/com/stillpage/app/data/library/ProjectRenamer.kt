package com.stillpage.app.data.library

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.stillpage.core.domain.ProjectMetadataCodec
import com.stillpage.core.domain.ProjectName

/**
 * 项目重命名（SP-0306）。
 *
 * 只修改 `project.json` 的 `title`，不重命名目录（目录改名依赖 SAF rename，未验证）。
 *
 * 数据安全：
 * - 写入前先把原内容备份为 `project.json.bak`；
 * - 覆盖写后立即读回并校验可解析；
 * - 成功才删除备份；失败保留备份并返回可诊断错误。
 */
class ProjectRenamer(private val context: Context) {

    private val resolver get() = context.contentResolver

    fun rename(rootUri: Uri, folder: String, newTitle: String): Result<String> {
        val title = newTitle.trim()
        ProjectName.validate(title)?.let { reason ->
            return Result.failure(IllegalArgumentException(reason))
        }

        val projectDirectoryId = SafLibraryDocuments.findChildDirectory(context, rootUri, folder)
            ?: return Result.failure(IllegalStateException("未找到项目目录：$folder"))
        val projectJsonId = SafLibraryDocuments.findChildDocument(
            context,
            rootUri,
            projectDirectoryId,
            PROJECT_FILE_NAME,
        ) ?: return Result.failure(IllegalStateException("项目缺少 project.json"))

        val projectJsonUri = SafLibraryDocuments.documentUri(rootUri, projectJsonId)
        val original = runCatching {
            resolver.openInputStream(projectJsonUri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            } ?: error("无法读取 project.json")
        }.getOrElse { error ->
            return Result.failure(IllegalStateException("无法读取 project.json：${error.message}", error))
        }

        val decoded = runCatching { ProjectMetadataCodec.decode(original) }.getOrElse { error ->
            return Result.failure(IllegalStateException("project.json 无法解析，已取消修改：${error.message}", error))
        }
        val updated = runCatching {
            ProjectMetadataCodec.encode(decoded.metadata.copy(title = title), decoded.originalTree)
        }.getOrElse { error ->
            return Result.failure(IllegalStateException("生成新元数据失败：${error.message}", error))
        }

        // 1. 备份原内容
        val backupUri = runCatching {
            val backupName = "$PROJECT_FILE_NAME.bak"
            DocumentsContract.createDocument(
                resolver,
                SafLibraryDocuments.documentUri(rootUri, projectDirectoryId),
                "application/json",
                backupName,
            )
        }.getOrNull() ?: return Result.failure(
            IllegalStateException("无法创建备份文件，已取消修改"),
        )

        try {
            resolver.openOutputStream(backupUri, "wt")?.use { output ->
                output.write(original.toByteArray(Charsets.UTF_8))
                output.flush()
            } ?: error("无法写入备份文件")
        } catch (error: Exception) {
            return Result.failure(IllegalStateException("备份写入失败，已取消修改：${error.message}", error))
        }

        // 2. 覆盖写入新内容
        try {
            resolver.openOutputStream(projectJsonUri, "wt")?.use { output ->
                output.write(updated.toByteArray(Charsets.UTF_8))
                output.flush()
            } ?: error("无法写入 project.json")

            // 3. 读回校验
            val verify = resolver.openInputStream(projectJsonUri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            } ?: error("写入后无法读取 project.json")
            ProjectMetadataCodec.decode(verify)
        } catch (error: Exception) {
            return Result.failure(
                IllegalStateException(
                    "重命名失败，原内容已备份为 $PROJECT_FILE_NAME.bak：${error.message}",
                    error,
                ),
            )
        }

        // 4. 成功后清理备份
        runCatching { DocumentsContract.deleteDocument(resolver, backupUri) }
        return Result.success(title)
    }

    private companion object {
        const val PROJECT_FILE_NAME = "project.json"
    }
}
