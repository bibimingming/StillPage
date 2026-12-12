package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

class FileFingerprintTest {

    @Test
    fun `相同内容生成相同指纹`() {
        assertEquals(
            FileFingerprint.of("同一段正文"),
            FileFingerprint.of("同一段正文"),
        )
    }

    @Test
    fun `不同内容生成不同指纹`() {
        assertNotEquals(
            FileFingerprint.of("版本A"),
            FileFingerprint.of("版本B"),
        )
    }

    @Test
    fun `空内容也有稳定指纹`() {
        assertEquals(
            FileFingerprint.of(""),
            FileFingerprint.of(""),
        )
        assertEquals(
            FileFingerprint.of("").contentHash,
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
        )
    }
}
