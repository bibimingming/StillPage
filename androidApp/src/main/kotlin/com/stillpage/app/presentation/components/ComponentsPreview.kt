package com.stillpage.app.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.stillpage.app.presentation.theme.StillpageSpacing

/**
 * SP-0202 基础组件预览。
 *
 * 只展示主题、排版与基础控件，不承载任何产品页面。
 * 用于检查低对比辅助信息、正文可读性与字体缩放表现。
 */
@Composable
fun ComponentsPreview(modifier: Modifier = Modifier) {
    var input by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(StillpageSpacing.md),
        verticalArrangement = Arrangement.spacedBy(StillpageSpacing.md),
    ) {
        Text("标题层级", style = MaterialTheme.typography.headlineMedium)
        Text(
            "正文层级：夜色沉下来，城市在远处缓慢呼吸。她合上笔记本，听见走廊尽头传来脚步声。",
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            "辅助信息：更新于 12-11 22:41，2581 字",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Button(onClick = {}) { Text("主要按钮") }
        OutlinedButton(onClick = {}) { Text("次要按钮") }

        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("输入框") },
            placeholder = { Text("在这里输入", style = MaterialTheme.typography.bodyMedium) },
        )

        Text(
            "错误态示例",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
}
