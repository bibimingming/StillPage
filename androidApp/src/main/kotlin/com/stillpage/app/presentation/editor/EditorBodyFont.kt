package com.stillpage.app.presentation.editor

import android.content.Context
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.stillpage.app.data.fonts.ImportedFonts
import com.stillpage.app.presentation.theme.StillpageSerif
import com.stillpage.core.domain.EditorFontFamily
import com.stillpage.core.domain.EditorPreferences

/**
 * 解析编辑器正文实际使用的字体族：
 * - 已导入字体优先（文件存在且可加载）；
 * - 文件丢失/损坏时静默回退内置宋体或系统黑体，不影响正文显示；
 * - 仅作用于正文，界面/标题仍使用内置宋体。
 */
fun resolveEditorFontFamily(context: Context, preferences: EditorPreferences): FontFamily {
    val custom = preferences.customFontFile
    if (!custom.isNullOrBlank()) {
        val file = ImportedFonts.file(context, custom)
        if (file != null) {
            val loaded = runCatching { FontFamily(Font(file)) }.getOrNull()
            if (loaded != null) return loaded
        }
    }
    return if (preferences.fontFamily == EditorFontFamily.SERIF) {
        StillpageSerif
    } else {
        FontFamily.SansSerif
    }
}
