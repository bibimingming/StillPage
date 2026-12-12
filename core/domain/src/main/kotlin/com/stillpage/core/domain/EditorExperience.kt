package com.stillpage.core.domain

/**
 * 编辑器的交互体验选项（SP-0505）。
 *
 * 只影响显示与输入行为，不改写正文。
 */
data class EditorExperience(
    val typewriterMode: Boolean = false,
    val fullscreen: Boolean = false,
    val keepScreenOn: Boolean = false,
)
