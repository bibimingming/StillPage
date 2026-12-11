package com.stillpage.app.presentation.prototype

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * SP-0104 SAF 目录选择与持久权限原型。
 *
 * 验证：ACTION_OPEN_DOCUMENT_TREE 选目录、takePersistableUriPermission、
 * 列目录、写入与读取测试文件，以及重启后权限是否仍然有效。
 *
 * 只做技术验证，不接入项目文件格式，也不写入用户小说。
 */
@Composable
fun SafPrototype(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("saf-prototype", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()

    var treeUri by remember { mutableStateOf(prefs.getString("tree_uri", null)?.let(Uri::parse)) }
    var lastDocumentUri by remember { mutableStateOf<Uri?>(null) }
    var status by remember { mutableStateOf("请先选择一个目录（建议使用临时测试目录）") }
    var permissionInfo by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) {
            status = "已取消选择"
            return@rememberLauncherForActivityResult
        }
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        try {
            context.contentResolver.takePersistableUriPermission(uri, flags)
            prefs.edit().putString("tree_uri", uri.toString()).apply()
            treeUri = uri
            status = "已保存持久权限：$uri"
        } catch (error: Exception) {
            status = "持久权限申请失败：${error.message}"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = status)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { picker.launch(null) }) { Text("选择目录") }
            Button(
                onClick = {
                    scope.launch {
                        permissionInfo = withContext(Dispatchers.IO) {
                            val permissions = context.contentResolver.persistedUriPermissions
                            if (permissions.isEmpty()) {
                                "当前没有任何持久 URI 权限"
                            } else {
                                permissions.joinToString("\n") {
                                    "${it.uri}  读=${it.isReadPermission} 写=${it.isWritePermission}"
                                }
                            }
                        }
                    }
                },
            ) { Text("检查权限") }
        }

        Button(
            enabled = treeUri != null,
            onClick = {
                val uri = treeUri ?: return@Button
                scope.launch {
                    val result = withContext(Dispatchers.IO) { runCatching { listChildren(context, uri) } }
                    status = result.fold(
                        onSuccess = { "目录内容：$it" },
                        onFailure = { "列目录失败（权限可能已失效）：${it.message}" },
                    )
                }
            },
        ) { Text("列目录") }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = treeUri != null,
                onClick = {
                    val uri = treeUri ?: return@Button
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { runCatching { writeTestFile(context, uri) } }
                        lastDocumentUri = result.getOrNull()
                        status = result.fold(
                            onSuccess = { "写入成功：$it" },
                            onFailure = { "写入失败（权限可能已失效）：${it.message}" },
                        )
                    }
                },
            ) { Text("写测试文件") }

            Button(
                enabled = lastDocumentUri != null,
                onClick = {
                    val document = lastDocumentUri ?: return@Button
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { runCatching { readText(context, document) } }
                        status = result.fold(
                            onSuccess = { "读取成功：$it" },
                            onFailure = { "读取失败（权限可能已失效）：${it.message}" },
                        )
                    }
                },
            ) { Text("读测试文件") }
        }

        if (permissionInfo.isNotEmpty()) {
            Text(text = permissionInfo)
        }
    }
}

private fun listChildren(context: Context, treeUri: Uri): String {
    val resolver = context.contentResolver
    val childUri = DocumentsContract.buildChildDocumentsUriUsingTree(
        treeUri,
        DocumentsContract.getTreeDocumentId(treeUri),
    )
    val names = mutableListOf<String>()
    resolver.query(
        childUri,
        arrayOf(
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
        ),
        null,
        null,
        null,
    )?.use { cursor ->
        while (cursor.moveToNext()) {
            names += "${cursor.getString(0)} (${cursor.getString(1)})"
        }
    }
    return if (names.isEmpty()) {
        "（空目录）"
    } else {
        "${names.size} 项：\n" + names.take(10).joinToString("\n")
    }
}

private fun writeTestFile(context: Context, treeUri: Uri): Uri {
    val resolver = context.contentResolver
    val name = "stillpage-saf-test-${System.currentTimeMillis()}.txt"
    // createDocument 的 parent 必须是 document URI，不能直接传 tree URI。
    val parentDocument = DocumentsContract.buildDocumentUriUsingTree(
        treeUri,
        DocumentsContract.getTreeDocumentId(treeUri),
    )
    val document = DocumentsContract.createDocument(resolver, parentDocument, "text/plain", name)
        ?: error("createDocument 返回 null")
    resolver.openOutputStream(document)?.use { output ->
        output.write("静页 SAF 测试内容\n".toByteArray(Charsets.UTF_8))
        output.flush()
    } ?: error("无法打开输出流")
    return document
}

private fun readText(context: Context, document: Uri): String {
    val resolver = context.contentResolver
    val bytes = resolver.openInputStream(document)?.use { it.readBytes() }
        ?: error("无法打开输入流")
    return bytes.toString(Charsets.UTF_8)
}
