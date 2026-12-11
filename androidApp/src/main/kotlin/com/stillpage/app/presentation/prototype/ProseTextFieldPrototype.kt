package com.stillpage.app.presentation.prototype

import android.text.InputType
import android.util.TypedValue
import android.widget.EditText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * SP-0102 / SP-0103 原生文本输入与长文本性能原型。
 *
 * SP-0102 验证中文输入法；SP-0103 增加合成文本加载与计时，用于测量
 * 10 万 / 50 万 / 100 万字符规模的加载耗时。
 *
 * 这不是正式编辑器：不保存内容、不接项目文件，只用于技术验证。
 */
@Composable
fun ProseTextFieldPrototype(modifier: Modifier = Modifier) {
    var editor by remember { mutableStateOf<EditText?>(null) }
    var status by remember { mutableStateOf("先点一个规模加载合成文本，再测试滚动与输入") }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextScaleButton("10 万", editor, 100_000) { status = it }
            TextScaleButton("50 万", editor, 500_000) { status = it }
            TextScaleButton("100 万", editor, 1_000_000) { status = it }
        }
        Text(
            text = status,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
        )
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                EditText(context).apply {
                    setBackgroundColor(0xFF141414.toInt())
                    setTextColor(0xFFE6E6E6.toInt())
                    setHintTextColor(0xFF7A7A7A.toInt())
                    hint = "在此输入中文，验证拼音组合、候选、光标与选区"
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                    setPadding(48, 48, 48, 48)
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                }
            },
            update = { editor = it },
        )
    }
}

@Composable
private fun TextScaleButton(
    label: String,
    editor: EditText?,
    targetChars: Int,
    onResult: (String) -> Unit,
) {
    Button(
        onClick = {
            val current = editor
            if (current == null) {
                onResult("编辑器尚未就绪")
                return@Button
            }
            val generateStart = System.nanoTime()
            val text = buildSyntheticText(targetChars)
            val generateMs = (System.nanoTime() - generateStart) / 1_000_000
            val setStart = System.nanoTime()
            current.setText(text)
            val setMs = (System.nanoTime() - setStart) / 1_000_000
            onResult("$targetChars 字符：生成 ${generateMs} ms，setText ${setMs} ms")
        },
    ) {
        Text(label)
    }
}

/**
 * 生成用于性能测试的合成中文文本。
 *
 * 只用于测量，不写入任何项目文件，也不包含用户数据。
 */
private fun buildSyntheticText(targetChars: Int): String {
    val paragraph =
        "夜色沉下来，城市在远处缓慢呼吸。她合上笔记本，听见走廊尽头传来脚步声。" +
            "窗外的雨落在铁皮棚上，敲出密集而均匀的节奏。他数着雨声，数到第三十七下时，灯灭了。\n"
    val builder = StringBuilder(targetChars + paragraph.length)
    while (builder.length < targetChars) {
        builder.append(paragraph)
    }
    return builder.substring(0, targetChars)
}
