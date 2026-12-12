package com.stillpage.core.domain

/**
 * 章节的光标与滚动位置（SP-0504）。
 *
 * 位置是辅助状态，不修改正文；文本长度变化后必须裁剪再使用。
 */
data class EditorPosition(
    val cursor: Int,
    val scrollY: Int,
) {
    fun clampedTo(textLength: Int): EditorPosition = EditorPosition(
        cursor = cursor.coerceIn(0, textLength.coerceAtLeast(0)),
        scrollY = scrollY.coerceAtLeast(0),
    )

    companion object {
        val START = EditorPosition(cursor = 0, scrollY = 0)
    }
}
