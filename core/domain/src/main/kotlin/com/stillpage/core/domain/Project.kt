package com.stillpage.core.domain

import java.util.UUID

/**
 * 项目（作品）的稳定身份。
 *
 * 约束来源：docs/PRODUCT_ARCHITECTURE.md 6.3
 * - 项目 ID 必须稳定且唯一
 * - 不得由标题或文件夹名派生
 */
@JvmInline
value class ProjectId private constructor(val value: String) {
    companion object {
        private val UUID_PATTERN =
            Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")

        fun generate(): ProjectId = ProjectId(UUID.randomUUID().toString())

        fun fromPersisted(raw: String): ProjectId {
            require(UUID_PATTERN.matches(raw)) { "非法的项目 ID：$raw" }
            return ProjectId(raw)
        }
    }
}

/** 卷的稳定身份，规则同 [ProjectId]。 */
@JvmInline
value class VolumeId private constructor(val value: String) {
    companion object {
        private val UUID_PATTERN =
            Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")

        fun generate(): VolumeId = VolumeId(UUID.randomUUID().toString())

        fun fromPersisted(raw: String): VolumeId {
            require(UUID_PATTERN.matches(raw)) { "非法的卷 ID：$raw" }
            return VolumeId(raw)
        }
    }
}

/**
 * 卷。
 *
 * [order] 是卷在作品内的排序值，独立于标题与文件名。
 * 编号展示规则（阿拉伯数字、中文数字、起始值）尚未确认，不在此实现。
 */
data class Volume(
    val id: VolumeId,
    val title: String,
    val order: Int,
) {
    init {
        require(order >= 0) { "卷排序不能为负：$order" }
    }
}

/**
 * 章节。
 *
 * 章节标题、排序与正文分离保存；[file] 是项目内相对路径，当前允许为空，
 * 是否必填属于未决事项（项目格式在 SP-0401 冻结）。
 */
data class Chapter(
    val id: ChapterId,
    val title: String,
    val volumeId: VolumeId?,
    val order: Int,
    val file: String? = null,
) {
    init {
        require(order >= 0) { "章节排序不能为负：$order" }
    }
}

/**
 * 作品。
 *
 * 允许没有卷时直接包含章节：此时 [Chapter.volumeId] 为 null。
 */
data class Project(
    val id: ProjectId,
    val title: String,
    val volumes: List<Volume> = emptyList(),
    val chapters: List<Chapter> = emptyList(),
) {
    init {
        require(volumes.map { it.id }.distinct().size == volumes.size) {
            "卷 ID 重复"
        }
        require(chapters.map { it.id }.distinct().size == chapters.size) {
            "章节 ID 重复"
        }
        val volumeIds = volumes.map { it.id }.toSet()
        require(chapters.all { it.volumeId == null || it.volumeId in volumeIds }) {
            "存在章节引用了不存在的卷"
        }
    }

    /**
     * 按阅读顺序排列章节：先无卷章节，再按卷的 [Volume.order]，
     * 同一卷内按 [Chapter.order]。
     *
     * 「无卷章节是否应排在最前」尚未确认，当前按最前处理，属于待确认假设。
     */
    fun sortedChapters(): List<Chapter> {
        val volumeOrder = volumes.associate { it.id to it.order }
        return chapters.sortedWith(
            compareBy(
                { chapter ->
                    val volumeId = chapter.volumeId
                    if (volumeId == null) -1 else volumeOrder[volumeId] ?: Int.MAX_VALUE
                },
                { it.order },
            ),
        )
    }
}
