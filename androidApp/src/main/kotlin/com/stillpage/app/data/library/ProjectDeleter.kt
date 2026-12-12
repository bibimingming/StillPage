package com.stillpage.app.data.library

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract

/**
 * 项目永久删除（SP-0306）。
 *
 * 只做「从磁盘永久删除」，不提供「移出作品库」语义。
 * 调用方必须先让用户明确确认，本类不承担确认交互。
 */
class ProjectDeleter(private val context: Context) {

    private val resolver get() = context.contentResolver

    fun delete(rootUri: Uri, folder: String): Result<Unit> {
        val projectDirectoryId = SafLibraryDocuments.findChildDirectory(context, rootUri, folder)
            ?: return Result.failure(IllegalStateException("未找到项目目录：$folder"))

        return try {
            val deleted = DocumentsContract.deleteDocument(
                resolver,
                SafLibraryDocuments.documentUri(rootUri, projectDirectoryId),
            )
            if (deleted) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("删除失败，可能没有写权限"))
            }
        } catch (error: Exception) {
            Result.failure(IllegalStateException("删除失败：${error.message}", error))
        }
    }
}
