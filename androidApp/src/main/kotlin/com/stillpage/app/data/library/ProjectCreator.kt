package com.stillpage.app.data.library

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.stillpage.core.domain.LibraryProject
import com.stillpage.core.domain.ProjectId
import com.stillpage.core.domain.ProjectMetadata
import com.stillpage.core.domain.ProjectMetadataCodec
import com.stillpage.core.domain.ProjectName
import java.time.Instant

/**
 * 在小说库根目录下创建项目（SP-0304）。
 *
 * 数据安全约束：
 * - 先创建目录，再写入 project.json；写入失败时删除刚创建的目录，避免留下半成品。
 * - 不覆盖已存在的同名目录（SAF 创建同名目录会失败）。
 * - 名称非法时直接拒绝，不触碰磁盘。
 */
class ProjectCreator(private val context: Context) {

    private val resolver get() = context.contentResolver

    fun create(rootUri: Uri, rawTitle: String): Result<LibraryProject> {
        val title = rawTitle.trim()
        ProjectName.validate(title)?.let { reason ->
            return Result.failure(IllegalArgumentException(reason))
        }

        val rootDocument = DocumentsContract.buildDocumentUriUsingTree(
            rootUri,
            DocumentsContract.getTreeDocumentId(rootUri),
        )
        val now = Instant.now()
        val metadata = ProjectMetadata(
            formatVersion = 1,
            projectId = ProjectId.generate().value,
            title = title,
            createdAt = now.toString(),
            updatedAt = now.toString(),
        )
        val json = ProjectMetadataCodec.encode(metadata)

        return try {
            val projectDirectory = DocumentsContract.createDocument(
                resolver,
                rootDocument,
                DocumentsContract.Document.MIME_TYPE_DIR,
                title,
            ) ?: return Result.failure(IllegalStateException("无法创建项目目录，可能已存在同名目录"))

            try {
                val projectFile = DocumentsContract.createDocument(
                    resolver,
                    projectDirectory,
                    "application/json",
                    "project.json",
                ) ?: error("无法创建 project.json")

                resolver.openOutputStream(projectFile)?.use { output ->
                    output.write(json.toByteArray(Charsets.UTF_8))
                    output.flush()
                } ?: error("无法写入 project.json")

                Result.success(
                    LibraryProject(
                        folder = title,
                        projectId = ProjectId.fromPersisted(metadata.projectId),
                        title = title,
                        updatedAt = now,
                    ),
                )
            } catch (error: Exception) {
                // 回滚：删除刚创建的目录，避免留下不完整项目。
                runCatching { DocumentsContract.deleteDocument(resolver, projectDirectory) }
                Result.failure(error)
            }
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
}
