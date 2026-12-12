package com.stillpage.core.domain

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SaveCoordinatorTest {

    private val folder = "星海之下"
    private val chapterId = ChapterId.generate()

    private fun access() = FakeProjectFileAccess(
        initialFiles = mapOf("$folder/chapters/.keep" to ""),
    )

    private fun coordinator(access: FakeProjectFileAccess) = SaveCoordinator { chapter, text ->
        ChapterContentRepository(access).write(folder, chapter, text)
    }

    @Test
    fun `单次保存成功并写入内容`() = runBlocking {
        val access = access()
        val saveCoordinator = coordinator(access)

        val result = saveCoordinator.save(chapterId, "第一次正文")

        assertTrue(result is SaveResult.Saved)
        val read = ChapterContentRepository(access).read(folder, chapterId)
        assertEquals("第一次正文", (read as ChapterTextResult.Success).text)
    }

    @Test
    fun `写入失败返回 Failed 且内容不变`() = runBlocking {
        val access = FakeProjectFileAccess()
        val saveCoordinator = SaveCoordinator { chapter, text ->
            ChapterContentRepository(access).write(folder, chapter, text)
        }

        val result = saveCoordinator.save(chapterId, "正文")

        assertTrue(result is SaveResult.Failed)
        assertTrue(ChapterContentRepository(access).read(folder, chapterId) is ChapterTextResult.Failure)
    }

    @Test
    fun `顺序保存两次最终为最后一次内容`() = runBlocking {
        val access = access()
        val saveCoordinator = coordinator(access)

        saveCoordinator.save(chapterId, "旧内容")
        saveCoordinator.save(chapterId, "新内容")

        val read = ChapterContentRepository(access).read(folder, chapterId)
        assertEquals("新内容", (read as ChapterTextResult.Success).text)
    }

    @Test
    fun `快速连续保存十次最终为最后一次内容`() = runBlocking {
        val access = access()
        val saveCoordinator = coordinator(access)

        repeat(10) { index ->
            saveCoordinator.save(chapterId, "内容$index")
        }

        val read = ChapterContentRepository(access).read(folder, chapterId)
        assertEquals("内容9", (read as ChapterTextResult.Success).text)
    }

    @Test
    fun `并发保存不会产生交错内容`() = runBlocking {
        val access = access()
        val saveCoordinator = coordinator(access)

        val results = (0 until 10).map { index ->
            async { saveCoordinator.save(chapterId, "并发内容$index") }
        }.awaitAll()

        assertTrue(results.all { it is SaveResult.Saved })
        val read = ChapterContentRepository(access).read(folder, chapterId)
        val text = (read as ChapterTextResult.Success).text
        // 内容必须是某一次完整写入，不能是两次写入交错的结果。
        assertTrue((0 until 10).any { text == "并发内容$it" })
    }

    @Test
    fun `保存失败后编辑状态保持 Dirty`() = runBlocking {
        val access = FakeProjectFileAccess()
        val saveCoordinator = SaveCoordinator { chapter, text ->
            ChapterContentRepository(access).write(folder, chapter, text)
        }
        val loaded = reduceEditorState(
            EditorState(),
            EditorEvent.ContentLoaded(chapterId, "正文"),
        )
        val dirty = reduceEditorState(loaded, EditorEvent.TextChanged("修改后正文"))
        val saving = reduceEditorState(dirty, EditorEvent.SaveStarted)

        val result = saveCoordinator.save(chapterId, "修改后正文")
        val failed = reduceEditorState(
            saving,
            if (result is SaveResult.Failed) {
                EditorEvent.SaveFailed(result.message)
            } else {
                EditorEvent.SaveSucceeded("修改后正文")
            },
        )

        assertEquals(EditorStatus.Error, failed.status)
        assertTrue(failed.isDirty)
        assertEquals("修改后正文", failed.editingText)
    }
}
