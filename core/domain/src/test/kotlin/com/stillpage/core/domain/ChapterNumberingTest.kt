package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ChapterNumberingTest {

    private fun metadata(
        chapters: List<ChapterRef>,
        volumes: List<VolumeRef> = emptyList(),
    ) = ProjectMetadata(
        formatVersion = 1,
        projectId = "123e4567-e89b-12d3-a456-426614174000",
        title = "星海之下",
        createdAt = "2026-12-12T09:00:00Z",
        updatedAt = "2026-12-12T09:00:00Z",
        volumes = volumes,
        chapters = chapters,
    )

    private fun chapter(id: String, order: Int, volumeId: String? = null) = ChapterRef(
        id = id,
        title = "章节$id",
        volumeId = volumeId,
        order = order,
        file = "chapters/$id.txt",
    )

    @Test
    fun `全书连续编号按阅读顺序`() {
        val policy = ChapterNumberingPolicy(mode = NumberingMode.WholeBook)
        val data = metadata(
            volumes = listOf(VolumeRef("v1", "第一卷", 0)),
            chapters = listOf(
                chapter("no1", 0),
                chapter("a", 0, "v1"),
                chapter("b", 1, "v1"),
            ),
        )

        val numbers = ChapterNumbering.numbers(data, policy)

        // 按卷顺序在前面，无卷章节最后。
        assertEquals(1, numbers["a"])
        assertEquals(2, numbers["b"])
        assertEquals(3, numbers["no1"])
    }

    @Test
    fun `卷内连续编号每卷重新计数`() {
        val policy = ChapterNumberingPolicy(mode = NumberingMode.VolumeLocal)
        val data = metadata(
            volumes = listOf(
                VolumeRef("v1", "第一卷", 0),
                VolumeRef("v2", "第二卷", 1),
            ),
            chapters = listOf(
                chapter("no1", 0),
                chapter("a", 0, "v1"),
                chapter("b", 1, "v1"),
                chapter("c", 0, "v2"),
            ),
        )

        val numbers = ChapterNumbering.numbers(data, policy)

        // 每卷重新计数；无卷章节最后。
        assertEquals(1, numbers["a"])
        assertEquals(2, numbers["b"])
        assertEquals(1, numbers["c"])
        assertEquals(1, numbers["no1"])
    }

    @Test
    fun `起始编号生效`() {
        val policy = ChapterNumberingPolicy(mode = NumberingMode.WholeBook, start = 5)
        val data = metadata(chapters = listOf(chapter("a", 0), chapter("b", 1)))

        val numbers = ChapterNumbering.numbers(data, policy)

        assertEquals(5, numbers["a"])
        assertEquals(6, numbers["b"])
    }

    @Test
    fun `移动章节后编号跟随顺序重算`() {
        val policy = ChapterNumberingPolicy(mode = NumberingMode.WholeBook)
        val before = metadata(chapters = listOf(chapter("a", 0), chapter("b", 1)))
        val after = metadata(chapters = listOf(chapter("a", 1), chapter("b", 0)))

        assertEquals(1, ChapterNumbering.numbers(before, policy)["a"])
        assertEquals(1, ChapterNumbering.numbers(after, policy)["b"])
    }

    @Test
    fun `编号计算不修改元数据`() {
        val data = metadata(chapters = listOf(chapter("a", 0)))
        val snapshot = data.toString()

        ChapterNumbering.numbers(data)

        assertEquals(snapshot, data.toString())
    }

    @Test
    fun `展示文本格式`() {
        assertEquals("第 3 章", ChapterNumbering.label(3))
    }
}
