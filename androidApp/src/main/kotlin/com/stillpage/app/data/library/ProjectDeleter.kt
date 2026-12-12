package com.stillpage.app.data.library

import com.stillpage.app.data.file.describeFileAccessError
import com.stillpage.core.domain.FileAccessResult
import com.stillpage.core.domain.ProjectFileAccess

/**
 * 项目永久删除（SP-0306，SP-0403 改为接口访问）。
 *
 * 只做「从磁盘永久删除」，不提供「移出作品库」语义。
 * 调用方必须先让用户明确确认，本类不承担确认交互。
 */
class ProjectDeleter(private val access: ProjectFileAccess) {

    fun delete(folder: String): Result<Unit> = when (val result = access.delete(folder)) {
        is FileAccessResult.Success -> Result.success(Unit)
        is FileAccessResult.Failure -> Result.failure(
            IllegalStateException("删除失败：${describeFileAccessError(result.error)}"),
        )
    }
}
