package com.stillpage.core.domain

/** 作品字数汇总（SP-0802）。 */
data class ProjectWordCount(
    val total: Int,
    val byChapter: Map<String, Int>,
    val byVolume: Map<String?, Int>,
)

/**
 * 字数汇总仓库（SP-0802）。
 *
 * - 以正文文件为事实来源，按稳定章节 ID 关联；
 * - 内存缓存可清空重建（[invalidate]）；
 * - 文件缺失的章节记 0，不崩溃。
 */
class WordCountRepository(access: ProjectFileAccess) {

    private val contentRepository = ChapterContentRepository(access)
    private val cache = mutableMapOf<String, Int>()

    fun countChapter(folder: String, chapterId: ChapterId): Int {
        cache[chapterId.value]?.let { return it }
        val text = when (val read = contentRepository.read(folder, chapterId)) {
            is ChapterTextResult.Success -> read.text
            is ChapterTextResult.Failure -> return 0
        }
        val count = WordCount.count(text)
        cache[chapterId.value] = count
        return count
    }

    fun countProject(folder: String, metadata: ProjectMetadata): ProjectWordCount {
        val byChapter = mutableMapOf<String, Int>()
        for (chapter in metadata.chapters) {
            val chapterId = runCatching { ChapterId.fromPersisted(chapter.id) }.getOrNull()
                ?: continue
            byChapter[chapter.id] = countChapter(folder, chapterId)
        }

        val byVolume = mutableMapOf<String?, Int>()
        for (chapter in metadata.chapters) {
            val count = byChapter[chapter.id] ?: 0
            byVolume[chapter.volumeId] = (byVolume[chapter.volumeId] ?: 0) + count
        }

        return ProjectWordCount(
            total = byChapter.values.sum(),
            byChapter = byChapter,
            byVolume = byVolume,
        )
    }

    /** 清空缓存；外部修改或保存后调用，下次重新从文件计算。 */
    fun invalidate() {
        cache.clear()
    }
}
