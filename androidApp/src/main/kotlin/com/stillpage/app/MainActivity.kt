package com.stillpage.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.stillpage.app.presentation.prototype.ProseTextFieldPrototype
import com.stillpage.app.presentation.prototype.SafPrototype
import com.stillpage.app.presentation.components.ComponentsPreview
import com.stillpage.app.presentation.prototype.StoragePrototype
import com.stillpage.app.presentation.theme.StillpageTheme

/**
 * 技术验证入口。
 *
 * 当前只承载两个原型页：文本输入/性能原型（SP-0102、SP-0103）与
 * SAF 目录原型（SP-0104）。不包含作品库、目录、保存或任何产品功能。
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            StillpageTheme {
                PrototypeHost()
            }
        }
    }
}

@Composable
private fun PrototypeHost() {
    var page by remember { mutableStateOf(0) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                TextButton(onClick = { page = 0 }) { Text("输入原型") }
                TextButton(onClick = { page = 1 }) { Text("SAF 原型") }
                TextButton(onClick = { page = 2 }) { Text("存储原型") }
                TextButton(onClick = { page = 3 }) { Text("组件") }
            }
            when (page) {
                0 -> ProseTextFieldPrototype()
                1 -> SafPrototype()
                2 -> StoragePrototype()
                else -> ComponentsPreview()
            }
        }
    }
}
