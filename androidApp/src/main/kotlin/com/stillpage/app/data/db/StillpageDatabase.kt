package com.stillpage.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * SP-0106 验证用的最小 Room 数据库。
 *
 * 只包含章节索引，用来验证 KSP + Room 的编译与基本读写链路。
 */
@Database(entities = [ChapterIndexEntity::class], version = 1, exportSchema = false)
abstract class StillpageDatabase : RoomDatabase() {

    abstract fun chapterIndexDao(): ChapterIndexDao

    companion object {
        @Volatile
        private var instance: StillpageDatabase? = null

        fun get(context: Context): StillpageDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    StillpageDatabase::class.java,
                    "stillpage-index.db",
                ).build().also { instance = it }
            }
    }
}
