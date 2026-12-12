package com.stillpage.core.domain

import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private class BackupFailureInjectingAccess(
    private val delegate: FakeProjectFileAccess,
    private val failOnWrite: (String) -> FileAccessError? = { null },
) : ProjectFileAccess by delegate {
    override fun writeText(path: String, content: String): FileAccessResult<Unit> {
        failOnWrite(path)?.let { return FileAccessResult.Failure(it) }
        return delegate.writeText(path, content)
    }
}

class AutoBackupServiceTest {

    private val folder = "星海之下"
    private val chapterId = ChapterId.generate()
    private val baseTime = Instant.parse("2026-12-12T10:00:00Z")

    private fun access() = FakeProjectFileAccess(
        initialFiles = mapOf("$folder/chapters/.keep" to ""),
    )

    private fun backupFiles(fake: FakeProjectFileAccess): List<String> {
        val directory = "$folder/backups/automatic/${chapterId.value}"
        return when (val listed = fake.list(directory)) {
            is FileAccessResult.Success -> listed.value.filter { !it.isDirectory }.map { it.path }
            is FileAccessResult.Failure -> emptyList()
        }
    }

    @Test
    fun `连续三次保存生成三个备份`() {
        val fake = access()
        val service = AutoBackupService(fake)

        repeat(3) { index ->
            val result = service.backup(folder, chapterId, "内容$index", baseTime.plusSeconds(index.toLong()))
            assertTrue(result is BackupResult.Created)
        }

        assertEquals(3, backupFiles(fake).size)
    }

    @Test
    fun `超过数量上限时删除最旧的备份`() {
        val fake = access()
        val service = AutoBackupService(
            fake,
            BackupRetentionPolicy(maxPerChapter = 2),
        )

        repeat(5) { index ->
            service.backup(folder, chapterId, "内容$index", baseTime.plusSeconds(index.toLong()))
        }

        val files = backupFiles(fake).sorted()
        assertEquals(2, files.size)
        // 最新两次对应 10:00:03 与 10:00:04。
        assertTrue(files[0].contains("10-00-03"))
        assertTrue(files[1].contains("10-00-04"))
    }

    @Test
    fun `空间上限会继续删除最旧的备份`() {
        val fake = access()
        val service = AutoBackupService(
            fake,
            BackupRetentionPolicy(maxPerChapter = 10, maxTotalBytes = 250),
        )
        val content = "x".repeat(100)

        repeat(5) { index ->
            service.backup(folder, chapterId, content, baseTime.plusSeconds(index.toLong()))
        }

        // 每份 100 字节，250 字节最多保留 2 份。
        assertEquals(2, backupFiles(fake).size)
    }

    @Test
    fun `备份写入失败返回失败`() {
        val fake = access()
        val failing = BackupFailureInjectingAccess(fake) { path ->
            if (path.endsWith(".txt")) FileAccessError.IoError("空间不足") else null
        }
        val service = AutoBackupService(failing)

        val result = service.backup(folder, chapterId, "内容")

        assertTrue(result is BackupResult.Failed)
        assertTrue(backupFiles(fake).isEmpty())
    }

    @Test
    fun `备份内容与保存版本一致`() {
        val fake = access()
        val service = AutoBackupService(fake)

        val result = service.backup(folder, chapterId, "已经保存的正文")
        val created = (result as BackupResult.Created).path

        assertEquals("已经保存的正文", (fake.readText(created) as FileAccessResult.Success).value)
    }

    @Test
    fun `备份目录按章节隔离`() {
        val fake = access()
        val service = AutoBackupService(fake)
        val otherChapter = ChapterId.generate()

        service.backup(folder, chapterId, "第一章")
        service.backup(folder, otherChapter, "第二章")

        assertEquals(1, backupFiles(fake).size)
        val otherDirectory = "$folder/backups/automatic/${otherChapter.value}"
        assertEquals(
            1,
            (fake.list(otherDirectory) as FileAccessResult.Success).value.size,
        )
    }
}
