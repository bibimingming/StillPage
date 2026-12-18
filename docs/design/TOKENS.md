# 静页设计 Token 初稿（SP-0101）

> 状态：**实验初稿**，不是最终设计定稿。
> 来源：SP-0101「验证 Compose 基础页面与主题」的主题实验页。
> 颜色与排版参数在后续设计任务中确认，任何改动需同步 `androidApp/src/main/kotlin/com/stillpage/app/presentation/theme/StillpageTheme.kt`。

## 1. 颜色 Token

| Token | 值 | 用途 | 状态 |
|---|---|---|---|
| `background` | `#2A2A2A`（固定中性） | 页面/正文主背景（深灰，不随动态取色变化） | 现行 |
| `onBackground` | `#8D8D8D`（固定中性） | 正文/主要文字（不随动态取色变化） | 现行 |
| `surface` | `#1F1F1F`（固定中性） | 顶栏、面板、按钮、卡片背景 | 现行 |
| `onSurface` | `#8D8D8D`（固定中性） | 浮层文字 | 现行 |
| `surfaceVariant` | `#1F1F1F`（固定中性） | 面板底 | 现行 |
| `onSurfaceVariant` | `#6E6E6E`（固定中性） | 次要文字、说明 | 现行 |
| `primary` | 固定 `#8FA6B8`；动态取色开启时为系统主题色（Android 12+） | 强调/控件（加号、顶栏图标、工具栏、光标、选择柄、滚动条、当前章节条、开关/滑块、搜索高亮、热力图） | 现行 |
| `secondary` / `tertiary` | 动态取色开启时为系统主题色，否则默认 | 备用强调色 | 现行 |
| `outline` / `outlineVariant` | `#1F1F1F` / `#373737`（固定中性） | 边框/分隔 | 现行 |
| `error` / `onError` | `#CF8A8A` / `#2B2B2B`（固定） | 错误提示 | 现行 |

取色依据：产品规范 5.1「深灰黑色背景、柔和白色或浅灰色正文、低饱和蓝灰色强调色」。

当前未定义的 Token（后续任务补充）：

- 分割线、禁用态、次要文字（低对比灰）、错误/警告色
- 纯正文区与工具区的分层背景差异

## 2. 字体 Token

| 用途 | 当前实现 | 状态 |
|---|---|---|
| 界面 / 标题 | 打包思源宋体 SC 子集（`res/font/noto_serif_sc.otf`，约 4.2MB，`StillpageSerif`）；Material3 Typography 全部样式映射到该字体 | 现行（2026-12-18） |
| 编辑器正文 | 默认内置宋体；可选「黑体」= 系统无衬线；可选**导入字体**（用户选择的 `.ttf / .otf / .ttc`，存应用私有 `files/fonts/`，仅正文使用） | 现行（2026-12-18 新增导入） |
| 系统宋体 | 不使用：真机虽有 `/system/fonts/NotoSerifCJK-Regular.ttc`，但 `FontFamily.Serif` 中文实测回退为无衬线，且各厂商系统字体不一致、无可靠检测方式 → 保留内置宋体，避免排版变化 | 决策（2026-12-18） |

- 字体偏好：`EditorPreferences.fontFamily`（内置宋体/黑体）+ `customFontFile`（导入字体文件名，DataStore key `editor_custom_font`）。
- 导入字体：单文件上限 30MB、按魔数校验 TTF/OTF/TTC；失败不留半成品；原文件不被修改；可删除；导入字体缺失/损坏时自动回退内置字体。
- 导入字体保存在应用私有目录，卸载应用会丢失，需要重新导入；正文文件不受影响。

## 3. 深色模式策略

- 当前实现：**固定深色**，`StillpageTheme` 始终使用深色方案，不读取系统深浅色设置。
- 动态取色（B 方案，2026-12-18 起）：在固定深色基础上，仅让 `primary`/`secondary`/`tertiary` 取系统主题强调色（Android 12+），中性色与正文保持固定深灰。
- 真机验证：系统深色与浅色模式下，应用界面均保持深色。
- 待确认：是否增加浅色主题、是否跟随系统、是否按时间自动切换（规范 5.3 将「主题亮度或背景深浅」列为建议设置项，属于 UNDECIDED）。

### 3.1 动态取色（完整 MD3 动态取色风格，2026-12-18 升级）

- 范围：**整套 MD3 动态色**（从 `dynamicDarkColorScheme(context)` 取色，仅 API 31+）：
  - `background` / `onBackground`：正文区背景与文字（动态 background / onBackground）
  - `surface` / `onSurface`：顶栏、面板、加号底、菜单、工具栏、按钮（映射到动态 `surfaceContainerHigh`，与背景分层）
  - `surfaceVariant`：菜单格等填充（映射到动态 `surfaceContainerHighest`）
  - `onSurfaceVariant`、`outline`、`outlineVariant`、`error`、`secondary`、`tertiary` 等全部取动态值
  - 强调控件（加号/顶栏图标/工具栏文字/光标/选择柄/选区/滚动条三角/目录当前章节条/开关/滑块/字体选中/搜索高亮/热力图）继续用动态 `primary`
  - 硬编码中性色已替换：顶栏标题、菜单文字、菜单格底、工具栏底、滚动条底、目录标题、遮罩（`scrim`）等
- 开关：`设置 → 外观 → 动态取色`（默认开；`AppPreferences` key `dynamic_color_enabled`；主题通过 DataStore flow 实时切换）。
- 回退：Android 12 以下或开关关闭时使用固定深灰配色（`StillpageDarkColors`：background `#2A2A2A`、surface `#1F1F1F`、onBackground `#8D8D8D`、primary `#8FA6B8`）。
- 验证（2026-12-18，HONOR RMO-AN00 / Android 13，系统 `system_accent1_500=#4F79A8`）：
  - 编辑器：正文背景变深黑、文字亮白、顶栏 surfaceContainerHigh 灰紫、加号/图标/滚动条三角为动态主题蓝（`/tmp/md3-editor.png`）
  - 弹出菜单：surfaceContainerHigh 面板 + onBackground 文字 + primary 加号（`/tmp/md3-menu.png`）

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
