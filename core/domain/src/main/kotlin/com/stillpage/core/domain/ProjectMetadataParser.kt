package com.stillpage.core.domain

import kotlinx.serialization.SerializationException

/**
 * 把 `project.json` 文本解析为元数据，并区分错误类型（SP-0402）。
 *
 * 纯逻辑：不涉及文件访问，便于单元测试。
 */
object ProjectMetadataParser {

    /** 当前支持的格式版本（与 docs/DATA_FORMAT_SPEC.md 一致）。 */
    const val SUPPORTED_VERSION = 1

    fun parse(json: String): ProjectMetadataResult {
        val metadata = try {
            ProjectMetadataCodec.decode(json).metadata
        } catch (error: SerializationException) {
            return ProjectMetadataResult.Failure(
                ProjectMetadataError.Corrupted(error.message ?: "JSON 解析失败"),
            )
        } catch (error: IllegalArgumentException) {
            return ProjectMetadataResult.Failure(
                ProjectMetadataError.Corrupted(error.message ?: "元数据字段非法"),
            )
        }

        if (metadata.formatVersion != SUPPORTED_VERSION) {
            return ProjectMetadataResult.Failure(
                ProjectMetadataError.UnsupportedVersion(metadata.formatVersion),
            )
        }
        return ProjectMetadataResult.Success(metadata)
    }
}
