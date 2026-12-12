package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EditorStateTest {

    private val chapterId = ChapterId.generate()

    private fun loadedState(text: String = "正文"): EditorState {
        val state = reduceEditorState(
            EditorState(),
            EditorEvent.ContentLoaded(chapterId, text),
        )
        return state
    }

    @Test
    fun `加载后进入 Loaded`() {
        val state = loadedState()

        assertEquals(EditorStatus.Loaded, state.status)
        assertEquals("正文", state.savedText)
        assertEquals("正文", state.editingText)
        assertFalse(state.isDirty)
    }

    @Test
    fun `输入后进入 Dirty`() {
        val state = reduceEditorState(loadedState(), EditorEvent.TextChanged("正文追加"))

        assertEquals(EditorStatus.Dirty, state.status)
        assertTrue(state.isDirty)
        assertEquals("正文", state.savedText)
        assertEquals("正文追加", state.editingText)
    }

    @Test
    fun `输入回原始文本后回到 Saved`() {
        val dirty = reduceEditorState(loadedState(), EditorEvent.TextChanged("正文追加"))
        val restored = reduceEditorState(dirty, EditorEvent.TextChanged("正文"))

        assertEquals(EditorStatus.Saved, restored.status)
        assertFalse(restored.isDirty)
    }

    @Test
    fun `Dirty 时外部加载不覆盖正在编辑的文本`() {
        val dirty = reduceEditorState(loadedState(), EditorEvent.TextChanged("未保存的新内容"))

        val afterLoad = reduceEditorState(dirty, EditorEvent.ContentLoaded(chapterId, "磁盘上的旧内容"))

        assertEquals(EditorStatus.Dirty, afterLoad.status)
        assertEquals("未保存的新内容", afterLoad.editingText)
        assertEquals("正文", afterLoad.savedText)
    }

    @Test
    fun `Saving 时外部加载不覆盖`() {
        val saving = reduceEditorState(
            reduceEditorState(loadedState(), EditorEvent.TextChanged("新内容")),
            EditorEvent.SaveStarted,
        )

        val afterLoad = reduceEditorState(saving, EditorEvent.ContentLoaded(chapterId, "磁盘内容"))

        assertEquals("新内容", afterLoad.editingText)
        assertEquals(EditorStatus.Saving, afterLoad.status)
    }

    @Test
    fun `保存成功后回到 Saved`() {
        val saving = reduceEditorState(
            reduceEditorState(loadedState(), EditorEvent.TextChanged("新内容")),
            EditorEvent.SaveStarted,
        )

        val saved = reduceEditorState(saving, EditorEvent.SaveSucceeded("新内容"))

        assertEquals(EditorStatus.Saved, saved.status)
        assertEquals("新内容", saved.savedText)
        assertFalse(saved.isDirty)
    }

    @Test
    fun `保存期间继续输入则保存后回到 Dirty`() {
        val saving = reduceEditorState(
            reduceEditorState(loadedState(), EditorEvent.TextChanged("第一版")),
            EditorEvent.SaveStarted,
        )
        val typedDuringSave = reduceEditorState(saving, EditorEvent.TextChanged("第一版继续写"))

        val afterSave = reduceEditorState(typedDuringSave, EditorEvent.SaveSucceeded("第一版"))

        assertEquals(EditorStatus.Dirty, afterSave.status)
        assertTrue(afterSave.isDirty)
        assertEquals("第一版", afterSave.savedText)
        assertEquals("第一版继续写", afterSave.editingText)
    }

    @Test
    fun `保存失败进入 Error 并保留编辑文本`() {
        val dirty = reduceEditorState(loadedState(), EditorEvent.TextChanged("新内容"))
        val failed = reduceEditorState(
            reduceEditorState(dirty, EditorEvent.SaveStarted),
            EditorEvent.SaveFailed("磁盘已满"),
        )

        assertEquals(EditorStatus.Error, failed.status)
        assertEquals("磁盘已满", failed.errorMessage)
        assertEquals("新内容", failed.editingText)
        assertTrue(failed.isDirty)
    }

    @Test
    fun `快速连续输入保留最后一次文本`() {
        var state = loadedState()
        repeat(50) { index ->
            state = reduceEditorState(state, EditorEvent.TextChanged("内容$index"))
        }

        assertEquals("内容49", state.editingText)
        assertEquals(EditorStatus.Dirty, state.status)
    }

    @Test
    fun `外部修改检测进入 Conflict 并保留双方版本`() {
        val dirty = reduceEditorState(loadedState(), EditorEvent.TextChanged("我的修改"))

        val conflict = reduceEditorState(dirty, EditorEvent.ExternalChangeDetected("外部版本"))

        assertEquals(EditorStatus.Conflict, conflict.status)
        assertEquals("外部版本", conflict.externalText)
        assertEquals("我的修改", conflict.editingText)
    }

    @Test
    fun `Conflict 状态下继续输入仍保持 Conflict`() {
        val conflict = reduceEditorState(
            reduceEditorState(loadedState(), EditorEvent.TextChanged("我的修改")),
            EditorEvent.ExternalChangeDetected("外部版本"),
        )

        val typed = reduceEditorState(conflict, EditorEvent.TextChanged("我的修改继续"))

        assertEquals(EditorStatus.Conflict, typed.status)
        assertEquals("外部版本", typed.externalText)
    }

    @Test
    fun `保存成功后清除冲突版本`() {
        val conflict = reduceEditorState(
            reduceEditorState(loadedState(), EditorEvent.TextChanged("我的修改")),
            EditorEvent.ExternalChangeDetected("外部版本"),
        )

        val saved = reduceEditorState(conflict, EditorEvent.SaveSucceeded("我的修改"))

        assertEquals(EditorStatus.Saved, saved.status)
        assertNull(saved.externalText)
    }

    @Test
    fun `Error 且无未保存修改时允许重新加载`() {
        val failed = reduceEditorState(loadedState(), EditorEvent.SaveFailed("失败"))
        // 保存失败但未产生新修改：editingText == savedText。

        val afterLoad = reduceEditorState(failed, EditorEvent.ContentLoaded(chapterId, "磁盘内容"))

        assertEquals(EditorStatus.Loaded, afterLoad.status)
        assertEquals("磁盘内容", afterLoad.editingText)
    }
}
