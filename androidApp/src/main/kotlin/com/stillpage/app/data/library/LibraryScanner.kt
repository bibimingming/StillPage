package com.stillpage.app.data.library

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.stillpage.core.domain.LibraryProject
import com.stillpage.core.domain.LibraryProjectParser

/** 扫描结果：成功解析的项目 + 被跳过的问题目录。 */
data class LibraryScanResult(
    val projects: List<LibraryProject>,
    val problems: List<String>,
)

/**
 * 扫描小说库根目录，读取各项目目录下的 `project.json`（SP-0303）。
 *
 * 只读：不创建、不修改、不删除任何文件。
 * 单个项目损坏时跳过并记录问题，不影响其他项目展示。
 */
class LibraryScanner(private val context: Context) {

    private val resolver get() = context.contentResolver

    fun scan(rootUri: Uri): LibraryScanResult {
        val projects = mutableListOf<LibraryProject>()
        val problems = mutableListOf<String>()

        val rootChildren = DocumentsContract.buildChildDocumentsUriUsingTree(
            rootUri,
            DocumentsContract.getTreeDocumentId(rootUri),
        )
        resolver.query(
            rootChildren,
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
                val directoryDocumentId = cursor.getString(0)
                val folderName = cursor.getString(1)
                val mimeType = cursor.getString(2)
                if (mimeType != DocumentsContract.Document.MIME_TYPE_DIR) continue

                val projectJson = readProjectJson(rootUri, directoryDocumentId)
                if (projectJson == null) {
                    // 没有 project.json 的目录不是项目，安静跳过。
                    continue
                }
                try {
                    projects += LibraryProjectParser.parse(folderName, projectJson)
                } catch (error: Exception) {
                    problems += "$folderName：${error.message ?: "无法解析 project.json"}"
                }
            }
        }

        return LibraryScanResult(
            projects = projects.sortedBy { it.title },
            problems = problems,
        )
    }

    private fun readProjectJson(treeUri: Uri, directoryDocumentId: String): String? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, directoryDocumentId)
        resolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            ),
            null,
            null,
            null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                if (cursor.getString(1) == PROJECT_FILE_NAME) {
                    val documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(0))
                    return resolver.openInputStream(documentUri)?.use { input ->
                        input.readBytes().toString(Charsets.UTF_8)
                    }
                }
            }
        }
        return null
    }

    private companion object {
        const val PROJECT_FILE_NAME = "project.json"
    }
}
