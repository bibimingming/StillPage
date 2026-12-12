package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BatchChapterUseCaseTest {

    private val folder = "星海之下"

    private fun projectJson(chapters: String = "[]", volumes: String = "[]"): String = """
        {
          "format_version": 1,
          "project_id": "123e4567-e89b-12d3-a456-426614174000",
          "title": "星海之下",
          "created_at": "2026-12-12T09:00:00Z",
          "updated_at": "2026-12-12T09:00:00Z",
          "volumes": $volumes,
          "chapters": [$chapters]
        }
    """.trimIndent()

    private fun chapterJson(id: String, order: Int, volumeId: String? = null): String {
        val volume = volumeId?.let { "\"$it\"" } ?: "null"
        return """{"id":"$id","title":"章节$id","volume_id":$volume,"order":$order,"file":"chapters/$id.txt"}"""
    }

    private fun access(vararg chapters: String): FakeProjectFileAccess {
        val fake = FakeProjectFileAccess(
            initialFiles = mapOf("$folder/project.json" to projectJson(chapters.joinToString(","))),
        )
        fake.createDirectory("$folder/chapters")
        return fake
    }

    @Test
    fun `批量删除全部成功`() {
        val fake = access(chapterJson("a", 0), chapterJson("b", 1))
        fake.writeText("$folder/chapters/a.txt", "A")
        fake.writeText("$folder/chapters/b.txt", "B")

        val result = BatchChapterUseCase(fake).deleteChapters(folder, listOf("a", "b"))

        assertEquals(listOf("a", "b"), result.succeeded.sorted())
        assertTrue(result.isFullySuccessful)
        assertTrue(!fake.exists("$folder/chapters/a.txt"))
        assertTrue(!fake.exists("$folder/chapters/b.txt"))
    }

    @Test
    fun `部分文件删除失败分开报告`() {
        val fake = access(chapterJson("a", 0), chapterJson("b", 1))
        fake.writeText("$folder/chapters/a.txt", "A")
        fake.writeText("$folder/chapters/b.txt", "B")
        val failing = object : ProjectFileAccess by fake {
            override fun delete(path: String): FileAccessResult<Unit> =
                if (path.endsWith("b.txt")) {
                    FileAccessResult.Failure(FileAccessError.PermissionDenied("只读"))
                } else {
                    fake.delete(path)
                }
        }

        val result = BatchChapterUseCase(failing).deleteChapters(folder, listOf("a", "b"))

        assertEquals(listOf("a"), result.succeeded)
        assertTrue(result.failed.containsKey("b"))
    }

    @Test
    fun `空选择返回空结果`() {
        val fake = access()

        val result = BatchChapterUseCase(fake).deleteChapters(folder, emptyList())

        assertTrue(result.succeeded.isEmpty())
        assertTrue(result.failed.isEmpty())
    }

    @Test
    fun `跨卷批量移动重排目标卷与源卷`() {
        val volumeJson = """{"id":"v1","title":"第一卷","order":0}"""
        val fake = FakeProjectFileAccess(
            initialFiles = mapOf(
                "$folder/project.json" to projectJson(
                    chapters = listOf(
                        chapterJson("a", 0, "v1"),
                        chapterJson("b", 1, "v1"),
                        chapterJson("c", 0, null),
                    ).joinToString(","),
                    volumes = "[$volumeJson]",
                ),
            ),
        )
        fake.createDirectory("$folder/chapters")

        val result = BatchChapterUseCase(fake).moveChapters(folder, listOf("a", "b"), null)

        assertEquals(listOf("a", "b"), result.succeeded.sorted())
        val metadata = ChapterManager(fake).readMetadata(folder)!!
        val movedA = metadata.chapters.first { it.id == "a" }
        assertEquals(null, movedA.volumeId)
        // 目标卷（无卷）order 连续。
        val nullVolumeOrders = metadata.chapters.filter { it.volumeId == null }.map { it.order }.sorted()
        assertEquals(listOf(0, 1, 2), nullVolumeOrders)
    }

    @Test
    fun `元数据写入失败时全部失败`() {
        val fake = access(chapterJson("a", 0))
        fake.writeText("$folder/chapters/a.txt", "A")
        val failing = object : ProjectFileAccess by fake {
            override fun writeText(path: String, content: String): FileAccessResult<Unit> =
                if (path.endsWith("project.json")) {
                    FileAccessResult.Failure(FileAccessError.IoError("空间不足"))
                } else {
                    fake.writeText(path, content)
                }
        }

        val result = BatchChapterUseCase(failing).deleteChapters(folder, listOf("a"))

        assertTrue(result.succeeded.isEmpty())
        assertTrue(result.failed.containsKey("a"))
        assertTrue(fake.exists("$folder/chapters/a.txt"))
    }

    @Test
    fun `选中不存在的章节记为失败`() {
        val fake = access(chapterJson("a", 0))

        val result = BatchChapterUseCase(fake).deleteChapters(folder, listOf("a", "missing"))

        assertEquals(listOf("a"), result.succeeded)
        assertTrue(result.failed.containsKey("missing"))
    }
}
