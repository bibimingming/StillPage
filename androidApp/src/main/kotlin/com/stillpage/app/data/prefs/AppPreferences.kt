package com.stillpage.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.stillpage.core.domain.EditorFontFamily
import com.stillpage.core.domain.ChapterNumberingPolicy
import com.stillpage.core.domain.EditorExperience
import com.stillpage.core.domain.NumberingMode
import com.stillpage.core.domain.EditorPosition
import com.stillpage.core.domain.EditorPreferences
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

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
    private val RECENT_PROJECT_FOLDER = stringPreferencesKey("recent_project_folder")
    private val EDITOR_FONT_SIZE = floatPreferencesKey("editor_font_size_sp")
    private val EDITOR_LINE_SPACING = floatPreferencesKey("editor_line_spacing")
    private val EDITOR_PADDING = intPreferencesKey("editor_padding_dp")
    private val EDITOR_FONT_FAMILY = stringPreferencesKey("editor_font_family")
    private val EDITOR_FONT_DEFAULT_MIGRATED = booleanPreferencesKey("editor_font_default_migrated")
    private val EDITOR_CUSTOM_FONT = stringPreferencesKey("editor_custom_font")
    private val TYPEWRITER_MODE = booleanPreferencesKey("editor_typewriter_mode")
    private val EDITOR_FULLSCREEN = booleanPreferencesKey("editor_fullscreen")
    private val EDITOR_KEEP_SCREEN_ON = booleanPreferencesKey("editor_keep_screen_on")
    private val EDITOR_AUTO_INDENT = booleanPreferencesKey("editor_auto_indent")
    private val NUMBERING_MODE = stringPreferencesKey("chapter_numbering_mode")
    private val SHOW_CHAPTER_META = booleanPreferencesKey("show_chapter_meta")
    private val SHOW_EDITED_TIME = booleanPreferencesKey("show_edited_time")
    private val DYNAMIC_COLOR_ENABLED = booleanPreferencesKey("dynamic_color_enabled")
    private val CUSTOM_SECTION_DIVIDER = stringPreferencesKey("custom_section_divider")
    private val CUSTOM_DIVIDERS = stringPreferencesKey("custom_dividers")

    suspend fun setLastChapterId(context: Context, projectId: String, chapterId: String) {
        context.stillpagePrefs.edit { preferences ->
            preferences[stringPreferencesKey("last_chapter_$projectId")] = chapterId
        }
    }

    suspend fun getLastChapterId(context: Context, projectId: String): String? =
        context.stillpagePrefs.data.first()[stringPreferencesKey("last_chapter_$projectId")]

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

    suspend fun setRecentProject(
        context: Context,
        projectId: String,
        openedAt: String,
        folder: String? = null,
    ) {
        context.stillpagePrefs.edit { preferences ->
            preferences[RECENT_PROJECT_ID] = projectId
            preferences[RECENT_OPENED_AT] = openedAt
            if (folder != null) preferences[RECENT_PROJECT_FOLDER] = folder
        }
    }

    /** 最近打开项目的目录名（用于免扫描定位）。 */
    suspend fun getRecentProjectFolder(context: Context): String? =
        context.stillpagePrefs.data.first()[RECENT_PROJECT_FOLDER]

    /** 记录某个项目的打开时间（用于书库「最近打开」排序）。 */
    suspend fun setProjectOpened(context: Context, projectId: String, openedAt: String) {
        context.stillpagePrefs.edit { preferences ->
            preferences[stringPreferencesKey("opened_$projectId")] = openedAt
        }
    }

    /** 一次读取全部项目的打开时间（避免逐项目读 DataStore）。 */
    /** 章节字数缓存（保存时更新，统计页免读正文）。 */
    suspend fun setChapterWords(context: Context, chapterId: String, words: Int) {
        context.stillpagePrefs.edit { preferences ->
            preferences[intPreferencesKey("chapter_words_$chapterId")] = words
        }
    }

    /** 批量写入章节字数（一次 edit，导入时用）。 */
    suspend fun setChapterWordsBatch(context: Context, words: Map<String, Int>) {
        if (words.isEmpty()) return
        context.stillpagePrefs.edit { preferences ->
            words.forEach { (chapterId, count) ->
                preferences[intPreferencesKey("chapter_words_$chapterId")] = count
            }
        }
    }

    /** 一次读取所有章节字数缓存。 */
    suspend fun getChapterWordsMap(context: Context): Map<String, Int> =
        context.stillpagePrefs.data.first().asMap()
            .mapNotNull { (key, value) ->
                if (key.name.startsWith("chapter_words_") && value is Int) {
                    key.name.removePrefix("chapter_words_") to value
                } else {
                    null
                }
            }
            .toMap()

    /** 目录缓存（JSON，按项目；冷启动直接读取，避免逐章读正文）。 */
    suspend fun setCatalogCache(context: Context, projectId: String, json: String) {
        context.stillpagePrefs.edit { preferences ->
            preferences[stringPreferencesKey("catalog_cache_$projectId")] = json
        }
    }

    suspend fun getCatalogCache(context: Context, projectId: String): String? =
        context.stillpagePrefs.data.first()[stringPreferencesKey("catalog_cache_$projectId")]

    /** 稿纸（工具菜单的空白文本区）：按项目持久化。 */
    suspend fun getScratchpad(context: Context, projectId: String): String =
        context.stillpagePrefs.data.first()[stringPreferencesKey("scratchpad_$projectId")].orEmpty()

    suspend fun setScratchpad(context: Context, projectId: String, text: String) {
        context.stillpagePrefs.edit { preferences ->
            preferences[stringPreferencesKey("scratchpad_$projectId")] = text
        }
    }

    /** 目录中折叠的卷 ID 集合（按项目持久化，跨重启保持）。 */
    suspend fun getCollapsedVolumes(context: Context, projectId: String): Set<String> =
        context.stillpagePrefs.data.first()[stringPreferencesKey("catalog_collapsed_$projectId")]
            .orEmpty()
            .split(",")
            .filter { it.isNotBlank() }
            .toSet()

    suspend fun setCollapsedVolumes(context: Context, projectId: String, volumeIds: Set<String>) {
        context.stillpagePrefs.edit { preferences ->
            preferences[stringPreferencesKey("catalog_collapsed_$projectId")] =
                volumeIds.joinToString(",")
        }
    }

    /** 项目统计缓存（字数/章节数/今日写作秒数，逗号分隔）。 */
    suspend fun setProjectStatsCache(
        context: Context,
        projectId: String,
        words: Int,
        chapters: Int,
        todaySeconds: Long,
    ) {
        context.stillpagePrefs.edit { preferences ->
            preferences[stringPreferencesKey("stats_$projectId")] =
                "$words,$chapters,$todaySeconds"
        }
    }

    suspend fun getProjectStatsCacheMap(context: Context): Map<String, String> =
        context.stillpagePrefs.data.first().asMap()
            .mapNotNull { (key, value) ->
                if (key.name.startsWith("stats_") && value is String) {
                    key.name.removePrefix("stats_") to value
                } else {
                    null
                }
            }
            .toMap()

    /** 上次创建章节的卷（用于单击「创建新章」直接创建）。 */
    suspend fun setLastCreatedVolume(context: Context, projectId: String, volumeId: String?) {
        context.stillpagePrefs.edit { preferences ->
            val key = stringPreferencesKey("last_volume_$projectId")
            if (volumeId == null) preferences.remove(key) else preferences[key] = volumeId
        }
    }

    suspend fun getLastCreatedVolume(context: Context, projectId: String): String? =
        context.stillpagePrefs.data.first()[stringPreferencesKey("last_volume_$projectId")]

    /** 章节最后编辑时间（毫秒时间戳）。 */
    suspend fun setChapterEditedAt(context: Context, chapterId: String, atMillis: Long) {
        context.stillpagePrefs.edit { preferences ->
            preferences[stringPreferencesKey("chapter_edited_$chapterId")] = atMillis.toString()
        }
    }

    suspend fun getChapterEditedMap(context: Context): Map<String, Long> =
        context.stillpagePrefs.data.first().asMap()
            .mapNotNull { (key, value) ->
                if (key.name.startsWith("chapter_edited_") && value is String) {
                    key.name.removePrefix("chapter_edited_") to (value.toLongOrNull() ?: 0L)
                } else {
                    null
                }
            }
            .toMap()

    /** 目录中是否显示章节编号/字数。 */
    suspend fun getShowChapterMeta(context: Context): Boolean =
        context.stillpagePrefs.data.first()[SHOW_CHAPTER_META] ?: true

    /** 目录中是否显示最后编辑时间（独立开关）。 */
    suspend fun getShowEditedTime(context: Context): Boolean =
        context.stillpagePrefs.data.first()[SHOW_EDITED_TIME] ?: true

    suspend fun setShowEditedTime(context: Context, show: Boolean) {
        context.stillpagePrefs.edit { preferences ->
            preferences[SHOW_EDITED_TIME] = show
        }
    }

    suspend fun setShowChapterMeta(context: Context, show: Boolean) {
        context.stillpagePrefs.edit { preferences ->
            preferences[SHOW_CHAPTER_META] = show
        }
    }
    /** 动态取色默认值：关（默认使用固定暗色经典主题；用户可在设置→外观中开启，Android 12+ 才生效）。 */
    const val DYNAMIC_COLOR_DEFAULT = false

    /** 是否启用动态取色（控件/强调色跟随系统主题色，正文保持中性深灰）。 */
    suspend fun getDynamicColorEnabled(context: Context): Boolean =
        context.stillpagePrefs.data.first()[DYNAMIC_COLOR_ENABLED] ?: DYNAMIC_COLOR_DEFAULT

    suspend fun setDynamicColorEnabled(context: Context, enabled: Boolean) {
        context.stillpagePrefs.edit { preferences ->
            preferences[DYNAMIC_COLOR_ENABLED] = enabled
        }
    }

    /** 动态取色开关变化流：主题实时响应开关切换。 */
    fun dynamicColorEnabledFlow(context: Context): kotlinx.coroutines.flow.Flow<Boolean> =
        context.stillpagePrefs.data.map { it[DYNAMIC_COLOR_ENABLED] ?: DYNAMIC_COLOR_DEFAULT }

    /** 自定义场景分隔线列表（每项单行，按换行分隔存储）。 */
    suspend fun getCustomDividers(context: Context): List<String> =
        context.stillpagePrefs.data.first()[CUSTOM_DIVIDERS]
            ?.split('\n')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinct()
            .orEmpty()

    suspend fun setCustomDividers(context: Context, values: List<String>) {
        context.stillpagePrefs.edit { preferences ->
            val cleaned = values.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (cleaned.isEmpty()) {
                preferences.remove(CUSTOM_DIVIDERS)
            } else {
                preferences[CUSTOM_DIVIDERS] = cleaned.joinToString("\n")
            }
        }
    }


    /** 今日新增字数（按项目+日期累加）。 */
    suspend fun addTodayWords(context: Context, projectId: String, delta: Int) {
        // 今日字数只累计新增（删字不回扣），符合"今日写作量"语义。
        if (delta <= 0) return
        val key = stringPreferencesKey("today_words_${projectId}_${java.time.LocalDate.now()}")
        context.stillpagePrefs.edit { preferences ->
            preferences[key] = ((preferences[key]?.toIntOrNull() ?: 0) + delta)
                .coerceAtLeast(0)
                .toString()
        }
    }

    suspend fun getTodayWords(context: Context, projectId: String): Int {
        val key = stringPreferencesKey("today_words_${projectId}_${java.time.LocalDate.now()}")
        return context.stillpagePrefs.data.first()[key]?.toIntOrNull() ?: 0
    }

    /** 读取某项目全部日期的每日字数（热力图数据）。 */
    suspend fun getDailyWordCounts(
        context: Context,
        projectId: String,
    ): Map<java.time.LocalDate, Int> {
        val prefix = "today_words_${projectId}_"
        return context.stillpagePrefs.data.first().asMap()
            .mapNotNull { (key, value) ->
                if (key.name.startsWith(prefix) && value is String) {
                    val date = runCatching {
                        java.time.LocalDate.parse(key.name.removePrefix(prefix))
                    }.getOrNull()
                    if (date != null) date to (value.toIntOrNull() ?: 0) else null
                } else {
                    null
                }
            }
            .toMap()
    }

    /** 全局每日字数（所有项目按日期求和，热力图数据）。 */
    suspend fun getGlobalDailyWordCounts(context: Context): Map<java.time.LocalDate, Int> {
        val result = mutableMapOf<java.time.LocalDate, Int>()
        context.stillpagePrefs.data.first().asMap().forEach { (key, value) ->
            if (key.name.startsWith("today_words_") && value is String) {
                val suffix = key.name.removePrefix("today_words_")
                val datePart = suffix.substringAfterLast('_', missingDelimiterValue = "")
                val date = runCatching { java.time.LocalDate.parse(datePart) }.getOrNull()
                if (date != null) {
                    result[date] = (result[date] ?: 0) + (value.toIntOrNull() ?: 0)
                }
            }
        }
        return result
    }

    /** 今日应用前台时长（秒）。 */
    suspend fun addForegroundSeconds(context: Context, seconds: Long) {
        if (seconds <= 0) return
        val key = stringPreferencesKey("foreground_${java.time.LocalDate.now()}")
        context.stillpagePrefs.edit { preferences ->
            preferences[key] = ((preferences[key]?.toLongOrNull() ?: 0L) + seconds).toString()
        }
    }

    suspend fun getForegroundSeconds(context: Context): Long {
        val key = stringPreferencesKey("foreground_${java.time.LocalDate.now()}")
        return context.stillpagePrefs.data.first()[key]?.toLongOrNull() ?: 0L
    }

    suspend fun getProjectOpenedMap(context: Context): Map<String, String> =
        context.stillpagePrefs.data.first().asMap()
            .mapNotNull { (key, value) ->
                if (key.name.startsWith("opened_") && value is String) {
                    key.name.removePrefix("opened_") to value
                } else {
                    null
                }
            }
            .toMap()

    suspend fun getRecentProjectId(context: Context): String? =
        context.stillpagePrefs.data.first()[RECENT_PROJECT_ID]

    suspend fun getRecentOpenedAt(context: Context): String? =
        context.stillpagePrefs.data.first()[RECENT_OPENED_AT]

    /**
     * 清理某项目的派生缓存（正文文件是权威，缓存均可重建）。
     *
     * 用于作品删除后（默认参数：全部清理）与快照恢复后（传 keepHistory = true、
     * clearRecent = false：保留不可重建的历史统计与最近打开记录）。
     * 不触碰库根目录、编辑器设置等全局偏好。
     *
     * @param chapterIds 章节 ID 列表，用于清理章节级缓存；未知时传空列表（项目级缓存仍会清理）。
     * @param keepHistory 是否保留历史统计（今日字数、写作时长、上次打开时间）：这些记录不能
     *   从正文文件重建，删除作品时应清理，恢复快照时应保留。
     * @param clearRecent 最近打开的项目正好是 [projectId] 时，是否一并清除最近打开记录。
     */
    suspend fun clearProjectCaches(
        context: Context,
        projectId: String,
        chapterIds: List<String> = emptyList(),
        keepHistory: Boolean = false,
        clearRecent: Boolean = true,
    ) {
        if (projectId.isBlank()) return
        // 项目级派生缓存（按项目 ID 精确匹配）。
        val projectKeys = mutableSetOf(
            "scratchpad_$projectId",
            "catalog_collapsed_$projectId",
            "catalog_cache_$projectId",
            "last_chapter_$projectId",
            "last_volume_$projectId",
            "stats_$projectId",
        )
        // 带日期后缀的项目级历史记录：today_words_<projectId>_<date>、writing_seconds_<projectId>_<date>。
        val projectPrefixes = mutableListOf<String>()
        if (!keepHistory) {
            projectKeys += "opened_$projectId"
            projectPrefixes += "today_words_${projectId}_"
            projectPrefixes += "writing_seconds_${projectId}_"
        }
        // 章节级派生缓存（按章节 ID 精确匹配）。
        val chapterKeys = chapterIds
            .filter { it.isNotBlank() }
            .flatMap { chapterId ->
                listOf(
                    "chapter_words_$chapterId",
                    "chapter_edited_$chapterId",
                    "editor_position_$chapterId",
                )
            }
            .toSet()

        context.stillpagePrefs.edit { preferences ->
            val keyNames = mutableSetOf<String>()
            for (key in preferences.asMap().keys) {
                val name = key.name
                if (name in projectKeys ||
                    name in chapterKeys ||
                    projectPrefixes.any { name.startsWith(it) }
                ) {
                    keyNames += name
                }
            }
            // 仅当最近打开的正是该项目时才清除最近打开记录，避免指向已被删除的目录。
            if (clearRecent && preferences[RECENT_PROJECT_ID] == projectId) {
                keyNames += RECENT_PROJECT_ID.name
                keyNames += RECENT_PROJECT_FOLDER.name
                keyNames += RECENT_OPENED_AT.name
            }
            // DataStore 的 Key 按 name 判等，类型不同的同名键也能用 stringPreferencesKey 移除。
            keyNames.forEach { name ->
                preferences.remove(stringPreferencesKey(name))
            }
        }
    }

    suspend fun getEditorPreferences(context: Context): EditorPreferences {
        val preferences = context.stillpagePrefs.data.first()
        return EditorPreferences(
            fontSizeSp = preferences[EDITOR_FONT_SIZE] ?: EditorPreferences.DEFAULT_FONT_SIZE_SP,
            lineSpacingMultiplier = preferences[EDITOR_LINE_SPACING]
                ?: EditorPreferences.DEFAULT_LINE_SPACING,
            horizontalPaddingDp = preferences[EDITOR_PADDING]
                ?: EditorPreferences.DEFAULT_PADDING_DP,
            fontFamily = resolveFontFamily(context, preferences),
            customFontFile = preferences[EDITOR_CUSTOM_FONT]?.takeIf { it.isNotBlank() },
        )
    }

    /**
     * 正文字体默认值：宋体（SERIF）。
     * 旧版本把「系统字体（SANS）」当作默认值写进偏好；这里做一次性迁移，把旧默认值改回宋体，
     * 之后用户主动选择的字体（宋体/黑体/系统）照常保存生效。
     */
    private suspend fun resolveFontFamily(
        context: Context,
        preferences: androidx.datastore.preferences.core.Preferences,
    ): EditorFontFamily {
        val raw = preferences[EDITOR_FONT_FAMILY]
        val migrated = preferences[EDITOR_FONT_DEFAULT_MIGRATED] ?: false
        if (migrated) {
            return if (raw == EditorFontFamily.SANS.name) {
                EditorFontFamily.SANS
            } else {
                EditorFontFamily.SERIF
            }
        }
        // 未迁移：旧默认（未写入或写入 SANS）统一回宋体；宋体保持。
        val family = EditorFontFamily.SERIF
        runCatching {
            context.stillpagePrefs.edit { store ->
                store[EDITOR_FONT_FAMILY] = family.name
                store[EDITOR_FONT_DEFAULT_MIGRATED] = true
            }
        }
        return family
    }

    suspend fun getEditorPosition(context: Context, chapterId: String): EditorPosition? {
        val raw = context.stillpagePrefs.data.first()[positionKey(chapterId)] ?: return null
        val parts = raw.split(',')
        if (parts.size != 2) return null
        val cursor = parts[0].toIntOrNull() ?: return null
        val scrollY = parts[1].toIntOrNull() ?: return null
        return EditorPosition(cursor = cursor, scrollY = scrollY)
    }

    suspend fun setEditorPosition(context: Context, chapterId: String, position: EditorPosition) {
        context.stillpagePrefs.edit { store ->
            store[positionKey(chapterId)] = "${position.cursor},${position.scrollY}"
        }
    }

    private fun positionKey(chapterId: String) = stringPreferencesKey("editor_position_$chapterId")

    suspend fun getEditorExperience(context: Context): EditorExperience {
        val preferences = context.stillpagePrefs.data.first()
        return EditorExperience(
            typewriterMode = preferences[TYPEWRITER_MODE] ?: false,
            fullscreen = preferences[EDITOR_FULLSCREEN] ?: false,
            keepScreenOn = preferences[EDITOR_KEEP_SCREEN_ON] ?: false,
        )
    }

    suspend fun getNumberingMode(context: Context): NumberingMode {
        val value = context.stillpagePrefs.data.first()[NUMBERING_MODE]
        // 默认全书连续编号，可在设置中切换为卷内编号。
        return when (value) {
            NumberingMode.VolumeLocal.name -> NumberingMode.VolumeLocal
            else -> NumberingMode.WholeBook
        }
    }

    suspend fun setNumberingMode(context: Context, mode: NumberingMode) {
        context.stillpagePrefs.edit { store ->
            store[NUMBERING_MODE] = mode.name
        }
    }

    private fun writingKey(projectId: String, date: LocalDate) =
        stringPreferencesKey("writing_seconds_${projectId}_$date")

    suspend fun addWritingSeconds(
        context: Context,
        projectId: String,
        date: LocalDate,
        seconds: Long,
    ) {
        if (seconds <= 0) return
        context.stillpagePrefs.edit { store ->
            val key = writingKey(projectId, date)
            val existing = store[key]?.toLongOrNull() ?: 0L
            store[key] = (existing + seconds).toString()
        }
    }

    suspend fun getWritingSeconds(context: Context, projectId: String, date: LocalDate): Long =
        context.stillpagePrefs.data.first()[writingKey(projectId, date)]?.toLongOrNull() ?: 0L

    /** 回车自动缩进：新段行首自动补两个全角空格（默认开）。 */
    suspend fun getAutoIndent(context: Context): Boolean =
        context.stillpagePrefs.data.first()[EDITOR_AUTO_INDENT] ?: true

    suspend fun setAutoIndent(context: Context, enabled: Boolean) {
        context.stillpagePrefs.edit { store ->
            store[EDITOR_AUTO_INDENT] = enabled
        }
    }

    suspend fun setEditorExperience(context: Context, experience: EditorExperience) {
        context.stillpagePrefs.edit { store ->
            store[TYPEWRITER_MODE] = experience.typewriterMode
            store[EDITOR_FULLSCREEN] = experience.fullscreen
            store[EDITOR_KEEP_SCREEN_ON] = experience.keepScreenOn
        }
    }

    suspend fun setEditorPreferences(context: Context, preferences: EditorPreferences) {
        context.stillpagePrefs.edit { store ->
            store[EDITOR_FONT_SIZE] = preferences.fontSizeSp
            store[EDITOR_LINE_SPACING] = preferences.lineSpacingMultiplier
            store[EDITOR_PADDING] = preferences.horizontalPaddingDp
            store[EDITOR_FONT_FAMILY] = preferences.fontFamily.name
            val customFont = preferences.customFontFile
            if (customFont.isNullOrBlank()) {
                store.remove(EDITOR_CUSTOM_FONT)
            } else {
                store[EDITOR_CUSTOM_FONT] = customFont
            }
        }
    }
}
