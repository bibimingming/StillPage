# 架构与包结构

> 反映当前实现（v1.0.1）。历史规划见 `docs/PRODUCT_ARCHITECTURE.md` 与 `docs/TECHNICAL_DECISIONS.md`。

## 1. 模块

| 模块 | 说明 |
|---|---|
| `:core:domain` | 纯 Kotlin/JVM 领域层，**不依赖 Android 或 Compose**；单元测试位于此处 |
| `:androidApp` | Android 应用（Jetpack Compose + Material 3，minSdk 26） |

除 `core/domain` 外不拆分更多 Gradle 模块，避免过度抽象。

## 2. 分层与依赖方向

```
Presentation（Compose 页面/主题/导航）
    ├── core/domain（用例与领域模型）
    └── androidApp/data（SAF 文件访问、DataStore 偏好、导入字体、书库扫描与项目操作）
```

- `core/domain`：项目元数据与编解码、章节仓库、保存协调、备份/快照/恢复、搜索、字数、编辑器偏好、文本整理、朗读分句、自动缩进等纯逻辑。
- `androidApp/data`：
  - `file/`：SAF 文件访问与错误映射（`SafProjectFileAccess`）。
  - `prefs/`：`AppPreferences`（DataStore：编辑器偏好、外观、目录缓存、稿纸、自定义分隔等）。
  - `fonts/`：`ImportedFonts`（导入字体存入应用私有目录，仅正文使用）。
  - `library/`：`ProjectCreator` / `ProjectRenamer` / `ProjectDeleter` / `LibraryScanner` / `OpenProjectUseCase` / `BookDataStatusScanner` / `ProjectMetadataRepository`。
- `androidApp/presentation`：主题、导航、首页、书库、编辑器、设置、统计、快照、组件。
- **页面直接组合 core/domain 用例与 data 仓库**；早期规划中的独立 Application 层没有建立（这是有意的取舍：避免巨型抽象与多余模块）。
- 不使用数据库：正文以 TXT 文件为唯一权威；索引/字数/目录为内存与 DataStore 缓存；早期 Room 原型已移除。
- 文件读写与耗时操作异步执行（IO 线程），不阻塞主线程。

## 3. 数据与存储

- 项目格式（`project.json`、`chapters/<id>.txt`、`backups/`、`format_version` 等）见 `docs/DATA_FORMAT_SPEC.md`。
- 小说库位于用户通过 SAF 选择的目录；应用卸载不删除小说库。
- 应用私有存储只保存：偏好（DataStore）、缓存、导入字体、稿纸/自定义分隔等轻量状态。
- 保存链路：输入防抖快速保存（普通输入 150ms）+ 完整安全保存；离开编辑器/切章前保存；外部修改冲突保护；自动备份（按章）；手动快照与恢复前保护/校验；全书替换前自动快照。

## 4. 编辑器

- 正文：Compose **state-based `BasicTextField`**（`TextFieldState`），系统光标透明、工具栏透明；自绘光标/选择柄/搜索高亮/朗读灰块，选择高亮为屏幕级覆盖层（仅绘制可见行）。
- 排版：字号、行距、边距、内置宋体/系统黑体、导入字体（仅正文）；新段回车自动缩进与新章初始缩进；导入 TXT 首段缩进保留。
- 目录：章节/卷折叠、拖拽排序、字数/摘要、最后编辑时间显示开关、当前章节指示。
- 工具菜单：搜索（分组、可展开）、替换（本章/全书、确认、进度、快照保护）、整理（`TextFormatter`）、稿纸、场景分隔线（预设+自定义列表）、朗读（系统 TTS + `SpeechSegmenter` 逐句、灰块跟踪、暂停/继续）。
- 性能：高频输入路径节流（字数/目录/光标字数延迟计算）；滚动条/选择手柄/选择高亮为独立子组件或屏幕级层，避免整页重组；具体见 `CHANGELOG.md` 与提交记录。

## 5. 主题与设计 Token

- 默认：固定暗色经典配色；可在设置→外观开启动态取色（Android 12+ 完整 MD3 动态色；低版本自动回退固定配色）。
- 强调色/图标/控件使用 `LocalStillpageAccent` 固定 token；正文保持中性深灰。
- 颜色/字体/间距见 `docs/design/TOKENS.md`；内置字体为 Noto Serif SC 子集（OFL 1.1，见 `THIRD_PARTY_NOTICES.md`）。

## 6. 测试与验证

- `./gradlew :core:domain:test`：256 个单元测试（38 个测试类）通过。
- `./gradlew :androidApp:assembleDebug` / `assembleRelease`；CI 见 `.github/workflows/android.yml`。
- 真机人工验证；详见 `docs/TESTING.md`。

## 7. 约束（摘要）

- `core/domain` 不得出现 `android.*` 引用。
- 不把正文仅存入数据库（当前无数据库）；不吞保存错误、不假成功。
- 不静默覆盖外部修改；恢复前先保护当前版本，校验失败不得恢复。
- 自动备份与手动快照是两种功能，不能互相替代。
- 不加入 AI 续写、账号、云服务、广告、社交等功能。
