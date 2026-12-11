package com.stillpage.core.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 项目元数据的最小序列化模型（SP-0105 技术验证用）。
 *
 * 注意：这不是最终冻结的项目格式。字段与默认值在 SP-0401 中确认，
 * 本任务只验证「稳定 ID、format_version、相对路径、未知字段保留」能否表达。
 */
@Serializable
data class ProjectMetadata(
    /** 项目格式版本，规范 11.3 要求必须存在，JSON 字段名为 format_version。 */
    @SerialName("format_version")
    val formatVersion: Int,
    /** 稳定项目 ID，不由文件夹名派生。 */
    val projectId: String,
    val title: String,
    val chapters: List<ChapterRef> = emptyList(),
)

@Serializable
data class ChapterRef(
    /** 稳定章节 ID 的持久化形式，值为 UUID 字符串。 */
    val id: String,
    val title: String,
    /** 项目内相对路径，例如 chapters/chapter_001.txt，不写设备绝对路径。 */
    val file: String,
)
