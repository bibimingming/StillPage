# 静页（Stillpage）

<p>
  <img src="docs/assets/icon.png" width="88" align="right" alt="静页图标" />
</p>

> 极简、沉浸式长小说写作软件，你所想的，在这里实现。

本地优先、专注长篇小说创作：正文以普通 UTF-8 TXT 文件保存在你选择的小说库目录中，
核心写作功能离线可用，不依赖账号、云服务或联网激活。深色、极简、低干扰，正文始终是界面中心。

当前版本：**1.0.0**（Android，minSdk 26 / targetSdk 36）

> **灵感来源**：静页的界面风格与写作体验灵感来源于 **[纯纯写作（Pure Writer）](https://writer.drakeet.com/)**，感谢它带来的启发。静页是独立实现的开源项目，未使用纯纯写作的代码或素材，与纯纯写作无关联。

**详细介绍、功能说明与全套界面截图：[docs/INTRODUCTION.md](docs/INTRODUCTION.md)　·　完整功能清单：[docs/FEATURES.md](docs/FEATURES.md)**

## 截图

| 编辑器 | 工具菜单 | 目录 |
|---|---|---|
| ![编辑器](docs/screenshots/editor.png) | ![工具菜单](docs/screenshots/tools.png) | ![目录](docs/screenshots/catalog.png) |

| 整理 | 朗读 | 设置 |
|---|---|---|
| ![整理](docs/screenshots/format.png) | ![朗读](docs/screenshots/read.png) | ![设置](docs/screenshots/settings.png) |

| 外观 | 字体 | 关于 |
|---|---|---|
| ![外观](docs/screenshots/appearance.png) | ![字体](docs/screenshots/font.png) | ![关于](docs/screenshots/about.png) |

> 截图来自测试书「星海之下」的示例章节（虚构演示文字），不是任何真实作品。

## 功能

- **编辑器**：自绘光标/选择柄、撤销、滚动条、底部工具栏（撤销/双引号/直角引号/复制/粘贴）、目录（章节/卷、折叠、拖拽排序）、阅读位置记忆
- **保存与数据安全**：防抖自动保存、离开/切章前保存、外部修改冲突保护、安全写入、自动备份（按章）、手动快照、恢复前保护与校验
- **搜索与替换**：全书/本章搜索（按章节分组、可展开）、替换（本章/全书、确认弹窗、进度条、替换前自动快照、单条替换）
- **工具菜单**：搜索、替换、整理（自动排版/段首缩进/取消段首空格/段间空行/取消段间空行/清理行尾空白）、稿纸、场景分隔线（预设 + 自定义列表）、朗读（系统 TTS 逐句朗读、灰色块跟踪、自动滚动、暂停/继续）；**横向滑动第 4 列 → 导出**
- **导入与导出**：书库导入 TXT（自动分章、保留首段缩进、失败回滚）；编辑器顶栏 **⋮ 工具菜单 → 横向滑动到第 4 列「导出」** → 导出整本 TXT（章节名样式可选，导出前自动保存当前章）
- **排版**：字号/行距/边距（设置中拖动滑块实时预览正文）、内置宋体/黑体、导入自定义字体（.ttf/.otf/.ttc，正文切换，可删除）、回车自动缩进（新段与空章）
- **界面**：五大分类设置（字体/编辑器/外观/存储/关于）、动态取色（完整 MD3 动态色，Android 12+，可关闭回退经典固定配色）、书库/统计/快照/关于页
- **数据归属**：正文保存在用户选择的 SAF 小说库目录（`<书名>/project.json`、`chapters/<id>.txt`、`backups/`），应用卸载不会删除小说库；应用私有目录仅保存偏好、缓存与导入字体

## 快速开始

环境要求：JDK 17、Android SDK（compileSdk 36 / build-tools 36）、Gradle Wrapper 自带。

```bash
# 1. 配置本机 Android SDK（local.properties 不入库）
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
# 或者使用环境变量 ANDROID_HOME

# 2. 运行领域层单元测试
./gradlew :core:domain:test

# 3. 构建 Debug APK
./gradlew :androidApp:assembleDebug
# 产物：androidApp/build/outputs/apk/debug/androidApp-debug.apk

# 4. 构建 Release APK（未配置正式签名时退回 debug 签名，仅供本地验证）
./gradlew :androidApp:assembleRelease
```

### 正式发布签名

复制 `signing.properties.example` 为 `signing.properties`（已在 `.gitignore` 中，切勿提交）并填写 keystore 信息：

```
storeFile=release.keystore
storePassword=******
keyAlias=stillpage
keyPassword=******
```

## 项目结构

```text
stillpage/
├── core/domain/                 纯 Kotlin 领域层（不依赖 Android）
│   └── src/main/...             项目格式、章节仓库、保存/冲突/快照、搜索、字数、文本整理、朗读分句…
├── androidApp/                  Android 应用（Jetpack Compose + Material 3）
│   └── src/main/...             SAF 文件访问、DataStore 偏好、编辑器/书库/设置/统计/快照
├── docs/
│   ├── INTRODUCTION.md          详细介绍（功能/截图/上手/隐私/路线图）
│   ├── screenshots/             界面截图
│   ├── assets/icon.png          应用图标
│   ├── PRODUCT_ARCHITECTURE.md  产品与工程规范（含早期规划）
│   ├── ARCHITECTURE.md          技术架构与包结构
│   ├── DATA_FORMAT_SPEC.md      项目文件格式规范
│   ├── design/TOKENS.md         设计 Token（颜色 / 字体 / 动态取色）
│   ├── TESTING.md               测试与本地验证说明
│   ├── TOOLCHAIN.md             构建工具链与版本
│   ├── TECHNICAL_DECISIONS.md   技术预研与决策记录（历史）
│   └── licenses/                第三方许可（Noto Serif SC / OFL）
├── gradle/libs.versions.toml    依赖版本集中管理
└── .github/workflows/           持续集成（领域测试 + Debug 构建）
```

## 文档

| 文档 | 内容 |
|---|---|
| [docs/INTRODUCTION.md](docs/INTRODUCTION.md) | **详细介绍**：功能详解、截图、快速上手、数据隐私、路线图 |
| [docs/FEATURES.md](docs/FEATURES.md) | **功能清单**：全部已实现功能的完整清单（含快捷操作、限制、未实现项） |
| [docs/PRODUCT_ARCHITECTURE.md](docs/PRODUCT_ARCHITECTURE.md) | 产品定位、功能范围、数据格式原则 |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | 分层与技术架构 |
| [docs/DATA_FORMAT_SPEC.md](docs/DATA_FORMAT_SPEC.md) | 项目文件格式 v1（`format_version`、目录结构、迁移规则） |
| [docs/design/TOKENS.md](docs/design/TOKENS.md) | 颜色/字体 Token、动态取色策略 |
| [docs/TESTING.md](docs/TESTING.md) | 测试分层、命令与验证记录 |
| [docs/TOOLCHAIN.md](docs/TOOLCHAIN.md) | 构建工具链与版本 |
| [docs/TECHNICAL_DECISIONS.md](docs/TECHNICAL_DECISIONS.md) | 技术预研与决策记录（历史） |
| [CHANGELOG.md](CHANGELOG.md) | 版本更新日志 |
| [CONTRIBUTING.md](CONTRIBUTING.md) | 贡献指南 |

> 说明：开发过程中的任务书、进度与验证记录保存在本地，**未随公开仓库发布**；仓库不包含任何用户小说正文。

## 隐私

- 应用不申请网络权限，不收集、不上传任何数据；没有账号、统计埋点或云服务
- 小说库目录由用户通过系统文件选择器（SAF）授权；卸载应用不会删除小说库
- 应用私有数据（DataStore 偏好、目录/字数缓存、导入字体）在清除数据或卸载时清除
- 导入的原字体文件不会被修改；内置字体为 Noto Serif SC 子集，许可见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)

## 已知限制

- 已导入的旧书籍若首段缩进丢失，需重新导入原 TXT（新导入会保留首段缩进）
- 朗读依赖设备系统的 TTS 中文语音包；不可用时会提示或回退系统默认语言
- 动态取色仅 Android 12+，低版本回退经典固定配色
- 「关于 → 检查更新」未接入在线更新（离线应用）；项目地址待补充
- 撤销重做尚在完善中（当前支持撤销）；今日字数统计口径待确认
- 大项目性能基准、多机型/低版本兼容与生命周期验收仍在进行

## 许可

- 项目代码：[MIT License](LICENSE)
- 第三方组件：见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)（内置 Noto Serif SC 字体按 SIL OFL 1.1 授权）

## 开发者

bibimingming · DeepSeek · ChatGPT

---

「文字，超脱飞扬」
