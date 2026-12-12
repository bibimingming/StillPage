package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SearchRepositoryTest {

    private val folder = "星海之下"
    private val chapterA = "323e4567-e89b-12d3-a456-426614174222"
    private val chapterB = "423e4567-e89b-12d3-a456-426614174333"

    private fun projectJson(chapters: String): String = """
        {
          "format_version": 1,
          "project_id": "123e4567-e89b-12d3-a456-426614174000",
          "title": "星海之下",
          "created_at": "2026-12-12T09:00:00Z",
          "updated_at": "2026-12-12T09:00:00Z",
          "volumes": [],
          "chapters": [$chapters]
        }
    """.trimIndent()

    private fun chapterJson(id: String, order: Int): String =
        """{"id":"$id","title":"章节$id","volume_id":null,"order":$order,"file":"chapters/$id.txt"}"""

    private fun access(): FakeProjectFileAccess {
        val fake = FakeProjectFileAccess(
            initialFiles = mapOf(
                "$folder/project.json" to projectJson(
                    "${chapterJson(chapterA, 0)},${chapterJson(chapterB, 1)}",
                ),
            ),
        )
        fake.createDirectory("$folder/chapters")
        fake.writeText("$folder/chapters/$chapterA.txt", "夜色沉下来，城市在远处呼吸。")
        fake.writeText("$folder/chapters/$chapterB.txt", "Hello World，世界 hello。")
        return fake
    }

    private fun metadata(fake: FakeProjectFileAccess): ProjectMetadata =
        ChapterManager(fake).readMetadata(folder)!!

    @Test
    fun `中文命中返回上下文与偏移`() {
        val fake = access()

        val hits = SearchRepository(fake).search(folder, metadata(fake), "城市")

        assertEquals(1, hits.size)
        assertEquals(chapterA, hits[0].chapterId)
        assertTrue(hits[0].context.contains("城市"))
        assertTrue(hits[0].offset >= 0)
    }

    @Test
    fun `英文大小写不敏感`() {
        val fake = access()

        val hits = SearchRepository(fake).search(folder, metadata(fake), "hello")

        assertEquals(2, hits.size)
        assertTrue(hits.all { it.chapterId == chapterB })
    }

    @Test
    fun `跨章节命中`() {
        val fake = access()

        val hits = SearchRepository(fake).search(folder, metadata(fake), "世界")

        assertEquals(1, hits.size)
        assertEquals(chapterB, hits[0].chapterId)
    }

    @Test
    fun `空查询返回空列表`() {
        val fake = access()

        assertTrue(SearchRepository(fake).search(folder, metadata(fake), "  ").isEmpty())
    }

    @Test
    fun `文件缺失的章节跳过`() {
        val fake = access()
        fake.delete("$folder/chapters/$chapterB.txt")

        val hits = SearchRepository(fake).search(folder, metadata(fake), "hello")

        assertTrue(hits.isEmpty())
    }

    @Test
    fun `结果数量受 limit 限制`() {
        val fake = access()
        fake.writeText("$folder/chapters/$chapterA.txt", "你好你好你好你好你好")

        val hits = SearchRepository(fake).search(folder, metadata(fake), "你好", limit = 3)

        assertEquals(3, hits.size)
    }
}
