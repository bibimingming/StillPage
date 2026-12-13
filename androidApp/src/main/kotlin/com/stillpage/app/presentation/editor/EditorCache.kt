package com.stillpage.app.presentation.editor

import com.stillpage.core.domain.ProjectMetadata

/**
 * 编辑器内存缓存（会话内）。
 *
 * 目的：避免每次打开编辑器/切换章节都重复读 project.json 与正文。
 * 安全性：只影响「显示」，保存时仍会读盘做冲突检测；外部修改不会被静默覆盖。
 */
object EditorCache {
    var projectId: String? = null
    var folder: String? = null
    var metadata: ProjectMetadata? = null
    val chapterTexts: MutableMap<String, String> = mutableMapOf()

    fun isFor(projectId: String): Boolean = this.projectId == projectId && metadata != null

    fun remember(projectId: String, folder: String, metadata: ProjectMetadata) {
        if (this.projectId != projectId) chapterTexts.clear()
        this.projectId = projectId
        this.folder = folder
        this.metadata = metadata
    }

    fun putText(chapterId: String, text: String) {
        chapterTexts[chapterId] = text
    }

    fun getText(chapterId: String): String? = chapterTexts[chapterId]
}
