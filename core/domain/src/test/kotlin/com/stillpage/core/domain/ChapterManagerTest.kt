package com.stillpage.core.domain

import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ChapterManagerTest {

    private val folder = "星海之下"

    private fun projectJson(
        volumes: String = "[]",
        chapters: String = "[]",
    ): String = """
        {
          "format_version": 1,
          "project_id": "123e4567-e89b-12d3-a456-426614174000",
          "title": "星海之下",
          "created_at": "2026-12-12T09:00:00Z",
          "updated_at": "2026-12-12T09:00:00Z",
          "volumes": $volumes,
          "chapters": $chapters
        }
    """.trimIndent()

    private fun chapterJson(id: String, title: String, file: String): String =
        """{"id":"$id","title":"$title","volume_id":null,"order":0,"file":"$file"}"""

    private fun access(chapter: String? = null, volumes: String = "[]"): FakeProjectFileAccess {
        val chapters = if (chapter == null) "[]" else "[$chapter]"
        val fake = FakeProjectFileAccess(
            initialFiles = mapOf("$folder/project.json" to projectJson(volumes, chapters)),
        )
        fake.createDirectory("$folder/chapters")
        return fake
    }

    private fun manager(fake: FakeProjectFileAccess) = ChapterManager(fake)

    @Test
    fun `创建章节生成稳定 ID 与空正文`() {
        val fake = access()
        val result = manager(fake).createChapter(folder, null, "第一章")

        val chapter = (result as Result<ChapterRef>).getOrThrow()
        assertTrue(chapter.id.isNotBlank())
        assertEquals("第一章", chapter.title)
        assertEquals("chapters/${chapter.id}.txt", chapter.file)
        assertTrue(fake.exists("$folder/${chapter.file}"))
    }

    @Test
    fun `重命名章节只改标题`() {
        val id = "aaa"
        val fake = access(chapterJson(id, "旧标题", "chapters/aaa.txt"))
        fake.writeText("$folder/chapters/aaa.txt", "正文")

        manager(fake).renameChapter(folder, id, "新标题").getOrThrow()

        val metadata = manager(fake).readMetadata(folder)!!
        val chapter = metadata.chapters.first { it.id == id }
        assertEquals("新标题", chapter.title)
        assertEquals("正文", (fake.readText("$folder/chapters/aaa.txt") as FileAccessResult.Success).value)
    }

    @Test
    fun `复制章节生成新 ID 与正文副本`() {
        val id = "aaa"
        val fake = access(chapterJson(id, "原章节", "chapters/aaa.txt"))
        fake.writeText("$folder/chapters/aaa.txt", "原正文")

        val copied = manager(fake).copyChapter(folder, id, "副本").getOrThrow()

        assertNotEquals(id, copied.id)
        assertEquals("副本", copied.title)
        assertEquals("原正文", (fake.readText("$folder/${copied.file}") as FileAccessResult.Success).value)
        assertEquals(2, manager(fake).readMetadata(folder)!!.chapters.size)
    }

    @Test
    fun `删除章节移除元数据与正文`() {
        val id = "aaa"
        val fake = access(chapterJson(id, "第一章", "chapters/aaa.txt"))
        fake.writeText("$folder/chapters/aaa.txt", "正文")

        manager(fake).deleteChapter(folder, id).getOrThrow()

        assertTrue(manager(fake).readMetadata(folder)!!.chapters.isEmpty())
        assertTrue(!fake.exists("$folder/chapters/aaa.txt"))
    }

    @Test
    fun `删除章节时文件删除失败返回失败并恢复章节记录`() {
        val id = "aaa"
        val fake = access(chapterJson(id, "第一章", "chapters/aaa.txt"))
        fake.writeText("$folder/chapters/aaa.txt", "正文")
        val failing = object : ProjectFileAccess by fake {
            override fun delete(path: String): FileAccessResult<Unit> =
                if (path.endsWith("aaa.txt")) {
                    FileAccessResult.Failure(FileAccessError.PermissionDenied("只读"))
                } else {
                    fake.delete(path)
                }
        }

        val result = ChapterManager(failing).deleteChapter(folder, id)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("已恢复章节记录") == true)
        // 元数据已恢复章节引用，文件保留：UI 与磁盘保持一致。
        val chapters = manager(fake).readMetadata(folder)!!.chapters
        assertEquals(listOf(id), chapters.map { it.id })
        assertTrue(fake.exists("$folder/chapters/aaa.txt"))
    }

    @Test
    fun `删除章节时文件删除与元数据恢复都失败则说明状态`() {
        val id = "aaa"
        val fake = access(chapterJson(id, "第一章", "chapters/aaa.txt"))
        fake.writeText("$folder/chapters/aaa.txt", "正文")
        var projectWrites = 0
        val failing = object : ProjectFileAccess by fake {
            override fun writeText(path: String, content: String): FileAccessResult<Unit> {
                if (path == "$folder/project.json") {
                    projectWrites += 1
                    if (projectWrites >= 2) {
                        return FileAccessResult.Failure(FileAccessError.IoError("空间不足"))
                    }
                }
                return fake.writeText(path, content)
            }

            override fun delete(path: String): FileAccessResult<Unit> =
                if (path.endsWith("aaa.txt")) {
                    FileAccessResult.Failure(FileAccessError.PermissionDenied("只读"))
                } else {
                    fake.delete(path)
                }
        }

        val result = ChapterManager(failing).deleteChapter(folder, id)

        assertTrue(result.isFailure)
        val message = result.exceptionOrNull()?.message.orEmpty()
        assertTrue(message.contains("元数据已移除"))
        assertTrue(message.contains("文件残留"))
        // 回滚失败：章节记录已被移除、正文文件仍在，错误信息必须说明这一不一致状态。
        assertTrue(manager(fake).readMetadata(folder)!!.chapters.isEmpty())
        assertTrue(fake.exists("$folder/chapters/aaa.txt"))
    }

    @Test
    fun `删除章节时正文文件已不存在按成功处理`() {
        val id = "aaa"
        val fake = access(chapterJson(id, "第一章", "chapters/aaa.txt"))
        // 不创建 aaa.txt：模拟正文文件在外部已被删除。

        manager(fake).deleteChapter(folder, id).getOrThrow()

        assertTrue(manager(fake).readMetadata(folder)!!.chapters.isEmpty())
        assertTrue(!fake.exists("$folder/chapters/aaa.txt"))
    }

    @Test
    fun `创建卷与删除卷将章节移到无卷`() {
        val fake = access()
        val volume = manager(fake).createVolume(folder, "第一卷").getOrThrow()
        val chapter = manager(fake).createChapter(folder, volume.id, "第一章").getOrThrow()
        assertEquals(volume.id, manager(fake).readMetadata(folder)!!.chapters.first().volumeId)

        manager(fake).deleteVolume(folder, volume.id).getOrThrow()

        val metadata = manager(fake).readMetadata(folder)!!
        assertTrue(metadata.volumes.isEmpty())
        assertEquals(null, metadata.chapters.first { it.id == chapter.id }.volumeId)
    }

    @Test
    fun `重名标题允许`() {
        val fake = access()
        val first = manager(fake).createChapter(folder, null, "同名").getOrThrow()
        val second = manager(fake).createChapter(folder, null, "同名").getOrThrow()

        assertNotEquals(first.id, second.id)
        assertEquals(2, manager(fake).readMetadata(folder)!!.chapters.size)
    }

    @Test
    fun `卷内上移交换顺序`() {
        val fake = FakeProjectFileAccess(
            initialFiles = mapOf("$folder/project.json" to projectJson()),
        )
        fake.createDirectory("$folder/chapters")
        val manager = ChapterManager(fake)
        val first = manager.createChapter(folder, null, "第一章").getOrThrow()
        val second = manager.createChapter(folder, null, "第二章").getOrThrow()

        manager.moveChapterUp(folder, second.id).getOrThrow()

        val chapters = manager.readMetadata(folder)!!.chapters.sortedBy { it.order }
        assertEquals(second.id, chapters[0].id)
        assertEquals(first.id, chapters[1].id)
    }

    @Test
    fun `首位上移无变化`() {
        val fake = access()
        val manager = ChapterManager(fake)
        val first = manager.createChapter(folder, null, "第一章").getOrThrow()
        manager.createChapter(folder, null, "第二章").getOrThrow()

        manager.moveChapterUp(folder, first.id).getOrThrow()

        val chapters = manager.readMetadata(folder)!!.chapters.sortedBy { it.order }
        assertEquals(first.id, chapters[0].id)
        assertEquals(listOf(0, 1), chapters.map { it.order })
    }

    @Test
    fun `跨卷移动变更卷引用并重排`() {
        val fake = access()
        val manager = ChapterManager(fake)
        val volume = manager.createVolume(folder, "第一卷").getOrThrow()
        val chapter = manager.createChapter(folder, null, "无卷章节").getOrThrow()

        manager.moveChapter(folder, chapter.id, volume.id, 0).getOrThrow()

        val metadata = manager.readMetadata(folder)!!
        val moved = metadata.chapters.first { it.id == chapter.id }
        assertEquals(volume.id, moved.volumeId)
        assertEquals(0, moved.order)
    }

    @Test
    fun `目标位置越界时放到末尾`() {
        val fake = access()
        val manager = ChapterManager(fake)
        val first = manager.createChapter(folder, null, "第一章").getOrThrow()
        manager.createChapter(folder, null, "第二章").getOrThrow()

        manager.moveChapter(folder, first.id, null, 99).getOrThrow()

        val chapters = manager.readMetadata(folder)!!.chapters.sortedBy { it.order }
        assertEquals(first.id, chapters.last().id)
        assertEquals(listOf(0, 1), chapters.map { it.order })
    }

    @Test
    fun `排序持久化后顺序一致`() {
        val fake = access()
        val manager = ChapterManager(fake)
        val a = manager.createChapter(folder, null, "A").getOrThrow()
        val b = manager.createChapter(folder, null, "B").getOrThrow()
        val c = manager.createChapter(folder, null, "C").getOrThrow()

        manager.moveChapter(folder, c.id, null, 0).getOrThrow()

        val chapters = manager.readMetadata(folder)!!.chapters.sortedBy { it.order }
        assertEquals(listOf(c.id, a.id, b.id), chapters.map { it.id })
    }

    @Test
    fun `排序写入失败时顺序不变`() {
        val fake = access()
        val manager = ChapterManager(fake)
        val a = manager.createChapter(folder, null, "A").getOrThrow()
        manager.createChapter(folder, null, "B").getOrThrow()
        val failing = object : ProjectFileAccess by fake {
            override fun writeText(path: String, content: String): FileAccessResult<Unit> =
                if (path.endsWith("project.json")) {
                    FileAccessResult.Failure(FileAccessError.IoError("空间不足"))
                } else {
                    fake.writeText(path, content)
                }
        }

        val result = ChapterManager(failing).moveChapter(folder, a.id, null, 1)

        assertTrue(result.isFailure)
        val chapters = manager.readMetadata(folder)!!.chapters.sortedBy { it.order }
        assertEquals(a.id, chapters[0].id)
    }

    @Test
    fun `元数据写入失败返回失败且原数据不变`() {
        val fake = access()
        val failing = object : ProjectFileAccess by fake {
            override fun writeText(path: String, content: String): FileAccessResult<Unit> =
                if (path.endsWith("project.json")) {
                    FileAccessResult.Failure(FileAccessError.IoError("空间不足"))
                } else {
                    fake.writeText(path, content)
                }
        }

        val result = ChapterManager(failing).createChapter(folder, null, "新章节")

        assertTrue(result.isFailure)
        assertTrue(manager(fake).readMetadata(folder)!!.chapters.isEmpty())
    }

    @Test
    fun `创建章节时正文写入失败回滚元数据`() {
        val fake = access()
        val failing = object : ProjectFileAccess by fake {
            override fun writeText(path: String, content: String): FileAccessResult<Unit> =
                if (path.contains("/chapters/")) {
                    FileAccessResult.Failure(FileAccessError.IoError("空间不足"))
                } else {
                    fake.writeText(path, content)
                }
        }

        val result = ChapterManager(failing).createChapter(folder, null, "新章节")

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("已回滚章节记录") == true)
        assertTrue(manager(fake).readMetadata(folder)!!.chapters.isEmpty())
        // 回滚后 chapters 目录下不残留正文或临时文件。
        val leftovers = (fake.list("$folder/chapters") as FileAccessResult.Success).value
        assertTrue(leftovers.isEmpty(), "残留文件：$leftovers")
    }

    @Test
    fun `创建章节时正文写入与元数据回滚都失败则说明状态`() {
        val fake = access()
        var projectWrites = 0
        val failing = object : ProjectFileAccess by fake {
            override fun writeText(path: String, content: String): FileAccessResult<Unit> {
                if (path.contains("/chapters/")) {
                    return FileAccessResult.Failure(FileAccessError.IoError("空间不足"))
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

        val result = ChapterManager(failing).createChapter(folder, null, "新章节")

        assertTrue(result.isFailure)
        val message = result.exceptionOrNull()?.message.orEmpty()
        assertTrue(message.contains("回滚章节记录失败"))
        assertTrue(message.contains("元数据中仍保留章节"))
        // 回滚失败：章节记录仍在，正文文件缺失，错误信息已说明。
        val chapters = manager(fake).readMetadata(folder)!!.chapters
        assertEquals(1, chapters.size)
        assertTrue(!fake.exists("$folder/${chapters[0].file}"))
    }

    @Test
    fun `创建章节时章节目录无法创建则元数据不变`() {
        val fake = FakeProjectFileAccess(
            initialFiles = mapOf("$folder/project.json" to projectJson()),
        )
        val failing = object : ProjectFileAccess by fake {
            override fun createDirectory(path: String): FileAccessResult<Unit> =
                FileAccessResult.Failure(FileAccessError.PermissionDenied("只读"))
        }

        val result = ChapterManager(failing).createChapter(folder, null, "新章节")

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("创建章节目录失败") == true)
        assertTrue(manager(fake).readMetadata(folder)!!.chapters.isEmpty())
    }

    @Test
    fun `创建章节时正文写入失败且清理残留失败则说明残留`() {
        val fake = access()
        val failing = object : ProjectFileAccess by fake {
            override fun writeText(path: String, content: String): FileAccessResult<Unit> =
                if (path.contains("/chapters/")) {
                    FileAccessResult.Failure(FileAccessError.IoError("空间不足"))
                } else {
                    fake.writeText(path, content)
                }

            override fun delete(path: String): FileAccessResult<Unit> =
                if (path.startsWith("$folder/chapters/")) {
                    FileAccessResult.Failure(FileAccessError.PermissionDenied("只读"))
                } else {
                    fake.delete(path)
                }
        }

        val result = ChapterManager(failing).createChapter(folder, null, "新章节")

        assertTrue(result.isFailure)
        val message = result.exceptionOrNull()?.message.orEmpty()
        assertTrue(message.contains("已回滚章节记录"))
        assertTrue(message.contains("残留不完整正文文件"))
        // 元数据已回滚，不引用任何章节；残留文件由错误信息说明。
        assertTrue(manager(fake).readMetadata(folder)!!.chapters.isEmpty())
    }

    @Test
    fun `复制章节时正文写入失败不改元数据`() {
        val id = "aaa"
        val fake = access(chapterJson(id, "原章节", "chapters/aaa.txt"))
        fake.writeText("$folder/chapters/aaa.txt", "原正文")
        val failing = object : ProjectFileAccess by fake {
            override fun writeText(path: String, content: String): FileAccessResult<Unit> =
                if (path.startsWith("$folder/chapters/") && !path.endsWith("aaa.txt")) {
                    FileAccessResult.Failure(FileAccessError.IoError("空间不足"))
                } else {
                    fake.writeText(path, content)
                }
        }

        val result = ChapterManager(failing).copyChapter(folder, id, "副本")

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("复制正文失败") == true)
        assertEquals(listOf(id), manager(fake).readMetadata(folder)!!.chapters.map { it.id })
        val files = (fake.list("$folder/chapters") as FileAccessResult.Success).value.map { it.path }
        assertEquals(listOf("$folder/chapters/aaa.txt"), files)
    }

    @Test
    fun `复制章节时元数据写入失败清理副本文件`() {
        val id = "aaa"
        val fake = access(chapterJson(id, "原章节", "chapters/aaa.txt"))
        fake.writeText("$folder/chapters/aaa.txt", "原正文")
        val failing = object : ProjectFileAccess by fake {
            override fun writeText(path: String, content: String): FileAccessResult<Unit> =
                if (path == "$folder/project.json") {
                    FileAccessResult.Failure(FileAccessError.IoError("空间不足"))
                } else {
                    fake.writeText(path, content)
                }
        }

        val result = ChapterManager(failing).copyChapter(folder, id, "副本")

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("已清理副本文件") == true)
        assertEquals(1, manager(fake).readMetadata(folder)!!.chapters.size)
        val files = (fake.list("$folder/chapters") as FileAccessResult.Success).value.map { it.path }
        assertEquals(listOf("$folder/chapters/aaa.txt"), files)
    }

    @Test
    fun `复制章节时元数据写入失败且清理副本失败则说明残留`() {
        val id = "aaa"
        val fake = access(chapterJson(id, "原章节", "chapters/aaa.txt"))
        fake.writeText("$folder/chapters/aaa.txt", "原正文")
        val failing = object : ProjectFileAccess by fake {
            override fun writeText(path: String, content: String): FileAccessResult<Unit> =
                if (path == "$folder/project.json") {
                    FileAccessResult.Failure(FileAccessError.IoError("空间不足"))
                } else {
                    fake.writeText(path, content)
                }

            override fun delete(path: String): FileAccessResult<Unit> =
                if (path.startsWith("$folder/chapters/") && !path.endsWith("aaa.txt")) {
                    FileAccessResult.Failure(FileAccessError.PermissionDenied("只读"))
                } else {
                    fake.delete(path)
                }
        }

        val result = ChapterManager(failing).copyChapter(folder, id, "副本")

        assertTrue(result.isFailure)
        val message = result.exceptionOrNull()?.message.orEmpty()
        assertTrue(message.contains("清理副本文件失败"))
        assertTrue(message.contains("可能残留孤立文件"))
        assertEquals(1, manager(fake).readMetadata(folder)!!.chapters.size)
    }

    @Test
    fun `并发创建章节不丢失更新`() {
        val fake = access()
        val threads = 16
        val start = CountDownLatch(1)
        val done = CountDownLatch(threads)
        val failures = ConcurrentLinkedQueue<Throwable>()
        val workers = (0 until threads).map { index ->
            Thread {
                try {
                    start.await()
                    // 每个线程使用独立 ChapterManager 实例，验证锁是进程级的。
                    ChapterManager(fake).createChapter(folder, null, "并发章节$index").getOrThrow()
                } catch (error: Throwable) {
                    failures += error
                } finally {
                    done.countDown()
                }
            }.also { it.start() }
        }

        start.countDown()
        assertTrue(done.await(30, TimeUnit.SECONDS), "并发创建超时")
        workers.forEach { it.join() }

        assertTrue(failures.isEmpty(), "并发创建失败：${failures.joinToString { it.message ?: it.toString() }}")
        val chapters = ChapterManager(fake).readMetadata(folder)!!.chapters
        assertEquals(threads, chapters.size)
        assertEquals(threads, chapters.map { it.id }.toSet().size)
        assertEquals((0 until threads).toList(), chapters.map { it.order }.sorted())
    }

    @Test
    fun `并发重排与重命名不丢失章节且顺序连续`() {
        val fake = access()
        val manager = ChapterManager(fake)
        val created = (0 until 6).map { manager.createChapter(folder, null, "章节$it").getOrThrow() }
        val ids = created.map { it.id }.toSet()
        val threads = 12
        val start = CountDownLatch(1)
        val done = CountDownLatch(threads)
        val failures = ConcurrentLinkedQueue<Throwable>()
        val workers = (0 until threads).map { index ->
            Thread {
                try {
                    start.await()
                    val target = created[index % created.size]
                    val worker = ChapterManager(fake)
                    if (index % 2 == 0) {
                        worker.moveChapterUp(folder, target.id).getOrThrow()
                    } else {
                        worker.moveChapterDown(folder, target.id).getOrThrow()
                    }
                    worker.renameChapter(folder, target.id, "改名$index").getOrThrow()
                } catch (error: Throwable) {
                    failures += error
                } finally {
                    done.countDown()
                }
            }.also { it.start() }
        }

        start.countDown()
        assertTrue(done.await(30, TimeUnit.SECONDS), "并发重排超时")
        workers.forEach { it.join() }

        assertTrue(failures.isEmpty(), "并发重排失败：${failures.joinToString { it.message ?: it.toString() }}")
        val chapters = manager.readMetadata(folder)!!.chapters
        assertEquals(ids, chapters.map { it.id }.toSet())
        assertEquals((0 until created.size).toList(), chapters.map { it.order }.sorted())
    }
}
