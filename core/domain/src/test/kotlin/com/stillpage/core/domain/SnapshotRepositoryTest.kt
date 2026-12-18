package com.stillpage.core.domain

import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SnapshotRepositoryTest {

    private val folder = "星海之下"
    private val chapterId = "323e4567-e89b-12d3-a456-426614174222"
    private val baseTime = Instant.parse("2026-12-12T10:00:00Z")

    private fun projectFiles() = mapOf(
        "$folder/project.json" to "{\"format_version\":1}",
        "${folder}/chapters/$chapterId.txt" to "第一章正文",
    )

    private fun access() = FakeProjectFileAccess(initialFiles = projectFiles())

    @Test
    fun `创建快照复制项目与章节并写备注`() {
        val fake = access()
        val repository = SnapshotRepository(fake)

        val result = repository.create(folder, "第三卷初稿完成", baseTime)

        assertTrue(result is SnapshotResult.Created)
        val info = (result as SnapshotResult.Created).info
        assertEquals("第三卷初稿完成", info.note)
        assertTrue(fake.exists("${info.path}/project.json"))
        assertTrue(fake.exists("${info.path}/chapters/$chapterId.txt"))
        assertTrue(fake.exists("${info.path}/snapshot.json"))
        assertEquals(
            "第一章正文",
            (fake.readText("${info.path}/chapters/$chapterId.txt") as FileAccessResult.Success).value,
        )
    }

    @Test
    fun `列表返回备注与创建时间`() {
        val fake = access()
        val repository = SnapshotRepository(fake)
        repository.create(folder, "节点A", baseTime)

        val snapshots = repository.list(folder)

        assertEquals(1, snapshots.size)
        assertEquals("节点A", snapshots[0].note)
        assertEquals(baseTime, snapshots[0].createdAt)
        assertFalse(snapshots[0].corrupted)
    }

    @Test
    fun `重名备注允许按时间区分`() {
        val fake = access()
        val repository = SnapshotRepository(fake)

        repository.create(folder, "同名", baseTime)
        repository.create(folder, "同名", baseTime.plusSeconds(1))

        val snapshots = repository.list(folder)

        assertEquals(2, snapshots.size)
        assertEquals(2, snapshots.count { it.note == "同名" })
    }

    @Test
    fun `损坏快照被标记`() {
        val fake = access()
        val repository = SnapshotRepository(fake)
        repository.create(folder, "正常", baseTime)

        // 手工构造一个缺 project.json 的快照目录（不同时间戳，避免与正常快照重名）。
        fake.createDirectory("$folder/backups/snapshots/2026-12-12T10-00-01-000")
        fake.writeText("$folder/backups/snapshots/2026-12-12T10-00-01-000/snapshot.json", "{\"note\":\"坏\"}")

        val snapshots = repository.list(folder)

        assertEquals(2, snapshots.size)
        assertTrue(snapshots.any { it.corrupted })
    }

    @Test
    fun `连续创建多个快照不自动清理`() {
        val fake = access()
        val repository = SnapshotRepository(fake)

        repeat(5) { index ->
            repository.create(folder, "快照$index", baseTime.plusSeconds(index.toLong()))
        }

        assertEquals(5, repository.list(folder).size)
    }

    @Test
    fun `创建失败回滚目录`() {
        val fake = access()
        val failing = object : ProjectFileAccess by fake {
            override fun writeText(path: String, content: String): FileAccessResult<Unit> =
                if (path.endsWith("snapshot.json")) {
                    FileAccessResult.Failure(FileAccessError.IoError("空间不足"))
                } else {
                    fake.writeText(path, content)
                }
        }
        val repository = SnapshotRepository(failing)

        val result = repository.create(folder, "失败", baseTime)

        assertTrue(result is SnapshotResult.Failed)
        assertTrue(repository.list(folder).isEmpty())
    }

    @Test
    fun `章节目录列出失败时创建失败并清理半成品`() {
        val fake = access()
        val failing = object : ProjectFileAccess by fake {
            override fun list(path: String): FileAccessResult<List<ProjectFileEntry>> =
                if (path == "$folder/chapters") {
                    FileAccessResult.Failure(FileAccessError.PermissionDenied("无读取权限"))
                } else {
                    fake.list(path)
                }
        }
        val repository = SnapshotRepository(failing)

        val result = repository.create(folder, "不应成功", baseTime)

        assertTrue(result is SnapshotResult.Failed)
        val message = (result as SnapshotResult.Failed).message
        assertTrue(message.contains("无法列出章节目录"))
        // 缺章节的快照不能留下：已写入的 project.json 与快照目录都要清理。
        assertFalse(fake.exists("$folder/backups/snapshots/2026-12-12T10-00-00-000"))
        assertTrue(fake.list("$folder/backups/snapshots").let { listed ->
            listed is FileAccessResult.Success && listed.value.isEmpty()
        })
    }

    @Test
    fun `尚未创建章节目录的新项目也能创建快照`() {
        // 只有 project.json、没有 chapters 目录：新项目尚未创建任何章节。
        val fake = FakeProjectFileAccess(
            initialFiles = mapOf("$folder/project.json" to "{\"format_version\":1}"),
        )
        val repository = SnapshotRepository(fake)

        val result = repository.create(folder, "新书第一份快照", baseTime)

        assertTrue(result is SnapshotResult.Created)
        val info = (result as SnapshotResult.Created).info
        assertTrue(fake.exists("${info.path}/project.json"))
        assertTrue(fake.exists("${info.path}/snapshot.json"))
        assertEquals(1, repository.list(folder).size)
    }

    @Test
    fun `章节目录列出失败且清理失败时说明半成品残留`() {
        val fake = access()
        val failing = object : ProjectFileAccess by fake {
            override fun list(path: String): FileAccessResult<List<ProjectFileEntry>> =
                if (path == "$folder/chapters") {
                    FileAccessResult.Failure(FileAccessError.IoError("读取目录失败"))
                } else {
                    fake.list(path)
                }

            override fun delete(path: String): FileAccessResult<Unit> =
                if (path.startsWith("$folder/backups/snapshots/")) {
                    FileAccessResult.Failure(FileAccessError.PermissionDenied("只读"))
                } else {
                    fake.delete(path)
                }
        }
        val repository = SnapshotRepository(failing)

        val result = repository.create(folder, "不应成功", baseTime)

        assertTrue(result is SnapshotResult.Failed)
        val message = (result as SnapshotResult.Failed).message
        assertTrue(message.contains("无法列出章节目录"))
        assertTrue(message.contains("半成品快照清理失败"))
        assertTrue(message.contains("可能残留"))
        // 半成品确实残留，错误信息已告知位置。
        assertTrue(fake.exists("$folder/backups/snapshots/2026-12-12T10-00-00-000/project.json"))
    }
}
