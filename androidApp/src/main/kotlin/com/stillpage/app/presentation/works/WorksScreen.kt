package com.stillpage.app.presentation.works

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.stillpage.app.presentation.theme.StillpageSpacing

/**
 * 作品管理页面骨架（SP-0203）。
 *
 * 只列出计划中的管理入口占位，不实现任何真实功能。
 */
@Composable
fun WorksScreen(
    onBack: () -> Unit,
    onOpenGlobalStatistics: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(StillpageSpacing.md),
        verticalArrangement = Arrangement.spacedBy(StillpageSpacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onBack) {
                Text("返回", style = MaterialTheme.typography.bodyMedium)
            }
            Text("作品管理", style = MaterialTheme.typography.headlineMedium)
            TextButton(onClick = onOpenGlobalStatistics) {
                Text("全局统计", style = MaterialTheme.typography.bodyMedium)
            }
            TextButton(onClick = {}) {
                Text(" ", style = MaterialTheme.typography.bodyMedium)
            }
        }

        PlaceholderEntry("章节目录", "卷与章节的创建、排序、移动（P07）")
        PlaceholderEntry("写作统计", "单部与全局统计（P08）")
        PlaceholderEntry("搜索与替换", "全书搜索、定位与替换（P08）")
        PlaceholderEntry("备份与快照", "自动备份、手动快照、恢复（P06）")
        PlaceholderEntry("导入导出", "TXT/Markdown 导入与导出（P09）")
    }
}

@Composable
private fun PlaceholderEntry(title: String, detail: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(
            detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
