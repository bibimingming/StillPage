package com.stillpage.core.domain

/** 字数统计规则（SP-0801）。 */
data class WordCountPolicy(
    /** 中文标点是否计数。 */
    val countPunctuation: Boolean = true,
    /** 英文按单词（true）或按字母（false）计数。 */
    val englishByWord: Boolean = true,
    /** 连续数字串算一个（true）或每个数字算一个（false）。 */
    val digitRuns: Boolean = true,
    /** emoji 是否计数。 */
    val countEmoji: Boolean = true,
)

/**
 * 统一字数统计（SP-0801）。
 *
 * 规则：
 * - 汉字每个算 1；
 * - 空白与换行恒不计；
 * - 标点、英文、数字、emoji 由 [WordCountPolicy] 控制；
 * - emoji 按码点统计（字素簇留后续）。
 */
object WordCount {

    fun count(text: String, policy: WordCountPolicy = WordCountPolicy()): Int {
        var total = 0
        var index = 0
        val length = text.length
        while (index < length) {
            val codePoint = text.codePointAt(index)
            val charCount = Character.charCount(codePoint)
            when {
                Character.isWhitespace(codePoint) -> index += charCount

                isCjk(codePoint) -> {
                    total += 1
                    index += charCount
                }

                isEmoji(codePoint) -> {
                    if (policy.countEmoji) total += 1
                    index += charCount
                }

                Character.isDigit(codePoint) -> {
                    if (policy.digitRuns) {
                        while (index < length && Character.isDigit(text.codePointAt(index))) {
                            index += Character.charCount(text.codePointAt(index))
                        }
                        total += 1
                    } else {
                        total += 1
                        index += charCount
                    }
                }

                Character.isLetter(codePoint) -> {
                    if (policy.englishByWord) {
                        // 只吞非 CJK 字母：英文单词遇到中文立即结束，中文单独计字。
                        while (
                            index < length &&
                            Character.isLetter(text.codePointAt(index)) &&
                            !isCjk(text.codePointAt(index))
                        ) {
                            index += Character.charCount(text.codePointAt(index))
                        }
                        total += 1
                    } else {
                        total += 1
                        index += charCount
                    }
                }

                else -> {
                    if (policy.countPunctuation) total += 1
                    index += charCount
                }
            }
        }
        return total
    }

    private fun isCjk(codePoint: Int): Boolean =
        codePoint in 0x4E00..0x9FFF ||
            codePoint in 0x3400..0x4DBF ||
            codePoint in 0xF900..0xFAFF

    private fun isEmoji(codePoint: Int): Boolean =
        codePoint in 0x1F300..0x1FAFF ||
            codePoint in 0x1F000..0x1F02F ||
            codePoint in 0x2600..0x27BF
}
