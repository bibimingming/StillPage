package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SpeechSegmenterTest {

    @Test
    fun `按句末标点分句并保留索引`() {
        val text = "你好。世界！结束"
        val segments = SpeechSegmenter.split(text)
        assertEquals(listOf("你好。", "世界！", "结束"), segments.map { it.text })
        segments.forEach { assertEquals(it.text, text.substring(it.start, it.end)) }
    }

    @Test
    fun `句末引号并入同一句`() {
        val text = "他说：“你好。”然后走了。"
        val segments = SpeechSegmenter.split(text)
        assertEquals(listOf("他说：“你好。”", "然后走了。"), segments.map { it.text })
    }

    @Test
    fun `连续标点与换行切分`() {
        val text = "真的吗？！\n下一段……结束"
        val segments = SpeechSegmenter.split(text)
        assertEquals(listOf("真的吗？！", "下一段……结束"), segments.map { it.text })
    }

    @Test
    fun `空白与空文本`() {
        assertTrue(SpeechSegmenter.split("").isEmpty())
        assertTrue(SpeechSegmenter.split("   \n\n  ").isEmpty())
    }

    @Test
    fun `每段索引与原文一致`() {
        val text = "  ＡＢＣ。\n\n“好的。”他说"
        val segments = SpeechSegmenter.split(text)
        segments.forEach { assertEquals(it.text, text.substring(it.start, it.end)) }
    }
}
