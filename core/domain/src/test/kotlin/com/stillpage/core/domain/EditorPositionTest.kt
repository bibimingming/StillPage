package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class EditorPositionTest {

    @Test
    fun `位置在文本长度内保持不变`() {
        val position = EditorPosition(cursor = 5, scrollY = 100)

        assertEquals(position, position.clampedTo(10))
    }

    @Test
    fun `光标超过文本长度时裁剪到末尾`() {
        val position = EditorPosition(cursor = 50, scrollY = 100)

        assertEquals(EditorPosition(cursor = 10, scrollY = 100), position.clampedTo(10))
    }

    @Test
    fun `负光标裁剪为0`() {
        val position = EditorPosition(cursor = -5, scrollY = 100)

        assertEquals(EditorPosition(cursor = 0, scrollY = 100), position.clampedTo(10))
    }

    @Test
    fun `负滚动位置裁剪为0`() {
        val position = EditorPosition(cursor = 5, scrollY = -20)

        assertEquals(EditorPosition(cursor = 5, scrollY = 0), position.clampedTo(10))
    }

    @Test
    fun `空文本时光标裁剪为0`() {
        val position = EditorPosition(cursor = 10, scrollY = 50)

        assertEquals(EditorPosition(cursor = 0, scrollY = 50), position.clampedTo(0))
    }

    @Test
    fun `负文本长度按0处理`() {
        val position = EditorPosition(cursor = 10, scrollY = 50)

        assertEquals(EditorPosition(cursor = 0, scrollY = 50), position.clampedTo(-3))
    }
}
