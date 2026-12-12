package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WordCountTest {

    @Test
    fun `汉字每个算一个字`() {
        assertEquals(4, WordCount.count("你好世界"))
    }

    @Test
    fun `英文按单词计数`() {
        assertEquals(2, WordCount.count("hello world"))
    }

    @Test
    fun `英文按字母计数`() {
        assertEquals(10, WordCount.count("hello world", WordCountPolicy(englishByWord = false)))
    }

    @Test
    fun `中文标点默认计数`() {
        assertEquals(6, WordCount.count("你好，世界！"))
    }

    @Test
    fun `中文标点可关闭`() {
        assertEquals(4, WordCount.count("你好，世界！", WordCountPolicy(countPunctuation = false)))
    }

    @Test
    fun `连续数字按一个计数`() {
        assertEquals(4, WordCount.count("2026年12月"))
    }

    @Test
    fun `数字按每位计数`() {
        assertEquals(8, WordCount.count("2026年12月", WordCountPolicy(digitRuns = false)))
    }

    @Test
    fun `空白与换行不计`() {
        assertEquals(4, WordCount.count("你好\n\n  世界"))
    }

    @Test
    fun `emoji 按码点计数`() {
        assertEquals(4, WordCount.count("😀😀测试"))
    }

    @Test
    fun `emoji 可关闭`() {
        assertEquals(2, WordCount.count("😀😀测试", WordCountPolicy(countEmoji = false)))
    }

    @Test
    fun `中英混排`() {
        assertEquals(5, WordCount.count("你好 hello 世界"))
    }

    @Test
    fun `空文本计数为零`() {
        assertEquals(0, WordCount.count(""))
        assertEquals(0, WordCount.count("   \n\n  "))
    }
}
