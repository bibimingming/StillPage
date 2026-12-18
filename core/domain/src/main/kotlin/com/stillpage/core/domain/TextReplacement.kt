package com.stillpage.core.domain

/** 文本替换结果：替换后的文本与替换次数。 */
data class TextReplacementResult(
    val text: String,
    val count: Int,
)

/**
 * 纯文本替换（搜索/替换功能）。
 *
 * - 大小写不敏感匹配（与全文搜索规则一致），替换时保留原文其他字符；
 * - 从后往前替换，避免替换结果被再次匹配；
 * - old 为空或无匹配时返回原文（count = 0）。
 */
object TextReplacement {

    fun replaceAll(text: String, old: String, new: String): TextReplacementResult {
        if (old.isEmpty() || text.isEmpty()) return TextReplacementResult(text, 0)
        val positions = mutableListOf<Int>()
        var i = 0
        val limit = text.length - old.length
        while (i <= limit) {
            if (text.regionMatches(i, old, 0, old.length, ignoreCase = true)) {
                positions += i
                i += old.length
            } else {
                i++
            }
        }
        if (positions.isEmpty()) return TextReplacementResult(text, 0)
        val sb = StringBuilder(text)
        for (pos in positions.asReversed()) {
            sb.replace(pos, pos + old.length, new)
        }
        return TextReplacementResult(sb.toString(), positions.size)
    }

    /**
     * 在指定位置替换一处（校验该位置确实匹配 old，避免搜索结果过期导致替换错位）。
     * 不匹配时返回 null。
     */
    fun replaceAt(
        text: String,
        old: String,
        new: String,
        offset: Int,
    ): TextReplacementResult? {
        if (old.isEmpty() || offset < 0 || offset + old.length > text.length) return null
        if (!text.regionMatches(offset, old, 0, old.length, ignoreCase = true)) return null
        val sb = StringBuilder(text)
        sb.replace(offset, offset + old.length, new)
        return TextReplacementResult(sb.toString(), 1)
    }
}
