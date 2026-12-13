package com.stillpage.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.stillpage.app.data.prefs.AppPreferences
import kotlinx.coroutines.launch
import com.stillpage.app.presentation.navigation.StillpageNavHost
import com.stillpage.app.presentation.theme.StillpageTheme

/**
 * 应用入口（SP-0203 导航骨架）。
 *
 * 页面：作品库 → 编辑器 → 作品管理；原型页收在「技术验证」入口下。
 * 当前所有页面都是占位，不接入真实数据。
 */
class MainActivity : ComponentActivity() {

    private var resumedAtMillis: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 记录应用前台时长（用于统计页「前台时间」）。
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) {
                resumedAtMillis = System.currentTimeMillis()
            }

            override fun onPause(owner: LifecycleOwner) {
                if (resumedAtMillis > 0) {
                    val seconds = (System.currentTimeMillis() - resumedAtMillis) / 1000
                    resumedAtMillis = 0
                    lifecycleScope.launch {
                        AppPreferences.addForegroundSeconds(this@MainActivity, seconds)
                    }
                }
            }
        })
        setContent {
            StillpageTheme {
                StillpageNavHost()
            }
        }
    }
}
