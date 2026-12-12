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
import com.stillpage.core.domain.ChapterContentRepository
import com.stillpage.core.domain.ChapterId
import com.stillpage.core.domain.ChapterTextError
import com.stillpage.core.domain.ChapterTextResult
import com.stillpage.core.domain.ProjectMetadataResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * SP-0404 章节正文仓库的临时验证页（原型区，非产品功能）。
 *
 * 只读取当前库根第一个项目的第一个章节，验证 UTF-8 解码、BOM 去除与错误分类。
 */
@Composable
fun ChapterPrototype(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val rootRepository = remember { LibraryRootRepository(context) }
    val scope = rememberCoroutineScope()

    var status by remember { mutableStateOf("点击读取验证章节正文") }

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
                    val result = withContext(Dispatchers.IO) {
                        val access = rootRepository.openFileAccess()
                            ?: return@withContext "尚未选择小说库目录"
                        val scan = LibraryScanner(access).scan()
                        val metadataRepository = ProjectMetadataRepository(access)
                        val found = scan.projects.firstNotNullOfOrNull { candidate ->
                            val metadata = (metadataRepository.read(candidate.folder) as? ProjectMetadataResult.Success)
                                ?.metadata
                            if (metadata != null && metadata.chapters.isNotEmpty()) {
                                candidate to metadata
                            } else {
                                null
                            }
                        } ?: return@withContext "没有包含章节的项目"
                        val (project, metadata) = found
                        val chapter = metadata.chapters.first()
                        val chapterId = runCatching { ChapterId.fromPersisted(chapter.id) }.getOrNull()
                            ?: return@withContext "章节 ID 非法：${chapter.id}"
                        val text = when (val read = ChapterContentRepository(access).read(project.folder, chapterId)) {
                            is ChapterTextResult.Success -> read.text
                            is ChapterTextResult.Failure -> return@withContext when (val error = read.error) {
                                is ChapterTextError.NotFound -> "章节文件缺失：${error.path}"
                                is ChapterTextError.EncodingError -> "编码错误：${error.message}"
                                is ChapterTextError.PermissionDenied -> "权限被拒绝：${error.message}"
                                is ChapterTextError.IoError -> "读取失败：${error.message}"
                                is ChapterTextError.WriteFailed -> "写入失败：${error.message}"
                            }
                        }
                        "读取成功（${project.title} · ${chapter.title}）：${text.length} 字符\n" +
                            "开头：${text.take(40).replace("\n", "⏎")}"
                    }
                    status = result
                }
            },
        ) { Text("读取第一个章节") }
    }
}
