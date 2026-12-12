package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ProjectFileAccessTest {

    @Test
    fun `列目录只返回直接子项`() {
        val access = FakeProjectFileAccess(
            initialFiles = mapOf(
                "星海之下/project.json" to "{}",
                "星海之下/chapters/a.txt" to "正文",
                "雨夜来信/project.json" to "{}",
            ),
        )

        val entries = (access.list("") as FileAccessResult.Success).value

        assertEquals(
            listOf("星海之下", "雨夜来信"),
            entries.map { it.path },
        )
        assertTrue(entries.all { it.isDirectory })
    }

    @Test
    fun `读取不存在的文件返回 NotFound`() {
        val access = FakeProjectFileAccess()

        val result = access.readText("不存在.txt")

        assertTrue(result is FileAccessResult.Failure)
        assertTrue((result as FileAccessResult.Failure).error is FileAccessError.NotFound)
    }

    @Test
    fun `写入后可以读回`() {
        val access = FakeProjectFileAccess()

        access.writeText("a.txt", "内容")
        val text = (access.readText("a.txt") as FileAccessResult.Success).value

        assertEquals("内容", text)
    }

    @Test
    fun `写入到不存在的父目录返回 NotFound`() {
        val access = FakeProjectFileAccess()

        val result = access.writeText("不存在目录/a.txt", "内容")

        assertTrue(result is FileAccessResult.Failure)
        assertTrue((result as FileAccessResult.Failure).error is FileAccessError.NotFound)
    }

    @Test
    fun `删除目录会递归删除内容`() {
        val access = FakeProjectFileAccess(
            initialFiles = mapOf("项目/project.json" to "{}", "项目/chapters/a.txt" to "正文"),
        )

        access.delete("项目")

        assertFalse(access.exists("项目"))
        assertFalse(access.exists("项目/project.json"))
        assertFalse(access.exists("项目/chapters/a.txt"))
    }

    @Test
    fun `能力不支持时移动返回 Unsupported`() {
        val access = FakeProjectFileAccess(
            initialFiles = mapOf("a.txt" to "内容"),
            capabilities = FileCapabilities(supportsRename = false, supportsAtomicReplace = false),
        )

        val result = access.move("a.txt", "b.txt")

        assertTrue(result is FileAccessResult.Failure)
        assertTrue((result as FileAccessResult.Failure).error is FileAccessError.Unsupported)
    }

    @Test
    fun `能力支持时移动成功`() {
        val access = FakeProjectFileAccess(initialFiles = mapOf("a.txt" to "内容"))

        val result = access.move("a.txt", "b.txt")

        assertTrue(result is FileAccessResult.Success)
        assertEquals("内容", (access.readText("b.txt") as FileAccessResult.Success).value)
        assertFalse(access.exists("a.txt"))
    }
}
