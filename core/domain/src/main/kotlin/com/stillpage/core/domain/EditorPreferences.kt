package com.stillpage.core.domain

/** 正文字体族（SP-0503）。只用系统字体，保证回退可用。 */
enum class EditorFontFamily {
    SANS,
    SERIF,
}

/**
 * 编辑器显示偏好（SP-0503）。
 *
 * 只影响显示，不改写正文内容。段距与首行缩进需要 Spannable 方案，未包含在内。
 */
data class EditorPreferences(
    val fontSizeSp: Float = DEFAULT_FONT_SIZE_SP,
    val lineSpacingMultiplier: Float = DEFAULT_LINE_SPACING,
    val horizontalPaddingDp: Int = DEFAULT_PADDING_DP,
    val fontFamily: EditorFontFamily = EditorFontFamily.SERIF,
) {
    fun withFontSize(sp: Float): EditorPreferences =
        copy(fontSizeSp = sp.coerceIn(MIN_FONT_SIZE_SP, MAX_FONT_SIZE_SP))

    fun withLineSpacing(multiplier: Float): EditorPreferences =
        copy(lineSpacingMultiplier = multiplier.coerceIn(MIN_LINE_SPACING, MAX_LINE_SPACING))

    fun withHorizontalPadding(dp: Int): EditorPreferences =
        copy(horizontalPaddingDp = dp.coerceIn(MIN_PADDING_DP, MAX_PADDING_DP))

    fun withFontFamily(family: EditorFontFamily): EditorPreferences =
        copy(fontFamily = family)

    companion object {
        const val MIN_FONT_SIZE_SP = 14f
        const val MAX_FONT_SIZE_SP = 24f
        const val MIN_LINE_SPACING = 1.2f
        const val MAX_LINE_SPACING = 2.2f
        const val MIN_PADDING_DP = 8
        const val MAX_PADDING_DP = 32
        const val DEFAULT_FONT_SIZE_SP = 17f
        const val DEFAULT_LINE_SPACING = 1.6f
        const val DEFAULT_PADDING_DP = 16
    }
}
