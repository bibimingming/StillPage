package com.stillpage.app.presentation.editor

import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.widget.EditText
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/**
 * 正文编辑器宿主（SP-0501）。
 *
 * 原生 EditText 嵌入 Compose：
 * - 初始文本只在 factory 中设置一次；
 * - update 中不做任何 setText，避免 Compose 重组重置文本与光标；
 * - 文本变化只回调，不在此处保存（自动保存属于 SP-0603）。
 *
 * 旋转/进程重建后的状态恢复不在本任务范围（SP-0502）。
 */
@Composable
fun EditorHost(
    initialText: String,
    modifier: Modifier = Modifier,
    onTextChanged: (String) -> Unit = {},
) {
    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { context ->
            EditText(context).apply {
                setBackgroundColor(0xFF141414.toInt())
                setTextColor(0xFFE6E6E6.toInt())
                setHintTextColor(0xFF7A7A7A.toInt())
                hint = "在这里输入正文"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                setLineSpacing(0f, 1.6f)
                gravity = Gravity.TOP or Gravity.START
                setPadding(48, 48, 48, 48)
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                setText(initialText)
                setSelection(text.length)
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(
                        s: CharSequence?,
                        start: Int,
                        count: Int,
                        after: Int,
                    ) = Unit

                    override fun onTextChanged(
                        s: CharSequence?,
                        start: Int,
                        before: Int,
                        count: Int,
                    ) = Unit

                    override fun afterTextChanged(s: Editable?) {
                        onTextChanged(s?.toString().orEmpty())
                    }
                })
            }
        },
    )
}
