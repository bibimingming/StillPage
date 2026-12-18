package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class TextReplacementTest {

    @Test
    fun `replaceAll 大小写不敏感`() {
        val result = TextReplacement.replaceAll("Y = COS X 与 y = cos x", "cos", "sin")
        assertEquals("Y = sin X 与 y = sin x", result.text)
        assertEquals(2, result.count)
    }

    @Test
    fun `replaceAll 中文替换`() {
        val result = TextReplacement.replaceAll("章北海看着章北海道，章北海笑了", "章北海", "某人")
        assertEquals("某人看着某人道，某人笑了", result.text)
        assertEquals(3, result.count)
    }

    @Test
    fun `replaceAll 从后往前替换且不重复匹配`() {
        val result = TextReplacement.replaceAll("abcabc", "abc", "abcabc")
        assertEquals("abcabcabcabc", result.text)
        assertEquals(2, result.count)
    }

    @Test
    fun `replaceAll 无匹配返回原文`() {
        val result = TextReplacement.replaceAll("你好世界", "不存在", "替换")
        assertEquals("你好世界", result.text)
        assertEquals(0, result.count)
    }

    @Test
    fun `replaceAll 空旧词不替换`() {
        val result = TextReplacement.replaceAll("你好", "", "x")
        assertEquals("你好", result.text)
        assertEquals(0, result.count)
    }

    @Test
    fun `replaceAt 位置匹配时替换一处`() {
        val result = TextReplacement.replaceAt("Y = COS X", "cos", "sin", 4)
        assertEquals("Y = sin X", result?.text)
        assertEquals(1, result?.count)
    }

    @Test
    fun `replaceAt 位置不匹配返回 null`() {
        assertNull(TextReplacement.replaceAt("Y = COS X", "sin", "x", 4))
        assertNull(TextReplacement.replaceAt("Y = COS X", "cos", "x", 0))
        assertNull(TextReplacement.replaceAt("Y = COS X", "cos", "x", -1))
    }
}
