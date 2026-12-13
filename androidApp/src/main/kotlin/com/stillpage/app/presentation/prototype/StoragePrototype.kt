package com.stillpage.app.presentation.prototype

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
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
import com.stillpage.app.data.db.ChapterIndexEntity
import com.stillpage.app.data.db.StillpageDatabase
import com.stillpage.app.data.prefs.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * SP-0106 Room 与 DataStore 验证原型。
 *
 * 只验证编译与基本读写，不接入正式数据层，也不保存用户正文。
 */
@Composable
fun StoragePrototype(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("尚未执行存储验证") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = status)

        Button(
            onClick = {
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            val dao = StillpageDatabase.get(context).chapterIndexDao()
                            val id = "chapter-${System.currentTimeMillis()}"
                            dao.upsert(
                                ChapterIndexEntity(
                                    chapterId = id,
                                    title = "测试章节",
                                    file = "chapters/test.txt",
                                    sortOrder = 1,
                                )
                            )
                            val all = dao.getAll()
                            "Room 写入并读取成功：count=${all.size}，最近=${all.last().title}"
                        }
                    }
                    status = result.fold(
                        onSuccess = { it },
                        onFailure = { "Room 失败：${it.message}" },
                    )
                }
            },
        ) { Text("Room 写入并读取") }

        Button(
            onClick = {
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            AppPreferences.setLastChapterId(context, "demo-project", "chapter-42")
                            "DataStore 读取成功：last=${AppPreferences.getLastChapterId(context, "demo-project")}"
                        }
                    }
                    status = result.fold(
                        onSuccess = { it },
                        onFailure = { "DataStore 失败：${it.message}" },
                    )
                }
            },
        ) { Text("DataStore 写入并读取") }
    }
}
