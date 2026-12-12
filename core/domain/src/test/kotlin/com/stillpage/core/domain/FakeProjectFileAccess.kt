package com.stillpage.core.domain

/**
 * 内存中的 [ProjectFileAccess] 实现（SP-0403 测试用）。
 *
 * 用于在 JVM 上验证调用方逻辑，不涉及任何平台 API。
 */
class FakeProjectFileAccess(
    initialFiles: Map<String, String> = emptyMap(),
    override val capabilities: FileCapabilities = FileCapabilities(
        supportsRename = true,
        supportsAtomicReplace = false,
    ),
) : ProjectFileAccess {

    private val files = initialFiles.toMutableMap()
    private val directories = mutableSetOf<String>()

    init {
        files.keys.forEach { path ->
            parentDirectories(path).forEach { directories += it }
        }
    }

    override fun list(path: String): FileAccessResult<List<ProjectFileEntry>> {
        if (path.isNotEmpty() && !exists(path)) {
            return FileAccessResult.Failure(FileAccessError.NotFound(path))
        }
        val prefix = if (path.isEmpty()) "" else "$path/"
        val entries = mutableListOf<ProjectFileEntry>()

        files.keys
            .filter { it.startsWith(prefix) && it != path }
            .forEach { filePath ->
                val remainder = filePath.removePrefix(prefix)
                if (!remainder.contains('/')) {
                    entries += ProjectFileEntry(filePath, isDirectory = false)
                }
            }
        directories
            .filter { it.startsWith(prefix) && it != path }
            .forEach { directory ->
                val remainder = directory.removePrefix(prefix)
                if (!remainder.contains('/') && remainder.isNotEmpty()) {
                    val entryPath = prefix + remainder
                    if (entries.none { it.path == entryPath }) {
                        entries += ProjectFileEntry(entryPath, isDirectory = true)
                    }
                }
            }
        return FileAccessResult.Success(entries.sortedBy { it.path })
    }

    override fun readText(path: String): FileAccessResult<String> {
        val content = files[path]
            ?: return FileAccessResult.Failure(FileAccessError.NotFound(path))
        return FileAccessResult.Success(content)
    }

    override fun readBytes(path: String): FileAccessResult<ByteArray> {
        val content = files[path]
            ?: return FileAccessResult.Failure(FileAccessError.NotFound(path))
        return FileAccessResult.Success(content.toByteArray(Charsets.UTF_8))
    }

    override fun writeText(path: String, content: String): FileAccessResult<Unit> {
        val parent = path.substringBeforeLast('/', missingDelimiterValue = "")
        if (parent.isNotEmpty() && !exists(parent)) {
            return FileAccessResult.Failure(FileAccessError.NotFound(parent))
        }
        files[path] = content
        parentDirectories(path).forEach { directories += it }
        return FileAccessResult.Success(Unit)
    }

    override fun createDirectory(path: String): FileAccessResult<Unit> {
        if (exists(path)) {
            return FileAccessResult.Failure(FileAccessError.IoError("已存在：$path"))
        }
        directories += path
        parentDirectories(path).forEach { directories += it }
        return FileAccessResult.Success(Unit)
    }

    override fun delete(path: String): FileAccessResult<Unit> {
        if (!exists(path)) {
            return FileAccessResult.Failure(FileAccessError.NotFound(path))
        }
        files.keys.filter { it == path || it.startsWith("$path/") }.forEach { files.remove(it) }
        directories.filter { it == path || it.startsWith("$path/") }.forEach { directories.remove(it) }
        return FileAccessResult.Success(Unit)
    }

    override fun move(from: String, to: String): FileAccessResult<Unit> {
        if (!capabilities.supportsRename) {
            return FileAccessResult.Failure(FileAccessError.Unsupported("move"))
        }
        val content = files[from]
            ?: return FileAccessResult.Failure(FileAccessError.NotFound(from))
        files.remove(from)
        files[to] = content
        parentDirectories(to).forEach { directories += it }
        return FileAccessResult.Success(Unit)
    }

    override fun exists(path: String): Boolean =
        files.containsKey(path) ||
            directories.contains(path) ||
            files.keys.any { it.startsWith("$path/") } ||
            directories.any { it.startsWith("$path/") }

    private fun parentDirectories(path: String): List<String> {
        val parts = path.split('/').filter { it.isNotEmpty() }
        return (1 until parts.size).map { index ->
            parts.take(index).joinToString("/")
        }
    }
}
