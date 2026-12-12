package com.stillpage.core.domain

/**
 * 项目结构校验（SP-0405）。
 *
 * 只诊断、只读；不删除、不覆盖、不修改任何文件。
 * 修复动作必须由独立任务实现并要求用户确认。
 */
class ProjectValidator(private val access: ProjectFileAccess) {

    fun validate(folder: String): ProjectDiagnostics {
        val issues = mutableListOf<ProjectIssue>()
        val projectJsonPath = "$folder/project.json"

        val metadata = when (val read = access.readText(projectJsonPath)) {
            is FileAccessResult.Failure -> {
                issues += ProjectIssue.CorruptedMetadata(
                    if (read.error is FileAccessError.NotFound) {
                        "缺少 project.json"
                    } else {
                        describe(read.error)
                    },
                )
                return ProjectDiagnostics(folder, issues, 0)
            }
            is FileAccessResult.Success -> when (val parsed = ProjectMetadataParser.parse(read.value)) {
                is ProjectMetadataResult.Failure -> {
                    issues += toIssue(parsed.error)
                    return ProjectDiagnostics(folder, issues, 0)
                }
                is ProjectMetadataResult.Success -> parsed.metadata
            }
        }

        metadata.volumes
            .groupBy { it.id }
            .filter { it.value.size > 1 }
            .keys
            .forEach { issues += ProjectIssue.DuplicateVolumeId(it) }

        metadata.chapters
            .groupBy { it.id }
            .filter { it.value.size > 1 }
            .keys
            .forEach { issues += ProjectIssue.DuplicateChapterId(it) }

        val volumeIds = metadata.volumes.map { it.id }.toSet()
        val referencedFiles = mutableSetOf<String>()

        for (chapter in metadata.chapters) {
            chapter.volumeId?.let { volumeId ->
                if (volumeId !in volumeIds) {
                    issues += ProjectIssue.UnknownVolumeReference(chapter.id, volumeId)
                }
            }
            if (!isValidRelativePath(chapter.file)) {
                issues += ProjectIssue.InvalidPath(chapter.id, chapter.file)
                continue
            }
            referencedFiles += chapter.file
            if (!access.exists("$folder/${chapter.file}")) {
                issues += ProjectIssue.MissingChapterFile(chapter.id, chapter.title, chapter.file)
            }
        }

        when (val listed = access.list("$folder/chapters")) {
            is FileAccessResult.Success -> {
                listed.value
                    .filter { !it.isDirectory }
                    .filter { !isAuxiliaryFile(it.path.substringAfterLast('/')) }
                    .forEach { entry ->
                        val relative = entry.path.removePrefix("$folder/")
                        if (relative !in referencedFiles) {
                            issues += ProjectIssue.OrphanFile(relative)
                        }
                    }
            }
            // chapters/ 目录不存在时没有孤立文件可言。
            is FileAccessResult.Failure -> Unit
        }

        return ProjectDiagnostics(
            folder = folder,
            issues = issues,
            checkedChapters = metadata.chapters.size,
        )
    }

    private fun isValidRelativePath(path: String): Boolean =
        path.isNotBlank() &&
            !path.startsWith("/") &&
            !path.contains("..") &&
            path.startsWith("chapters/")

    private fun isAuxiliaryFile(name: String): Boolean =
        name.startsWith(".") || name.endsWith(".bak")

    private fun toIssue(error: ProjectMetadataError): ProjectIssue = when (error) {
        is ProjectMetadataError.UnsupportedVersion -> ProjectIssue.UnsupportedVersion(error.version)
        is ProjectMetadataError.Corrupted -> ProjectIssue.CorruptedMetadata(error.message)
        ProjectMetadataError.Missing -> ProjectIssue.CorruptedMetadata("缺少 project.json")
        is ProjectMetadataError.PermissionDenied -> ProjectIssue.CorruptedMetadata("权限被拒绝：${error.message}")
        is ProjectMetadataError.WriteFailed -> ProjectIssue.CorruptedMetadata(error.message)
    }

    private fun describe(error: FileAccessError): String = when (error) {
        is FileAccessError.NotFound -> "路径不存在：${error.path}"
        is FileAccessError.PermissionDenied -> "权限被拒绝：${error.message}"
        is FileAccessError.Unsupported -> "不支持的操作：${error.operation}"
        is FileAccessError.IoError -> "读取失败：${error.message}"
    }
}
