package com.stillpage.core.domain

import java.time.Instant

/**
 * 作品库索引中的一条项目记录。
 *
 * 只存定位信息（稳定 ID、目录名、最近打开时间），不存作品标题、字数等展示数据：
 * 这些数据在显示时从项目的 project.json 读取，避免索引与项目文件双重事实来源。
 */
data class LibraryEntry(
    val projectId: ProjectId,
    val folder: String,
    val lastOpenedAt: Instant? = null,
)

/**
 * 统一小说库索引。
 *
 * 这是**可重建缓存**，不是权威数据：权威是每个项目目录里的 project.json。
 * 索引丢失或损坏时，通过扫描目录并读取 project_id 重建。
 */
data class Library(val entries: List<LibraryEntry> = emptyList()) {
    init {
        require(entries.map { it.projectId }.distinct().size == entries.size) {
            "项目 ID 重复"
        }
        require(entries.map { it.folder }.distinct().size == entries.size) {
            "项目目录名重复"
        }
    }

    fun findByProjectId(projectId: ProjectId): LibraryEntry? =
        entries.firstOrNull { it.projectId == projectId }

    fun findByFolder(folder: String): LibraryEntry? =
        entries.firstOrNull { it.folder == folder }
}

/** 扫描项目目录后得到的摘要，用于重建索引。 */
data class ScannedProject(
    val folder: String,
    val projectId: ProjectId,
)

/**
 * 索引重建。
 *
 * 规则：
 * - 身份以 project_id 为准，目录名只用于定位；
 * - 同一 project_id 只保留第一条扫描结果（异常重复目录不会造成索引异常）；
 * - 上一次索引中的 last_opened_at 按 project_id 保留，重建不丢失打开时间。
 */
object LibraryRebuilder {

    fun rebuild(scanned: List<ScannedProject>, previous: Library? = null): Library {
        val previousById = previous?.entries?.associateBy { it.projectId }.orEmpty()
        val entries = scanned
            .distinctBy { it.projectId }
            .map { project ->
                LibraryEntry(
                    projectId = project.projectId,
                    folder = project.folder,
                    lastOpenedAt = previousById[project.projectId]?.lastOpenedAt,
                )
            }
        return Library(entries)
    }
}

/**
 * 领域索引与 library.json 序列化模型之间的映射。
 *
 * 时间使用 ISO 8601 UTC 字符串；解析失败时按「无最近打开时间」处理，
 * 不让一条坏时间导致整个索引不可用。
 */
object LibraryMapper {

    const val FORMAT_VERSION = 1

    fun toDto(library: Library): LibraryIndex = LibraryIndex(
        formatVersion = FORMAT_VERSION,
        projects = library.entries.map { entry ->
            ProjectEntry(
                projectId = entry.projectId.value,
                folder = entry.folder,
                lastOpenedAt = entry.lastOpenedAt?.toString(),
            )
        },
    )

    fun fromDto(index: LibraryIndex): Library = Library(
        entries = index.projects.map { entry ->
            LibraryEntry(
                projectId = ProjectId.fromPersisted(entry.projectId),
                folder = entry.folder,
                lastOpenedAt = entry.lastOpenedAt?.let { value ->
                    runCatching { Instant.parse(value) }.getOrNull()
                },
            )
        },
    )
}
