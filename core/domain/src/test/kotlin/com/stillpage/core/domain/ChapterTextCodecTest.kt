package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ChapterTextCodecTest {

    private fun decodeBytes(bytes: ByteArray): ChapterTextResult = ChapterTextCodec.decode(bytes)

    @Test
    fun `中文正文往返`() {
        val text = "夜色沉下来，城市在远处缓慢呼吸。\n"

        val encoded = ChapterTextCodec.encode(text)
        val decoded = ChapterTextCodec.decode(encoded)

        assertTrue(decoded is ChapterTextResult.Success)
        assertEquals(text, (decoded as ChapterTextResult.Success).text)
    }

    @Test
    fun `英文与换行保留`() {
        val text = "line one\r\nline two\n"

        val decoded = ChapterTextCodec.decode(ChapterTextCodec.encode(text))

        assertEquals(text, (decoded as ChapterTextResult.Success).text)
    }

    @Test
    fun `UTF8 BOM 被去除`() {
        val withBom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            "正文".toByteArray(Charsets.UTF_8)

        val decoded = ChapterTextCodec.decode(withBom)

        assertEquals("正文", (decoded as ChapterTextResult.Success).text)
    }

    @Test
    fun `非法 UTF-8 字节归类为编码错误`() {
        // 0xFF 0xFE 不是合法 UTF-8 序列起始字节。
        val invalid = byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0x41)

        val decoded = ChapterTextCodec.decode(invalid)

        assertTrue(decoded is ChapterTextResult.Failure)
        assertTrue((decoded as ChapterTextResult.Failure).error is ChapterTextError.EncodingError)
    }

    @Test
    fun `空正文合法`() {
        val decoded = ChapterTextCodec.decode(ByteArray(0))

        assertEquals("", (decoded as ChapterTextResult.Success).text)
    }
}
