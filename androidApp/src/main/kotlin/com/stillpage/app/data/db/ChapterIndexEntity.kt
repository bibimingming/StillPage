package com.stillpage.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 章节索引（SP-0106 验证用）。
 *
 * 数据库只保存索引与统计所需数据，正文仍以 TXT/Markdown 文件为准。
 */
@Entity(tableName = "chapter_index")
data class ChapterIndexEntity(
    @PrimaryKey val chapterId: String,
    val title: String,
    val file: String,
    val sortOrder: Int,
)
