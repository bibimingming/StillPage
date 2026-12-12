package com.stillpage.app.data.library

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract

/**
 * SAF 文档查找辅助（SP-0306）。
 *
 * 只做只读查询：查找子目录、查找指定名称的文件。
 */
internal object SafLibraryDocuments {

    fun childDocumentsUri(treeUri: Uri, parentDocumentId: String): Uri =
        DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocumentId)

    fun documentUri(treeUri: Uri, documentId: String): Uri =
        DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)

    /** 在库根下按目录名查找子目录，返回 documentId。 */
    fun findChildDirectory(context: Context, treeUri: Uri, folder: String): String? =
        findChild(context, treeUri, DocumentsContract.Document.MIME_TYPE_DIR, folder)

    /** 在指定目录下按名称查找文件，返回 documentId。 */
    fun findChildDocument(
        context: Context,
        treeUri: Uri,
        parentDocumentId: String,
        name: String,
    ): String? = findChild(context, treeUri, null, name, parentDocumentId)

    private fun findChild(
        context: Context,
        treeUri: Uri,
        requiredMimeType: String?,
        name: String,
        parentDocumentId: String = DocumentsContract.getTreeDocumentId(treeUri),
    ): String? {
        val childrenUri = childDocumentsUri(treeUri, parentDocumentId)
        context.contentResolver.query(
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
                val documentId = cursor.getString(0)
                val displayName = cursor.getString(1)
                val mimeType = cursor.getString(2)
                if (displayName != name) continue
                if (requiredMimeType != null && mimeType != requiredMimeType) continue
                return documentId
            }
        }
        return null
    }
}
