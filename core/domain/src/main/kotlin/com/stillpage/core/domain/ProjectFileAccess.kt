package com.stillpage.core.domain

/** 文件访问能力（SP-0403）。 */
data class FileCapabilities(
    /** 是否支持移动/重命名。SAF 不同提供者行为不一致，不支持时必须明确返回。 */
    val supportsRename: Boolean,
    /** 是否支持原子替换。 */
    val supportsAtomicReplace: Boolean,
)

/** 文件访问错误分类。 */
sealed interface FileAccessError {
    data class NotFound(val path: String) : FileAccessError
    data class PermissionDenied(val message: String) : FileAccessError
    data class Unsupported(val operation: String) : FileAccessError
    data class IoError(val message: String) : FileAccessError
}

/** 文件访问结果。 */
sealed interface FileAccessResult<out T> {
    data class Success<T>(val value: T) : FileAccessResult<T>
    data class Failure(val error: FileAccessError) : FileAccessResult<Nothing>
}

/** 目录项。 */
data class ProjectFileEntry(
    /** 相对根的路径，例如 "星海之下/project.json"。 */
    val path: String,
    val isDirectory: Boolean,
)

/**
 * 平台无关的项目文件访问接口（SP-0403）。
 *
 * 设计约束：
 * - 路径使用**相对路径字符串**，不暴露 URI、绝对路径或平台句柄；
 * - 实例绑定一个根（库根或项目根），所有路径相对该根；
 * - 不支持的操作必须返回 [FileAccessError.Unsupported]，不得假装成功。
 *
 * Android 提供 SAF 实现，未来桌面端可用 Java NIO 实现同一接口。
 */
interface ProjectFileAccess {

    val capabilities: FileCapabilities

    /** 列出目录下的直接子项；[path] 为空字符串表示根。 */
    fun list(path: String): FileAccessResult<List<ProjectFileEntry>>

    fun readText(path: String): FileAccessResult<String>

    /** 按字节读取，供需要检测编码/BOM 的调用方使用（SP-0404）。 */
    fun readBytes(path: String): FileAccessResult<ByteArray>

    /** 覆盖写文本；文件不存在时创建。 */
    fun writeText(path: String, content: String): FileAccessResult<Unit>

    fun createDirectory(path: String): FileAccessResult<Unit>

    /** 删除文件或目录（目录递归删除）。 */
    fun delete(path: String): FileAccessResult<Unit>

    /** 移动或重命名；能力不支持时返回 [FileAccessError.Unsupported]。 */
    fun move(from: String, to: String): FileAccessResult<Unit>

    fun exists(path: String): Boolean
}
