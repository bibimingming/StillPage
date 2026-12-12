package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 故障注入装饰器：按路径模拟写入失败（SP-0602 测试用）。
 */
private class FailureInjectingAccess(
    private val delegate: FakeProjectFileAccess,
    private val failOnWrite: (String) -> FileAccessError? = { null },
) : ProjectFileAccess by delegate {
    override fun writeText(path: String, content: String): FileAccessResult<Unit> {
        failOnWrite(path)?.let { return FileAccessResult.Failure(it) }
        return delegate.writeText(path, content)
    }
}

class SafeWriteStrategyTest {

    private val path = "星海之下/chapters/323e4567-e89b-12d3-a456-426614174222.txt"
    private val folders = mapOf("星海之下/chapters/.keep" to "")

    private fun access(extra: Map<String, String> = emptyMap()) =
        FakeProjectFileAccess(initialFiles = folders + extra)

    @Test
    fun `正常写入更新内容并清理临时与备份`() {
        val fake = access(mapOf(path to "旧正文"))
        val strategy = SafeWriteStrategy(fake)

        val result = strategy.writeText(path, "新正文")

        assertTrue(result is FileAccessResult.Success)
        assertEquals("新正文", (fake.readText(path) as FileAccessResult.Success).value)
        assertFalse(fake.exists("$path.tmp.txt"))
        assertFalse(fake.exists("$path.bak.txt"))
    }

    @Test
    fun `新文件写入不需要备份`() {
        val fake = access()
        val strategy = SafeWriteStrategy(fake)

        val result = strategy.writeText(path, "新文件正文")

        assertTrue(result is FileAccessResult.Success)
        assertEquals("新文件正文", (fake.readText(path) as FileAccessResult.Success).value)
    }

    @Test
    fun `临时文件写入失败时正式文件不变`() {
        val fake = access(mapOf(path to "旧正文"))
        val strategy = SafeWriteStrategy(
            FailureInjectingAccess(fake) { writtenPath ->
                if (writtenPath.endsWith(".tmp.txt")) FileAccessError.IoError("磁盘已满") else null
            },
        )

        val result = strategy.writeText(path, "新正文")

        assertTrue(result is FileAccessResult.Failure)
        assertEquals("旧正文", (fake.readText(path) as FileAccessResult.Success).value)
    }

    @Test
    fun `备份失败时不覆盖正式文件`() {
        val fake = access(mapOf(path to "旧正文"))
        val strategy = SafeWriteStrategy(
            FailureInjectingAccess(fake) { writtenPath ->
                if (writtenPath.endsWith(".bak.txt")) FileAccessError.IoError("只读") else null
            },
        )

        val result = strategy.writeText(path, "新正文")

        assertTrue(result is FileAccessResult.Failure)
        assertEquals("旧正文", (fake.readText(path) as FileAccessResult.Success).value)
        assertFalse(fake.exists("$path.bak.txt"))
    }

    @Test
    fun `正式文件写入失败时保留备份`() {
        val fake = access(mapOf(path to "旧正文"))
        val strategy = SafeWriteStrategy(
            FailureInjectingAccess(fake) { writtenPath ->
                if (writtenPath == path) FileAccessError.IoError("写入中断") else null
            },
        )

        val result = strategy.writeText(path, "新正文")

        assertTrue(result is FileAccessResult.Failure)
        assertEquals("旧正文", (fake.readText(path) as FileAccessResult.Success).value)
        assertEquals("旧正文", (fake.readText("$path.bak.txt") as FileAccessResult.Success).value)
    }

    @Test
    fun `空间不足返回失败不假报成功`() {
        val fake = access(mapOf(path to "旧正文"))
        val strategy = SafeWriteStrategy(
            FailureInjectingAccess(fake) { writtenPath ->
                if (writtenPath == path) FileAccessError.IoError("No space left on device") else null
            },
        )

        val result = strategy.writeText(path, "新正文")

        assertTrue(result is FileAccessResult.Failure)
    }

    @Test
    fun `只读提供者返回失败`() {
        val fake = access(mapOf(path to "旧正文"))
        val strategy = SafeWriteStrategy(
            FailureInjectingAccess(fake) { FileAccessError.PermissionDenied("只读") },
        )

        val result = strategy.writeText(path, "新正文")

        assertTrue(result is FileAccessResult.Failure)
        assertEquals("旧正文", (fake.readText(path) as FileAccessResult.Success).value)
    }

    @Test
    fun `支持原子替换时用移动分支`() {
        val fake = FakeProjectFileAccess(
            initialFiles = folders + mapOf(path to "旧正文"),
            capabilities = FileCapabilities(supportsRename = true, supportsAtomicReplace = true),
        )
        val strategy = SafeWriteStrategy(fake)

        val result = strategy.writeText(path, "新正文")

        assertTrue(result is FileAccessResult.Success)
        assertEquals("新正文", (fake.readText(path) as FileAccessResult.Success).value)
        assertFalse(fake.exists("$path.tmp.txt"))
    }
}
