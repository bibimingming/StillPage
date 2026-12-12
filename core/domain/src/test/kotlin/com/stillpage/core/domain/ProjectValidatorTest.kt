package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ProjectValidatorTest {

    private val projectId = "123e4567-e89b-12d3-a456-426614174000"
    private val chapterId = "323e4567-e89b-12d3-a456-426614174222"
    private val volumeId = "223e4567-e89b-12d3-a456-426614174111"

    private fun metadataJson(
        version: Int = 1,
        volumes: String = "[]",
        chapters: String = "[]",
    ): String = """
        {
          "format_version": $version,
          "project_id": "$projectId",
          "title": "星海之下",
          "created_at": "2026-12-11T15:30:00Z",
          "updated_at": "2026-12-11T16:45:12Z",
          "volumes": $volumes,
          "chapters": $chapters
        }
    """.trimIndent()

    private fun chapterJson(
        id: String = chapterId,
        volumeId: String? = null,
        file: String = "chapters/$chapterId.txt",
    ): String = """
        {"id": "$id", "title": "第一章", "volume_id": ${volumeId?.let { "\"$it\"" } ?: "null"}, "order": 0, "file": "$file"}
    """.trimIndent()

    private fun validate(files: Map<String, String>): ProjectDiagnostics {
        val access = FakeProjectFileAccess(initialFiles = files)
        return ProjectValidator(access).validate("星海之下")
    }

    @Test
    fun `结构完整项目没有诊断问题`() {
        val diagnostics = validate(
            mapOf(
                "星海之下/project.json" to metadataJson(chapters = "[${chapterJson()}]"),
                "星海之下/chapters/$chapterId.txt" to "正文",
            ),
        )

        assertTrue(diagnostics.isHealthy)
        assertEquals(1, diagnostics.checkedChapters)
    }

    @Test
    fun `缺失章节文件被报告`() {
        val diagnostics = validate(
            mapOf(
                "星海之下/project.json" to metadataJson(chapters = "[${chapterJson()}]"),
            ),
        )

        assertTrue(diagnostics.issues.any { it is ProjectIssue.MissingChapterFile })
    }

    @Test
    fun `孤立章节文件被报告`() {
        val diagnostics = validate(
            mapOf(
                "星海之下/project.json" to metadataJson(chapters = "[${chapterJson()}]"),
                "星海之下/chapters/$chapterId.txt" to "正文",
                "星海之下/chapters/orphan.txt" to "没有引用",
            ),
        )

        assertTrue(diagnostics.issues.any { it is ProjectIssue.OrphanFile })
    }

    @Test
    fun `路径越界被报告`() {
        val diagnostics = validate(
            mapOf(
                "星海之下/project.json" to metadataJson(
                    chapters = "[${chapterJson(file = "../outside.txt")}]",
                ),
            ),
        )

        assertTrue(diagnostics.issues.any { it is ProjectIssue.InvalidPath })
    }

    @Test
    fun `未知版本被报告`() {
        val diagnostics = validate(
            mapOf(
                "星海之下/project.json" to metadataJson(version = 2),
            ),
        )

        assertTrue(diagnostics.issues.any { it is ProjectIssue.UnsupportedVersion })
    }

    @Test
    fun `重复章节ID被报告`() {
        val diagnostics = validate(
            mapOf(
                "星海之下/project.json" to metadataJson(
                    chapters = "[${chapterJson()}, ${chapterJson()}]",
                ),
                "星海之下/chapters/$chapterId.txt" to "正文",
            ),
        )

        assertTrue(diagnostics.issues.any { it is ProjectIssue.DuplicateChapterId })
    }

    @Test
    fun `悬空卷引用被报告`() {
        val diagnostics = validate(
            mapOf(
                "星海之下/project.json" to metadataJson(
                    chapters = "[${chapterJson(volumeId = VolumeId.generate().value)}]",
                ),
                "星海之下/chapters/$chapterId.txt" to "正文",
            ),
        )

        assertTrue(diagnostics.issues.any { it is ProjectIssue.UnknownVolumeReference })
    }

    @Test
    fun `元数据损坏被报告`() {
        val diagnostics = validate(
            mapOf("星海之下/project.json" to "{ broken"),
        )

        assertTrue(diagnostics.issues.any { it is ProjectIssue.CorruptedMetadata })
        assertFalse(diagnostics.isHealthy)
    }

    @Test
    fun `缺少project_json被报告`() {
        val diagnostics = validate(emptyMap())

        assertTrue(diagnostics.issues.any { it is ProjectIssue.CorruptedMetadata })
    }
}
