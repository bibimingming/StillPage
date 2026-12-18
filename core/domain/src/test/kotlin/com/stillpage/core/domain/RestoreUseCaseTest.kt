package com.stillpage.core.domain

import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RestoreUseCaseTest {

    private val folder = "星海之下"
    private val snapshotPath = "$folder/backups/snapshots/2026-12-12T10-00-00-000"
    private val baseTime = Instant.parse("2026-12-12T10:00:00Z")
    private val chapterId = "323e4567-e89b-12d3-a456-426614174222"

    private fun projectJson(title: String): String = """
        {
          "format_version": 1,
          "project_id": "123e4567-e89b-12d3-a456-426614174000",
          "title": "$title",
          "created_at": "2026-12-12T09:00:00Z",
          "updated_at": "2026-12-12T09:00:00Z",
          "volumes": [],
          "chapters": [
            {
              "id": "$chapterId",
              "title": "第一章",
              "volume_id": null,
              "order": 0,
              "file": "chapters/$chapterId.txt"
            }
          ]
        }
    """.trimIndent()

    private fun snapshotFiles(): Map<String, String> = mapOf(
        "$snapshotPath/snapshot.json" to """{"format_version":1,"created_at":"2026-12-12T10:00:00Z","note":"旧版本"}""",
        "$snapshotPath/project.json" to projectJson("旧标题"),
        "$snapshotPath/chapters/$chapterId.txt" to "旧正文",
    )

    private fun currentFiles(): Map<String, String> = mapOf(
        "$folder/project.json" to projectJson("当前标题"),
        "$folder/chapters/$chapterId.txt" to "当前正文",
    )

    private fun access() = FakeProjectFileAccess(initialFiles = snapshotFiles() + currentFiles())

    private fun repository(fake: FakeProjectFileAccess) = SnapshotRepository(fake)

    @Test
    fun `正常恢复替换当前内容并生成保护副本`() {
        val fake = access()
        val useCase = RestoreUseCase(fake, repository(fake))

        val result = useCase.restore(folder, snapshotPath, baseTime.plusSeconds(60))

        assertTrue(result is RestoreResult.Restored)
        assertEquals("旧标题", snapshotTitleOf(fake, folder))
        assertEquals(
            "旧正文",
            (fake.readText("$folder/chapters/$chapterId.txt") as FileAccessResult.Success).value,
        )
        val protection = (result as RestoreResult.Restored).protectionPath
        assertTrue(fake.exists("$protection/project.json"))
    }

    @Test
    fun `快照缺少 project_json 时拒绝恢复`() {
        val files = (snapshotFiles() - "$snapshotPath/project.json") + currentFiles()
        val fake = FakeProjectFileAccess(initialFiles = files)
        val useCase = RestoreUseCase(fake, repository(fake))

        val result = useCase.restore(folder, snapshotPath, baseTime.plusSeconds(60))

        assertTrue(result is RestoreResult.Failed)
        assertEquals(
            "当前正文",
            (fake.readText("$folder/chapters/$chapterId.txt") as FileAccessResult.Success).value,
        )
    }

    @Test
    fun `保护副本创建失败时中止恢复`() {
        val fake = access()
        val failing = object : ProjectFileAccess by fake {
            override fun writeText(path: String, content: String): FileAccessResult<Unit> =
                if (path.contains("snapshot.json")) {
                    FileAccessResult.Failure(FileAccessError.IoError("空间不足"))
                } else {
                    fake.writeText(path, content)
                }
        }
        val useCase = RestoreUseCase(failing, SnapshotRepository(failing))

        val result = useCase.restore(folder, snapshotPath, baseTime.plusSeconds(60))

        assertTrue(result is RestoreResult.Failed)
        assertEquals(
            "当前正文",
            (fake.readText("$folder/chapters/$chapterId.txt") as FileAccessResult.Success).value,
        )
    }

    @Test
    fun `恢复中断时回滚保护副本`() {
        val fake = access()
        var chapterWrites = 0
        val failing = object : ProjectFileAccess by fake {
            override fun writeText(path: String, content: String): FileAccessResult<Unit> {
                if (path == "$folder/chapters/$chapterId.txt") {
                    chapterWrites += 1
                    if (chapterWrites == 1) {
                        return FileAccessResult.Failure(FileAccessError.IoError("写入中断"))
                    }
                }
                return fake.writeText(path, content)
            }
        }
        val useCase = RestoreUseCase(failing, SnapshotRepository(failing))

        val result = useCase.restore(folder, snapshotPath, baseTime.plusSeconds(60))

        assertTrue(result is RestoreResult.Failed)
        assertTrue((result as RestoreResult.Failed).message.contains("已回滚到保护副本"))
        // 回滚后章节恢复为当前版本内容。
        assertEquals(
            "当前正文",
            (fake.readText("$folder/chapters/$chapterId.txt") as FileAccessResult.Success).value,
        )
    }

    @Test
    fun `删除多余章节失败时回滚保护副本并报告已回滚`() {
        val fake = access()
        fake.writeText("$folder/chapters/extra.txt", "多余章节")
        val failing = object : ProjectFileAccess by fake {
            override fun delete(path: String): FileAccessResult<Unit> =
                if (path == "$folder/chapters/extra.txt") {
                    FileAccessResult.Failure(FileAccessError.PermissionDenied("只读"))
                } else {
                    fake.delete(path)
                }
        }
        val useCase = RestoreUseCase(failing, repository(fake))

        val result = useCase.restore(folder, snapshotPath, baseTime.plusSeconds(60))

        assertTrue(result is RestoreResult.Failed)
        val message = (result as RestoreResult.Failed).message
        assertTrue(message.contains("已回滚"))
        assertTrue(message.contains("删除多余章节 extra.txt 失败"))
        // 回滚后当前标题与正文恢复为保护副本内容，多余章节仍在。
        assertEquals("当前标题", snapshotTitleOf(fake, folder))
        assertEquals(
            "当前正文",
            (fake.readText("$folder/chapters/$chapterId.txt") as FileAccessResult.Success).value,
        )
        assertTrue(fake.exists("$folder/chapters/extra.txt"))
    }

    @Test
    fun `回滚失败时失败信息说明保护副本位置`() {
        val fake = access()
        var projectWrites = 0
        var chapterWrites = 0
        val failing = object : ProjectFileAccess by fake {
            override fun writeText(path: String, content: String): FileAccessResult<Unit> {
                if (path == "$folder/chapters/$chapterId.txt") {
                    chapterWrites += 1
                    if (chapterWrites == 1) {
                        return FileAccessResult.Failure(FileAccessError.IoError("写入中断"))
                    }
                }
                if (path == "$folder/project.json") {
                    projectWrites += 1
                    if (projectWrites >= 2) {
                        return FileAccessResult.Failure(FileAccessError.IoError("空间不足"))
                    }
                }
                return fake.writeText(path, content)
            }
        }
        val useCase = RestoreUseCase(failing, repository(fake))

        val result = useCase.restore(folder, snapshotPath, baseTime.plusSeconds(60))

        assertTrue(result is RestoreResult.Failed)
        val message = (result as RestoreResult.Failed).message
        assertTrue(message.contains("回滚保护副本失败"))
        val protectionPath = "$folder/backups/snapshots/2026-12-12T10-01-00-000"
        assertTrue(message.contains(protectionPath))
        // 保护副本仍然完整存在，可作为人工恢复依据。
        assertTrue(fake.exists("$protectionPath/project.json"))
    }

    @Test
    fun `快照章节目录无法列出时恢复失败并回滚`() {
        val fake = access()
        val failing = object : ProjectFileAccess by fake {
            override fun list(path: String): FileAccessResult<List<ProjectFileEntry>> =
                if (path == "$snapshotPath/chapters") {
                    FileAccessResult.Failure(FileAccessError.IoError("读取目录失败"))
                } else {
                    fake.list(path)
                }
        }
        val useCase = RestoreUseCase(failing, repository(fake))

        val result = useCase.restore(folder, snapshotPath, baseTime.plusSeconds(60))

        assertTrue(result is RestoreResult.Failed)
        val message = (result as RestoreResult.Failed).message
        assertTrue(message.contains("已回滚"))
        assertTrue(message.contains("列出章节目录失败"))
        // 当前项目没有被误删或覆盖，仍保持当前版本。
        assertEquals("当前标题", snapshotTitleOf(fake, folder))
        assertEquals(
            "当前正文",
            (fake.readText("$folder/chapters/$chapterId.txt") as FileAccessResult.Success).value,
        )
        assertTrue(fake.exists("$folder/chapters/$chapterId.txt"))
    }

    @Test
    fun `目标章节目录无法列出时恢复失败并说明回滚失败`() {
        val fake = access()
        val failing = object : ProjectFileAccess by fake {
            override fun list(path: String): FileAccessResult<List<ProjectFileEntry>> =
                if (path == "$folder/chapters") {
                    FileAccessResult.Failure(FileAccessError.IoError("读取目录失败"))
                } else {
                    fake.list(path)
                }
        }
        val useCase = RestoreUseCase(failing, repository(fake))

        val result = useCase.restore(folder, snapshotPath, baseTime.plusSeconds(60))

        assertTrue(result is RestoreResult.Failed)
        val message = (result as RestoreResult.Failed).message
        assertTrue(message.contains("回滚保护副本失败"))
        assertTrue(message.contains("列出章节目录失败"))
    }

    @Test
    fun `当前多余章节在恢复后被删除`() {
        val fake = access()
        fake.writeText("$folder/chapters/extra.txt", "多余章节")
        val useCase = RestoreUseCase(fake, repository(fake))

        useCase.restore(folder, snapshotPath, baseTime.plusSeconds(60))

        assertFalse(fake.exists("$folder/chapters/extra.txt"))
    }

    @Test
    fun `快照中当前没有的章节会被创建`() {
        val fake = access()
        fake.writeText("$snapshotPath/chapters/second.txt", "第二章")
        val useCase = RestoreUseCase(fake, repository(fake))

        useCase.restore(folder, snapshotPath, baseTime.plusSeconds(60))

        assertTrue(fake.exists("$folder/chapters/second.txt"))
    }

    private fun snapshotTitleOf(fake: FakeProjectFileAccess, folder: String): String {
        val json = (fake.readText("$folder/project.json") as FileAccessResult.Success).value
        return (ProjectMetadataParser.parse(json) as ProjectMetadataResult.Success).metadata.title
    }
}
