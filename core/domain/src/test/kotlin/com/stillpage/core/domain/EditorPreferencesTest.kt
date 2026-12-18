package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class EditorPreferencesTest {

    @Test
    fun `默认值符合约定`() {
        val preferences = EditorPreferences()

        assertEquals(17f, preferences.fontSizeSp)
        assertEquals(1.6f, preferences.lineSpacingMultiplier)
        assertEquals(16, preferences.horizontalPaddingDp)
        assertEquals(EditorFontFamily.SERIF, preferences.fontFamily)
    }

    @Test
    fun `字号超出范围被夹紧`() {
        val preferences = EditorPreferences()

        assertEquals(14f, preferences.withFontSize(10f).fontSizeSp)
        assertEquals(24f, preferences.withFontSize(40f).fontSizeSp)
        assertEquals(20f, preferences.withFontSize(20f).fontSizeSp)
    }

    @Test
    fun `行距超出范围被夹紧`() {
        val preferences = EditorPreferences()

        assertEquals(1.2f, preferences.withLineSpacing(0.5f).lineSpacingMultiplier)
        assertEquals(2.2f, preferences.withLineSpacing(5f).lineSpacingMultiplier)
    }

    @Test
    fun `边距超出范围被夹紧`() {
        val preferences = EditorPreferences()

        assertEquals(8, preferences.withHorizontalPadding(2).horizontalPaddingDp)
        assertEquals(32, preferences.withHorizontalPadding(100).horizontalPaddingDp)
    }

    @Test
    fun `切换字体只改变字体`() {
        val preferences = EditorPreferences(fontSizeSp = 20f)

        val changed = preferences.withFontFamily(EditorFontFamily.SERIF)

        assertEquals(EditorFontFamily.SERIF, changed.fontFamily)
        assertEquals(20f, changed.fontSizeSp)
    }

    @Test
    fun `自定义字体选择与回退内置`() {
        val preferences = EditorPreferences()
        assertEquals(null, preferences.customFontFile)

        val custom = preferences.withCustomFont("myfont.ttf")
        assertEquals("myfont.ttf", custom.customFontFile)

        val builtIn = custom.withBuiltInFont(EditorFontFamily.SANS)
        assertEquals(null, builtIn.customFontFile)
        assertEquals(EditorFontFamily.SANS, builtIn.fontFamily)

        assertEquals(null, preferences.withCustomFont("").customFontFile)
    }
}
