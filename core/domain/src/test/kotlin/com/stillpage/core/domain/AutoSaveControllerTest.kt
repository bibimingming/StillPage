package com.stillpage.core.domain

import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AutoSaveControllerTest {

    @Test
    fun `快速连续输入只保存最后一次`() = runTest {
        val saved = mutableListOf<String>()
        val controller = AutoSaveController(debounceMs = 500)

        repeat(10) { index ->
            controller.onTextChanged(this, "内容$index") { saved += it }
        }
        advanceTimeBy(600)
        runCurrent()

        assertEquals(listOf("内容9"), saved)
    }

    @Test
    fun `停止输入后等待防抖时间才保存`() = runTest {
        val saved = mutableListOf<String>()
        val controller = AutoSaveController(debounceMs = 500)

        controller.onTextChanged(this, "一段正文") { saved += it }
        advanceTimeBy(300)
        runCurrent()
        assertTrue(saved.isEmpty())

        advanceTimeBy(300)
        runCurrent()
        assertEquals(listOf("一段正文"), saved)
    }

    @Test
    fun `flush 立即保存挂起文本`() = runTest {
        val saved = mutableListOf<String>()
        val controller = AutoSaveController(debounceMs = 500)

        controller.onTextChanged(this, "待保存正文") { saved += it }
        controller.flush { saved += it }

        assertEquals(listOf("待保存正文"), saved)
        // 防抖任务已被取消，不应再次保存。
        advanceTimeBy(600)
        runCurrent()
        assertEquals(listOf("待保存正文"), saved)
    }

    @Test
    fun `没有挂起文本时 flush 不写盘`() = runTest {
        val saved = mutableListOf<String>()
        val controller = AutoSaveController(debounceMs = 500)

        controller.flush { saved += it }

        assertTrue(saved.isEmpty())
    }

    @Test
    fun `cancel 后防抖不再保存`() = runTest {
        val saved = mutableListOf<String>()
        val controller = AutoSaveController(debounceMs = 500)

        controller.onTextChanged(this, "将被取消") { saved += it }
        controller.cancel()
        advanceTimeBy(600)
        runCurrent()

        assertTrue(saved.isEmpty())
    }

    @Test
    fun `输入后立即 flush 只保存一次且不重复`() = runTest {
        val saved = mutableListOf<String>()
        val controller = AutoSaveController(debounceMs = 500)

        controller.onTextChanged(this, "最后一版") { saved += it }
        controller.flush { saved += it }
        controller.flush { saved += it }

        assertEquals(listOf("最后一版"), saved)
    }
}
