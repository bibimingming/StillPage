package com.stillpage.app.data.library

import com.stillpage.core.domain.LibraryProject
import com.stillpage.core.domain.LibraryProjectLookup
import com.stillpage.core.domain.ProjectId

/**
 * 按稳定项目 ID 打开作品（SP-0305，SP-0403 改为接口访问）。
 *
 * 通过扫描库根并匹配 project_id 定位，不依赖目录名；
 * 找不到时返回可诊断错误。
 */
class OpenProjectUseCase(private val scanner: LibraryScanner) {

    fun open(projectId: ProjectId): Result<LibraryProject> {
        val scanResult = runCatching { scanner.scan() }.getOrElse { error ->
            return Result.failure(IllegalStateException("读取作品库失败：${error.message}", error))
        }
        val project = LibraryProjectLookup.find(scanResult.projects, projectId)
            ?: return Result.failure(
                IllegalStateException("未找到该作品，可能已被移动、删除或 project.json 损坏"),
            )
        return Result.success(project)
    }
}
