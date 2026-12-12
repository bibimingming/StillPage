package com.stillpage.app.data.file

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.stillpage.core.domain.FileAccessError
import com.stillpage.core.domain.FileAccessResult
import com.stillpage.core.domain.FileCapabilities
import com.stillpage.core.domain.ProjectFileAccess
import com.stillpage.core.domain.ProjectFileEntry

/**
 * Android SAF 实现的 [ProjectFileAccess]（SP-0403-B）。
 *
 * - 路径是相对库根的字符串，内部逐级解析为 SAF documentId；
 * - 能力检测保守：`renameDocument` 行为在不同提供者上不一致，标记为不支持；
 * - 不做原子替换（SAF 无可靠原子移动），调用方需自行使用临时文件 + 备份策略。
 */
class SafProjectFileAccess(
    private val context: Context,
    private val treeUri: Uri,
) : ProjectFileAccess {

    override val capabilities: FileCapabilities = FileCapabilities(
        supportsRename = false,
        supportsAtomicReplace = false,
    )

    private val resolver get() = context.contentResolver

    override fun list(path: String): FileAccessResult<List<ProjectFileEntry>> {
        val parentId = resolve(path)
            ?: return FileAccessResult.Failure(FileAccessError.NotFound(path))
        return try {
            val entries = childrenOf(parentId).map { (_, name, mimeType) ->
                ProjectFileEntry(
                    path = if (path.isEmpty()) name else "$path/$name",
                    isDirectory = mimeType == DocumentsContract.Document.MIME_TYPE_DIR,
                )
            }
            FileAccessResult.Success(entries)
        } catch (error: SecurityException) {
            FileAccessResult.Failure(
                FileAccessError.PermissionDenied(error.message ?: "无读取权限"),
            )
        } catch (error: Exception) {
            FileAccessResult.Failure(
                FileAccessError.IoError(error.message ?: "列出目录失败"),
            )
        }
    }

    override fun readText(path: String): FileAccessResult<String> {
        val documentId = resolve(path)
            ?: return FileAccessResult.Failure(FileAccessError.NotFound(path))
        return try {
            val text = resolver.openInputStream(documentUri(documentId))?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            } ?: return FileAccessResult.Failure(FileAccessError.NotFound(path))
            FileAccessResult.Success(text)
        } catch (error: SecurityException) {
            FileAccessResult.Failure(
                FileAccessError.PermissionDenied(error.message ?: "无读取权限"),
            )
        } catch (error: Exception) {
            FileAccessResult.Failure(
                FileAccessError.IoError(error.message ?: "读取失败"),
            )
        }
    }

    override fun readBytes(path: String): FileAccessResult<ByteArray> {
        val documentId = resolve(path)
            ?: return FileAccessResult.Failure(FileAccessError.NotFound(path))
        return try {
            val bytes = resolver.openInputStream(documentUri(documentId))?.use { input ->
                input.readBytes()
            } ?: return FileAccessResult.Failure(FileAccessError.NotFound(path))
            FileAccessResult.Success(bytes)
        } catch (error: SecurityException) {
            FileAccessResult.Failure(
                FileAccessError.PermissionDenied(error.message ?: "无读取权限"),
            )
        } catch (error: Exception) {
            FileAccessResult.Failure(
                FileAccessError.IoError(error.message ?: "读取失败"),
            )
        }
    }

    override fun writeText(path: String, content: String): FileAccessResult<Unit> {
        val parentPath = path.substringBeforeLast('/', missingDelimiterValue = "")
        val name = path.substringAfterLast('/')
        if (name.isEmpty()) {
            return FileAccessResult.Failure(FileAccessError.IoError("路径非法：$path"))
        }
        val parentId = resolve(parentPath)
            ?: return FileAccessResult.Failure(FileAccessError.NotFound(parentPath))

        return try {
            val existingId = findChild(parentId, name)
            val targetUri = if (existingId != null) {
                documentUri(existingId)
            } else {
                DocumentsContract.createDocument(
                    resolver,
                    documentUri(parentId),
                    mimeTypeFor(name),
                    name,
                ) ?: error("无法创建文件：$path")
            }
            resolver.openOutputStream(targetUri, "wt")?.use { output ->
                output.write(content.toByteArray(Charsets.UTF_8))
                output.flush()
            } ?: error("无法写入：$path")
            FileAccessResult.Success(Unit)
        } catch (error: SecurityException) {
            FileAccessResult.Failure(
                FileAccessError.PermissionDenied(error.message ?: "无写入权限"),
            )
        } catch (error: Exception) {
            FileAccessResult.Failure(
                FileAccessError.IoError(error.message ?: "写入失败"),
            )
        }
    }

    override fun createDirectory(path: String): FileAccessResult<Unit> {
        val parentPath = path.substringBeforeLast('/', missingDelimiterValue = "")
        val name = path.substringAfterLast('/')
        if (name.isEmpty()) {
            return FileAccessResult.Failure(FileAccessError.IoError("路径非法：$path"))
        }
        val parentId = resolve(parentPath)
            ?: return FileAccessResult.Failure(FileAccessError.NotFound(parentPath))

        return try {
            if (findChild(parentId, name) != null) {
                return FileAccessResult.Failure(FileAccessError.IoError("已存在：$path"))
            }
            DocumentsContract.createDocument(
                resolver,
                documentUri(parentId),
                DocumentsContract.Document.MIME_TYPE_DIR,
                name,
            ) ?: error("无法创建目录：$path")
            FileAccessResult.Success(Unit)
        } catch (error: SecurityException) {
            FileAccessResult.Failure(
                FileAccessError.PermissionDenied(error.message ?: "无写入权限"),
            )
        } catch (error: Exception) {
            FileAccessResult.Failure(
                FileAccessError.IoError(error.message ?: "创建目录失败"),
            )
        }
    }

    override fun delete(path: String): FileAccessResult<Unit> {
        val documentId = resolve(path)
            ?: return FileAccessResult.Failure(FileAccessError.NotFound(path))
        return try {
            val deleted = DocumentsContract.deleteDocument(resolver, documentUri(documentId))
            if (deleted) {
                FileAccessResult.Success(Unit)
            } else {
                FileAccessResult.Failure(FileAccessError.IoError("删除失败：$path"))
            }
        } catch (error: SecurityException) {
            FileAccessResult.Failure(
                FileAccessError.PermissionDenied(error.message ?: "无删除权限"),
            )
        } catch (error: Exception) {
            FileAccessResult.Failure(
                FileAccessError.IoError(error.message ?: "删除失败"),
            )
        }
    }

    override fun move(from: String, to: String): FileAccessResult<Unit> =
        FileAccessResult.Failure(FileAccessError.Unsupported("move"))

    override fun exists(path: String): Boolean {
        if (path.isEmpty()) return true
        return runCatching { resolve(path) != null }.getOrDefault(false)
    }

    /**
     * 根据文件名推断 MIME。
     *
     * 必须与扩展名匹配：若用 `text/plain` 创建名为 `project.json` 的文件，
     * 外部存储提供者会自动补成 `project.json.txt`，导致项目无法被识别。
     */
    private fun mimeTypeFor(name: String): String = when {
        name.endsWith(".json") || name.endsWith(".json.bak") -> "application/json"
        name.endsWith(".md") -> "text/markdown"
        name.endsWith(".txt") -> "text/plain"
        else -> "application/octet-stream"
    }

    private fun resolve(path: String): String? {
        if (path.isBlank()) return rootDocumentId()
        var current = rootDocumentId()
        for (segment in path.split('/').filter { it.isNotBlank() }) {
            current = findChild(current, segment) ?: return null
        }
        return current
    }

    private fun rootDocumentId(): String = DocumentsContract.getTreeDocumentId(treeUri)

    private fun documentUri(documentId: String): Uri =
        DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)

    private fun findChild(parentDocumentId: String, name: String): String? =
        childrenOf(parentDocumentId).firstOrNull { it.name == name }?.documentId

    private fun childrenOf(parentDocumentId: String): List<ChildDocument> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocumentId)
        val children = mutableListOf<ChildDocument>()
        resolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            ),
            null,
            null,
            null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                children += ChildDocument(
                    documentId = cursor.getString(0),
                    name = cursor.getString(1),
                    mimeType = cursor.getString(2),
                )
            }
        }
        return children
    }

    private data class ChildDocument(
        val documentId: String,
        val name: String,
        val mimeType: String,
    )
}
