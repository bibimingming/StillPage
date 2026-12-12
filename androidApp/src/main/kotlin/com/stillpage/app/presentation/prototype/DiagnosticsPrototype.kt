package com.stillpage.app.presentation.prototype

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.stillpage.app.data.library.LibraryRootRepository
import com.stillpage.app.data.library.LibraryScanner
import com.stillpage.core.domain.ProjectIssue
import com.stillpage.core.domain.ProjectValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * SP-0405 项目结构诊断的临时验证页（原型区，非产品功能）。
 *
 * 只诊断第一个项目并展示问题列表，不做任何修复。
 */
@Composable
fun DiagnosticsPrototype(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val rootRepository = remember { LibraryRootRepository(context) }
    val scope = rememberCoroutineScope()

    var status by remember { mutableStateOf("点击诊断第一个项目") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(status, style = MaterialTheme.typography.bodyMedium)

        Button(
            onClick = {
                scope.launch {
                    status = withContext(Dispatchers.IO) {
                        val access = rootRepository.openFileAccess()
                            ?: return@withContext "尚未选择小说库目录"
                        val scan = LibraryScanner(access).scan()
                        if (scan.projects.isEmpty()) {
                            return@withContext "库根下没有项目"
                        }
                        val validator = ProjectValidator(access)
                        val results = scan.projects.map { project ->
                            project.title to validator.validate(project.folder)
                        }
                        val problems = results.filter { !it.second.isHealthy }
                        if (problems.isEmpty()) {
                            "全部 ${results.size} 个项目结构正常"
                        } else {
                            problems.joinToString("\n\n") { (title, diagnostics) ->
                                "$title 发现 ${diagnostics.issues.size} 个问题：\n" +
                                    diagnostics.issues.joinToString("\n") { describeIssue(it) }
                            }
                        }
                    }
                }
            },
        ) { Text("诊断第一个项目") }
    }
}

private fun describeIssue(issue: ProjectIssue): String = when (issue) {
    is ProjectIssue.MissingChapterFile -> "缺少正文：${issue.path}（${issue.title}）"
    is ProjectIssue.OrphanFile -> "孤立文件：${issue.path}"
    is ProjectIssue.InvalidPath -> "非法路径：${issue.path}"
    is ProjectIssue.UnsupportedVersion -> "不支持的版本：${issue.version}"
    is ProjectIssue.DuplicateChapterId -> "重复章节 ID：${issue.chapterId}"
    is ProjectIssue.DuplicateVolumeId -> "重复卷 ID：${issue.volumeId}"
    is ProjectIssue.UnknownVolumeReference -> "悬空卷引用：${issue.chapterId} → ${issue.volumeId}"
    is ProjectIssue.CorruptedMetadata -> "元数据损坏：${issue.message}"
}
