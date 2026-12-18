package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TxtChapterParserTest {

    @Test
    fun `识别第X章`() {
        val text = "第一章 开端\n内容一\n\n第二章 发展\n内容二"
        val chapters = TxtChapterParser.parse(text)
        assertEquals(2, chapters.size)
        assertEquals("第一章 开端", chapters[0].title)
        assertEquals("内容一", chapters[0].content)
        assertEquals("第二章 发展", chapters[1].title)
    }

    @Test
    fun `识别Chapter`() {
        val text = "Chapter 1\nHello\nChapter 2\nWorld"
        val chapters = TxtChapterParser.parse(text)
        assertEquals(2, chapters.size)
    }

    @Test
    fun `无章节名整篇一章`() {
        val text = "一段没有章节名的文字。"
        val chapters = TxtChapterParser.parse(text)
        assertEquals(1, chapters.size)
        assertEquals("正文", chapters[0].title)
    }

    @Test
    fun `卷标题跳过只保留章节`() {
        val text = "第一卷 风起\n第一章 开始\n内容"
        val chapters = TxtChapterParser.parse(text)
        // 卷只作分组标记，不单独成章。
        assertEquals(1, chapters.size)
        assertEquals("第一章 开始", chapters[0].title)
    }
}

class TxtChapterParserIndentTest {

    @Test
    fun `章节第一段的缩进保留`() {
        val text = "第一章 开始\n　　第一段内容\n　　第二段内容"
        val chapters = TxtChapterParser.parse(text)
        assertEquals(1, chapters.size)
        assertEquals("　　第一段内容\n　　第二段内容", chapters[0].content)
    }

    @Test
    fun `章节开头结尾空行去掉但首行缩进保留`() {
        val text = "第一章 开始\n\n\n　　第一段\n内容二\n\n\n第二章 下一章\n　　下一段"
        val chapters = TxtChapterParser.parse(text)
        assertEquals(2, chapters.size)
        assertEquals("　　第一段\n内容二", chapters[0].content)
        assertEquals("　　下一段", chapters[1].content)
    }

    @Test
    fun `无章节名时首段缩进保留`() {
        val text = "　　只有一段带缩进的文字。"
        val chapters = TxtChapterParser.parse(text)
        assertEquals("正文", chapters[0].title)
        assertEquals("　　只有一段带缩进的文字。", chapters[0].content)
    }
}
