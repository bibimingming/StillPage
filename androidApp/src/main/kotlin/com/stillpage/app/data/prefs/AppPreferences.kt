package com.stillpage.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.stillpagePrefs by preferencesDataStore(name = "stillpage_prefs")

/**
 * 应用偏好（SP-0106 / SP-0302）。
 *
 * 只保存界面与编辑位置相关的轻量状态，不保存正文。
 */
object AppPreferences {

    private val LAST_CHAPTER_ID = stringPreferencesKey("last_chapter_id")
    private val LIBRARY_ROOT_URI = stringPreferencesKey("library_root_uri")
    private val RECENT_PROJECT_ID = stringPreferencesKey("recent_project_id")
    private val RECENT_OPENED_AT = stringPreferencesKey("recent_opened_at")

    suspend fun setLastChapterId(context: Context, chapterId: String) {
        context.stillpagePrefs.edit { preferences ->
            preferences[LAST_CHAPTER_ID] = chapterId
        }
    }

    suspend fun getLastChapterId(context: Context): String? =
        context.stillpagePrefs.data.first()[LAST_CHAPTER_ID]

    suspend fun setLibraryRootUri(context: Context, uri: String) {
        context.stillpagePrefs.edit { preferences ->
            preferences[LIBRARY_ROOT_URI] = uri
        }
    }

    suspend fun getLibraryRootUri(context: Context): String? =
        context.stillpagePrefs.data.first()[LIBRARY_ROOT_URI]

    suspend fun clearLibraryRootUri(context: Context) {
        context.stillpagePrefs.edit { preferences ->
            preferences.remove(LIBRARY_ROOT_URI)
        }
    }

    suspend fun setRecentProject(context: Context, projectId: String, openedAt: String) {
        context.stillpagePrefs.edit { preferences ->
            preferences[RECENT_PROJECT_ID] = projectId
            preferences[RECENT_OPENED_AT] = openedAt
        }
    }

    suspend fun getRecentProjectId(context: Context): String? =
        context.stillpagePrefs.data.first()[RECENT_PROJECT_ID]

    suspend fun getRecentOpenedAt(context: Context): String? =
        context.stillpagePrefs.data.first()[RECENT_OPENED_AT]
}
