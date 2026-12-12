package com.stillpage.core.domain

import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ProjectNameTest {

    @Test
    fun `正常中文名称合法`() {
        assertNull(ProjectName.validate("星海之下"))
        assertNull(ProjectName.validate("  雨夜来信  "))
    }

    @Test
    fun `空名称被拒绝`() {
        assertNotNull(ProjectName.validate(""))
        assertNotNull(ProjectName.validate("   "))
    }

    @Test
    fun `包含斜杠的名称被拒绝`() {
        assertNotNull(ProjectName.validate("星海/之下"))
        assertNotNull(ProjectName.validate("星海\\之下"))
    }

    @Test
    fun `点名称被拒绝`() {
        assertNotNull(ProjectName.validate("."))
        assertNotNull(ProjectName.validate(".."))
    }

    @Test
    fun `超长名称被拒绝`() {
        val longName = "名".repeat(ProjectName.MAX_LENGTH + 1)
        assertNotNull(ProjectName.validate(longName))
    }
}
