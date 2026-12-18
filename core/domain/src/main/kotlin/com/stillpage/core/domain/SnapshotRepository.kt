package com.stillpage.core.domain

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** 快照信息（SP-0605）。 */
data class SnapshotInfo(
    val path: String,
    val createdAt: Instant?,
    val note: String,
    val corrupted: Boolean,
)

/** 快照创建结果。 */
sealed interface SnapshotResult {
    data class Created(val info: SnapshotInfo) : SnapshotResult
    data class Failed(val message: String) : SnapshotResult
}

/**
 * 手动快照仓库（SP-0605）。
 *
 * - 项目级完整副本：`backups/snapshots/<timestamp>/` 含 `project.json`、`chapters/`、`snapshot.json`；
 * - 备注存 `snapshot.json`，随项目迁移；
 * - 默认不自动清理，与自动备份完全分开。
 */
class SnapshotRepository(private val access: ProjectFileAccess) {

    private val timestampFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH-mm-ss-SSS").withZone(ZoneOffset.UTC)

    fun create(
        folder: String,
        note: String,
        now: Instant = Instant.now(),
    ): SnapshotResult {
        val snapshotPath = "$folder/backups/snapshots/${timestampFormatter.format(now)}"
        return try {
            ensureDirectory("$snapshotPath/chapters")

            val projectJson = when (val read = access.readText("$folder/project.json")) {
                is FileAccessResult.Success -> read.value
                is FileAccessResult.Failure -> return SnapshotResult.Failed(
                    "无法读取 project.json：${describe(read.error)}",
                )
            }
            writeOrFail("$snapshotPath/project.json", projectJson)?.let {
                return rollbackAndFail(snapshotPath, it)
            }

            val chapters = when (val listed = access.list("$folder/chapters")) {
                is FileAccessResult.Success -> listed.value.filter { !it.isDirectory }
                is FileAccessResult.Failure -> {
                    if (listed.error is FileAccessError.NotFound) {
                        // 新项目可能尚未创建 chapters 目录：视为没有章节，快照仍然完整。
                        emptyList()
                    } else {
                        // 列出章节目录失败时无法确认章节是否齐全，禁止生成缺章节的快照。
                        return rollbackAndFail(
                            snapshotPath,
                            "无法列出章节目录：${describe(listed.error)}",
                        )
                    }
                }
            }
            for (entry in chapters) {
                val content = when (val read = access.readText(entry.path)) {
                    is FileAccessResult.Success -> read.value
                    is FileAccessResult.Failure -> return rollbackAndFail(
                        snapshotPath,
                        "无法读取 ${entry.path}：${describe(read.error)}",
                    )
                }
                writeOrFail("$snapshotPath/chapters/${entry.path.substringAfterLast('/')}", content)?.let {
                    return rollbackAndFail(snapshotPath, it)
                }
            }

            val snapshotJson = buildJsonObject {
                put("format_version", 1)
                put("created_at", now.toString())
                put("note", note)
            }.toString()
            writeOrFail("$snapshotPath/snapshot.json", snapshotJson)?.let {
                return rollbackAndFail(snapshotPath, it)
            }

            SnapshotResult.Created(
                SnapshotInfo(path = snapshotPath, createdAt = now, note = note, corrupted = false),
            )
        } catch (error: Exception) {
            rollbackAndFail(snapshotPath, error.message ?: "创建快照失败")
        }
    }

    fun list(folder: String): List<SnapshotInfo> {
        val directory = "$folder/backups/snapshots"
        val entries = when (val listed = access.list(directory)) {
            is FileAccessResult.Success -> listed.value.filter { it.isDirectory }
            is FileAccessResult.Failure -> return emptyList()
        }

        return entries.map { entry ->
            val name = entry.path.substringAfterLast('/')
            val createdAt = runCatching {
                java.time.LocalDateTime.parse(name, DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH-mm-ss-SSS"))
                    .toInstant(ZoneOffset.UTC)
            }.getOrNull()
            val note = readNote("${entry.path}/snapshot.json")
            val hasProject = access.exists("${entry.path}/project.json")
            val hasSnapshotJson = access.exists("${entry.path}/snapshot.json")
            SnapshotInfo(
                path = entry.path,
                createdAt = createdAt,
                note = note ?: "",
                corrupted = !hasProject || !hasSnapshotJson || note == null,
            )
        }.sortedByDescending { it.createdAt ?: Instant.EPOCH }
    }

    private fun readNote(path: String): String? {
        val text = (access.readText(path) as? FileAccessResult.Success)?.value ?: return null
        return runCatching {
            Json.parseToJsonElement(text).jsonObject["note"]?.jsonPrimitive?.content
        }.getOrNull()
    }

    private fun ensureDirectory(path: String) {
        if (access.exists(path)) return
        val parent = path.substringBeforeLast('/', missingDelimiterValue = "")
        if (parent.isNotEmpty()) ensureDirectory(parent)
        when (val created = access.createDirectory(path)) {
            is FileAccessResult.Success -> Unit
            is FileAccessResult.Failure -> if (!access.exists(path)) throw IllegalStateException(describe(created.error))
        }
    }

    private fun writeOrFail(path: String, content: String): String? =
        when (val written = access.writeText(path, content)) {
            is FileAccessResult.Success -> null
            is FileAccessResult.Failure -> "写入 $path 失败：${describe(written.error)}"
        }

    private fun rollbackAndFail(snapshotPath: String, message: String): SnapshotResult {
        val cleanup = runCatching { access.delete(snapshotPath) }.getOrNull()
        // 路径本来就不存在（NotFound）不算清理失败；其余失败或异常必须如实说明半成品残留位置。
        val cleanupFailed = cleanup == null ||
            (cleanup is FileAccessResult.Failure && cleanup.error !is FileAccessError.NotFound)
        val suffix = if (cleanupFailed) {
            "；半成品快照清理失败，可能残留：$snapshotPath"
        } else {
            ""
        }
        return SnapshotResult.Failed(message + suffix)
    }

    private fun describe(error: FileAccessError): String = when (error) {
        is FileAccessError.NotFound -> "路径不存在：${error.path}"
        is FileAccessError.PermissionDenied -> "权限被拒绝：${error.message}"
        is FileAccessError.Unsupported -> "不支持的操作：${error.operation}"
        is FileAccessError.IoError -> "读写失败：${error.message}"
    }
}
