package com.stillpage.app.presentation.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.stillpage.app.presentation.theme.StillpageSpacing

/**
 * 正文编辑器页面骨架（SP-0203）。
 *
 * 纯净画布方向：默认只显示正文区域，顶部与底部工具按需出现。
 * 目录作为覆盖层，点击「目录」才显示。
 *
 * 不包含真实编辑器、保存或章节数据，这些在 P05/P06 实现。
 */
@Composable
fun EditorScreen(
    onBack: () -> Unit,
    onOpenWorks: () -> Unit,
) {
    var showChapters by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = StillpageSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = onBack) {
                    Text("返回", style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    "示例作品 · 第一章",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { showChapters = true }) {
                    Text("目录", style = MaterialTheme.typography.bodyMedium)
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = StillpageSpacing.lg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "正文编辑区\n\n编辑器在 P05 实现，这里只验证纯净画布方向",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = StillpageSpacing.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = onOpenWorks) {
                    Text("作品管理", style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(modifier = Modifier)
            }
        }

        if (showChapters) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(StillpageSpacing.md),
                ) {
                    Text("章节目录（占位）", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "卷章管理在 P07 实现",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = { showChapters = false }) {
                        Text("关闭目录", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
