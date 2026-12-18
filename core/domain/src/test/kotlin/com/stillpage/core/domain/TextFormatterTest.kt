package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TextFormatterTest {

    @Test
    fun `段首缩进统一为两个全角空格`() {
        val text = "第一段\n　　第二段\n  第三段\n\n第四段"
        assertEquals(
            "　　第一段\n　　第二段\n　　第三段\n\n　　第四段",
            TextFormatter.indentParagraphs(text),
        )
    }

    @Test
    fun `取消段首空格`() {
        val text = "　　第一段\n  第二段\n\t第三段\n第三段"
        assertEquals(
            "第一段\n第二段\n第三段\n第三段",
            TextFormatter.removeParagraphIndent(text),
        )
    }

    @Test
    fun `段间空行：每段之间恰好一个空行`() {
        val text = "第一段\n第二段\n\n\n第三段\n\n第四段"
        assertEquals(
            "第一段\n\n第二段\n\n第三段\n\n第四段",
            TextFormatter.blankLineBetweenParagraphs(text),
        )
    }

    @Test
    fun `取消段间空行`() {
        val text = "第一段\n\n第二段\n\n\n第三段"
        assertEquals(
            "第一段\n第二段\n第三段",
            TextFormatter.removeBlankLines(text),
        )
    }

    @Test
    fun `清理行尾空白`() {
        val text = "第一行  \n 第二行\t\n"
        assertEquals("第一行\n 第二行\n", TextFormatter.trimLineEnds(text))
    }

    @Test
    fun `自动排版：缩进加行尾清理，保留空行结构`() {
        val text = "第一段  \n　　第二段\t\n\n第三段"
        assertEquals(
            "　　第一段\n　　第二段\n\n　　第三段",
            TextFormatter.autoFormat(text),
        )
    }

    @Test
    fun `整理结果幂等`() {
        val text = "　　第一段\n　　第二段"
        assertEquals(text, TextFormatter.autoFormat(text))
        assertEquals(text, TextFormatter.indentParagraphs(text))
    }

    @Test
    fun `兼容CRLF换行`() {
        val text = "第一段\r\n第二段"
        assertEquals("　　第一段\n　　第二段", TextFormatter.indentParagraphs(text))
    }
}
