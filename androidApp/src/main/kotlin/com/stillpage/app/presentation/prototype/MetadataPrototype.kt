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
import com.stillpage.app.data.library.ProjectMetadataRepository
import com.stillpage.core.domain.ProjectMetadataError
import com.stillpage.core.domain.ProjectMetadataResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * SP-0402 元数据仓库的临时验证页（原型区，非产品功能）。
 *
 * 只读取当前库根下第一个项目的元数据；「原样写回」会把读到的内容原样写回，
 * 用于验证写入链路与 .bak 清理，不改变标题内容。
 */
@Composable
fun MetadataPrototype(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val rootRepository = remember { LibraryRootRepository(context) }
    val scope = rememberCoroutineScope()

    var status by remember { mutableStateOf("选择一个项目后读取元数据") }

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
                    val root = rootRepository.savedRoot()
                    if (root == null) {
                        status = "尚未选择小说库目录"
                        return@launch
                    }
                    val result = withContext(Dispatchers.IO) {
                        val access = rootRepository.openFileAccess()
                            ?: return@withContext null
                        val scan = LibraryScanner(access).scan()
                        val first = scan.projects.firstOrNull()
                            ?: return@withContext null
                        ProjectMetadataRepository(access).read(first.folder) to first.folder
                    }
                    status = when {
                        result == null -> "库根下没有项目"
                        result.second.let { result.first is ProjectMetadataResult.Success } -> {
                            val metadata = (result.first as ProjectMetadataResult.Success).metadata
                            "读取成功（${result.second}）：title=${metadata.title}，" +
                                "version=${metadata.formatVersion}，chapters=${metadata.chapters.size}"
                        }
                        else -> "读取失败：${describeError((result.first as ProjectMetadataResult.Failure).error)}"
                    }
                }
            },
        ) { Text("读取第一个项目") }

        Button(
            onClick = {
                scope.launch {
                    val root = rootRepository.savedRoot()
                    if (root == null) {
                        status = "尚未选择小说库目录"
                        return@launch
                    }
                    val result = withContext(Dispatchers.IO) {
                        val access = rootRepository.openFileAccess()
                            ?: return@withContext null
                        val scan = LibraryScanner(access).scan()
                        val first = scan.projects.firstOrNull()
                            ?: return@withContext null
                        val repository = ProjectMetadataRepository(access)
                        val read = repository.read(first.folder)
                        if (read !is ProjectMetadataResult.Success) {
                            return@withContext "读取失败：${describeError((read as ProjectMetadataResult.Failure).error)}"
                        }
                        val write = repository.write(first.folder, read.metadata)
                        when (write) {
                            is ProjectMetadataResult.Success -> "原样写回成功（${first.folder}），.bak 已清理"
                            is ProjectMetadataResult.Failure -> "写回失败：${describeError(write.error)}"
                        }
                    }
                    status = result ?: "库根下没有项目"
                }
            },
        ) { Text("原样写回") }
    }
}

private fun describeError(error: ProjectMetadataError): String = when (error) {
    ProjectMetadataError.Missing -> "project.json 缺失"
    is ProjectMetadataError.Corrupted -> "元数据损坏：${error.message}"
    is ProjectMetadataError.UnsupportedVersion -> "不支持的版本：${error.version}"
    is ProjectMetadataError.PermissionDenied -> "权限被拒绝：${error.message}"
    is ProjectMetadataError.WriteFailed -> "写入失败：${error.message}"
}
