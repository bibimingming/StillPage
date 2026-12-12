package com.stillpage.core.domain

import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class LibraryProjectLookupTest {

    private fun project(folder: String, id: ProjectId) =
        LibraryProject(
            folder = folder,
            projectId = id,
            title = "星海之下",
            updatedAt = Instant.parse("2026-12-11T16:45:12Z"),
        )

    @Test
    fun `按项目ID查找不依赖目录名`() {
        val targetId = ProjectId.generate()
        val projects = listOf(
            project("甲目录", ProjectId.generate()),
            project("乙目录", targetId),
        )

        val found = LibraryProjectLookup.find(projects, targetId)

        assertEquals("乙目录", found?.folder)
        assertEquals(targetId, found?.projectId)
    }

    @Test
    fun `项目移动到新目录后仍能找到`() {
        val id = ProjectId.generate()
        val before = listOf(project("旧目录", id))
        val after = listOf(project("新目录", id))

        assertEquals("旧目录", LibraryProjectLookup.find(before, id)?.folder)
        assertEquals("新目录", LibraryProjectLookup.find(after, id)?.folder)
    }

    @Test
    fun `项目不存在时返回null`() {
        val projects = listOf(project("星海之下", ProjectId.generate()))

        assertNull(LibraryProjectLookup.find(projects, ProjectId.generate()))
    }
}
