package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ChapterContentRepositoryTest {

    private val folder = "星海之下"
    private val chapterId = ChapterId.generate()

    private fun accessWithChaptersDir() = FakeProjectFileAccess(
        initialFiles = mapOf("$folder/chapters/.keep" to ""),
    )

    @Test
    fun `章节路径由稳定ID生成`() {
        val repository = ChapterContentRepository(accessWithChaptersDir())

        assertEquals("$folder/chapters/${chapterId.value}.txt", repository.chapterPath(folder, chapterId))
    }

    @Test
    fun `写入后可以读回中文正文`() {
        val repository = ChapterContentRepository(accessWithChaptersDir())
        val text = "第一章\n\n夜色沉下来。"

        val write = repository.write(folder, chapterId, text)
        val read = repository.read(folder, chapterId)

        assertTrue(write is ChapterTextResult.Success)
        assertEquals(text, (read as ChapterTextResult.Success).text)
    }

    @Test
    fun `章节文件缺失归类为 NotFound`() {
        val repository = ChapterContentRepository(accessWithChaptersDir())

        val read = repository.read(folder, chapterId)

        assertTrue(read is ChapterTextResult.Failure)
        assertTrue((read as ChapterTextResult.Failure).error is ChapterTextError.NotFound)
    }

    @Test
    fun `章节目录不存在时写入失败`() {
        val repository = ChapterContentRepository(FakeProjectFileAccess())

        val write = repository.write(folder, chapterId, "正文")

        assertTrue(write is ChapterTextResult.Failure)
    }
}
