package com.stillpage.core.domain

/** 项目结构问题（SP-0405）。只描述问题，不包含修复动作。 */
sealed interface ProjectIssue {
    data class MissingChapterFile(
        val chapterId: String,
        val title: String,
        val path: String,
    ) : ProjectIssue

    data class OrphanFile(val path: String) : ProjectIssue

    data class InvalidPath(val chapterId: String, val path: String) : ProjectIssue

    data class UnsupportedVersion(val version: Int) : ProjectIssue

    data class DuplicateChapterId(val chapterId: String) : ProjectIssue

    data class DuplicateVolumeId(val volumeId: String) : ProjectIssue

    data class UnknownVolumeReference(
        val chapterId: String,
        val volumeId: String,
    ) : ProjectIssue

    data class CorruptedMetadata(val message: String) : ProjectIssue
}

/** 项目诊断结果。 */
data class ProjectDiagnostics(
    val folder: String,
    val issues: List<ProjectIssue>,
    val checkedChapters: Int,
) {
    val isHealthy: Boolean get() = issues.isEmpty()
}
