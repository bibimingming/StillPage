package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EditorExperienceTest {

    @Test
    fun `默认全部关闭`() {
        val experience = EditorExperience()

        assertFalse(experience.typewriterMode)
        assertFalse(experience.fullscreen)
        assertFalse(experience.keepScreenOn)
    }

    @Test
    fun `切换单项不影响其他项`() {
        val experience = EditorExperience().copy(typewriterMode = true)

        assertTrue(experience.typewriterMode)
        assertFalse(experience.fullscreen)
        assertFalse(experience.keepScreenOn)
    }

    @Test
    fun `全屏与常亮可同时开启`() {
        val experience = EditorExperience().copy(fullscreen = true, keepScreenOn = true)

        assertTrue(experience.fullscreen)
        assertTrue(experience.keepScreenOn)
        assertEquals(false, experience.typewriterMode)
    }
}
