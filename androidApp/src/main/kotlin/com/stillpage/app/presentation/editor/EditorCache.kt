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
    val chapterTexts: MutableMap<String, String> =
        java.util.concurrent.ConcurrentHashMap()

    fun isFor(projectId: String): Boolean = this.projectId == projectId && metadata != null

    fun remember(projectId: String, folder: String, metadata: ProjectMetadata) {
        if (this.projectId != projectId) {
            chapterTexts.clear()
            // 切换项目必须清空另一个项目的目录缓存，避免被误用。
            catalog = null
            catalogProjectId = null
        }
        this.projectId = projectId
        this.folder = folder
        this.metadata = metadata
    }

    fun putText(chapterId: String, text: String) {
        chapterTexts[chapterId] = text
    }

    fun getText(chapterId: String): String? = chapterTexts[chapterId]

    /** 删除作品 / 恢复快照后清空内存缓存（否则会命中旧内容）。 */
    fun invalidate(projectId: String? = null) {
        if (projectId == null || this.projectId == projectId) {
            chapterTexts.clear()
            catalog = null
            catalogProjectId = null
            this.projectId = null
            folder = null
            metadata = null
        }
    }

    /** 目录缓存（切换章节时直接复用，免逐章读正文）。 */
    var catalog: List<CatalogCacheItem>? = null
    private var catalogProjectId: String? = null

    fun rememberCatalog(projectId: String, items: List<CatalogCacheItem>) {
        catalog = items
        catalogProjectId = projectId
    }

    /** 仅当目录缓存属于该项目时返回（避免读到其他书的目录）。 */
    fun catalogFor(projectId: String): List<CatalogCacheItem>? =
        if (catalogProjectId == projectId) catalog else null
}

/** 目录缓存项（与界面 CatalogItem 对应）。 */
@kotlinx.serialization.Serializable
data class CatalogCacheItem(
    val chapterId: String,
    val title: String,
    val excerpt: String,
    val words: Int,
    val volumeId: String?,
    val numberLabel: String,
    val editedAtMillis: Long,
)
