package com.stillpage.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface ChapterIndexDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(chapter: ChapterIndexEntity)

    @Query("SELECT * FROM chapter_index ORDER BY sortOrder ASC")
    suspend fun getAll(): List<ChapterIndexEntity>

    @Query("SELECT COUNT(*) FROM chapter_index")
    suspend fun count(): Int
}
