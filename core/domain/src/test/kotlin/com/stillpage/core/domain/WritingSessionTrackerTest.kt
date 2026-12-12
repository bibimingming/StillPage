package com.stillpage.core.domain

import java.time.Duration
import java.time.Instant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WritingSessionTrackerTest {

    private var now: Instant = Instant.parse("2026-12-12T10:00:00Z")

    private fun advance(seconds: Long) {
        now = now.plusSeconds(seconds)
    }

    private fun tracker() = WritingSessionTracker(
        idleTimeout = Duration.ofMinutes(2),
        clock = { now },
    )

    @Test
    fun `连续活动按实际时间累计`() {
        val tracker = tracker()
        tracker.onActivity()
        repeat(10) {
            advance(60)
            tracker.onActivity()
        }

        assertEquals(Duration.ofMinutes(10), tracker.currentTotal())
    }

    @Test
    fun `闲置超过阈值只计阈值时间`() {
        val tracker = tracker()
        tracker.onActivity()
        advance(300) // 5 分钟无活动
        tracker.onActivity()

        assertEquals(Duration.ofMinutes(2), tracker.currentTotal())
    }

    @Test
    fun `后台期间不计时`() {
        val tracker = tracker()
        tracker.onActivity()
        advance(60)
        tracker.onAppBackground() // 累计 1 分钟
        advance(600)              // 后台 10 分钟
        tracker.onAppForeground()
        advance(60)
        tracker.onActivity()

        assertEquals(Duration.ofMinutes(2), tracker.currentTotal())
    }

    @Test
    fun `时钟回拨不产生负时长`() {
        val tracker = tracker()
        tracker.onActivity()
        now = now.minusSeconds(60)
        tracker.onActivity()

        assertEquals(Duration.ZERO, tracker.currentTotal())
    }

    @Test
    fun `正好阈值按阈值计入`() {
        val tracker = tracker()
        tracker.onActivity()
        advance(120)
        tracker.onActivity()

        assertEquals(Duration.ofMinutes(2), tracker.currentTotal())
    }

    @Test
    fun `reset 清空累计`() {
        val tracker = tracker()
        tracker.onActivity()
        advance(60)
        tracker.onActivity()

        tracker.reset()

        assertEquals(Duration.ZERO, tracker.currentTotal())
    }

    @Test
    fun `totalIncludingNow 不修改状态`() {
        val tracker = tracker()
        tracker.onActivity()
        advance(30)

        val including = tracker.totalIncludingNow()

        assertTrue(including >= Duration.ZERO)
        assertEquals(Duration.ZERO, tracker.currentTotal())
    }
}
