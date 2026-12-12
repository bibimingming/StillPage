package com.stillpage.app.data.file

import com.stillpage.core.domain.FileAccessError

/** 把文件访问错误转成可展示的中文说明（SP-0403）。 */
internal fun describeFileAccessError(error: FileAccessError): String = when (error) {
    is FileAccessError.NotFound -> "路径不存在：${error.path}"
    is FileAccessError.PermissionDenied -> "权限被拒绝：${error.message}"
    is FileAccessError.Unsupported -> "不支持的操作：${error.operation}"
    is FileAccessError.IoError -> "读写失败：${error.message}"
}
