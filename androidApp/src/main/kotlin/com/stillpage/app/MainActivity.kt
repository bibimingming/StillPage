package com.stillpage.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.stillpage.app.editor.ProseTextFieldPrototype
import com.stillpage.app.theme.StillpageTheme

/**
 * SP-0102 输入法验证入口。
 *
 * 当前只显示原生 EditText 原型，用于验证中文输入法与编辑行为。
 * 不包含作品库、目录、保存或任何产品功能。
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            StillpageTheme {
                InputPrototypePage()
            }
        }
    }
}

@Composable
private fun InputPrototypePage() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        ProseTextFieldPrototype()
    }
}
