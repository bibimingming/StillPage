package com.stillpage.app

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

/**
 * 工程骨架入口。
 *
 * 这里刻意只显示应用名，用于验证构建链路，不代表任何已实现的产品功能。
 * 后续根据阶段计划替换为 Compose 外壳与正文编辑器。
 */
class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(
            TextView(this).apply {
                text = getString(R.string.app_name)
            }
        )
    }
}
