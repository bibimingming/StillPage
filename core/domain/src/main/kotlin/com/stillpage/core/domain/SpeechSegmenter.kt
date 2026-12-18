package com.stillpage.core.domain

/** 朗读分段：原文索引（end 不含）与朗读文本。 */
data class SpeechSegment(
    val start: Int,
    val end: Int,
    val text: String,
)

/**
 * 朗读分句：按句末标点/换行切分，返回带原文索引的句子（用于 TTS 逐句朗读与高亮跟踪）。
 */
object SpeechSegmenter {

    private val TERMINATORS = charArrayOf('。', '！', '？', '!', '?', '；', ';')
    private val CLOSERS = charArrayOf('”', '’', '」', '』', '）', ')', '》', '】')

    fun split(text: String): List<SpeechSegment> {
        val segments = mutableListOf<SpeechSegment>()
        val n = text.length
        var i = 0
        while (i < n) {
            while (i < n && text[i].isWhitespace()) i++
            if (i >= n) break
            val start = i
            var j = i
            while (j < n) {
                val c = text[j]
                j++
                if (c == '\n') break
                if (c in TERMINATORS) {
                    while (j < n && (text[j] in TERMINATORS || text[j] in CLOSERS)) j++
                    break
                }
            }
            var s = start
            while (s < j && text[s].isWhitespace()) s++
            var e = j
            while (e > s && text[e - 1].isWhitespace()) e--
            if (e > s) {
                segments += SpeechSegment(s, e, text.substring(s, e))
            }
            i = j
        }
        return segments
    }
}
