package com.stillpage.core.domain

/**
 * 正文整理工具（仅作用于当前章节文本）。
 *
 * 不合并/拆分段落，只规范段首缩进、空行与行尾空白；结果可撤销、自动保存。
 */
object TextFormatter {

    /** 段首缩进：两个全角空格。 */
    const val INDENT = "\u3000\u3000"

    private val INDENT_CHARS = charArrayOf(' ', '\u3000', '\t')

    /** 自动排版：段首统一两个全角空格 + 清理行尾空白（保留空行结构）。 */
    fun autoFormat(text: String): String = trimLineEnds(indentParagraphs(text))

    /** 段首缩进：每个非空段落行首统一为两个全角空格（已有缩进会被规范化）。 */
    fun indentParagraphs(text: String): String = linesOf(text).joinToString("\n") { line ->
        if (line.isBlank()) "" else INDENT + line.trimStart(*INDENT_CHARS)
    }

    /** 取消段首空格：去掉每段开头的半角空格 / 全角空格 / 制表符。 */
    fun removeParagraphIndent(text: String): String = linesOf(text).joinToString("\n") { line ->
        if (line.isBlank()) "" else line.trimStart(*INDENT_CHARS)
    }

    /** 段间空行：每个非空段落之间统一空一行（删除多余空行，段内不合并）。 */
    fun blankLineBetweenParagraphs(text: String): String =
        linesOf(text).filter { it.isNotBlank() }.joinToString("\n\n") { it.trimEnd() }

    /** 取消段间空行：删除所有空行，段落逐行紧接。 */
    fun removeBlankLines(text: String): String =
        linesOf(text).filter { it.isNotBlank() }.joinToString("\n")

    /** 清理行尾空白。 */
    fun trimLineEnds(text: String): String =
        linesOf(text).joinToString("\n") { it.trimEnd() }

    private fun linesOf(text: String): List<String> =
        text.replace("\r\n", "\n").replace('\r', '\n').split('\n')
}
