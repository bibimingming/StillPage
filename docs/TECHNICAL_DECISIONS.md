# 技术决策记录（P01 技术预研结论）

> 注：本文件为阶段性历史记录；最新功能与状态以 `docs/development/PROGRESS.md` 为准。

> 版本：1.0（2026-12-11）
> 依据：SP-0101 ~ SP-0106 的真机与单元测试证据，详见 `docs/development/evidence/` 与本文末尾的证据索引。
> 状态标记：**已冻结** = 有实测依据，正式实现沿用；**待验证** = 未实测，不得当作通过；**未决** = 产品决策未定，不得由 AI 自行拍板。

## 1. 决策总表

| 领域 | 决策 | 依据 | 状态 |
|---|---|---|---|
| 语言 | Kotlin 2.3.21 | 全量构建与单元测试通过 | 已冻结 |
| 构建 | Gradle 8.14 + AGP 8.13.2 + JDK 17 | 官方兼容表；构建验证 | 已冻结 |
| compileSdk / targetSdk | 36 | AGP 8.13 支持上限 36.1 | 已冻结 |
| minSdk | 26 | 当前技术假设，非产品确认 | 未决 |
| UI 外壳 | Jetpack Compose（BOM 2025.12.01，ui 1.10.0 + material3 1.4.0） | SP-0101 主题实验与真机渲染 | 已冻结 |
| 正文编辑器 | 原生 `EditText`，经 Compose `AndroidView` 嵌入 | SP-0102 中文输入法真机验证 | 已冻结 |
| 长文本能力 | 100 万字符可加载与滚动，滚动 0 janky；输入体感正常 | SP-0103 `gfxinfo` 与用户实测 | 已冻结（原型规模） |
| 文件访问 | SAF `ACTION_OPEN_DOCUMENT_TREE` + 持久 URI 权限 + document URI 操作 | SP-0104 真机重启后读写 | 已冻结 |
| 元数据格式 | JSON + `kotlinx.serialization 1.13.0`；`format_version` 用 snake_case；未知字段必须保留 | SP-0105 单元测试 | 已冻结（schema 待 SP-0401） |
| 数据库 | Room 2.8.5 + KSP 2.3.15；只存索引、统计与缓存，不存正文 | SP-0106 真机读写与持久化 | 已冻结 |
| 偏好存储 | DataStore Preferences 1.3.0 | SP-0106 真机读写 | 已冻结 |
| 主题 | 深色 Material3，当前固定深色不跟随系统 | SP-0101 深/浅系统模式真机验证 | 已冻结（浅色主题未决） |
| 模块结构 | `core:domain` 纯 JVM + `androidApp` | 构建与测试通过 | 已冻结（P02 扩展） |

## 2. 关键结论与依据

### 2.1 Compose 接入

- 最新 Compose BOM `2026.12.00` 解析出的 ui 1.13.1 / material3 1.5.0 / core-ktx 1.19.0 **要求 AGP 9.1.0+**，与当前 AGP 8.13.2 不兼容。
- 采用 BOM `2025.12.01`（ui 1.10.0、material3 1.4.0、activity-compose 1.10.1），构建与真机渲染通过。
- 结论：**不升级 AGP**，锁定当前组合；未来升级 AGP 9.x 需要单独评估 Gradle 9.6 与 compileSdk 37。

### 2.2 中文输入与编辑器路线

- `EditText` 嵌入 Compose 后，键盘弹出、焦点、拼音组合输入、候选显示、中英文与大小写切换、光标、复制粘贴、删除在真机上可用。
- 未验证：选区拖动、撤销重做、切后台恢复、百度输入法。
- 结论：编辑器路线继续采用「Compose 外壳 + 原生 EditText 正文」，不采用 Compose `TextField` 作为正文编辑器。

### 2.3 长文本性能

- 100 万字符滚动：0 janky，99th 帧 11 ms。
- 输入帧数据在 10 万 / 50 万 / 100 万规模下接近（19%–26% janky），**不随文本长度恶化**，主要来自 adb 高频注入与键盘动画。
- 用户体感：无延迟卡顿。
- 未验证：长时间输入、内存/GC、大段粘贴、分页/分段加载需求。

### 2.4 SAF

- 目录选择、持久权限、列目录、写入、读取、进程重启后访问均通过。
- 关键坑：`DocumentsContract.createDocument()` 的 parent 必须是 **document URI**，不能直接传 tree URI。
- 未验证：权限撤销场景、第三方 DocumentProvider、原子替换与重命名能力。

