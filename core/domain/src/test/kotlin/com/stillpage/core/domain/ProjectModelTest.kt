package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class ProjectModelTest {

    private fun chapter(order: Int, volumeId: VolumeId? = null, title: String = "章节$order") =
        Chapter(
            id = ChapterId.generate(),
            title = title,
            volumeId = volumeId,
            order = order,
        )

    @Test
    fun `项目与卷ID生成唯一且可持久化往返`() {
        val projectA = ProjectId.generate()
        val projectB = ProjectId.generate()
        assertNotEquals(projectA, projectB)

        val restored = ProjectId.fromPersisted(projectA.value)
        assertEquals(projectA, restored)

        val volume = VolumeId.generate()
        assertEquals(volume, VolumeId.fromPersisted(volume.value))
    }

    @Test
    fun `标题不能作为项目ID`() {
        assertThrows(IllegalArgumentException::class.java) {
            ProjectId.fromPersisted("星海之下")
        }
    }

    @Test
    fun `章节按卷排序与卷内排序排列`() {
        val volumeA = VolumeId.generate()
        val volumeB = VolumeId.generate()
        val project = Project(
            id = ProjectId.generate(),
            title = "星海之下",
            volumes = listOf(
                Volume(volumeA, "第一卷", order = 0),
                Volume(volumeB, "第二卷", order = 1),
            ),
            chapters = listOf(
                chapter(order = 0, volumeId = volumeB, title = "乙一"),
                chapter(order = 1, volumeId = volumeA, title = "甲二"),
                chapter(order = 0, volumeId = volumeA, title = "甲一"),
                chapter(order = 0, volumeId = null, title = "无卷"),
            ),
        )

        val sorted = project.sortedChapters().map { it.title }
        assertEquals(listOf("无卷", "甲一", "甲二", "乙一"), sorted)
    }

    @Test
    fun `重复卷ID被拒绝`() {
        val id = VolumeId.generate()
        assertThrows(IllegalArgumentException::class.java) {
            Project(
                id = ProjectId.generate(),
                title = "重复卷",
                volumes = listOf(
                    Volume(id, "第一卷", order = 0),
                    Volume(id, "重复", order = 1),
                ),
            )
        }
    }

    @Test
    fun `重复章节ID被拒绝`() {
        val chapterId = ChapterId.generate()
        assertThrows(IllegalArgumentException::class.java) {
            Project(
                id = ProjectId.generate(),
                title = "重复章节",
                chapters = listOf(
                    Chapter(chapterId, "第一章", volumeId = null, order = 0),
                    Chapter(chapterId, "重复", volumeId = null, order = 1),
                ),
            )
        }
    }

    @Test
    fun `章节引用不存在的卷被拒绝`() {
        assertThrows(IllegalArgumentException::class.java) {
            Project(
                id = ProjectId.generate(),
                title = "悬空引用",
                volumes = listOf(Volume(VolumeId.generate(), "第一卷", order = 0)),
                chapters = listOf(chapter(order = 0, volumeId = VolumeId.generate())),
            )
        }
    }

    @Test
    fun `排序值为负被拒绝`() {
        assertThrows(IllegalArgumentException::class.java) {
            Volume(VolumeId.generate(), "负排序", order = -1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            chapter(order = -1)
        }
    }

    @Test
    fun `无卷作品只有章节时排序正常`() {
        val project = Project(
            id = ProjectId.generate(),
            title = "无卷作品",
            chapters = listOf(
                chapter(order = 2, title = "三"),
                chapter(order = 0, title = "一"),
                chapter(order = 1, title = "二"),
            ),
        )

        assertEquals(
            listOf("一", "二", "三"),
            project.sortedChapters().map { it.title },
        )
    }
}
