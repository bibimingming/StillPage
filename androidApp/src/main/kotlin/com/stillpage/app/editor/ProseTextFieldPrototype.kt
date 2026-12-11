package com.stillpage.app.editor

import android.text.InputType
import android.util.TypedValue
import android.widget.EditText
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/**
 * SP-0102 原生文本输入原型。
 *
 * 目的：验证 Android 原生 [EditText] 在 Compose 外壳中的中文输入法表现
 * （拼音组合输入、候选选择、中英切换、光标、选区、复制粘贴）。
 *
 * 这不是正式编辑器：不保存内容、不接项目文件、不做章节管理，
 * 只用于技术验证。正式编辑器在后续任务中单独设计。
 */
@Composable
fun ProseTextFieldPrototype(modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { context ->
            EditText(context).apply {
                // 深色背景、浅色正文，与 SP-0101 的主题方向保持一致，便于观察光标与选区。
                setBackgroundColor(0xFF141414.toInt())
                setTextColor(0xFFE6E6E6.toInt())
                setHintTextColor(0xFF7A7A7A.toInt())
                hint = "在此输入中文，验证拼音组合、候选、光标与选区"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                setPadding(48, 48, 48, 48)
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            }
        },
    )
}
