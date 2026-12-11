package com.stillpage.core.domain

import kotlinx.serialization.SerializationException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ProjectMetadataCodecTest {

    private val sampleJson = """
        {
          "format_version": 1,
          "project_id": "123e4567-e89b-12d3-a456-426614174000",
          "title": "星海之下",
          "created_at": "2026-12-11T15:30:00Z",
          "updated_at": "2026-12-11T16:45:12Z",
          "volumes": [
            {
              "id": "223e4567-e89b-12d3-a456-426614174111",
              "title": "第一卷 雨夜",
              "order": 0
            }
          ],
          "chapters": [
            {
              "id": "323e4567-e89b-12d3-a456-426614174222",
              "title": "第一章 雨夜",
              "volume_id": "223e4567-e89b-12d3-a456-426614174111",
              "order": 0,
              "file": "chapters/323e4567-e89b-12d3-a456-426614174222.txt"
            },
            {
              "id": "423e4567-e89b-12d3-a456-426614174333",
              "title": "无卷章节示例",
              "volume_id": null,
              "order": 0,
              "file": "chapters/423e4567-e89b-12d3-a456-426614174333.txt"
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `示例项目往返序列化保持字段`() {
        val decoded = ProjectMetadataCodec.decode(sampleJson)
        val encoded = ProjectMetadataCodec.encode(decoded.metadata, decoded.originalTree)
        val decodedAgain = ProjectMetadataCodec.decode(encoded)

        assertEquals(decoded.metadata, decodedAgain.metadata)
        assertEquals(1, decoded.metadata.formatVersion)
        assertEquals(2, decoded.metadata.chapters.size)
        assertEquals(
            "chapters/323e4567-e89b-12d3-a456-426614174222.txt",
            decoded.metadata.chapters[0].file,
        )
        assertEquals(null, decoded.metadata.chapters[1].volumeId)
    }

    @Test
    fun `顶层未知字段读取后写回仍然保留`() {
        val withUnknown = sampleJson.replaceFirst(
            "\"format_version\": 1,",
            "\"format_version\": 1,\n  \"future_top_level\": {\"note\": \"keep-me\"},",
        )

        val decoded = ProjectMetadataCodec.decode(withUnknown)
        val encoded = ProjectMetadataCodec.encode(
            decoded.metadata.copy(title = "改名后作品"),
            decoded.originalTree,
        )

        assertTrue(encoded.contains("future_top_level"))
        assertTrue(encoded.contains("keep-me"))
        assertTrue(encoded.contains("改名后作品"))
    }

    @Test
    fun `章节内的嵌套未知字段保留`() {
        val withNested = sampleJson.replaceFirst(
            "\"file\": \"chapters/323e4567-e89b-12d3-a456-426614174222.txt\"",
            "\"file\": \"chapters/323e4567-e89b-12d3-a456-426614174222.txt\",\n              \"future_chapter_field\": \"keep-nested\"",
        )

        val decoded = ProjectMetadataCodec.decode(withNested)
        val encoded = ProjectMetadataCodec.encode(
            decoded.metadata.copy(title = "改名后作品"),
            decoded.originalTree,
        )

        assertTrue(encoded.contains("future_chapter_field"))
        assertTrue(encoded.contains("keep-nested"))
        assertTrue(encoded.contains("改名后作品"))
    }

    @Test
    fun `删除的章节不会因未知字段保留而复活`() {
        val withNested = sampleJson.replaceFirst(
            "\"file\": \"chapters/423e4567-e89b-12d3-a456-426614174333.txt\"",
            "\"file\": \"chapters/423e4567-e89b-12d3-a456-426614174333.txt\",\n              \"future_chapter_field\": \"keep-nested\"",
        )

        val decoded = ProjectMetadataCodec.decode(withNested)
        val withoutSecond = decoded.metadata.copy(chapters = decoded.metadata.chapters.take(1))
        val encoded = ProjectMetadataCodec.encode(withoutSecond, decoded.originalTree)

        assertTrue(encoded.contains("323e4567-e89b-12d3-a456-426614174222"))
        assertFalse(encoded.contains("423e4567-e89b-12d3-a456-426614174333"))
        assertFalse(encoded.contains("future_chapter_field"))
    }

    @Test
    fun `缺少必填字段时抛出明确异常`() {
        val missingTitle = """
            {
              "format_version": 1,
              "project_id": "123e4567-e89b-12d3-a456-426614174000",
              "created_at": "2026-12-11T15:30:00Z",
              "updated_at": "2026-12-11T16:45:12Z",
              "volumes": [],
              "chapters": []
            }
        """.trimIndent()

        assertThrows(SerializationException::class.java) {
            ProjectMetadataCodec.decode(missingTitle)
        }
    }

    @Test
    fun `非法JSON被拒绝`() {
        assertThrows(SerializationException::class.java) {
            ProjectMetadataCodec.decode("{ this is not json ")
        }
    }

    @Test
    fun `library索引往返`() {
        val index = LibraryIndex(
            formatVersion = 1,
            projects = listOf(
                ProjectEntry(
                    projectId = "123e4567-e89b-12d3-a456-426614174000",
                    folder = "星海之下",
                    lastOpenedAt = "2026-12-11T16:45:12Z",
                ),
            ),
        )

        val encoded = ProjectMetadataCodec.encodeLibrary(index)
        val decoded = ProjectMetadataCodec.decodeLibrary(encoded)

        assertEquals(index, decoded)
    }

    @Test
    fun `空章节列表也是合法元数据`() {
        val empty = ProjectMetadataCodec.decode(sampleJson)
            .metadata
            .copy(volumes = emptyList(), chapters = emptyList())

        val decoded = ProjectMetadataCodec.decode(ProjectMetadataCodec.encode(empty))

        assertEquals(0, decoded.metadata.chapters.size)
    }
}
