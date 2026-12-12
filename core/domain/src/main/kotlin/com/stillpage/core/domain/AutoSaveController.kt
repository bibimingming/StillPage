package com.stillpage.core.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 自动保存触发策略（SP-0603）。
 *
 * - 输入停止 [debounceMs] 毫秒后才保存，快速输入不会每键写盘；
 * - [flush] 用于返回/切后台，立即保存挂起的文本，且不因作用域取消而丢失；
 * - 不做请求合并以外的智能策略；生命周期回调不承诺绝对可靠。
 */
class AutoSaveController(
    private val debounceMs: Long = DEFAULT_DEBOUNCE_MS,
) {
    private var pendingText: String? = null
    private var activeJob: Job? = null

    /** 记录最新文本并重置防抖计时。 */
    fun onTextChanged(scope: CoroutineScope, text: String, save: suspend (String) -> Unit) {
        pendingText = text
        activeJob?.cancel()
        activeJob = scope.launch {
            delay(debounceMs)
            val toSave = pendingText ?: return@launch
            pendingText = null
            // 取消只作用于防抖等待；一旦开始保存，必须完整执行，避免状态卡在 Saving。
            withContext(NonCancellable) { save(toSave) }
        }
    }

    /** 立即保存挂起文本；使用 NonCancellable 保证作用域取消后仍完成。 */
    suspend fun flush(save: suspend (String) -> Unit) {
        activeJob?.cancel()
        activeJob = null
        val toSave = pendingText ?: return
        pendingText = null
        withContext(NonCancellable) { save(toSave) }
    }

    fun cancel() {
        activeJob?.cancel()
        activeJob = null
        pendingText = null
    }

    companion object {
        const val DEFAULT_DEBOUNCE_MS = 500L
    }
}
