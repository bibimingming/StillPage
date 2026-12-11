package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class ChapterIdTest {

    @Test
    fun `生成的ID彼此不同`() {
        val first = ChapterId.generate()
        val second = ChapterId.generate()

        assertNotEquals(first, second)
    }

    @Test
    fun `持久化往返保持值不变`() {
        val generated = ChapterId.generate()

        val restored = ChapterId.fromPersisted(generated.value)

        assertEquals(generated, restored)
    }

    @Test
    fun `相同值的ID相等且哈希一致`() {
        val a = ChapterId.fromPersisted("123e4567-e89b-12d3-a456-426614174000")
        val b = ChapterId.fromPersisted("123e4567-e89b-12d3-a456-426614174000")

        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
    }

    @Test
    fun `标题不能当作章节ID`() {
        assertThrows(IllegalArgumentException::class.java) {
            ChapterId.fromPersisted("第一章 雨夜")
        }
    }

    @Test
    fun `空值不能当作章节ID`() {
        assertThrows(IllegalArgumentException::class.java) {
            ChapterId.fromPersisted("")
        }
    }
}
