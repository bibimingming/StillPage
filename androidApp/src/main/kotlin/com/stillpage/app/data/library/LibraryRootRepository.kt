package com.stillpage.app.data.library

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.stillpage.app.data.file.SafProjectFileAccess
import com.stillpage.app.data.prefs.AppPreferences
import com.stillpage.core.domain.ProjectFileAccess

/**
 * 小说库根目录的授权与记忆（SP-0302）。
 *
 * 职责：
 * - 保存用户选择的库根目录，并在重启后恢复；
 * - 申请持久 URI 权限；
 * - 检查权限是否仍然有效，供 UI 提示重新选择。
 *
 * 不负责创建目录：库根必须是用户已选择、已存在的目录，不擅自创建不可访问路径。
 */
class LibraryRootRepository(private val context: Context) {

    private val resolver get() = context.contentResolver

    suspend fun savedRoot(): Uri? =
        AppPreferences.getLibraryRootUri(context)?.let(Uri::parse)

    /**
     * 返回绑定当前库根的文件访问接口（SP-0403）。
     *
     * 调用方不应再接触 tree URI；未选择库根时返回 null。
     */
    suspend fun openFileAccess(): ProjectFileAccess? {
        val uri = savedRoot() ?: return null
        return SafProjectFileAccess(context, uri)
    }

    /**
     * 保存用户选择的目录并申请持久权限。
     *
     * @return true 表示持久权限申请成功且已保存；false 表示权限申请失败（未保存）。
     */
    suspend fun saveRoot(uri: Uri): Boolean {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        return try {
            resolver.takePersistableUriPermission(uri, flags)
            AppPreferences.setLibraryRootUri(context, uri.toString())
            true
        } catch (error: SecurityException) {
            false
        }
    }

    /** 检查已保存的目录是否仍拥有读写持久权限。 */
    fun isPermissionValid(uri: Uri): Boolean =
        resolver.persistedUriPermissions.any { permission ->
            permission.uri == uri && permission.isReadPermission && permission.isWritePermission
        }

    suspend fun clear() {
        AppPreferences.clearLibraryRootUri(context)
    }

    /** 把 tree URI 转成用户可读的路径片段，例如 Documents/Stillpage。 */
    fun readablePath(uri: Uri): String {
        val documentId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
        return documentId?.substringAfter(':', documentId)?.takeIf { it.isNotBlank() }
            ?: uri.toString()
    }
}
