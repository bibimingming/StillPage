package com.stillpage.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.stillpage.app.presentation.navigation.StillpageNavHost
import com.stillpage.app.presentation.theme.StillpageTheme

/**
 * 应用入口（SP-0203 导航骨架）。
 *
 * 页面：作品库 → 编辑器 → 作品管理；原型页收在「技术验证」入口下。
 * 当前所有页面都是占位，不接入真实数据。
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StillpageTheme {
                StillpageNavHost()
            }
        }
    }
}
