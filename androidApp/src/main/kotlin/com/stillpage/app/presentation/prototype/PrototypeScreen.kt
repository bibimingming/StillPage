package com.stillpage.app.presentation.prototype

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Modifier

/**
 * 技术验证入口（SP-0203 收拢原型页）。
 *
 * P01 的四个原型页保留在这里供回看，不属于产品功能，
 * 正式功能开发后可以整体删除。
 */
@Composable
fun PrototypeScreen(onBack: () -> Unit) {
    var page by remember { mutableStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            TextButton(onClick = onBack) { Text("返回") }
            TextButton(onClick = { page = 0 }) { Text("输入原型") }
            TextButton(onClick = { page = 1 }) { Text("SAF 原型") }
            TextButton(onClick = { page = 2 }) { Text("存储原型") }
            TextButton(onClick = { page = 3 }) { Text("组件") }
            TextButton(onClick = { page = 4 }) { Text("元数据") }
            TextButton(onClick = { page = 5 }) { Text("章节") }
            TextButton(onClick = { page = 6 }) { Text("诊断") }
        }
        when (page) {
            0 -> ProseTextFieldPrototype()
            1 -> SafPrototype()
            2 -> StoragePrototype()
            3 -> com.stillpage.app.presentation.components.ComponentsPreview()
            4 -> MetadataPrototype()
            5 -> ChapterPrototype()
            else -> DiagnosticsPrototype()
        }
    }
}
