package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ProjectMetadataParserTest {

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
    fun `正常元数据解析成功`() {
        val result = ProjectMetadataParser.parse(validJson)

        assertTrue(result is ProjectMetadataResult.Success)
        val metadata = (result as ProjectMetadataResult.Success).metadata
        assertEquals("星海之下", metadata.title)
        assertEquals(1, metadata.formatVersion)
    }

    @Test
    fun `损坏 JSON 归类为 Corrupted`() {
        val result = ProjectMetadataParser.parse("{ this is not json")

        assertTrue(result is ProjectMetadataResult.Failure)
        val error = (result as ProjectMetadataResult.Failure).error
        assertTrue(error is ProjectMetadataError.Corrupted)
    }

    @Test
    fun `未知版本归类为 UnsupportedVersion`() {
        val future = validJson.replace("\"format_version\": 1", "\"format_version\": 2")

        val result = ProjectMetadataParser.parse(future)

        assertTrue(result is ProjectMetadataResult.Failure)
        val error = (result as ProjectMetadataResult.Failure).error
        assertTrue(error is ProjectMetadataError.UnsupportedVersion)
        assertEquals(2, (error as ProjectMetadataError.UnsupportedVersion).version)
    }

    @Test
    fun `版本为零也被拒绝`() {
        val zero = validJson.replace("\"format_version\": 1", "\"format_version\": 0")

        val result = ProjectMetadataParser.parse(zero)

        assertTrue(result is ProjectMetadataResult.Failure)
        assertTrue((result as ProjectMetadataResult.Failure).error is ProjectMetadataError.UnsupportedVersion)
    }

    @Test
    fun `缺少必填字段归类为 Corrupted`() {
        val missingTitle = """
            {
              "format_version": 1,
              "project_id": "123e4567-e89b-12d3-a456-426614174000",
              "created_at": "2026-12-11T15:30:00Z",
              "updated_at": "2026-12-11T16:45:12Z"
            }
        """.trimIndent()

        val result = ProjectMetadataParser.parse(missingTitle)

        assertTrue(result is ProjectMetadataResult.Failure)
        assertTrue((result as ProjectMetadataResult.Failure).error is ProjectMetadataError.Corrupted)
    }
}
