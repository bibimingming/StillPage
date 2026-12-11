package com.stillpage.core.domain

import kotlinx.serialization.SerializationException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ProjectMetadataCodecTest {

    private fun sampleMetadata() = ProjectMetadata(
        formatVersion = 1,
        projectId = "123e4567-e89b-12d3-a456-426614174000",
        title = "星海之下",
        chapters = listOf(
            ChapterRef(
                id = "223e4567-e89b-12d3-a456-426614174111",
                title = "第一章 雨夜",
                file = "chapters/chapter_001.txt",
            ),
            ChapterRef(
                id = "323e4567-e89b-12d3-a456-426614174222",
                title = "第二章 来信",
                file = "chapters/chapter_002.md",
            ),
        ),
    )

    @Test
    fun `往返序列化保持稳定ID与相对路径`() {
        val original = sampleMetadata()

        val jsonText = ProjectMetadataCodec.encode(original)
        val decoded = ProjectMetadataCodec.decode(jsonText)

        assertEquals(original, decoded.metadata)
        // 稳定 ID 与相对路径没有变成绝对路径或标题派生值
        assertTrue(jsonText.contains("\"123e4567-e89b-12d3-a456-426614174000\""))
        assertTrue(jsonText.contains("chapters/chapter_001.txt"))
        assertTrue(jsonText.contains("\"format_version\": 1"))
    }

    @Test
    fun `未知字段读取后写回仍然保留`() {
        val withFutureField = """
            {
              "format_version": 1,
              "projectId": "123e4567-e89b-12d3-a456-426614174000",
              "title": "星海之下",
              "chapters": [],
              "futureField": {"nested": [1, 2, 3]},
              "anotherFuture": "keep-me"
            }
        """.trimIndent()

        val decoded = ProjectMetadataCodec.decode(withFutureField)
        assertEquals("星海之下", decoded.metadata.title)
        assertEquals(2, decoded.unknownFields.size)

        val reEncoded = ProjectMetadataCodec.encode(decoded.metadata, decoded.unknownFields)
        assertTrue(reEncoded.contains("futureField"))
        assertTrue(reEncoded.contains("keep-me"))
    }

    @Test
    fun `缺少必填字段时抛出明确异常`() {
        val missingTitle = """
            {
              "format_version": 1,
              "projectId": "123e4567-e89b-12d3-a456-426614174000",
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
    fun `章节列表为空也是合法元数据`() {
        val empty = sampleMetadata().copy(chapters = emptyList())

        val decoded = ProjectMetadataCodec.decode(ProjectMetadataCodec.encode(empty))

        assertNotNull(decoded.metadata)
        assertEquals(0, decoded.metadata.chapters.size)
    }
}
