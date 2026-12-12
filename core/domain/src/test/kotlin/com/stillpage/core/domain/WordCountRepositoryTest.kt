package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WordCountRepositoryTest {

    private val folder = "星海之下"
    private val chapterA = "323e4567-e89b-12d3-a456-426614174222"
    private val chapterB = "423e4567-e89b-12d3-a456-426614174333"

    private fun projectJson(chapters: String, volumes: String = "[]"): String = """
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

    private fun chapterJson(id: String, order: Int, volumeId: String? = null): String {
        val volume = volumeId?.let { "\"$it\"" } ?: "null"
        return """{"id":"$id","title":"章节$id","volume_id":$volume,"order":$order,"file":"chapters/$id.txt"}"""
    }

    private fun access(): FakeProjectFileAccess {
        val fake = FakeProjectFileAccess(
            initialFiles = mapOf(
                "$folder/project.json" to projectJson(
                    chapters = "[${chapterJson(chapterA, 0)}, ${chapterJson(chapterB, 1)}]",
                ),
            ),
        )
        fake.createDirectory("$folder/chapters")
        fake.writeText("$folder/chapters/$chapterA.txt", "你好世界")
        fake.writeText("$folder/chapters/$chapterB.txt", "hello world")
        return fake
    }

    private fun metadata(fake: FakeProjectFileAccess): ProjectMetadata =
        ChapterManager(fake).readMetadata(folder)!!

    @Test
    fun `单章节字数与 WordCount 一致`() {
        val fake = access()
        val repository = WordCountRepository(fake)

        val count = repository.countChapter(folder, ChapterId.fromPersisted(chapterA))

        assertEquals(4, count)
    }

    @Test
    fun `作品汇总按章节与卷分组`() {
        val fake = access()
        val repository = WordCountRepository(fake)

        val result = repository.countProject(folder, metadata(fake))

        assertEquals(6, result.total)
        assertEquals(4, result.byChapter[chapterA])
        assertEquals(2, result.byChapter[chapterB])
        assertEquals(6, result.byVolume[null])
    }

    @Test
    fun `缓存失效后重新计算`() {
        val fake = access()
        val repository = WordCountRepository(fake)
        repository.countChapter(folder, ChapterId.fromPersisted(chapterA))
        fake.writeText("$folder/chapters/$chapterA.txt", "你好世界你好世界")

        repository.invalidate()
        val count = repository.countChapter(folder, ChapterId.fromPersisted(chapterA))

        assertEquals(8, count)
    }

    @Test
    fun `章节移动后按卷汇总更新`() {
        val fake = access()
        val repository = WordCountRepository(fake)
        val volumeJson = """{"id":"v1","title":"第一卷","order":0}"""
        fake.writeText(
            "$folder/project.json",
            projectJson(
                chapters = "[${chapterJson(chapterA, 0, "v1")}, ${chapterJson(chapterB, 1, "v1")}]",
                volumes = "[$volumeJson]",
            ),
        )

        val result = repository.countProject(folder, metadata(fake))

        assertEquals(6, result.byVolume["v1"])
        assertEquals(null, result.byVolume[null])
    }

    @Test
    fun `文件缺失时章节记零`() {
        val fake = access()
        fake.delete("$folder/chapters/$chapterB.txt")
        val repository = WordCountRepository(fake)

        val result = repository.countProject(folder, metadata(fake))

        assertEquals(4, result.total)
        assertEquals(0, result.byChapter[chapterB])
    }

    @Test
    fun `项目重命名不影响统计`() {
        val fake = access()
        val repository = WordCountRepository(fake)
        val renamed = projectJson(
            chapters = "[${chapterJson(chapterA, 0)}, ${chapterJson(chapterB, 1)}]",
        ).replace("\"title\": \"星海之下\"", "\"title\": \"新标题\"")
        fake.writeText("$folder/project.json", renamed)

        val result = repository.countProject(folder, metadata(fake))

        assertEquals(6, result.total)
        assertEquals(4, result.byChapter[chapterA])
    }
}
