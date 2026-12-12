package com.stillpage.core.domain

/** 章节正文错误分类（SP-0404）。 */
sealed interface ChapterTextError {
    data class NotFound(val path: String) : ChapterTextError
    data class EncodingError(val message: String) : ChapterTextError
    data class PermissionDenied(val message: String) : ChapterTextError
    data class IoError(val message: String) : ChapterTextError
    data class WriteFailed(val message: String) : ChapterTextError
}

/** 章节正文读写结果。 */
sealed interface ChapterTextResult {
    data class Success(val text: String) : ChapterTextResult
    data class Failure(val error: ChapterTextError) : ChapterTextResult
}
