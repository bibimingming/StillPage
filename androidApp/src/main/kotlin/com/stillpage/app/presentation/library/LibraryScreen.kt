package com.stillpage.app.presentation.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.stillpage.app.presentation.theme.StillpageSpacing

/**
 * 作品库页面骨架（SP-0203）。
 *
 * 只展示空状态与导航入口，不读取真实作品数据。
 */
@Composable
fun LibraryScreen(
    onOpenEditor: () -> Unit,
    onOpenWorks: () -> Unit,
    onOpenPrototype: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(StillpageSpacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("静页", style = MaterialTheme.typography.headlineMedium)
            TextButton(onClick = onOpenPrototype) {
                Text(
                    "技术验证",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(StillpageSpacing.md),
        ) {
            Text("还没有作品", style = MaterialTheme.typography.bodyLarge)
            Text(
                "作品库与创建流程将在后续任务实现",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(onClick = onOpenEditor) { Text("打开示例编辑器") }
        }

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            TextButton(onClick = onOpenWorks) {
                Text("作品管理", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
