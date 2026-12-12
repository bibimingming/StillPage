package com.stillpage.core.domain

import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ProjectMetadataMapperTest {

    private val createdAt = Instant.parse("2026-12-11T15:30:00Z")
    private val updatedAt = Instant.parse("2026-12-11T16:45:12Z")

    private fun sampleProject(): Project {
        val volumeId = VolumeId.generate()
        return Project(
            id = ProjectId.generate(),
            title = "星海之下",
            volumes = listOf(Volume(volumeId, "第一卷 雨夜", order = 0)),
            chapters = listOf(
                Chapter(
                    id = ChapterId.generate(),
                    title = "第一章 雨夜",
                    volumeId = volumeId,
                    order = 0,
                    file = "chapters/chapter_001.txt",
                ),
                Chapter(
                    id = ChapterId.generate(),
                    title = "无卷章节",
                    volumeId = null,
                    order = 1,
                    file = "chapters/chapter_002.txt",
                ),
            ),
        )
    }

    @Test
    fun `领域模型与元数据往返一致`() {
        val project = sampleProject()

        val metadata = ProjectMetadataMapper.toMetadata(project, createdAt, updatedAt).getOrThrow()
        val restored = ProjectMetadataMapper.toProject(metadata).getOrThrow()

        assertEquals(project, restored)
        assertEquals(createdAt.toString(), metadata.createdAt)
        assertEquals(updatedAt.toString(), metadata.updatedAt)
        assertEquals(2, metadata.chapters.size)
        assertEquals(null, metadata.chapters[1].volumeId)
    }

    @Test
    fun `章节缺少文件路径时映射失败`() {
        val project = sampleProject().copy(
            chapters = listOf(
                Chapter(
                    id = ChapterId.generate(),
                    title = "无文件章节",
                    volumeId = null,
                    order = 0,
                    file = null,
                ),
            ),
        )

        val result = ProjectMetadataMapper.toMetadata(project, createdAt, updatedAt)

        assertTrue(result.isFailure)
    }

    @Test
    fun `非法项目ID映射失败`() {
        val metadata = ProjectMetadata(
            formatVersion = 1,
            projectId = "第一章 雨夜",
            title = "星海之下",
            createdAt = createdAt.toString(),
            updatedAt = updatedAt.toString(),
        )

        val result = ProjectMetadataMapper.toProject(metadata)

        assertTrue(result.isFailure)
    }

    @Test
    fun `章节引用不存在的卷映射失败`() {
        val metadata = ProjectMetadata(
            formatVersion = 1,
            projectId = ProjectId.generate().value,
            title = "悬空引用",
            createdAt = createdAt.toString(),
            updatedAt = updatedAt.toString(),
            chapters = listOf(
                ChapterRef(
                    id = ChapterId.generate().value,
                    title = "第一章",
                    volumeId = VolumeId.generate().value,
                    order = 0,
                    file = "chapters/a.txt",
                ),
            ),
        )

        val result = ProjectMetadataMapper.toProject(metadata)

        assertTrue(result.isFailure)
    }

    @Test
    fun `负排序映射失败`() {
        val metadata = ProjectMetadata(
            formatVersion = 1,
            projectId = ProjectId.generate().value,
            title = "负排序",
            createdAt = createdAt.toString(),
            updatedAt = updatedAt.toString(),
            chapters = listOf(
                ChapterRef(
                    id = ChapterId.generate().value,
                    title = "第一章",
                    volumeId = null,
                    order = -1,
                    file = "chapters/a.txt",
                ),
            ),
        )

        val result = ProjectMetadataMapper.toProject(metadata)

        assertTrue(result.isFailure)
    }
}