### 2.5 元数据序列化

- 往返、未知字段保留、缺字段异常、非法 JSON、空章节五类用例通过。
- 关键约束：`format_version` 必须 snake_case（`@SerialName`）；未知字段默认被丢弃，需手动分离与合并。
- 未完成：正式 schema 与迁移策略（SP-0401）。

### 2.6 Room 与 DataStore

- Room 2.8.5 + KSP 2.3.15 + DataStore 1.3.0 编译通过；真机写入读取、重启后数据仍在。
- 关键约束：KSP 版本独立于 Kotlin；Room 正式实现必须开启 schema 导出。
- 未验证：并发写入、数据库损坏恢复、升级迁移、instrumentation 测试。

## 3. 风险清单

| 等级 | 风险 | 现状 | 应对 |
|---|---|---|---|
| P1 | 正文保存链路尚未实现 | 未开始 | P06 按规范实现安全写入、备份、恢复 |
| P1 | 项目格式未冻结 | 未开始 | SP-0401 冻结 schema 与迁移 |
| P2 | KSP 版本与 Kotlin 升级耦合 | 已锁定 2.3.15 | 升级 Kotlin 时同步确认 KSP |
| P2 | Room schema 未导出 | 原型 `exportSchema=false` | 正式实现开启并纳入版本管理 |
| P2 | SAF 原子替换能力未知 | 未验证 | 保存层按能力检测设计 |
| P2 | 权限撤销场景未实测 | 错误路径已实现 | 后续补测 |
| P2 | 第三方 provider 未测 | 未验证 | 跨平台迁移任务覆盖 |
| P2 | 未做 instrumentation 测试 | 只有真机手动验证 | 数据层引入时补 |
| P3 | APK 体积增长（12 MB） | 调试包 | 发布前评估 R8 与资源裁剪 |
| P3 | 设备可用存储 8.5 GB | 测试环境 | 测试时注意空间 |

## 4. 被否决或暂缓的方案

| 方案 | 原因 |
|---|---|
| 升级 AGP 9.1 + Compose BOM 2026.12 | 需 Gradle 9.6 + compileSdk 37，超出 P01 范围，风险与收益不匹配 |
| 用 Compose `TextField` 作为正文编辑器 | 规范要求先验证原生 EditText；其中文输入与长文本行为未证明优于 EditText |
| 正文存入数据库 | 违反规范 11.3「正文必须是 TXT/Markdown 文件」 |
| 云同步、账号、AI 续写 | 产品规范明确不做 |
| 引入 Robolectric 做 DAO 测试 | 会增加较重依赖，P01 阶段以真机手动验证替代，后续评估 |

## 5. 未决事项（UNDECIDED，需用户决策）

1. 是否支持浅色主题；是否跟随系统或按时间切换。
2. minSdk 最终值（当前 26 为假设）。
3. 正文字体、字号、行距、段距、缩进、边距的默认值与可调范围。
4. 项目格式字段名、默认值与 `format_version` 初值（SP-0401）。
5. 自动备份的保留数量、频率与空间上限。
6. 手动快照是否支持整部作品与单章节两种范围。
7. Markdown 是否与 TXT 同为首发正文格式。
8. 桌面端编辑器技术路线（Compose Desktop 未评估）。
9. 大段粘贴与超长文本的内存策略（是否需要分段加载）。

## 6. 证据索引

| 任务 | 证据 |
|---|---|
| SP-0101 | 主题实验截图（`research/evidence/SP-0101-*.png`）、`docs/design/TOKENS.md` |
| SP-0102 | `docs/development/evidence/SP-0102-验证记录.md` |
| SP-0103 | `docs/development/evidence/SP-0103-性能记录.md` |
| SP-0104 | `docs/development/evidence/SP-0104-SAF验证记录.md` |
| SP-0105 | `docs/development/evidence/SP-0105-序列化记录.md` |
| SP-0106 | `docs/development/evidence/SP-0106-存储记录.md` |

## 7. 复现命令

```bash
export JAVA_HOME="<你的 JDK 17 目录>"
export PATH="$JAVA_HOME/bin:$PATH"

./gradlew :core:domain:test          # 领域层与序列化测试（10 个）
./gradlew :androidApp:assembleDebug  # Android 构建
```
