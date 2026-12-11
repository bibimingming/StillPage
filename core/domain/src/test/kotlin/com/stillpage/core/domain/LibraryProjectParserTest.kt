package com.stillpage.core.domain

import kotlinx.serialization.SerializationException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class LibraryProjectParserTest {

    private val validJson = """
        {
          "format_version": 1,
          "project_id": "123e4567-e89b-12d3-a456-426614174000",
          "title": "星海之下",
          "created_at": "2026-12-11T15:30:00Z",
          "updated_at": "2026-12-11T16:45:12Z",
          "volumes": [],
          "chapters": []
        }
    """.trimIndent()

    @Test
    fun `解析正常项目文件`() {
        val project = LibraryProjectParser.parse("星海之下", validJson)

        assertEquals("星海之下", project.title)
        assertEquals("星海之下", project.folder)
        assertEquals("123e4567-e89b-12d3-a456-426614174000", project.projectId.value)
        assertEquals("2026-12-11T16:45:12Z", project.updatedAt.toString())
    }

    @Test
    fun `更高格式版本被拒绝`() {
        val futureVersion = validJson.replace("\"format_version\": 1", "\"format_version\": 2")

        assertThrows(IllegalArgumentException::class.java) {
            LibraryProjectParser.parse("未来项目", futureVersion)
        }
    }

    @Test
    fun `非法项目ID被拒绝`() {
        val badId = validJson.replace(
            "123e4567-e89b-12d3-a456-426614174000",
            "第一章 雨夜",
        )

        assertThrows(IllegalArgumentException::class.java) {
            LibraryProjectParser.parse("坏 ID", badId)
        }
    }

    @Test
    fun `缺少标题时抛出序列化异常`() {
        val missingTitle = """
            {
              "format_version": 1,
              "project_id": "123e4567-e89b-12d3-a456-426614174000",
              "created_at": "2026-12-11T15:30:00Z",
              "updated_at": "2026-12-11T16:45:12Z"
            }
        """.trimIndent()

        assertThrows(SerializationException::class.java) {
            LibraryProjectParser.parse("缺字段", missingTitle)
        }
    }

    @Test
    fun `非法更新时间不会导致项目不可读`() {
        val badTime = validJson.replace("2026-12-11T16:45:12Z", "not-a-time")

        val project = LibraryProjectParser.parse("坏时间", badTime)

        assertEquals("星海之下", project.title)
        assertNull(project.updatedAt)
    }
}
