package com.stillpage.core.domain

/** 编辑器状态（SP-0502）。 */
enum class EditorStatus {
    Loading,
    Loaded,
    Dirty,
    Saving,
    Saved,
    Error,
    Conflict,
}

/**
 * 编辑状态：区分 UI 文本、已保存版本与未保存修改。
 *
 * - `savedText` 是上次成功保存（或外部加载）的版本；
 * - `editingText` 是编辑器中当前的文本；
 * - `status` 是单向数据流的状态标记。
 */
data class EditorState(
    val chapterId: ChapterId? = null,
    val savedText: String = "",
    val editingText: String = "",
    val status: EditorStatus = EditorStatus.Loading,
    val errorMessage: String? = null,
    val externalText: String? = null,
) {
    val isDirty: Boolean get() = editingText != savedText
}

/** 编辑器事件（单向数据流入口）。 */
sealed interface EditorEvent {
    /** 外部加载（打开章节、重新读取文件）。 */
    data class ContentLoaded(val chapterId: ChapterId?, val text: String) : EditorEvent

    /** 用户在编辑器中输入。 */
    data class TextChanged(val text: String) : EditorEvent

    /** 检测到正文在应用外被修改（SP-0607）。 */
    data class ExternalChangeDetected(val externalText: String) : EditorEvent

    data object SaveStarted : EditorEvent

    data class SaveSucceeded(val savedText: String) : EditorEvent

    data class SaveFailed(val message: String) : EditorEvent
}

/**
 * 编辑状态转换（SP-0502）。
 *
 * 关键规则：
 * - 外部加载在 `Dirty` / `Saving` 时被忽略，避免覆盖用户正在编辑的新文本；
 * - `TextChanged` 只更新编辑文本，不回写编辑器（避免双向循环）；
 * - 保存成功后，若用户又继续输入，状态回到 `Dirty`。
 */
fun reduceEditorState(state: EditorState, event: EditorEvent): EditorState = when (event) {
    is EditorEvent.ContentLoaded -> {
        if (state.status == EditorStatus.Dirty || state.status == EditorStatus.Saving) {
            state
        } else {
            state.copy(
                chapterId = event.chapterId,
                savedText = event.text,
                editingText = event.text,
                status = EditorStatus.Loaded,
                errorMessage = null,
                externalText = null,
            )
        }
    }

    is EditorEvent.TextChanged -> state.copy(
        editingText = event.text,
        status = when {
            state.status == EditorStatus.Conflict -> EditorStatus.Conflict
            event.text == state.savedText -> EditorStatus.Saved
            else -> EditorStatus.Dirty
        },
        errorMessage = null,
    )

    is EditorEvent.ExternalChangeDetected -> state.copy(
        status = EditorStatus.Conflict,
        externalText = event.externalText,
        errorMessage = null,
    )

    EditorEvent.SaveStarted -> state.copy(status = EditorStatus.Saving)

    is EditorEvent.SaveSucceeded -> state.copy(
        savedText = event.savedText,
        status = if (state.editingText == event.savedText) EditorStatus.Saved else EditorStatus.Dirty,
        errorMessage = null,
        externalText = null,
    )

    is EditorEvent.SaveFailed -> state.copy(
        status = EditorStatus.Error,
        errorMessage = event.message,
    )
}
