package com.stillpage.core.domain

import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class LibraryTest {

    private fun entry(folder: String = "星海之下", openedAt: Instant? = null) =
        LibraryEntry(
            projectId = ProjectId.generate(),
            folder = folder,
            lastOpenedAt = openedAt,
        )

    @Test
    fun `重复项目ID被拒绝`() {
        val id = ProjectId.generate()
        assertThrows(IllegalArgumentException::class.java) {
            Library(
                listOf(
                    LibraryEntry(id, "目录一"),
                    LibraryEntry(id, "目录二"),
                ),
            )
        }
    }

    @Test
    fun `重复目录名被拒绝`() {
        assertThrows(IllegalArgumentException::class.java) {
            Library(
                listOf(
                    LibraryEntry(ProjectId.generate(), "同名目录"),
                    LibraryEntry(ProjectId.generate(), "同名目录"),
                ),
            )
        }
    }

    @Test
    fun `按项目ID与目录名查找`() {
        val a = entry("甲目录")
        val b = entry("乙目录")
        val library = Library(listOf(a, b))

        assertEquals(a, library.findByProjectId(a.projectId))
        assertEquals(b, library.findByFolder("乙目录"))
        assertNull(library.findByFolder("不存在"))
    }

    @Test
    fun `重建索引时按项目ID去重并保留最近打开时间`() {
        val keptId = ProjectId.generate()
        val openedAt = Instant.parse("2026-12-11T16:45:12Z")
        val previous = Library(listOf(LibraryEntry(keptId, "旧目录", openedAt)))

        val rebuilt = LibraryRebuilder.rebuild(
            scanned = listOf(
                ScannedProject("旧目录", keptId),
                ScannedProject("重复目录", keptId),
            ),
            previous = previous,
        )

        assertEquals(1, rebuilt.entries.size)
        assertEquals(keptId, rebuilt.entries[0].projectId)
        assertEquals(openedAt, rebuilt.entries[0].lastOpenedAt)
    }

    @Test
    fun `目录改名后仍可通过项目ID识别`() {
        val projectId = ProjectId.generate()
        val before = LibraryRebuilder.rebuild(listOf(ScannedProject("旧目录", projectId)))
        val after = LibraryRebuilder.rebuild(listOf(ScannedProject("新目录", projectId)), previous = before)

        assertEquals("旧目录", before.findByProjectId(projectId)?.folder)
        assertEquals("新目录", after.findByProjectId(projectId)?.folder)
        assertEquals(projectId, after.findByProjectId(projectId)?.projectId)
    }

    @Test
    fun `索引与library_json往返`() {
        val library = Library(
            listOf(
                LibraryEntry(
                    ProjectId.generate(),
                    "星海之下",
                    Instant.parse("2026-12-11T16:45:12Z"),
                ),
            ),
        )

        val dto = LibraryMapper.toDto(library)
        val restored = LibraryMapper.fromDto(dto)

        assertEquals(1, dto.formatVersion)
        assertEquals(library, restored)
    }

    @Test
    fun `非法时间字符串不会导致索引不可用`() {
        val index = LibraryIndex(
            formatVersion = 1,
            projects = listOf(
                ProjectEntry(
                    projectId = ProjectId.generate().value,
                    folder = "损坏时间",
                    lastOpenedAt = "not-a-time",
                ),
            ),
        )

        val library = LibraryMapper.fromDto(index)

        assertEquals(1, library.entries.size)
        assertNull(library.entries[0].lastOpenedAt)
    }
}
