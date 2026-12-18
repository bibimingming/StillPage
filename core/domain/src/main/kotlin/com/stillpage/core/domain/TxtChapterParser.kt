package com.stillpage.core.domain

/** 解析出的章节（标题 + 正文）。 */
data class ParsedChapter(
    val title: String,
    val content: String,
)

/**
 * TXT 章节解析（导入功能）。
 *
 * 识别常见章节命名规则：
 * - 第X章 / 第X节 / 第X回 / 第X卷
 * - Chapter X / CHAPTER X
 * - 番外 / 序章 / 楔子 / 后记 / 尾声
 */
object TxtChapterParser {

    private val chapterPattern = Regex(
        "^\\s*(" +
            "第[0-9零一二三四五六七八九十百千两]+[章节回卷篇部]" +
            "|Chapter\\s+[0-9IVXLCivxlc]+" +
            "|CHAPTER\\s+[0-9IVXLCivxlc]+" +
            "|番外[^\\n]*" +
            "|序章[^\\n]*" +
            "|楔子[^\\n]*" +
            "|后记[^\\n]*" +
            "|尾声[^\\n]*" +
            ").*$",
    )

    private val volumePattern = Regex("^\\s*第[0-9零一二三四五六七八九十百千两]+卷.*$")

    /** 标题行最大长度（超过视为正文）。 */
    private const val MAX_TITLE_LENGTH = 40

    /** 解析全文为章节列表；无匹配时整篇作为单章。 */
    fun parse(text: String): List<ParsedChapter> {
        if (text.isBlank()) return emptyList()
        val lines = text.replace("\r\n", "\n").split("\n")
        val titleLines = lines.mapIndexedNotNull { index, line ->
            val trimmed = line.trim()
            if (trimmed.isNotEmpty() &&
                trimmed.length <= MAX_TITLE_LENGTH &&
                chapterPattern.containsMatchIn(trimmed) &&
                chapterPattern.find(trimmed)?.range?.first == 0
            ) {
                index
            } else {
                null
            }
        }
        if (titleLines.isEmpty()) {
            return listOf(ParsedChapter("正文", trimBlankLines(text)))
        }
        val chapters = mutableListOf<ParsedChapter>()
        titleLines.forEachIndexed { i, lineIndex ->
            val title = lines[lineIndex].trim()
            val contentEnd = titleLines.getOrNull(i + 1) ?: lines.size
            val content = trimBlankLines(
                lines.subList(lineIndex + 1, contentEnd).joinToString("\n"),
            )
            // 卷标题只作分组标记，不单独成章。
            if (!volumePattern.matches(title)) {
                chapters.add(ParsedChapter(title, content))
            }
        }
        return chapters.ifEmpty { listOf(ParsedChapter("正文", trimBlankLines(text))) }
    }

    /**
     * 去掉开头/结尾的空行，但保留每行行首的空白（首行缩进/全角空格），
     * 否则导入后每章第一段会顶格显示。
     */
    private fun trimBlankLines(text: String): String {
        val lines = text.split("\n")
        var start = 0
        var end = lines.size
        while (start < end && lines[start].isBlank()) start++
        while (end > start && lines[end - 1].isBlank()) end--
        return lines.subList(start, end).joinToString("\n")
    }
}
