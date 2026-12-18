package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class AutoIndentTest {

    @Test
    fun `在段尾输入换行时返回换行后的位置`() {
        assertEquals(4, AutoIndent.indentInsertPosition("第一段", "第一段\n"))
    }

    @Test
    fun `在段中间输入换行时返回换行后的位置`() {
        assertEquals(2, AutoIndent.indentInsertPosition("一二三", "一\n二三"))
    }

    @Test
    fun `非换行输入不触发`() {
        assertNull(AutoIndent.indentInsertPosition("第一段", "第一段。"))
    }

    @Test
    fun `粘贴多字或多行不触发`() {
        assertNull(AutoIndent.indentInsertPosition("第一段", "第一段\n第二段"))
        assertNull(AutoIndent.indentInsertPosition("第一段", "第一段\n\n"))
    }

    @Test
    fun `删除或替换不触发`() {
        assertNull(AutoIndent.indentInsertPosition("第一段\n", "第一段"))
        assertNull(AutoIndent.indentInsertPosition("第一段\n", "第一段。"))
    }

    @Test
    fun `缩进常量是两个全角空格`() {
        assertEquals("\u3000\u3000", AutoIndent.INDENT)
    }
}
