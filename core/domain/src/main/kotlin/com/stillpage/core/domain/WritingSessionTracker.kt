package com.stillpage.core.domain

import java.time.Duration
import java.time.Instant

/**
 * 活跃写作会话计时（SP-0803）。
 *
 * - 只有 [onActivity] 才累计，闲置超过 [idleTimeout] 的部分不计入；
 * - [onAppBackground] 结束当前段，[onAppForeground] 重新开始；
 * - 时钟可注入，便于虚拟时间测试。
 */
class WritingSessionTracker(
    private val idleTimeout: Duration = DEFAULT_IDLE_TIMEOUT,
    private val clock: () -> Instant = Instant::now,
) {
    private var lastActivity: Instant? = null
    private var accumulated: Duration = Duration.ZERO

    /** 记录一次编辑活动（输入、光标移动）。 */
    fun onActivity() {
        val now = clock()
        val previous = lastActivity
        if (previous != null) {
            accumulated = accumulated.plus(cappedDelta(now, previous))
        }
        lastActivity = now
    }

    /** 应用进入后台：结束当前段。 */
    fun onAppBackground() {
        val now = clock()
        val previous = lastActivity
        if (previous != null) {
            accumulated = accumulated.plus(cappedDelta(now, previous))
        }
        lastActivity = null
    }

    /** 应用回到前台：开始新段。 */
    fun onAppForeground() {
        lastActivity = clock()
    }

    fun currentTotal(): Duration = accumulated

    /** 含当前段的累计（只读，不修改状态）。 */
    fun totalIncludingNow(): Duration {
        val previous = lastActivity ?: return accumulated
        return accumulated.plus(cappedDelta(clock(), previous))
    }

    fun reset() {
        lastActivity = null
        accumulated = Duration.ZERO
    }

    private fun cappedDelta(now: Instant, previous: Instant): Duration {
        val delta = Duration.between(previous, now)
        if (delta.isNegative) return Duration.ZERO
        return if (delta > idleTimeout) idleTimeout else delta
    }

    companion object {
        /** 默认闲置阈值（产品决策项，可配置）。 */
        val DEFAULT_IDLE_TIMEOUT: Duration = Duration.ofMinutes(2)
    }
}
