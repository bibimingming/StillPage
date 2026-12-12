package com.stillpage.core.domain


/**
 * 章节正文仓库（SP-0404）。
 *
 * 正文按稳定章节 ID 关联到 `chapters/<chapter_id>.txt`，UTF-8 保存；
 * 正文不进入 Room，与 project.json 中的章节元数据分离。
 */
class ChapterContentRepository(private val access: ProjectFileAccess) {

    private val safeWrite = SafeWriteStrategy(access)

    fun read(folder: String, chapterId: ChapterId): ChapterTextResult {
        val path = chapterPath(folder, chapterId)
        val bytes = when (val result = access.readBytes(path)) {
            is FileAccessResult.Success -> result.value
            is FileAccessResult.Failure -> return ChapterTextResult.Failure(mapError(result.error, path))
        }
        return ChapterTextCodec.decode(bytes)
    }

    fun write(folder: String, chapterId: ChapterId, text: String): ChapterTextResult {
        val path = chapterPath(folder, chapterId)
        return when (val result = safeWrite.writeText(path, text)) {
            is FileAccessResult.Success -> ChapterTextResult.Success(text)
            is FileAccessResult.Failure -> ChapterTextResult.Failure(mapError(result.error, path))
        }
    }

    fun chapterPath(folder: String, chapterId: ChapterId): String =
        "$folder/chapters/${chapterId.value}.txt"

    private fun mapError(error: FileAccessError, path: String): ChapterTextError = when (error) {
        is FileAccessError.NotFound -> ChapterTextError.NotFound(path)
        is FileAccessError.PermissionDenied -> ChapterTextError.PermissionDenied(error.message)
        is FileAccessError.Unsupported -> ChapterTextError.IoError("不支持的操作：${error.operation}")
        is FileAccessError.IoError -> ChapterTextError.IoError(error.message)
    }
}
