package com.stillpage.core.domain

/**
 * 安全写入策略（SP-0602）。
 *
 * 目标：旧正文在新版本被确认前不被销毁；写入失败不返回成功。
 *
 * 分支：
 * - 支持原子替换：写临时文件 → 校验 → `move(tmp, path)` 原子替换；
 * - 不支持原子替换（当前 SAF）：写临时文件 → 校验 → 备份原文件 → 覆盖写 → 校验 → 清理。
 *   覆盖写失败时保留 `.bak` 供恢复，绝不静默吞掉错误。
 */
class SafeWriteStrategy(private val access: ProjectFileAccess) {

    fun writeText(path: String, content: String): FileAccessResult<Unit> {
        return if (access.capabilities.supportsAtomicReplace) {
            writeWithReplace(path, content)
        } else {
            writeWithBackup(path, content)
        }
    }

    /** 临时/备份文件使用标准扩展名，避免 SAF 提供者按 MIME 改写文件名。 */
    private fun tempPathOf(path: String): String = "$path.tmp.txt"

    private fun backupPathOf(path: String): String = "$path.bak.txt"

    /** 原子替换分支：临时文件 + move 替换。 */
    private fun writeWithReplace(path: String, content: String): FileAccessResult<Unit> {
        val tempPath = tempPathOf(path)

        if (!writeAndVerify(tempPath, content)) {
            runCatching { access.delete(tempPath) }
            return fileFailure(FileAccessError.IoError("临时文件写入或校验失败"))
        }
        if (!access.exists(path)) {
            // 新文件不存在时直接把临时文件移正。
            val moved = access.move(tempPath, path)
            if (moved is FileAccessResult.Failure) {
                runCatching { access.delete(tempPath) }
                return fileFailure(moved.error)
            }
            return FileAccessResult.Success(Unit)
        }
        val moved = access.move(tempPath, path)
        if (moved is FileAccessResult.Failure) {
            runCatching { access.delete(tempPath) }
            return fileFailure(FileAccessError.IoError("原子替换失败：${describe(moved.error)}"))
        }
        return FileAccessResult.Success(Unit)
    }

    /** 备份副本分支：临时文件 + 备份 + 覆盖写 + 校验。 */
    private fun writeWithBackup(path: String, content: String): FileAccessResult<Unit> {
        val tempPath = tempPathOf(path)
        val backupPath = backupPathOf(path)

        val original = when (val read = access.readText(path)) {
            is FileAccessResult.Success -> read.value
            is FileAccessResult.Failure -> {
                if (read.error is FileAccessError.NotFound) {
                    null
                } else {
                    return fileFailure(read.error)
                }
            }
        }

        if (!writeAndVerify(tempPath, content)) {
            runCatching { access.delete(tempPath) }
            return fileFailure(FileAccessError.IoError("临时文件写入或校验失败"))
        }

        if (original != null) {
            when (val backup = access.writeText(backupPath, original)) {
                is FileAccessResult.Failure -> {
                    runCatching { access.delete(tempPath) }
                    return fileFailure(
                        FileAccessError.IoError("备份失败，未覆盖原文件：${describe(backup.error)}"),
                    )
                }
                is FileAccessResult.Success -> Unit
            }
        }

        try {
            when (val written = access.writeText(path, content)) {
                is FileAccessResult.Failure -> error(describe(written.error))
                is FileAccessResult.Success -> Unit
            }
            val verify = (access.readText(path) as? FileAccessResult.Success)?.value
            if (verify != content) error("写入后校验失败")
        } catch (error: Exception) {
            runCatching { access.delete(tempPath) }
            return fileFailure(
                FileAccessError.IoError("写入失败，原内容已备份为 $backupPath：${error.message}"),
            )
        }

        runCatching { access.delete(tempPath) }
        runCatching { access.delete(backupPath) }
        return FileAccessResult.Success(Unit)
    }

    private fun writeAndVerify(path: String, content: String): Boolean {
        when (val written = access.writeText(path, content)) {
            is FileAccessResult.Failure -> return false
            is FileAccessResult.Success -> Unit
        }
        val readBack = (access.readText(path) as? FileAccessResult.Success)?.value
        return readBack == content
    }

    private fun fileFailure(error: FileAccessError): FileAccessResult<Unit> =
        FileAccessResult.Failure(error)

    private fun describe(error: FileAccessError): String = when (error) {
        is FileAccessError.NotFound -> "路径不存在：${error.path}"
        is FileAccessError.PermissionDenied -> "权限被拒绝：${error.message}"
        is FileAccessError.Unsupported -> "不支持的操作：${error.operation}"
        is FileAccessError.IoError -> "读写失败：${error.message}"
    }
}
