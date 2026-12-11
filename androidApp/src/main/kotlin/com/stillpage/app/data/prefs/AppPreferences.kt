package com.stillpage.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.stillpagePrefs by preferencesDataStore(name = "stillpage_prefs")

/**
 * 应用偏好（SP-0106 验证用）。
 *
 * 只保存界面与编辑位置相关的轻量状态，不保存正文。
 */
object AppPreferences {

    private val LAST_CHAPTER_ID = stringPreferencesKey("last_chapter_id")

    suspend fun setLastChapterId(context: Context, chapterId: String) {
        context.stillpagePrefs.edit { preferences ->
            preferences[LAST_CHAPTER_ID] = chapterId
        }
    }

    suspend fun getLastChapterId(context: Context): String? =
        context.stillpagePrefs.data.first()[LAST_CHAPTER_ID]
}
