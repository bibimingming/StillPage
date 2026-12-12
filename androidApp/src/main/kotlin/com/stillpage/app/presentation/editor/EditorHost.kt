package com.stillpage.app.presentation.editor

import android.content.Context
import android.graphics.Typeface
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.widget.EditText
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.stillpage.core.domain.EditorFontFamily
import com.stillpage.core.domain.EditorPosition
import com.stillpage.core.domain.EditorPreferences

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
    preferences: EditorPreferences = EditorPreferences(),
    initialPosition: EditorPosition? = null,
    modifier: Modifier = Modifier,
    onTextChanged: (String) -> Unit = {},
    onPositionChanged: (EditorPosition) -> Unit = {},
) {
    var lastApplied by remember { mutableStateOf<EditorPreferences?>(null) }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { context ->
            PositionAwareEditText(context).apply {
                setBackgroundColor(0xFF141414.toInt())
                setTextColor(0xFFE6E6E6.toInt())
                setHintTextColor(0xFF7A7A7A.toInt())
                hint = "在这里输入正文"
                gravity = Gravity.TOP or Gravity.START
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                applyEditorPreferences(this, preferences)

                var lastCursor = (initialPosition ?: EditorPosition.START).cursor
                var lastScrollY = (initialPosition ?: EditorPosition.START).scrollY
                onCursorChanged = { cursor ->
                    lastCursor = cursor
                    onPositionChanged(EditorPosition(lastCursor, lastScrollY))
                }
                setOnScrollChangeListener { _, _, scrollY, _, _ ->
                    lastScrollY = scrollY
                    onPositionChanged(EditorPosition(lastCursor, lastScrollY))
                }

                setText(initialText)
                val restored = (initialPosition ?: EditorPosition.START).clampedTo(text.length)
                setSelection(restored.cursor)
                post { scrollTo(0, restored.scrollY) }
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
        update = { editText ->
            // 只应用显示设置，绝不调用 setText，避免重置正文与光标。
            if (lastApplied != preferences) {
                applyEditorPreferences(editText, preferences)
                lastApplied = preferences
            }
        },
    )
}

private fun applyEditorPreferences(editText: EditText, preferences: EditorPreferences) {
    editText.setTextSize(TypedValue.COMPLEX_UNIT_SP, preferences.fontSizeSp)
    editText.setLineSpacing(0f, preferences.lineSpacingMultiplier)
    val paddingPx = (preferences.horizontalPaddingDp * editText.resources.displayMetrics.density).toInt()
    editText.setPadding(paddingPx, paddingPx, paddingPx, paddingPx)
    editText.typeface = when (preferences.fontFamily) {
        EditorFontFamily.SANS -> Typeface.SANS_SERIF
        EditorFontFamily.SERIF -> Typeface.SERIF
    }
}


/**
 * 重写 [android.widget.EditText.onSelectionChanged] 以兼容 API 26（`setOnSelectionChanged` 需要 API 29）。
 */
private class PositionAwareEditText(context: Context) : EditText(context) {
    var onCursorChanged: ((Int) -> Unit)? = null

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        onCursorChanged?.invoke(selStart)
    }
}
