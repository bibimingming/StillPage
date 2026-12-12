package com.stillpage.app.data.library

import android.content.Context
import android.net.Uri
import com.stillpage.core.domain.LibraryProject
import com.stillpage.core.domain.LibraryProjectLookup
import com.stillpage.core.domain.ProjectId

/**
 * 按稳定项目 ID 打开作品（SP-0305）。
 *
 * 通过扫描库根并匹配 project_id 定位项目，不依赖目录名；
 * 索引缺失或项目被移动时仍可找到。找不到时返回可诊断错误。
 */
class OpenProjectUseCase(
    context: Context,
    private val scanner: LibraryScanner = LibraryScanner(context),
) {

    fun open(rootUri: Uri, projectId: ProjectId): Result<LibraryProject> {
        val scanResult = try {
            scanner.scan(rootUri)
        } catch (error: Exception) {
            return Result.failure(IllegalStateException("读取作品库失败：${error.message}", error))
        }
        val project = LibraryProjectLookup.find(scanResult.projects, projectId)
            ?: return Result.failure(
                IllegalStateException("未找到该作品，可能已被移动、删除或 project.json 损坏"),
            )
        return Result.success(project)
    }
}
