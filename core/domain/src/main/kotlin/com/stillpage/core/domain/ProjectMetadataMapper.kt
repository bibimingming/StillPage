package com.stillpage.core.domain

import java.time.Instant

/**
 * 领域模型 `Project` 与序列化模型 `ProjectMetadata` 之间的映射（SP-0402）。
 *
 * 设计取舍：
 * - `Project` 不携带时间字段，时间由调用方传入（读取时保留原值，写入时用当前时间）；
 * - 章节文件路径在格式 v1 中必填，领域模型允许 null，映射时缺失会返回失败；
 * - 反向映射会利用 `Project` 构造器校验 ID、卷引用与排序等不变量。
 */
object ProjectMetadataMapper {

    fun toMetadata(
        project: Project,
        createdAt: Instant,
        updatedAt: Instant,
    ): Result<ProjectMetadata> {
        val chapterRefs = mutableListOf<ChapterRef>()
        for (chapter in project.chapters) {
            val file = chapter.file
                ?: return Result.failure(
                    IllegalArgumentException("章节「${chapter.title}」缺少文件路径"),
                )
            chapterRefs += ChapterRef(
                id = chapter.id.value,
                title = chapter.title,
                volumeId = chapter.volumeId?.value,
                order = chapter.order,
                file = file,
            )
        }

        return Result.success(
            ProjectMetadata(
                formatVersion = ProjectMetadataParser.SUPPORTED_VERSION,
                projectId = project.id.value,
                title = project.title,
                createdAt = createdAt.toString(),
                updatedAt = updatedAt.toString(),
                volumes = project.volumes.map { volume ->
                    VolumeRef(id = volume.id.value, title = volume.title, order = volume.order)
                },
                chapters = chapterRefs,
            ),
        )
    }

    fun toProject(metadata: ProjectMetadata): Result<Project> {
        return runCatching {
            val projectId = ProjectId.fromPersisted(metadata.projectId)
            val volumes = metadata.volumes.map { volume ->
                Volume(
                    id = VolumeId.fromPersisted(volume.id),
                    title = volume.title,
                    order = volume.order,
                )
            }
            val chapters = metadata.chapters.map { chapter ->
                Chapter(
                    id = ChapterId.fromPersisted(chapter.id),
                    title = chapter.title,
                    volumeId = chapter.volumeId?.let { VolumeId.fromPersisted(it) },
                    order = chapter.order,
                    file = chapter.file,
                )
            }
            Project(
                id = projectId,
                title = metadata.title,
                volumes = volumes,
                chapters = chapters,
            )
        }
    }
}
