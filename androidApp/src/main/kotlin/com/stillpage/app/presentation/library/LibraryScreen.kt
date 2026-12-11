package com.stillpage.app.presentation.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import com.stillpage.app.data.library.LibraryRootRepository
import com.stillpage.app.presentation.theme.StillpageSpacing
import kotlinx.coroutines.launch

/**
 * 作品库页面（SP-0302）。
 *
 * 当前只实现小说库根目录的选择与记忆，作品列表在后续任务实现。
 */
@Composable
fun LibraryScreen(
    onOpenEditor: () -> Unit,
    onOpenWorks: () -> Unit,
    onOpenPrototype: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember { LibraryRootRepository(context) }
    val scope = rememberCoroutineScope()

    var rootUri by remember { mutableStateOf<Uri?>(null) }
    var permissionValid by remember { mutableStateOf(true) }
    var loaded by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val saved = repository.savedRoot()
        rootUri = saved
        permissionValid = saved?.let { repository.isPermissionValid(it) } ?: true
        loaded = true
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) {
            message = "已取消选择"
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val saved = repository.saveRoot(uri)
            if (saved) {
                rootUri = uri
                permissionValid = true
                message = "已选择小说库目录：${repository.readablePath(uri)}"
            } else {
                message = "无法保存目录授权，请重试或换一个目录"
            }
        }
    }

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

        Spacer(modifier = Modifier.height(StillpageSpacing.md))

        Column(verticalArrangement = Arrangement.spacedBy(StillpageSpacing.xs)) {
            Text(
                "小说库目录",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when {
                !loaded -> Text("正在读取…", style = MaterialTheme.typography.bodySmall)
                rootUri == null -> Text("未选择目录", style = MaterialTheme.typography.bodyLarge)
                !permissionValid -> Text(
                    "目录授权已失效，请重新选择",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                )
                else -> Text(
                    repository.readablePath(rootUri!!),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(StillpageSpacing.sm)) {
                TextButton(onClick = { picker.launch(null) }) {
                    Text(if (rootUri == null) "选择目录" else "重新选择")
                }
            }
            message?.let {
                Text(
                    it,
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
