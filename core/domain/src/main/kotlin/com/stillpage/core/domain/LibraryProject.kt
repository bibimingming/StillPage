package com.stillpage.core.domain

import java.time.Instant

/**
 * 作品库列表中的一项（显示用，不持久化）。
 *
 * 标题与更新时间来自 `project.json`，不写入 `library.json`（见 SP-0301 决策）。
 */
data class LibraryProject(
    val folder: String,
    val projectId: ProjectId,
    val title: String,
    val updatedAt: Instant?,
)

/**
 * 解析单个项目的 `project.json` 内容（SP-0303）。
 *
 * 纯函数，便于在 JVM 上测试；文件读取由平台层负责。
 */
object LibraryProjectParser {

    /** 支持的格式版本。遇到更高版本时拒绝，避免按旧规则处理新数据。 */
    const val SUPPORTED_FORMAT_VERSION = 1

    /**
     * @throws IllegalArgumentException 格式版本不支持或 ID 非法时抛出。
     * @throws kotlinx.serialization.SerializationException JSON 非法或缺少必填字段时抛出。
     */
    fun parse(folder: String, json: String): LibraryProject {
        val decoded = ProjectMetadataCodec.decode(json)
        require(decoded.metadata.formatVersion == SUPPORTED_FORMAT_VERSION) {
            "不支持的格式版本：${decoded.metadata.formatVersion}"
        }
        return LibraryProject(
            folder = folder,
            projectId = ProjectId.fromPersisted(decoded.metadata.projectId),
            title = decoded.metadata.title,
            updatedAt = runCatching { Instant.parse(decoded.metadata.updatedAt) }.getOrNull(),
        )
    }
}
