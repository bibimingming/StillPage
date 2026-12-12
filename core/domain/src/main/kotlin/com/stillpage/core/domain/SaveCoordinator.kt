package com.stillpage.core.domain

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 保存结果（SP-0601）。 */
sealed interface SaveResult {
    data class Saved(val chapterId: ChapterId) : SaveResult
    data class Failed(val chapterId: ChapterId, val message: String) : SaveResult
}

/**
 * 单文档串行保存协调器（SP-0601）。
 *
 * - 同一时刻只允许一个写入，按调用顺序串行执行，避免旧写入覆盖新内容；
 * - 只有底层写入成功才返回 [SaveResult.Saved]；
 * - 失败返回 [SaveResult.Failed]，调用方必须保留 dirty 状态，不得标记已保存。
 *
 * 不合并请求、不防抖：自动保存触发策略属于 SP-0603。
 */
class SaveCoordinator(
    private val writeChapter: suspend (ChapterId, String) -> ChapterTextResult,
) {
    private val mutex = Mutex()

    suspend fun save(chapterId: ChapterId, text: String): SaveResult = mutex.withLock {
        when (val result = writeChapter(chapterId, text)) {
            is ChapterTextResult.Success -> SaveResult.Saved(chapterId)
            is ChapterTextResult.Failure -> SaveResult.Failed(chapterId, describe(result.error))
        }
    }

    private fun describe(error: ChapterTextError): String = when (error) {
        is ChapterTextError.NotFound -> "章节文件不存在：${error.path}"
        is ChapterTextError.EncodingError -> "编码错误：${error.message}"
        is ChapterTextError.PermissionDenied -> "权限被拒绝：${error.message}"
        is ChapterTextError.IoError -> "写入失败：${error.message}"
        is ChapterTextError.WriteFailed -> "写入失败：${error.message}"
    }
}
