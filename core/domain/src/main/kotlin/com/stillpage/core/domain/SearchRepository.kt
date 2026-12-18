package com.stillpage.core.domain

/** 全文搜索命中（SP-0806）。 */
data class SearchHit(
    val chapterId: String,
    val chapterTitle: String,
    val context: String,
    val offset: Int,
)

/** 按章节分组的全文搜索命中（总命中数 + 每章前若干条片段）。 */
data class SearchChapterGroup(
    val chapterId: String,
    val chapterTitle: String,
    val totalCount: Int,
    val hits: List<SearchHit>,
)

/**
 * 全文搜索（SP-0806）。
 *
 * - 每次实时读取正文，不持久化索引（可重建、外部修改后自然最新）；
 * - 大小写不敏感；
 * - 空查询返回空列表；文件缺失的章节跳过。
 */
class SearchRepository(access: ProjectFileAccess) {

    private val contentRepository = ChapterContentRepository(access)

    fun search(
        folder: String,
        metadata: ProjectMetadata,
        query: String,
        limit: Int = DEFAULT_LIMIT,
        textProvider: ((String) -> String?)? = null,
    ): List<SearchHit> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val needle = trimmed.lowercase()

        val hits = mutableListOf<SearchHit>()
        for (chapter in metadata.chapters.sortedBy { it.order }) {
            if (hits.size >= limit) break
            val chapterId = runCatching { ChapterId.fromPersisted(chapter.id) }.getOrNull()
                ?: continue
            val text = textProvider?.invoke(chapter.id) ?: when (
                val read = contentRepository.read(folder, chapterId)
            ) {
                is ChapterTextResult.Success -> read.text
                is ChapterTextResult.Failure -> continue
            }
            val haystack = text.lowercase()
            var index = haystack.indexOf(needle)
            while (index >= 0 && hits.size < limit) {
                hits += SearchHit(
                    chapterId = chapter.id,
                    chapterTitle = chapter.title,
                    context = contextOf(text, index, needle.length),
                    offset = index,
                )
                val next = index + needle.length.coerceAtLeast(1)
                index = if (next >= haystack.length) -1 else haystack.indexOf(needle, next)
            }
        }
        return hits
    }

    /**
     * 按章节分组搜索：每章统计全部命中数（totalCount），并返回前 perChapterLimit 条命中片段。
     * 避免一个高频词把结果列表全部占满（单章刷屏）。
     */
    fun searchGrouped(
        folder: String,
        metadata: ProjectMetadata,
        query: String,
        perChapterLimit: Int = DEFAULT_PER_CHAPTER_LIMIT,
        textProvider: ((String) -> String?)? = null,
    ): List<SearchChapterGroup> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val needle = trimmed.lowercase()
        val groups = mutableListOf<SearchChapterGroup>()
        for (chapter in metadata.chapters.sortedBy { it.order }) {
            val chapterId = runCatching { ChapterId.fromPersisted(chapter.id) }.getOrNull()
                ?: continue
            val text = textProvider?.invoke(chapter.id) ?: when (
                val read = contentRepository.read(folder, chapterId)
            ) {
                is ChapterTextResult.Success -> read.text
                is ChapterTextResult.Failure -> continue
            }
            val haystack = text.lowercase()
            var index = haystack.indexOf(needle)
            if (index < 0) continue
            var total = 0
            val hits = mutableListOf<SearchHit>()
            while (index >= 0) {
                total++
                if (hits.size < perChapterLimit) {
                    hits += SearchHit(
                        chapterId = chapter.id,
                        chapterTitle = chapter.title,
                        context = contextOf(text, index, needle.length),
                        offset = index,
                    )
                }
                val next = index + needle.length.coerceAtLeast(1)
                index = if (next >= haystack.length) -1 else haystack.indexOf(needle, next)
            }
            groups += SearchChapterGroup(
                chapterId = chapter.id,
                chapterTitle = chapter.title,
                totalCount = total,
                hits = hits,
            )
        }
        return groups
    }

    private fun contextOf(text: String, offset: Int, length: Int): String {
        val start = (offset - CONTEXT_CHARS).coerceAtLeast(0)
        val end = (offset + length + CONTEXT_CHARS).coerceAtMost(text.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < text.length) "…" else ""
        return prefix + text.substring(start, end).replace("\n", " ") + suffix
    }

    companion object {
        const val DEFAULT_LIMIT = 50
        const val DEFAULT_PER_CHAPTER_LIMIT = 100
        private const val CONTEXT_CHARS = 20
    }
}
