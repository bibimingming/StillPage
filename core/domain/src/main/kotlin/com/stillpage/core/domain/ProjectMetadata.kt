package com.stillpage.core.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * `project.json` 的序列化模型（格式规范 v1，见 docs/DATA_FORMAT_SPEC.md）。
 *
 * 字段名使用 snake_case，与规范文档一致；未来桌面端读取同一份 JSON。
 */
@Serializable
data class ProjectMetadata(
    @SerialName("format_version") val formatVersion: Int,
    @SerialName("project_id") val projectId: String,
    val title: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    val volumes: List<VolumeRef> = emptyList(),
    val chapters: List<ChapterRef> = emptyList(),
)

@Serializable
data class VolumeRef(
    val id: String,
    val title: String,
    val order: Int,
)

@Serializable
data class ChapterRef(
    val id: String,
    val title: String,
    /** null 表示不属于任何卷。 */
    @SerialName("volume_id") val volumeId: String? = null,
    val order: Int,
    /** 项目内相对路径，例如 chapters/<id>.txt。 */
    val file: String,
)

/** `library.json` 的可重建索引（见规范第 4 节）。 */
@Serializable
data class LibraryIndex(
    @SerialName("format_version") val formatVersion: Int,
    val projects: List<ProjectEntry> = emptyList(),
)

@Serializable
data class ProjectEntry(
    @SerialName("project_id") val projectId: String,
    /** 相对库根的目录名。 */
    val folder: String,
    @SerialName("last_opened_at") val lastOpenedAt: String? = null,
)
