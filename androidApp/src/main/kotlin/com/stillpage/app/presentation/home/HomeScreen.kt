package com.stillpage.app.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.zIndex
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stillpage.app.presentation.theme.LocalStillpageAccent

/** 首页：按概念图还原（尺寸取自 1080×2400 概念图，density 2.625）。 */
@Composable
fun HomeScreen(
    onOpenLibrary: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenStatistics: () -> Unit = {},
    onOpenSnapshots: () -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.offset(y = (-155).dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(23.dp),
                ) {
                    Text(
                        text = "「静页」思",
                        fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                        fontSize = 50.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "从这里开始",
                        fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                        fontSize = 28.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 顶栏：悬浮在内容之上。
        StillpageTopBar(
            onLeftMenu = { /* 左侧菜单占位 */ },
            onChapterMenu = { /* 章节目录占位 */ },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .zIndex(10f),
        )

        // 展开时的遮罩：点击空白处收起菜单。
        if (menuExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { menuExpanded = false },
            )
        }

        // 加号上方的功能菜单。
        if (menuExpanded) {
            FunctionMenu(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 32.dp, bottom = 108.dp)
                    .softShadow(cornerRadius = 10.dp),
                onSelect = { label ->
                    menuExpanded = false
                    when (label) {
                        "书库" -> onOpenLibrary()
                        "设置" -> onOpenSettings()
                        "统计" -> onOpenStatistics()
                        "快照" -> onOpenSnapshots()
                        "创建新章" -> android.widget.Toast.makeText(
                            context, "请先打开作品再创建章节", android.widget.Toast.LENGTH_SHORT,
                        ).show()
                        "创建新书" -> android.widget.Toast.makeText(
                            context, "创建新书功能即将接入", android.widget.Toast.LENGTH_SHORT,
                        ).show()
                        else -> Unit
                    }
                },
            )
        }

        // 右下角加号：整个软件的操作核心入口。
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 32.dp, bottom = 36.dp)
                .size(64.dp)
                .softShadow(cornerRadius = 8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surface)
                .clickable { menuExpanded = !menuExpanded },
            contentAlignment = Alignment.Center,
        ) {
            if (menuExpanded) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "关闭",
                    tint = LocalStillpageAccent.current.plusIcon,
                    modifier = Modifier.size(26.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "功能菜单",
                    tint = LocalStillpageAccent.current.plusIcon,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

/** 顶栏：参考纯纯写作，圆角块 + 左 ⋮、中间标题、右 ≡。 */
@Composable
fun StillpageTopBar(
    title: String = "",
    onLeftMenu: () -> Unit,
    onChapterMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .height(52.dp)
            .softShadow(cornerRadius = 12.dp, spread = 4.dp, maxAlpha = 0.07f)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clickable(onClick = onLeftMenu),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "菜单",
                tint = LocalStillpageAccent.current.topBarIcon,
                modifier = Modifier.size(22.dp),
            )
        }
        if (title.isNotEmpty()) {
            Text(
                text = title,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                fontFamily = com.stillpage.app.presentation.theme.StillpageSerif,
                fontSize = 16.sp,
                color = LocalStillpageAccent.current.topBarTitle,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        } else {
            Box(modifier = Modifier.weight(1f))
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clickable(onClick = onChapterMenu),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Menu,
                contentDescription = "章节目录",
                tint = LocalStillpageAccent.current.topBarIcon,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * 扩散式柔和阴影：多层低透明白色扩散圆角矩形，四周柔化，不生成硬边。
 *
 * 扩散范围 5dp、单层透明度最高约 0.10，避免在深色背景上过黑。
 */
fun Modifier.softShadow(
    cornerRadius: Dp,
    spread: Dp = 4.dp,
    maxAlpha: Float = 0.06f,
): Modifier = drawBehind {
    val radius = cornerRadius.toPx()
    val spreadPx = spread.toPx()
    val layers = 5
    for (i in layers downTo 1) {
        val ratio = i.toFloat() / layers
        val offset = spreadPx * ratio
        val alpha = maxAlpha * (1f - ratio) + maxAlpha * 0.2f
        drawRoundRect(
            color = Color.Black.copy(alpha = alpha),
            topLeft = Offset(-offset, -offset),
            size = Size(size.width + offset * 2f, size.height + offset * 2f),
            cornerRadius = CornerRadius(radius + offset),
        )
    }
}


/** 加号展开的功能菜单（概念图 6 项）。 */
@Composable
fun FunctionMenu(
    modifier: Modifier = Modifier,
    items: List<String> = listOf("创建新章", "设置", "书库", "统计", "快照", "创建新书"),
    onSelect: (String) -> Unit,
    onLongSelect: ((String) -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .width(160.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 4.dp),
    ) {
        items.forEach { label ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .combinedClickable(
                        interactionSource = remember {
                            androidx.compose.foundation.interaction.MutableInteractionSource()
                        },
                        indication = null,
                        onClick = { onSelect(label) },
                        onLongClick = { onLongSelect?.invoke(label) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
    }
}
