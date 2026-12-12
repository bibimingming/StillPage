# 架构与包结构

> 对应任务：SP-0201 建立基础包结构与模块边界。
> 当前阶段：P02 初期，只有一个 Android 模块与一个纯 JVM 领域模块，未拆分更多 Gradle 模块。

## 1. 分层与依赖方向

```
Presentation  →  Application  →  Domain
                     ↑
                    Data（实现 Application/Domain 定义的接口）
```

规则：

- **Domain** 不依赖 Android、Compose、Data 或任何平台 API。
- **Application** 编排用例，只依赖 Domain 与接口；不直接持有 Android UI。
- **Data** 实现文件、数据库、备份等存储；通过接口向上暴露，不反向依赖 UI。
- **Presentation**（Compose 页面、Activity、编辑器适配）只调用 Application/Data 的接口，不解析项目文件格式、不实现备份策略。

当前处于 P02 初期，Application 层尚未建立，原型页面暂时直接调用 Data 层。这是过渡状态，正式功能（作品库、编辑器、保存）实现前必须先引入 Application 层，不允许 UI 直接写文件或操作数据库。

## 2. 当前包结构

```
core/domain/                        纯 JVM 模块（无 Android 依赖）
└── com.stillpage.core.domain
    ├── ChapterId.kt                稳定章节 ID 值对象
    ├── ProjectMetadata.kt          元数据模型（format_version 等）
    └── ProjectMetadataCodec.kt     JSON 编解码 + 未知字段保留

androidApp/                         Android 模块
└── com.stillpage.app
    ├── MainActivity.kt             入口 Activity，仅承载原型页面切换
    ├── presentation/
    │   ├── theme/StillpageTheme.kt         深色主题
    │   └── prototype/                      技术验证原型页（非正式功能）
    │       ├── ProseTextFieldPrototype.kt  EditText 输入与长文本性能
    │       ├── SafPrototype.kt             SAF 目录与持久权限
    │       └── StoragePrototype.kt         Room / DataStore 验证
    └── data/
        ├── db/                      Room：章节索引、数据库单例
        └── prefs/                   DataStore：界面偏好
```

## 3. 各层职责

| 层 | 当前内容 | 后续规划 |
|---|---|---|
| Domain | 稳定 ID、元数据模型与编解码 | 作品/卷/章节实体、排序与编号规则、写作会话 |
| Application | 暂无 | 项目创建/打开、章节管理、保存协调、备份恢复 |
| Data | Room 索引、DataStore 偏好、SAF 原型 | TXT/Markdown 仓库、SAF 文件访问适配、备份存储 |
| Presentation | Compose 主题、原型页 | 作品库、编辑器、目录、设置 |

## 4. 依赖检查方式

- 编译命令：`./gradlew :androidApp:assembleDebug`
- 领域层不得出现 Android 引用：`grep -rn "android\." core/domain/src/main` 应无结果。
- 编译通过即说明模块依赖方向未被破坏（`core:domain` 未依赖 `androidApp`）。

## 5. 原型代码说明

`presentation/prototype/` 下的三个页面是 P01 技术验证的产物，不是产品功能：

- 它们不保存用户正文，不接入项目格式。
- 正式功能开发时，这些页面可以被替换或删除，不应被产品代码引用。
- 原型页面直接调用 Data 层属于验证便利，正式实现必须经过 Application 层。

## 6. 不做过早抽象

- 暂不拆分 `core:application`、`data:file` 等额外 Gradle 模块，保持单模块分包。
- 只有当真实需求（跨平台共享、构建时间、依赖冲突）出现时才拆模块。
- 不为「架构漂亮」增加空接口、空类或未使用的抽象。

## 7. 作品库索引的职责划分（SP-0301）

避免同一事实出现多个来源，明确三者的职责：

| 数据 | 位置 | 职责 | 是否权威 |
|---|---|---|---|
| 项目结构 | 各项目目录的 `project.json` | 项目/卷/章节 ID、标题、文件相对路径、排序 | **是** |
| 库索引 | 库根 `library.json` | `project_id`、目录名、最近打开时间 | 否，可重建缓存 |
| 运行时索引 | Room（`stillpage-index.db`） | 章节索引、统计与搜索缓存 | 否，可重建 |

规则：

1. **项目定位以 `project_id` 为准**：目录名只用于找到文件，改名后仍通过 `project.json` 的 `project_id` 识别。
2. **标题、字数不进入 `library.json`**：显示时读取 `project.json`，避免缓存与项目文件不一致。
3. **索引丢失可重建**：扫描库根下含 `project.json` 的目录，读取 `project_id` 与目录名重建；重建时按 `project_id` 保留上次的最近打开时间。
4. **重复 `project_id`**：重建时只保留第一条扫描结果，并记录异常，不因重复目录导致索引失败。
5. **删除或损坏 `library.json` / Room** 不应导致作品不可访问。

对应实现：`core/domain/Library.kt`（`Library`、`LibraryEntry`、`LibraryRebuilder`、`LibraryMapper`）。

## 8. 文件访问抽象（SP-0403）

所有项目文件操作通过平台无关接口进行，调用方不接触 URI 或绝对路径：

| 组件 | 位置 | 职责 |
|---|---|---|
| `ProjectFileAccess` | `core/domain` | 列目录、读、写、创建目录、删除、move、exists；路径为相对根字符串 |
| `FileCapabilities` | `core/domain` | 能力检测：`supportsRename`、`supportsAtomicReplace` |
| `FileAccessError` | `core/domain` | `NotFound / PermissionDenied / Unsupported / IoError` |
| `SafProjectFileAccess` | `androidApp/data/file` | Android SAF 实现，能力保守（move 返回 Unsupported） |
| `LibraryRootRepository.openFileAccess()` | `androidApp/data/library` | 由保存的库根 URI 创建接口实例，是 UI 获取文件访问的唯一入口 |

规则：

1. **路径一律相对库根**，例如 `星海之下/project.json`；接口签名中不出现 `Uri`、`File` 或绝对路径。
2. **能力检测优先于假设**：不支持的能力返回 `Unsupported`，不做静默降级；SAF 的 rename 未验证，标记为不支持。
3. **Adapter 只提供基础原语**：`.bak` 备份、读回校验等数据安全策略由调用方（Repository / Renamer）负责。
4. **MIME 必须与扩展名匹配**：用 `text/plain` 创建 `project.json` 会被提供者补成 `.txt`，Adapter 按扩展名推断 MIME。
5. 未来 Linux 桌面使用 Java NIO 实现同一接口，UI 与用例无需修改。
