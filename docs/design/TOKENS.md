# 静页设计 Token 初稿（SP-0101）

> 状态：**实验初稿**，不是最终设计定稿。
> 来源：SP-0101「验证 Compose 基础页面与主题」的主题实验页。
> 颜色与排版参数在后续设计任务中确认，任何改动需同步 `androidApp/src/main/kotlin/com/stillpage/app/theme/StillpageTheme.kt`。

## 1. 颜色 Token

| Token | 值 | 用途 | 状态 |
|---|---|---|---|
| `background` | `#141414` | 编辑器与页面主背景（深灰黑） | 初稿，可调 |
| `onBackground` | `#E6E6E6` | 主文字颜色（柔和浅灰，非纯白） | 初稿，可调 |
| `surface` | `#1B1B1B` | 浮层、面板、卡片背景 | 初稿，可调 |
| `onSurface` | `#E6E6E6` | 浮层上的文字 | 初稿，可调 |
| `primary` | `#8FA6B8` | 低饱和蓝灰强调色（选中、链接、强调控件） | 初稿，可调 |

取色依据：产品规范 5.1「深灰黑色背景、柔和白色或浅灰色正文、低饱和蓝灰色强调色」。

当前未定义的 Token（后续任务补充）：

- 分割线、禁用态、次要文字（低对比灰）、错误/警告色
- 纯正文区与工具区的分层背景差异

## 2. 字体 Token

当前直接使用 Material3 默认 `Typography`，未自定义字体族。

| 用途 | 当前实现 | 状态 |
|---|---|---|
| 占位页标题 | `MaterialTheme.typography.headlineMedium` | 实验占位 |
| 正文 | 尚未使用 | 待设计（规范 5.3 建议支持字体、字号、字重、行距、段距、首行缩进、边距、正文宽度） |
| 字体族 | 系统默认（中文为系统 sans） | 待确认是否内置字体；纯纯写作有内置霞鹜文楷，但静页不照搬 |

字体在不同系统缩放下的表现已验证（见第 4 节），但正文排版参数尚未定义。

## 3. 深色模式策略

- 当前实现：**固定深色**，`StillpageTheme` 始终使用 `darkColorScheme`，不读取系统深浅色设置。
- 真机验证：系统深色与浅色模式下，应用界面均保持深色。
- 待确认：是否增加浅色主题、是否跟随系统、是否按时间自动切换（规范 5.3 将「主题亮度或背景深浅」列为建议设置项，属于 UNDECIDED）。

## 4. 验证记录（真机 HONOR RMO-AN00 / Android 13）

| 检查项 | 结果 | 证据 |
|---|---|---|
| 系统深色模式 | 深灰背景 + 浅灰文字，渲染正常 | `research/evidence/SP-0101-系统深色.png` |
| 系统浅色模式 | 应用保持深色，不跟随系统 | `research/evidence/SP-0101-系统浅色.png` |
| 字体缩放 1.3× | 文字放大，居中布局稳定，无溢出 | `research/evidence/SP-0101-字体130.png` |
| 字体缩放 0.85× | 文字缩小，居中布局稳定 | `research/evidence/SP-0101-字体085.png` |
| 崩溃日志 | 无 | 会话记录 |

测试后系统字体缩放与深色模式均已恢复原值。

## 5. 依赖最小化

SP-0101 只引入：`androidx.compose.ui:ui`、`androidx.compose.material3:material3`、`androidx.activity:activity-compose`，以及 Compose BOM `2025.12.01` 与 Kotlin Compose 编译器插件 `2.3.21`。

未引入导航、图标库、预览工具或第三方 UI 库。无 INTERNET、存储、相机等敏感权限（仅 AndroidX 自动生成的自定义签名权限 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`）。
