package com.stillpage.core.domain

import java.time.Instant
import kotlinx.serialization.json.Json

/** 恢复结果（SP-0606）。 */
sealed interface RestoreResult {
    data class Restored(val protectionPath: String) : RestoreResult
    data class Failed(val message: String) : RestoreResult
}

/**
 * 快照恢复（SP-0606）。
 *
 * 流程：
 * 1. 校验快照完整（snapshot.json、project.json 可解析、章节文件存在）；
 * 2. 用 [SnapshotRepository] 为当前版本创建保护副本；
 * 3. 用快照内容完整替换当前项目（project.json + chapters，含删除多余章节）；
 * 4. 失败时尽力回滚保护副本并如实报告。
 */
class RestoreUseCase(
    private val access: ProjectFileAccess,
    private val snapshotRepository: SnapshotRepository,
) {
    fun restore(
        folder: String,
        snapshotPath: String,
        now: Instant = Instant.now(),
    ): RestoreResult {
        validateSnapshot(snapshotPath)?.let { return RestoreResult.Failed(it) }

        val protectionPath = when (val created = snapshotRepository.create(folder, "恢复前保护", now)) {
            is SnapshotResult.Created -> created.info.path
            is SnapshotResult.Failed -> return RestoreResult.Failed("无法创建保护副本：${created.message}")
        }

        return try {
            replaceProject(folder, snapshotPath)
            if (access.readText("$folder/project.json") is FileAccessResult.Failure) {
                throw IllegalStateException("恢复后无法读取 project.json")
            }
            RestoreResult.Restored(protectionPath)
        } catch (error: Exception) {
            runCatching { replaceProject(folder, protectionPath) }
            RestoreResult.Failed("恢复失败，已尝试回滚：${error.message}")
        }
    }

    private fun validateSnapshot(snapshotPath: String): String? {
        val snapshotJson = when (val read = access.readText("$snapshotPath/snapshot.json")) {
            is FileAccessResult.Success -> read.value
            is FileAccessResult.Failure -> return "快照缺少 snapshot.json"
        }
        runCatching { Json.parseToJsonElement(snapshotJson) }
            .getOrElse { return "快照 snapshot.json 损坏" }

        val projectJson = when (val read = access.readText("$snapshotPath/project.json")) {
            is FileAccessResult.Success -> read.value
            is FileAccessResult.Failure -> return "快照缺少 project.json"
        }
        val parsed = when (val result = ProjectMetadataParser.parse(projectJson)) {
            is ProjectMetadataResult.Success -> result.metadata
            is ProjectMetadataResult.Failure -> return "快照 project.json 损坏"
        }
        for (chapter in parsed.chapters) {
            if (!access.exists("$snapshotPath/${chapter.file}")) {
                return "快照缺少章节文件：${chapter.file}"
            }
        }
        return null
    }

    private fun replaceProject(folder: String, sourcePath: String) {
        ensureDirectory("$folder/chapters")

        val projectJson = (access.readText("$sourcePath/project.json") as FileAccessResult.Success).value
        val projectWrite = SafeWriteStrategy(access).writeText("$folder/project.json", projectJson)
        if (projectWrite is FileAccessResult.Failure) {
            throw IllegalStateException("写入 project.json 失败")
        }

        val sourceChapters = listChapters(sourcePath)
        val sourceNames = sourceChapters.map { it.path.substringAfterLast('/') }.toSet()
        for (entry in sourceChapters) {
            val name = entry.path.substringAfterLast('/')
            val content = (access.readText(entry.path) as FileAccessResult.Success).value
            val written = SafeWriteStrategy(access).writeText("$folder/chapters/$name", content)
            if (written is FileAccessResult.Failure) {
                throw IllegalStateException("写入章节 $name 失败")
            }
        }

        for (entry in listChapters(folder)) {
            val name = entry.path.substringAfterLast('/')
            if (name !in sourceNames) {
                access.delete(entry.path)
            }
        }
    }

    private fun listChapters(folder: String): List<ProjectFileEntry> =
        when (val listed = access.list("$folder/chapters")) {
            is FileAccessResult.Success -> listed.value.filter { !it.isDirectory }
            is FileAccessResult.Failure -> emptyList()
        }

    private fun ensureDirectory(path: String) {
        if (access.exists(path)) return
        val parent = path.substringBeforeLast('/', missingDelimiterValue = "")
        if (parent.isNotEmpty()) ensureDirectory(parent)
        when (val created = access.createDirectory(path)) {
            is FileAccessResult.Success -> Unit
            is FileAccessResult.Failure -> if (!access.exists(path)) {
                throw IllegalStateException("无法创建目录：$path")
            }
        }
    }
}
