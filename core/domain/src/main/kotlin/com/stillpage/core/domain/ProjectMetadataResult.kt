package com.stillpage.core.domain

/** 项目元数据错误分类（SP-0402）。 */
sealed interface ProjectMetadataError {
    /** project.json 不存在。 */
    data object Missing : ProjectMetadataError

    /** JSON 非法、缺少必填字段或字段语义非法。 */
    data class Corrupted(val message: String) : ProjectMetadataError

    /** 格式版本高于当前支持版本，不能按 v1 处理。 */
    data class UnsupportedVersion(val version: Int) : ProjectMetadataError

    /** SAF 权限失效或不可访问。 */
    data class PermissionDenied(val message: String) : ProjectMetadataError

    /** 写入失败（含读回校验失败）。 */
    data class WriteFailed(val message: String) : ProjectMetadataError
}

/** 元数据读取/写入结果。 */
sealed interface ProjectMetadataResult {
    data class Success(val metadata: ProjectMetadata) : ProjectMetadataResult
    data class Failure(val error: ProjectMetadataError) : ProjectMetadataResult
}
