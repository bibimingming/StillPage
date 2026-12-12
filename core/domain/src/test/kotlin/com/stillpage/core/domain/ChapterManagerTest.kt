package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ChapterManagerTest {

    private val folder = "星海之下"

    private fun projectJson(
        volumes: String = "[]",
        chapters: String = "[]",
    ): String = """
        {
          "format_version": 1,
          "project_id": "123e4567-e89b-12d3-a456-426614174000",
          "title": "星海之下",
          "created_at": "2026-12-12T09:00:00Z",
          "updated_at": "2026-12-12T09:00:00Z",
          "volumes": $volumes,
          "chapters": $chapters
        }
    """.trimIndent()

    private fun chapterJson(id: String, title: String, file: String): String =
        """{"id":"$id","title":"$title","volume_id":null,"order":0,"file":"$file"}"""

    private fun access(chapter: String? = null, volumes: String = "[]"): FakeProjectFileAccess {
        val chapters = if (chapter == null) "[]" else "[$chapter]"
        val fake = FakeProjectFileAccess(
            initialFiles = mapOf("$folder/project.json" to projectJson(volumes, chapters)),
        )
        fake.createDirectory("$folder/chapters")
        return fake
    }

    private fun manager(fake: FakeProjectFileAccess) = ChapterManager(fake)

    @Test
    fun `创建章节生成稳定 ID 与空正文`() {
        val fake = access()
        val result = manager(fake).createChapter(folder, null, "第一章")

        val chapter = (result as Result<ChapterRef>).getOrThrow()
        assertTrue(chapter.id.isNotBlank())
        assertEquals("第一章", chapter.title)
        assertEquals("chapters/${chapter.id}.txt", chapter.file)
        assertTrue(fake.exists("$folder/${chapter.file}"))
    }

    @Test
    fun `重命名章节只改标题`() {
        val id = "aaa"
        val fake = access(chapterJson(id, "旧标题", "chapters/aaa.txt"))
        fake.writeText("$folder/chapters/aaa.txt", "正文")

        manager(fake).renameChapter(folder, id, "新标题").getOrThrow()

        val metadata = manager(fake).readMetadata(folder)!!
        val chapter = metadata.chapters.first { it.id == id }
        assertEquals("新标题", chapter.title)
        assertEquals("正文", (fake.readText("$folder/chapters/aaa.txt") as FileAccessResult.Success).value)
    }

    @Test
    fun `复制章节生成新 ID 与正文副本`() {
        val id = "aaa"
        val fake = access(chapterJson(id, "原章节", "chapters/aaa.txt"))
        fake.writeText("$folder/chapters/aaa.txt", "原正文")

        val copied = manager(fake).copyChapter(folder, id, "副本").getOrThrow()

        assertNotEquals(id, copied.id)
        assertEquals("副本", copied.title)
        assertEquals("原正文", (fake.readText("$folder/${copied.file}") as FileAccessResult.Success).value)
        assertEquals(2, manager(fake).readMetadata(folder)!!.chapters.size)
    }

    @Test
    fun `删除章节移除元数据与正文`() {
        val id = "aaa"
        val fake = access(chapterJson(id, "第一章", "chapters/aaa.txt"))
        fake.writeText("$folder/chapters/aaa.txt", "正文")

        manager(fake).deleteChapter(folder, id).getOrThrow()

        assertTrue(manager(fake).readMetadata(folder)!!.chapters.isEmpty())
        assertTrue(!fake.exists("$folder/chapters/aaa.txt"))
    }

    @Test
    fun `删除章节时文件删除失败返回失败`() {
        val id = "aaa"
        val fake = access(chapterJson(id, "第一章", "chapters/aaa.txt"))
        fake.writeText("$folder/chapters/aaa.txt", "正文")
        val failing = object : ProjectFileAccess by fake {
            override fun delete(path: String): FileAccessResult<Unit> =
                if (path.endsWith("aaa.txt")) {
                    FileAccessResult.Failure(FileAccessError.PermissionDenied("只读"))
                } else {
                    fake.delete(path)
                }
        }

        val result = ChapterManager(failing).deleteChapter(folder, id)

        assertTrue(result.isFailure)
        // 元数据已移除，文件残留（诊断可发现）。
        assertTrue(fake.exists("$folder/chapters/aaa.txt"))
    }

    @Test
    fun `创建卷与删除卷将章节移到无卷`() {
        val fake = access()
        val volume = manager(fake).createVolume(folder, "第一卷").getOrThrow()
        val chapter = manager(fake).createChapter(folder, volume.id, "第一章").getOrThrow()
        assertEquals(volume.id, manager(fake).readMetadata(folder)!!.chapters.first().volumeId)

        manager(fake).deleteVolume(folder, volume.id).getOrThrow()

        val metadata = manager(fake).readMetadata(folder)!!
        assertTrue(metadata.volumes.isEmpty())
        assertEquals(null, metadata.chapters.first { it.id == chapter.id }.volumeId)
    }

    @Test
    fun `重名标题允许`() {
        val fake = access()
        val first = manager(fake).createChapter(folder, null, "同名").getOrThrow()
        val second = manager(fake).createChapter(folder, null, "同名").getOrThrow()

        assertNotEquals(first.id, second.id)
        assertEquals(2, manager(fake).readMetadata(folder)!!.chapters.size)
    }

    @Test
    fun `元数据写入失败返回失败且原数据不变`() {
        val fake = access()
        val failing = object : ProjectFileAccess by fake {
            override fun writeText(path: String, content: String): FileAccessResult<Unit> =
                if (path.endsWith("project.json")) {
                    FileAccessResult.Failure(FileAccessError.IoError("空间不足"))
                } else {
                    fake.writeText(path, content)
                }
        }

        val result = ChapterManager(failing).createChapter(folder, null, "新章节")

        assertTrue(result.isFailure)
        assertTrue(manager(fake).readMetadata(folder)!!.chapters.isEmpty())
    }
}
