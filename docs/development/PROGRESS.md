# 静页开发进度跟踪

> 状态由真实验收结果驱动；不根据 AI 的口头声称自动勾选。

## 当前焦点
- 当前阶段：P00–P08 已完成；P09 进行中（质量加固、发布收尾）
- 当前任务：P09 收尾（发布配置、回归验收、性能与生命周期验收）
- 最近完成：用户追加功能（2026-12-18 ~ 12-19，见文末清单）；GitHub 发布前收尾（2026-12-19）
- 阻塞事项：无
- 最近更新：2026-12-19

## 状态定义
- `NOT_STARTED`：未开始
- `IN_PROGRESS`：进行中
- `BLOCKED`：被依赖/决策/环境阻塞
- `REVIEW`：实现完成，等待审查/验收
- `DONE`：证据齐全且验收通过
- `DEFERRED`：用户明确延期

## 任务状态

### P00 · 项目接入与基线勘察（已完成）
- [x] SP-0001 — DONE — 建立仓库与目录基线
  - 证据：Git 仓库已建立（首个提交 `6601157`）；`.gitignore` 覆盖 `.gradle/`、`build/`、`local.properties`、`research/`、`.kotlin/`；`git ls-files` 无密钥、签名或小说数据；README 与目录说明见根 `README.md`。
- [x] SP-0002 — DONE — 接入 DeepSeek Harness 与 Skill
  - 证据：`.dsh/skills/SKILL.md` 已安装并在本会话通过 skill 工具加载；`AGENTS.md` 作为工作区指令注入；加载方式与复述记录见 `docs/development/HARNESS_SETUP.md`。
- [x] SP-0003 — DONE — 建立 AGENTS.md 项目规则
  - 证据：`AGENTS.md` 含产品定位、10 条数据安全红线、分层边界、开发流程、Git 约束、规则来源与更新策略；与 `SKILL.md` 为摘要引用关系，未复制出冲突规则。
- [x] SP-0004 — DONE — 建立 Android 空工程并记录工具链
  - 证据：Gradle 8.14 / AGP 8.13.2 / Kotlin 2.3.21 / compileSdk 36；`./gradlew :core:domain:test` 5 个测试 0 失败；`assembleDebug` 产出 853 KB APK；真机 HONOR 真机（Android 13）安装成功、冷启动 416 ms、无崩溃日志；版本记录见 `docs/TOOLCHAIN.md`。

### P01 · 关键技术预研与风险验证（已完成）
- [x] SP-0101 — DONE — 验证 Compose 基础页面与主题
  - 证据：Compose BOM 2025.12.01（ui 1.10.0 + material3 1.4.0）与 activity-compose 1.10.1 接入；`assembleDebug` BUILD SUCCESSFUL；真机 HONOR 真机 冷启动 1091 ms、无崩溃；系统深色与浅色模式下均保持深色；字体缩放 1.3× / 0.85× 布局稳定；Token 初稿见 `docs/design/TOKENS.md`。
- [x] SP-0102 — DONE — 验证 EditText 中文输入与 IME
  - 证据：Compose `AndroidView` 内嵌原生 EditText 原型；真机 HONOR 真机 / Android 13 / 搜狗输入法验证拼音组合输入、候选显示、中英文切换、大小写、光标、复制粘贴、删除均正常；记录见 `docs/development/evidence/SP-0102-验证记录.md`。未验证：选区拖动、撤销重做、切后台、百度输入法。
- [x] SP-0103 — DONE — 验证长文本编辑性能
  - 证据：合成文本 10 万/50 万/100 万字符；100 万滚动 0 janky、99th 11 ms；输入帧数据与文本长度无关；用户体感无延迟卡顿；记录见 `docs/development/evidence/SP-0103-性能记录.md`。
- [x] SP-0104 — DONE — 验证 SAF 目录选择与持久权限
  - 证据：选择目录、持久权限、列目录、写入、读取、重启后列目录与写入均成功；`createDocument` 误传 tree URI 的 bug 已修复；记录见 `docs/development/evidence/SP-0104-SAF验证记录.md`。未验证：权限撤销场景、第三方 DocumentProvider。
- [x] SP-0105 — DONE — 验证项目元数据序列化
  - 证据：kotlinx.serialization 1.13.0；5 个序列化用例（往返、未知字段保留、缺字段、非法 JSON、空章节）全部通过；`format_version` 字段名问题与 prettyPrint 问题已修正；记录见 `docs/development/evidence/SP-0105-序列化记录.md`。
- [x] SP-0106 — DONE — 验证 Room 与 DataStore 基础接入
  - 证据：Room 2.8.5 + KSP 2.3.15 + DataStore 1.3.0 编译通过；真机验证 Room 写入读取、重启后 count=2、DataStore last=chapter-42；记录见 `docs/development/evidence/SP-0106-存储记录.md`。
- [x] SP-0107 — DONE — 完成技术预研结论与路线冻结
  - 证据：`docs/TECHNICAL_DECISIONS.md` 汇总 6 项 Spike 结论、风险清单、被否决方案与未决事项；每项技术选择均有实测依据或明确标注待验证。

### P02 · 应用骨架与领域基础（已完成）
- [x] SP-0201 — DONE — 建立基础包结构与模块边界
  - 证据：原型与主题代码收敛到 `presentation/`，Data 层保留 `data/db`、`data/prefs`；`core:domain` 无 Android 引用（grep 验证）；包结构与依赖方向见 `docs/ARCHITECTURE.md`。
- [x] SP-0202 — DONE — 建立主题、排版与基础组件
  - 证据：颜色/排版/间距 token 进入 StillpageTheme；ComponentsPreview 展示标题、正文、辅助信息、按钮、输入框、错误态；真机验证竖屏、1.3 倍字体、横屏；1.3 倍字体下标签换行问题已修复；记录见 `docs/development/evidence/SP-0202-主题组件记录.md`。
- [x] SP-0203 — DONE — 建立导航与空白页面骨架
  - 证据：library/editor/works/prototype 四个路由；按钮与系统返回键均可往返；编辑器默认纯净画布、目录按需呼出；导航库降级到 2.9.8 以兼容 AGP 8.13；记录见 `docs/development/evidence/SP-0203-导航记录.md`。
- [x] SP-0204 — DONE — 定义 Domain 基础模型
  - 证据：ProjectId/VolumeId/ChapterId、Volume/Chapter/Project 与不变量；排序规则明确；8 个模型测试通过（领域层共 18 个测试）；验收时补测「重复章节 ID」缺口；记录见 `docs/development/evidence/SP-0204-领域模型记录.md`。
- [x] SP-0205 — DONE — 建立测试基线与 CI 可执行命令
  - 证据：`docs/TESTING.md` 记录测试分层、命令清单（来自 `tasks --all` 实际输出）与运行记录；`:core:domain:test` 18 个用例通过；`:androidApp:testDebugUnitTest` 可执行但无测试源码。
- [x] SP-0401 — DONE — 冻结项目文件格式 v1
  - 证据：`docs/DATA_FORMAT_SPEC.md` 定义目录结构、library/project schema、章节文件命名、备份结构、format_version 与迁移规则、未知字段策略；`docs/format-example/` 提供完整示例项目；模型与编解码升级到 v1 并保留嵌套未知字段；21 个领域测试通过。

### P03 · 作品库与小说项目生命周期（已完成）
- [x] SP-0301 — DONE — 设计作品库索引模型
  - 证据：`Library`/`LibraryEntry`/`LibraryRebuilder`/`LibraryMapper`；按 project_id 定位与重建（去重、保留打开时间）；7 个用例通过（领域层共 28 个测试）；职责划分见 `docs/ARCHITECTURE.md` 第 7 节。
- [x] SP-0302 — DONE — 实现小说总目录选择与记忆
  - 证据：`LibraryRootRepository` + `AppPreferences.library_root_uri`；真机选择目录、持久授权、重启后恢复显示；失效提示与重新选择入口已实现（撤权未实测）。
- [x] SP-0303 — DONE — 实现作品库列表读取
  - 证据：`LibraryScanner` 扫描 SAF 库根解析 project.json；列表显示标题与更新时间；空库、损坏项目（跳过并提示原因）均已真机验证；5 个解析用例通过（领域层共 33 个测试）；目录不可用未实测。
- [x] SP-0304 — DONE — 实现创建小说项目
  - 证据：`ProjectName` 校验 + `ProjectCreator` 创建目录与 project.json（失败回滚删除目录）；真机验证正常创建、空名称、含斜杠、重启持久；同名目录由 SAF 自动追加后缀（符合格式规范）；5 个名称校验用例通过（领域层共 38 个测试）。
- [x] SP-0305 — DONE — 实现打开与最近作品状态
  - 证据：`LibraryProjectLookup` + `OpenProjectUseCase` 按稳定 ID 打开；编辑器显示真实标题；「最近打开」记录与标记；真机验证点击打开、快速退出、重启保留；3 个查找用例通过（领域层共 41 个测试）。
- [x] SP-0306 — DONE — 实现重命名与安全删除项目
  - 证据：`ProjectRenamer` 只改标题（.bak 备份 + 读回校验 + 失败保留）；`ProjectDeleter` 永久删除；删除对话框勾选确认；真机验证重命名、空标题拒绝、勾选删除、重启一致；记录见 `docs/development/evidence/SP-0306-重命名删除记录.md`。

### P04 · 项目文件格式与文件访问（已完成）
- [x] SP-0402 — DONE — 实现 Project Metadata Repository
  - 证据：`ProjectMetadataResult`（5 类错误）、`ProjectMetadataParser`、`ProjectMetadataMapper`（处理两套模型映射的技术债）、`ProjectMetadataRepository`（.bak + 读回校验）；51 个领域测试通过；真机读取与写回验证；记录见 `docs/development/evidence/SP-0402-元数据仓库记录.md`。
- [x] SP-0403 — DONE — 实现平台文件访问抽象与 SAF Adapter
  - 证据：`ProjectFileAccess` 接口 + `SafProjectFileAccess`；6 个 data 类与 3 个 UI 文件迁移到接口；修复 MIME 导致 `project.json.txt` 的缺陷；删除被取代的 `SafLibraryDocuments`；架构文档第 8 节；真机回归（扫描/创建/重命名/删除/打开/元数据）通过。
- [x] SP-0404 — DONE — 实现章节正文 TXT/Markdown 仓库
  - 证据：`ChapterTextCodec`（UTF-8 无 BOM、严格解码、BOM 去除）、`ChapterContentRepository`（稳定 ID 路径）、`ProjectFileAccess.readBytes`；67 个领域测试通过；真机读取「星海之下 · 第一章 雨夜」成功；记录见 `docs/development/evidence/SP-0404-章节仓库记录.md`。
- [x] SP-0405 — DONE — 实现项目结构校验与缺失文件诊断
  - 证据：`ProjectIssue`（8 类）+ `ProjectValidator`（只读诊断）；76 个领域测试通过；真机用构造夹具诊断出孤立文件与缺失正文；记录见 `docs/development/evidence/SP-0405-结构诊断记录.md`。

### P05 · 正文编辑器（已完成）
- [x] SP-0501 — DONE — 建立 EditorScreen 与 EditText 容器
  - 证据：`EditorHost`（AndroidView + EditText，factory 只设置一次文本）、`EditorScreen` 读取第一章正文；真机验证正文显示、输入、重组后文字与光标保留、未写入文件；记录见 `docs/development/evidence/SP-0501-编辑器记录.md`。
- [x] SP-0502 — DONE — 建立编辑状态与单向数据流
  - 证据：`EditorState`/`EditorEvent`/`reduceEditorState`（六态、Dirty 时忽略外部加载）；底栏状态标记；86 个领域测试通过；真机验证「已保存 → 未保存 → 已保存」与重组保持；记录见 `docs/development/evidence/SP-0502-编辑状态记录.md`。
- [x] SP-0503 — DONE — 实现编辑器排版设置
  - 证据：`EditorPreferences`（字号/行距/边距/字体，范围夹紧）、DataStore 持久化、设置覆盖层；`EditorHost` 只调 `setTextSize` 等显示属性，不调 `setText`；91 个领域测试通过；真机验证字号 17→22、正文不变、重启持久化；记录见 `docs/development/evidence/SP-0503-排版设置记录.md`。
- [x] SP-0504 — DONE — 实现章节光标与滚动位置记忆
  - 证据：`EditorPosition`（裁剪）、DataStore 按 chapter_id 保存、`EditorHost` 恢复与 `PositionAwareEditText` 上报；97 个领域测试通过；真机验证位置保存 `36,0`、外部改短不崩溃；记录见 `docs/development/evidence/SP-0504-位置记忆记录.md`。
- [x] SP-0505 — DONE — 实现编辑器基础快捷交互
  - 证据：`EditorExperience`（打字机/全屏/常亮）+ DataStore 持久化；全屏隐藏顶栏底栏、系统返回退出全屏、`FLAG_KEEP_SCREEN_ON` 生效/清除；100 个领域测试通过；真机验证全屏、返回退出、常亮 flag、重启持久化；记录见 `docs/development/evidence/SP-0505-快捷交互记录.md`。

### P06 · 保存、恢复与版本保护（已完成）
- [x] SP-0601 — DONE — 实现单文档串行保存协调器
  - 证据：`SaveCoordinator`（Mutex 串行化）+ `SaveResult`；106 个领域测试通过（并发不交错、失败保持 Dirty）；记录见 `docs/development/evidence/SP-0601-保存协调记录.md`。
- [x] SP-0602 — DONE — 实现安全写入与失败恢复
  - 证据：`SafeWriteStrategy`（按能力分支：原子替换 / 备份副本 + 覆盖写 + 校验）；`ChapterContentRepository` 接入；114 个领域测试通过（8 个故障注入用例）；记录见 `docs/development/evidence/SP-0602-安全写入记录.md`。
- [x] SP-0603 — DONE — 实现自动保存触发策略
  - 证据：`AutoSaveController`（500ms 防抖 + flush）、`EditorScreen` 接入返回/ON_PAUSE 保存；120 个领域测试通过；真机验证自动保存与切后台保存；调试中修复 SAF `.tmp` 命名与保存上下文缺失两个真实缺陷；记录见 `docs/development/evidence/SP-0603-自动保存记录.md`。
- [x] SP-0604 — DONE — 实现自动备份保留策略
  - 证据：`AutoBackupService`（`backups/automatic/<id>/<timestamp>.txt`，数量 10 份/空间 50MB 上限）；保存成功后触发、失败只记日志；126 个领域测试通过；真机生成 3 个备份并验证目录结构；记录见 `docs/development/evidence/SP-0604-自动备份记录.md`。
- [x] SP-0605 — DONE — 实现手动快照及备注
  - 证据：`SnapshotRepository`（项目级快照 + `snapshot.json` 备注）、编辑器快照覆盖层；132 个领域测试通过；真机创建快照并验证目录结构；记录见 `docs/development/evidence/SP-0605-手动快照记录.md`。
- [x] SP-0606 — DONE — 实现快照恢复与恢复前保护
  - 证据：`RestoreUseCase`（校验 → 保护副本 → 完整替换 → 回滚）+ 恢复确认对话框；138 个领域测试通过；真机验证成功恢复、保护副本、损坏快照拒绝；记录见 `docs/development/evidence/SP-0606-快照恢复记录.md`。
- [x] SP-0607 — DONE — 实现外部修改检测与冲突保护
  - 证据：`FileFingerprint`（SHA-256）+ `EditorState` 的 `Conflict` 状态；保存前指纹检测、冲突对话框（重新加载外部版本/保留我的版本）；144 个领域测试通过；真机验证两种选择；记录见 `docs/development/evidence/SP-0607-冲突保护记录.md`。

### P07 · 卷章管理（已完成）
- [x] SP-0701 — DONE — 实现卷与章节 CRUD
  - 证据：`ChapterManager`（创建/重命名/复制/删除卷章）+ 目录真实 UI；152 个领域测试通过；真机验证创建/重命名/复制/删除；记录见 `docs/development/evidence/SP-0701-卷章CRUD记录.md`。
- [x] SP-0702 — DONE — 实现章节排序与跨卷移动
  - 证据：`ChapterManager.moveChapter/Up/Down`（只改元数据、order 连续重排）+ 章节「操作」下拉菜单；158 个领域测试通过；真机验证跨卷移动与上移；拖动 UI 未实现（按钮替代，已在报告标注）；记录见 `docs/development/evidence/SP-0702-排序移动记录.md`。
- [x] SP-0703 — DONE — 实现章节批量选择与批量操作
  - 证据：`BatchChapterUseCase`（批量删除/移动、部分失败报告）+ 目录多选模式与二次确认；164 个领域测试通过；真机验证多选与批量移动、删除二次确认；记录见 `docs/development/evidence/SP-0703-批量操作记录.md`。
- [x] SP-0704 — DONE — 实现自动编号与自定义编号规则
  - 证据：`ChapterNumbering`（卷内/全书、起始值、纯计算）+ 目录显示「第 N 章 · 标题」+ 设置切换；170 个领域测试通过；真机验证两种模式；记录见 `docs/development/evidence/SP-0704-编号记录.md`。

### P08 · 统计与搜索（已完成）
- [x] SP-0801 — DONE — 定义并实现统一字数统计规则
  - 证据：`WordCountPolicy`（标点/英文/数字/emoji 开关）+ `WordCount.count` 纯函数；182 个领域测试通过（新增 12 个边界用例）；记录见 `docs/development/evidence/SP-0801-字数规则记录.md`。
- [x] SP-0802 — DONE — 实现章节/作品字数汇总
  - 证据：`WordCountRepository`（章节/按卷汇总、内存缓存、invalidate）+ 目录显示总字数与章节字数；188 个领域测试通过；真机验证外部修改后刷新（5154→5158）；记录见 `docs/development/evidence/SP-0802-字数汇总记录.md`。
- [x] SP-0803 — DONE — 实现活跃写作会话计时
  - 证据：`WritingSessionTracker`（活动累计、2 分钟闲置阈值、后台暂停）+ DataStore 按项目/日期存秒数 + 底栏「今日 X 分钟」；195 个领域测试通过；真机验证写入路径；记录见 `docs/development/evidence/SP-0803-会话计时记录.md`。
- [x] SP-0804 — DONE — 实现单部小说统计页面
  - 证据：`ProjectStatisticsScreen`（总字数、今日时长、各卷/章节字数、趋势占位）+ 统计路由 + 编辑器入口；195 个领域测试通过；真机验证统计内容；记录见 `docs/development/evidence/SP-0804-统计页面记录.md`。
- [x] SP-0805 — DONE — 实现全局统计页面
  - 证据：`GlobalStatisticsScreen`（全部作品数、总字数、今日时长、各作品对比、趋势占位）+ 作品管理入口；195 个领域测试通过；真机验证 5 部作品聚合；记录见 `docs/development/evidence/SP-0805-全局统计记录.md`。
- [x] SP-0806 — DONE — 实现全文搜索与结果定位
  - 证据：`SearchRepository`（实时搜索、上下文、偏移）+ 编辑器搜索覆盖层 + `editor?chapterId&cursor` 可选参数；201 个领域测试通过；真机验证搜索命中与跳转；记录见 `docs/development/evidence/SP-0806-搜索记录.md`。

### P09 · 质量加固、迁移与首发交付（进行中）
- [ ] SP-0901 — IN_PROGRESS — 实现数据健康检查与诊断报告（已部分：设置→存储「数据状态」只读扫描；诊断/修复报告未完成）
- [ ] SP-0902 — REVIEW — 实现项目导入与导出（TXT 导入、导出已有实现；待正式验收）
- [ ] SP-0903 — NOT_STARTED — 执行大项目性能测试
- [ ] SP-0904 — NOT_STARTED — 执行 Android 设备与生命周期验收
- [ ] SP-0905 — IN_PROGRESS — 整理发布配置与隐私权限（已：README/LICENSE/字体 OFL 声明/签名模板/版本 1.0.0/图标/CI/隐私说明；正式签名与首发材料待完成）
- [ ] SP-0906 — NOT_STARTED — 首发候选版本回归与签收

## 决策与风险日志
| 日期 | 任务 | 决策/风险 | 负责人确认 |
|---|---|---|---|
| 2026-12-11 | P00 | 任务书由仓库根 `Taskbook/` 合并到 `docs/development/`；删除根 `references/` 与任务书内 `references/` 副本；产品架构唯一权威为 `docs/PRODUCT_ARCHITECTURE.md`，Skill 唯一权威为 `.dsh/skills/SKILL.md`；任务文件路径引用已批量修正 | 用户要求整理工作区 |
| 2026-12-11 | SP-0004 | 未安装模拟器系统镜像，「模拟器可启动应用」以真机 HONOR 真机 / Android 13 验证替代 | 待用户确认 |
| 2026-12-11 | SP-0004 | `minSdk 26` 为当前技术假设，不是已确认的产品决策 | 待确认 |
| 2026-12-11 | 环境 | 构建依赖本机代理 `127.0.0.1:7890` 与阿里云镜像；关闭代理需移除 `~/.gradle/gradle.properties` 中的 proxy 配置 | 无需确认 |
| 2026-12-11 | SP-0101 | Compose BOM 采用 `2025.12.01`：最新 `2026.12.00` 解析出的 ui 1.13.1 / material3 1.5.0 / core-ktx 1.19.0 要求 AGP 9.1，按「不擅自升级到未经验证的最新版」保持 AGP 8.13.2 | 依据已记录 |
| 2026-12-11 | SP-0101 | 深色模式策略暂定「固定深色、不跟随系统」；是否增加浅色主题属于 UNDECIDED | 待用户确认 |
| 2026-12-11 | SP-0101 | 本机 HTTP 代理端口 `7890` 已关闭，构建改为直连；已移除全局 Gradle 代理配置（保留超时） | 无需确认 |
| 2026-12-11 | SP-0102 | 原生 EditText 在 Compose `AndroidView` 中工作正常，编辑器技术路线继续沿用「Compose 外壳 + EditText 正文」 | 依据真机验证 |
| 2026-12-11 | SP-0102 | 未验证项：选区拖动、撤销重做、切后台、百度输入法；撤销重做属于编辑器质量门槛，须在后续编辑器任务中补测 | 待后续任务 |
| 2026-12-11 | SP-0103 | 百万字滚动客观流畅、用户体感输入无卡顿；但未做长时间输入与内存/GC 测量，不宣称支持更大规模或所有设备 | 用户已确认体感 |
| 2026-12-11 | SP-0104 | SAF 持久权限在进程重启后有效；`createDocument` 必须使用 document URI；权限撤销场景与第三方 provider 未实测 | 用户确认正常 |
| 2026-12-11 | SP-0105 | JSON 采用 kotlinx.serialization；`format_version` 必须用 snake_case 与 `@SerialName`；未知字段默认丢弃，需手动保留；正式 schema 待 SP-0401 冻结 | 依据规范与实测 |
| 2026-12-11 | SP-0106 | Room 2.8.5 + KSP 2.3.15 + DataStore 1.3.0 可用；正式实现需开启 Room schema 导出与迁移策略 | 依据实测 |
| 2026-12-11 | P01 | 技术路线冻结：Compose 外壳 + EditText 正文、SAF 文件访问、kotlinx.serialization 元数据、Room + DataStore 辅助数据；详见 `docs/TECHNICAL_DECISIONS.md` | 未决事项待用户确认 |
| 2026-12-11 | SP-0201 | 单模块分包：`presentation/`（主题、原型）、`data/`（db、prefs）、`core/domain` 纯 JVM；Application 层尚未建立，正式功能前必须引入 | 依据架构文档 |
| 2026-12-11 | SP-0202 | 深色视觉基线：颜色/排版/间距 token + 基础组件；1.3 倍字体下标签换行问题已修复（横向滚动） | 依据真机验证 |
| 2026-12-11 | SP-0203 | 导航采用 navigation-compose 2.9.8（2.10.x 依赖 lifecycle 2.11 要求 AGP 9.1）；编辑器默认纯净画布、目录覆盖层按需呼出 | 依据真机验证 |
| 2026-12-11 | SP-0204 | 领域模型采用稳定 UUID 值对象与明确排序字段；无卷章节暂排最前、Chapter.file 暂可空，均标注待确认；验收补测重复章节 ID | 用户已验收通过 |
| 2026-12-11 | SP-0205 | 测试基线：命令必须来自真实 Gradle task；androidApp 暂无自动化测试，connectedDebugAndroidTest 未执行；不搭建 CI | 用户已验收通过 |
| 2026-12-11 | SP-0401 | 格式 v1 冻结：章节文件用稳定 ID 命名、无卷章节 volume_id=null 且排最前、library.json 仅为可重建缓存、快照首发项目级、时间字段 ISO8601 UTC、snake_case、未知字段按树合并保留（含嵌套） | 用户已确认 |
| 2026-12-11 | SP-0301 | 作品标题不进入 library.json（避免双重事实来源），列表显示时读 project.json；重复 project_id 重建时保留第一条 | 用户已确认 |
| 2026-12-11 | SP-0302 | 库根目录用 SAF 持久权限 + DataStore 记忆；只使用系统选择器，不擅自创建目录 | 用户已确认 |
| 2026-12-11 | SP-0303 | 列表数据实时读取 project.json，不缓存标题；单个项目损坏跳过并提示；androidApp 依赖 core:domain | 用户已确认 |
| 2026-12-12 | SP-0304 | 创建项目遵循「同名允许、目录自动后缀」的格式规范；写入失败回滚删除目录，不留半成品 | 用户已确认 |
| 2026-12-12 | SP-0305 | 修复两个真实缺陷：协程取消被误判为「读取作品库失败」；快速退出导致最近打开未记录（改为点击即记录 + NonCancellable） | 用户已确认 |
| 2026-12-12 | SP-0306 | 重命名只改标题不改目录；删除为永久删除（勾选确认）；写回前备份 .bak 并读回校验；「移出作品库」待后续 | 用户已确认 |
| 2026-12-12 | SP-0402 | Project 不加时间字段（由调用方传入）；本任务暂不重构 ProjectRenamer；两套模型映射已补齐 | 用户已确认 |
| 2026-12-12 | SP-0403 | 文件访问统一为相对路径接口；SAF 能力保守（move=Unsupported）；Adapter 只提供原语，备份/校验策略留在调用方；MIME 必须与扩展名匹配 | 用户已确认 |
| 2026-12-12 | SP-0404 | 章节正文 UTF-8 无 BOM；BOM 读取时去除；非法编码报错不转换（GBK 留导入任务）；章节扩展名首发固定 .txt；ChapterContentRepository 放 domain（纯 JVM） | 用户已确认 |
| 2026-12-12 | SP-0405 | 结构诊断只读不修复；不纳入编码检查（由章节仓库处理）；忽略隐藏文件与 .bak 的孤立判定 | 用户已确认 |
| 2026-12-12 | SP-0501 | EditText 初始文本只在 factory 设置一次，update 不 setText；本任务不做保存与旋转恢复（分别属于 SP-0603、SP-0502） | 用户已确认 |
| 2026-12-12 | SP-0502 | 外部加载在 Dirty/Saving 时被忽略；保存成功后若又输入回到 Dirty；编辑状态放 domain 纯函数便于测试 | 用户已确认 |
| 2026-12-12 | SP-0503 | 本任务只做字号/行距/边距/字体；段距与首行缩进需 Spannable，留后续；设置只改显示不改正文 | 用户已确认 |
| 2026-12-12 | SP-0504 | 位置存 DataStore（不进项目目录）；只覆盖返回按钮保存；系统返回键与后台保存留后续 | 用户已确认 |
| 2026-12-12 | SP-0505 | 全屏用系统返回键退出，不加手势；打字机模式接受「手动滚动后会被拉回」的限制 | 用户已确认 |
| 2026-12-12 | SP-0601 | 保存协调器只做纯逻辑与测试，不接 UI；不做请求合并/防抖（留给 SP-0603）；domain 增加 coroutines 依赖 | 用户已确认 |
| 2026-12-12 | SP-0602 | 当前 SAF 走备份副本策略（不依赖 rename）；失败保留 .bak、清理 .tmp；真机端到端留 SP-0603 | 用户已确认 |
| 2026-12-12 | SP-0603 | 防抖 500ms + 返回/ON_PAUSE flush；临时/备份文件用标准扩展名（SAF 限制）；保存失败显示错误详情 | 用户已确认 |
| 2026-12-12 | SP-0604 | 自动备份默认每章节 10 份、单章节 50MB；备份失败静默记录不影响正文；自动备份与手动快照分开 | 用户已确认 |
| 2026-12-12 | SP-0605 | 备注存快照内 `snapshot.json`（随项目迁移，格式已补充文档）；快照默认不自动清理 | 用户已确认 |
| 2026-12-12 | SP-0606 | 恢复 = 完整覆盖项目（含删除快照外章节），保护副本兜底；确认对话框明确覆盖范围；恢复后提示重新打开 | 用户已确认 |
| 2026-12-12 | SP-0607 | 指纹用内容哈希（无 mtime）；冲突立即暂停保存，用户二选一；不做自动合并 | 用户已确认 |
| 2026-12-12 | SP-0701 | 删除卷时章节移到无卷不删正文；删除章节先移除元数据再删文件；重名允许 | 用户已确认 |
| 2026-12-12 | SP-0702 | 排序用上移/下移按钮替代拖动（拖动留后续）；排序只改元数据；每次操作读最新元数据 | 用户已确认 |
| 2026-12-12 | SP-0703 | 批量删除部分失败时部分成功 + 报告；文件本就不存在按成功处理；批量删除二次确认 | 用户已确认 |
| 2026-12-12 | SP-0704 | 默认卷内连续编号；格式固定「第 N 章」；起始值 1（UI 未暴露）；编号纯计算不写正文 | 用户已确认 |
| 2026-12-12 | SP-0801 | 字数口径：汉字 1、标点算、英文按词、数字串算 1、emoji 算 1、空白不计 | 用户已确认 |
| 2026-12-12 | SP-0802 | 统计按稳定章节 ID、以文件为事实来源；内存缓存可重建；目录显示字数 | 用户已确认 |
| 2026-12-12 | SP-0803 | 闲置阈值默认 2 分钟（可配置）；只有编辑活动计时；按项目 ID + 日期存时长 | 用户已确认 |
| 2026-12-12 | SP-0804 | 统计页独立页面不干扰编辑；趋势无数据不编造；只显示真实可计算数据 | 用户已确认 |
| 2026-12-12 | SP-0805 | 全局统计按项目 ID 聚合；今日时长按项目隔离求和；趋势与今日新增不编造 | 用户已确认 |
| 2026-12-12 | SP-0806 | 搜索实时读文件不建持久索引；编辑器支持 chapterId/cursor 可选参数；后续测试改用独立测试项目 | 用户已确认 |

## 会话交接记录

### 2026-12-11 · P00 完成
- 当前任务与状态：P00 全部完成（SP-0001–SP-0004 均为 DONE），下一任务 SP-0101。
- 已检查文件：`README.md`、`AGENTS.md`、`docs/PRODUCT_ARCHITECTURE.md`、`.dsh/skills/SKILL.md`、`docs/development/**`、Gradle 配置、`core/domain`、`androidApp`。
- 已完成修改：任务书合并到 `docs/development/`；删除 3 份重复的产品架构副本与 2 份重复 Skill 副本；批量修正 113 处文档路径引用；新增根 `README.md`、`docs/TOOLCHAIN.md`、`docs/development/HARNESS_SETUP.md`；`AGENTS.md` 补充规则来源与更新策略；`.gitignore` 忽略 `.kotlin/`。
- 实际运行命令：`./gradlew clean :core:domain:test :androidApp:assembleDebug`（BUILD SUCCESSFUL）、`./gradlew projects`、`git check-ignore`、真机 `adb install` 与冷启动验证。
- 尚未解决：模拟器验证以真机替代（待用户确认）；`minSdk 26` 待产品确认。
- 下一步最小动作：执行 SP-0101「验证 Compose 基础页面与主题」。

### 2026-12-11 · SP-0101 完成
- 当前任务与状态：SP-0101 DONE，下一任务 SP-0102（EditText 中文输入与 IME）。
- 已完成修改：新增 `theme/StillpageTheme.kt`；`MainActivity` 改为 Compose 单页；`libs.versions.toml` 增加 Compose 依赖与 kotlin-compose 插件；`androidApp/build.gradle.kts` 启用 compose；新增 `docs/design/TOKENS.md`。
- 实际运行命令：`./gradlew :androidApp:assembleDebug`（BUILD SUCCESSFUL，1m54s）；真机 `adb install` / `am start -W`；`cmd uimode night` 切换；`settings put system font_scale` 1.3 与 0.85 并恢复。
- 验证证据：`research/evidence/SP-0101-*.png`（系统深色、系统浅色、字体 1.3×、字体 0.85×）。
- 尚未解决：浅色主题是否支持待确认；正文字体与排版参数待后续任务。
- 下一步最小动作：执行 SP-0102「验证 EditText 中文输入与 IME」。

### 2026-12-11 · SP-0102 完成
- 当前任务与状态：SP-0102 DONE，下一任务 SP-0103（长文本编辑性能）。
- 已完成修改：新增 `editor/ProseTextFieldPrototype.kt`（AndroidView + EditText）；`MainActivity` 改为输入原型页；修正 AGENTS.md 与 TOOLCHAIN.md 中过时的代理说明；新增 `docs/development/evidence/SP-0102-验证记录.md`。
- 实际运行命令：`./gradlew :androidApp:assembleDebug`（BUILD SUCCESSFUL）；真机 `adb install` / `am start -W`；`dumpsys input_method` 确认键盘弹出与客户端绑定。
- 验证证据：用户真机确认输入、粘贴、光标、中英文与大小写切换正常；截图 `research/evidence/SP-0102-*.png`。
- 尚未解决：选区拖动、撤销重做、切后台、百度输入法未验证。
- 下一步最小动作：执行 SP-0103「验证长文本编辑性能」。

### 2026-12-11 · SP-0103 完成
- 当前任务与状态：SP-0103 DONE，下一任务 SP-0104（SAF 目录选择与持久权限）。
- 已完成修改：原型页增加 10 万/50 万/100 万合成文本加载与计时；新增 `docs/development/evidence/SP-0103-性能记录.md`。
- 实际运行命令：`./gradlew :androidApp:assembleDebug`；真机 `adb install` / `am start -W`；`dumpsys gfxinfo` 测量滚动与输入帧。
- 验证证据：100 万字符滚动 0 janky、99th 11 ms；输入帧数据与文本长度无关；用户体感无卡顿。
- 尚未解决：长时间输入、内存/GC、大段粘贴未测量。
- 下一步最小动作：执行 SP-0104「验证 SAF 目录选择与持久权限」。

### 2026-12-11 · SP-0104 完成
- 当前任务与状态：SP-0104 DONE，下一任务 SP-0105（验证项目元数据序列化）。
- 已完成修改：新增 `saf/SafPrototype.kt`；MainActivity 增加原型切换；修复 `createDocument` tree URI bug；新增 SAF 验证记录。
- 实际运行命令：`./gradlew :androidApp:assembleDebug`；真机选择目录、写入、读取、force-stop 重启后复测。
- 验证证据：重启后列目录（1 项）与写入均成功；截图 `research/evidence/SP-0104-持久权限验证.png`。
- 尚未解决：权限撤销场景、第三方 DocumentProvider 未测。
- 下一步最小动作：执行 SP-0105「验证项目元数据序列化」。

### 2026-12-11 · SP-0105 完成
- 当前任务与状态：SP-0105 DONE，下一任务 SP-0106（验证 Room 与 DataStore 基础接入）。
- 已完成修改：`core/domain` 增加 kotlinx.serialization 插件与依赖；新增 `ProjectMetadata`、`ProjectMetadataCodec`、`ProjectMetadataCodecTest`。
- 实际运行命令：`./gradlew :core:domain:test`（BUILD SUCCESSFUL，10 个测试 0 失败）。
- 验证证据：往返、未知字段保留、缺字段、非法 JSON、空章节五类用例通过。
- 尚未解决：正式 schema 字段名与默认值待 SP-0401 冻结；未知字段与已知字段冲突规则待定。
- 下一步最小动作：执行 SP-0106「验证 Room 与 DataStore 基础接入」。

### 2026-12-11 · SP-0106 完成
- 当前任务与状态：SP-0106 DONE，下一任务 SP-0107（技术预研结论与路线冻结）。
- 已完成修改：引入 Room 2.8.5 + KSP 2.3.15 + DataStore 1.3.0；新增章节索引实体/DAO/数据库与 AppPreferences；新增 StoragePrototype 验证页。
- 实际运行命令：`./gradlew :androidApp:assembleDebug`（BUILD SUCCESSFUL）；真机 Room 写入读取、重启后 count=2、DataStore last=chapter-42。
- 验证证据：`research/evidence/SP-0106-存储验证.png`。
- 尚未解决：Room schema 导出与迁移、instrumentation 测试、并发与损坏恢复未验证。
- 下一步最小动作：执行 SP-0107「完成技术预研结论与路线冻结」。

### 2026-12-11 · P01 完成
- 当前任务与状态：P01 全部完成（SP-0101–SP-0107 均 DONE），下一阶段 P02，首任务 SP-0201。
- 已完成修改：新增 `docs/TECHNICAL_DECISIONS.md`（技术决策、风险清单、被否决方案、未决事项、证据索引）。
- 实际运行命令：`./gradlew :core:domain:test`（BUILD SUCCESSFUL）、`./gradlew :androidApp:assembleDebug`（BUILD SUCCESSFUL）。
- 验证证据：P01 各任务证据记录齐备，见 `docs/development/evidence/`。
- 尚未解决：未决事项列表（浅色主题、minSdk、排版参数、格式字段、备份策略、Markdown 地位、桌面路线、内存策略）。
- 下一步最小动作：执行 SP-0201「建立基础包结构与模块边界」。

### 2026-12-11 · SP-0201 完成
- 当前任务与状态：SP-0201 DONE，下一任务 SP-0202（建立主题、排版与基础组件）。
- 已完成修改：原型页与主题移入 `presentation/`，更新包名与 import；新增 `docs/ARCHITECTURE.md`。
- 实际运行命令：`./gradlew :core:domain:test :androidApp:assembleDebug`（BUILD SUCCESSFUL）；`grep -rn "android\." core/domain/src/main` 无结果。
- 验证证据：编译通过；领域层无 Android 引用。
- 尚未解决：Application 层未建立；正式功能前补齐。
- 下一步最小动作：执行 SP-0202「建立主题、排版与基础组件」。

### 2026-12-11 · SP-0202 完成
- 当前任务与状态：SP-0202 DONE，下一任务 SP-0203（建立导航与空白页面骨架）。
- 已完成修改：StillpageTheme 增加完整颜色、Typography、间距 token；新增 ComponentsPreview；MainActivity 增加组件页与横向滚动标签。
- 实际运行命令：`./gradlew :androidApp:assembleDebug`；真机验证竖屏、1.3 倍字体、横屏。
- 验证证据：`research/evidence/SP-0202-*.png`；1.3 倍字体标签换行问题已修复。
- 尚未解决：0.85 倍字体、平板布局、其他语言排版未测。
- 下一步最小动作：执行 SP-0203「建立导航与空白页面骨架」。

### 2026-12-11 · SP-0203 完成
- 当前任务与状态：SP-0203 DONE，下一任务 SP-0204（定义 Domain 基础模型）。
- 已完成修改：引入 navigation-compose 2.9.8；新增 NavHost、LibraryScreen、EditorScreen、WorksScreen、PrototypeScreen；MainActivity 改为 NavHost 入口。
- 实际运行命令：`./gradlew :androidApp:assembleDebug`（BUILD SUCCESSFUL）；真机验证四条导航路径与系统返回键。
- 验证证据：`research/evidence/SP-0203-*.png`。
- 尚未解决：深链接、转场动画、未保存确认、横屏导航布局未验证。
- 下一步最小动作：执行 SP-0204「定义 Domain 基础模型」。

### 2026-12-11 · SP-0204 完成
- 当前任务与状态：SP-0204 DONE，下一任务 SP-0205（建立测试基线与 CI 可执行命令）。
- 已完成修改：新增 `Project.kt`（ProjectId、VolumeId、Volume、Chapter、Project 与排序）；新增/补测 `ProjectModelTest`（8 个用例）；新增领域模型记录。
- 实际运行命令：`./gradlew :core:domain:test`（BUILD SUCCESSFUL，18 个测试 0 失败）。
- 验证证据：`docs/development/evidence/SP-0204-领域模型记录.md`。
- 尚未解决：无卷章节位置、Chapter.file 必填性、编号规则、空标题规则。
- 下一步最小动作：执行 SP-0205「建立测试基线与 CI 可执行命令」。

### 2026-12-11 · SP-0205 完成
- 当前任务与状态：SP-0205 DONE，下一任务 SP-0401（冻结项目文件格式 v1）。
- 已完成修改：新增 `docs/TESTING.md`；无代码改动。
- 实际运行命令：`./gradlew :core:domain:test`、`:androidApp:testDebugUnitTest`、`:androidApp:assembleDebug`（均 BUILD SUCCESSFUL）。
- 验证证据：`docs/TESTING.md` 第 3 节运行记录。
- 尚未解决：androidApp 无自动化测试、无 UI 测试、无 CI。
- 下一步最小动作：执行 SP-0401「冻结项目文件格式 v1」。

### 2026-12-11 · SP-0401 完成 / P02 完成
- 当前任务与状态：SP-0401 DONE；P02 全部完成，下一阶段 P03，首任务 SP-0301。
- 已完成修改：新增 `docs/DATA_FORMAT_SPEC.md`、`docs/format-example/`；升级 `ProjectMetadata`/`ProjectMetadataCodec`（v1 schema、树合并保留嵌套未知字段、LibraryIndex）；重写编解码测试为 8 个用例。
- 实际运行命令：`./gradlew :core:domain:test`（BUILD SUCCESSFUL，21 个测试 0 失败）。
- 验证证据：21 个领域测试；示例项目目录；`docs/DATA_FORMAT_SPEC.md`。
- 尚未解决：Project 领域模型与 ProjectMetadata 序列化模型尚未映射（P04 实现 Repository 时必须补）；章节文件存在性校验未实现；批量迁移未实现（任务明确不做）。
- 下一步最小动作：执行 SP-0301「设计作品库索引模型」。

### 2026-12-11 · SP-0301 完成
- 当前任务与状态：SP-0301 DONE，下一任务 SP-0302（实现小说总目录选择与记忆）。
- 已完成修改：新增 `Library.kt`（索引模型、重建、DTO 映射）；新增 `LibraryTest`（7 个用例）；`docs/ARCHITECTURE.md` 补充第 7 节索引职责。
- 实际运行命令：`./gradlew :core:domain:test`（BUILD SUCCESSFUL，28 个测试 0 失败）。
- 验证证据：目录改名后按 project_id 识别、索引重建保留打开时间、library.json 往返。
- 尚未解决：扫描目录与 library.json 读写实现（SP-0302/0303）；重复 project_id 冲突未上报。
- 下一步最小动作：执行 SP-0302「实现小说总目录选择与记忆」。

### 2026-12-11 · SP-0302 完成
- 当前任务与状态：SP-0302 DONE，下一任务 SP-0303（实现作品库列表读取）。
- 已完成修改：`AppPreferences` 增加库根 URI；新增 `LibraryRootRepository`；`LibraryScreen` 显示库根状态与选择入口。
- 实际运行命令：`./gradlew :androidApp:assembleDebug`；真机选择目录、重启验证。
- 验证证据：`research/evidence/SP-0302-库根已选择.png`。
- 尚未解决：撤权、只读目录、目录被删除场景未实测。
- 下一步最小动作：执行 SP-0303「实现作品库列表读取」。

### 2026-12-11 · SP-0303 完成
- 当前任务与状态：SP-0303 DONE，下一任务 SP-0304（实现创建小说项目）。
- 已完成修改：新增 `LibraryProject`/`LibraryProjectParser`（domain）与 `LibraryScanner`（SAF）；`LibraryScreen` 增加列表与四态；`androidApp` 增加 `:core:domain` 依赖。
- 实际运行命令：`./gradlew :core:domain:test`（33 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机验证正常库、空库、损坏项目。
- 验证证据：`research/evidence/SP-0303-作品列表.png`。
- 尚未解决：目录不可用未实测；列表点击进入编辑器未实现；扫描未缓存。
- 下一步最小动作：执行 SP-0304「实现创建小说项目」。

### 2026-12-12 · SP-0304 完成
- 当前任务与状态：SP-0304 DONE，下一任务 SP-0305（实现打开与最近作品状态）。
- 已完成修改：新增 `ProjectName`（domain）与 `ProjectCreator`（SAF 创建 + 回滚）；`LibraryScreen` 增加创建对话框、列表刷新、目录名区分显示。
- 实际运行命令：`./gradlew :core:domain:test`（38 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机验证创建、非法名称、空名称、重启持久。
- 验证证据：`research/evidence/SP-0304-创建作品.png`。
- 尚未解决：只读目录、磁盘写满未验证；同名策略保持 SAF 自动后缀。
- 下一步最小动作：执行 SP-0305「实现打开与最近作品状态」。

### 2026-12-12 · SP-0305 完成（含缺陷修复）
- 当前任务与状态：SP-0305 DONE，下一任务 SP-0306（实现重命名与安全删除项目）。
- 已完成修改：新增 `LibraryProjectLookup`（domain）与 `OpenProjectUseCase`；导航改为 `editor/{projectId}`；`EditorScreen` 显示真实标题与失效提示；`LibraryScreen` 点击打开并显示「最近打开」；`AppPreferences` 增加最近记录。
- 缺陷修复：`CancellationException` 不再被当作读取失败；最近打开改为点击瞬间记录（`NonCancellable`）。
- 实际运行命令：`./gradlew :core:domain:test`（41 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机验证打开、快速退出、压测 5 次、重启。
- 验证证据：`research/evidence/SP-0305-打开作品.png`。
- 尚未解决：编辑器失效 UI 路径无法触发实测。
- 下一步最小动作：执行 SP-0306「实现重命名与安全删除项目」。

### 2026-12-12 · SP-0306 完成 / P03 完成
- 当前任务与状态：SP-0306 DONE；P03 全部完成，下一阶段 P04，首任务 SP-0402。
- 已完成修改：新增 `SafLibraryDocuments`、`ProjectRenamer`（.bak + 校验）、`ProjectDeleter`；`LibraryScreen` 增加改名/删除入口与确认对话框；`core:domain` 的 serialization 改为 `api` 暴露。
- 实际运行命令：`./gradlew :androidApp:assembleDebug`；真机验证重命名、空标题、勾选删除、重启一致。
- 验证证据：`research/evidence/SP-0306-重命名与删除.png`。
- 尚未解决：写回失败与删除权限失败未构造；「移出作品库」未实现。
- 下一步最小动作：执行 SP-0402「实现 Project Metadata Repository」。

### 2026-12-12 · SP-0402 完成
- 当前任务与状态：SP-0402 DONE，下一任务 SP-0403（实现平台文件访问抽象与 SAF Adapter）。
- 已完成修改：新增 `ProjectMetadataResult`/`Parser`/`Mapper`（domain）与 `ProjectMetadataRepository`（data）；原型区增加元数据验证页。
- 实际运行命令：`./gradlew :core:domain:test`（51 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机读取与写回验证。
- 验证证据：`research/evidence/SP-0402-元数据仓库.png`。
- 尚未解决：权限错误与事务性写入失败未构造；未知版本 UI 未单独验证。
- 下一步最小动作：执行 SP-0403「实现平台文件访问抽象与 SAF Adapter」。

### 2026-12-12 · SP-0403 完成（A/B/C/D）
- 当前任务与状态：SP-0403 DONE，下一任务 SP-0404（实现章节正文 TXT/Markdown 仓库）。
- 已完成修改：新增 `ProjectFileAccess`（domain）与 `SafProjectFileAccess`；迁移 6 个 data 类与 3 个 UI 文件；删除 `SafLibraryDocuments`；`ARCHITECTURE.md` 增加第 8 节。
- 缺陷修复：MIME 与扩展名不匹配导致 `project.json` 被改名为 `project.json.txt`。
- 实际运行命令：`./gradlew :core:domain:test`（58 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机回归全部通过。
- 验证证据：`research/evidence/SP-0403-*.png`；`docs/development/evidence/SP-0403-文件访问抽象记录.md`。
- 尚未解决：权限撤销、move 能力、第三方 provider、写入中断未验证。
- 下一步最小动作：执行 SP-0404「实现章节正文 TXT/Markdown 仓库」。

### 2026-12-12 · SP-0404 完成
- 当前任务与状态：SP-0404 DONE，下一任务 SP-0405（实现项目结构校验与缺失文件诊断）。
- 已完成修改：新增 `ChapterTextCodec`、`ChapterTextResult`、`ChapterContentRepository`（domain）与 `ChapterPrototype`；`ProjectFileAccess` 增加 `readBytes` 并同步 Fake/SAF 实现。
- 实际运行命令：`./gradlew :core:domain:test`（67 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机读取章节成功。
- 验证证据：`research/evidence/SP-0404-章节读取.png`。
- 尚未解决：BOM/非法编码真机路径、写入章节真机验证、大章节性能未测。
- 下一步最小动作：执行 SP-0405「实现项目结构校验与缺失文件诊断」。

### 2026-12-12 · SP-0405 完成 / P04 完成
- 当前任务与状态：SP-0405 DONE；P04 全部完成，下一阶段 P05，首任务 SP-0501。
- 已完成修改：新增 `ProjectIssue`/`ProjectValidator`（domain）与 `DiagnosticsPrototype`（原型区）。
- 实际运行命令：`./gradlew :core:domain:test`（76 个测试通过）；真机诊断构造夹具。
- 验证证据：`research/evidence/SP-0405-结构诊断.png`。
- 尚未解决：编码检查未纳入、修复动作未实现、诊断性能未测。
- 下一步最小动作：执行 SP-0501「建立 EditorScreen 与 EditText 容器」。

### 2026-12-12 · SP-0501 完成
- 当前任务与状态：SP-0501 DONE，下一任务 SP-0502（实现编辑页状态保存与恢复）。
- 已完成修改：新增 `EditorHost`；`EditorScreen` 从占位改为真实单章编辑器。
- 实际运行命令：`./gradlew :androidApp:assembleDebug`；真机验证显示、输入、重组、未写入。
- 验证证据：`research/evidence/SP-0501-*.png`。
- 尚未解决：旋转/进程重建会重置文本（SP-0502 处理）；中文输入法与复制粘贴未在本页复测。
- 下一步最小动作：执行 SP-0502「实现编辑页状态保存与恢复」。

### 2026-12-12 · SP-0502 完成
- 当前任务与状态：SP-0502 DONE，下一任务 SP-0503（建立目录抽屉与章节切换）。
- 已完成修改：新增 `EditorState`/`EditorEvent`/`reduceEditorState`；`EditorScreen` 接入单向数据流与状态标记。
- 实际运行命令：`./gradlew :core:domain:test`（86 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机验证状态切换与重组保持。
- 验证证据：`research/evidence/SP-0502-状态标记.png`。
- 尚未解决：保存路径只测单元、多章竞态未实测、旋转恢复未做。
- 下一步最小动作：执行 SP-0503「建立目录抽屉与章节切换」。

### 2026-12-12 · SP-0503 完成
- 当前任务与状态：SP-0503 DONE，下一任务 SP-0504（实现撤销重做与系统返回保护）。
- 已完成修改：新增 `EditorPreferences`；`AppPreferences` 增加读写；`EditorHost` 应用显示设置；`EditorScreen` 增加设置覆盖层。
- 实际运行命令：`./gradlew :core:domain:test`（91 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机验证字号调整与持久化。
- 验证证据：`research/evidence/SP-0503-字号22.png`。
- 尚未解决：段距/缩进未实现；光标在调整字号时的保持未单独验证；字体视觉未对比。
- 下一步最小动作：执行 SP-0504「实现撤销重做与系统返回保护」。

### 2026-12-12 · SP-0504 完成
- 当前任务与状态：SP-0504 DONE，下一任务 SP-0505（实现编辑器基础快捷交互）。
- 已完成修改：新增 `EditorPosition`；`AppPreferences` 按章节保存位置；`EditorHost` 恢复位置并用自定义 EditText 上报光标；`EditorScreen` 打开/返回时读写。
- 实际运行命令：`./gradlew :core:domain:test`（97 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机验证位置保存与改短裁剪。
- 验证证据：`research/evidence/SP-0504-位置恢复.png`。
- 尚未解决：滚动位置未验证；切章未实测；系统返回键未覆盖。
- 下一步最小动作：执行 SP-0505「实现编辑器基础快捷交互」。

### 2026-12-12 · SP-0505 完成 / P05 完成
- 当前任务与状态：SP-0505 DONE；P05 全部完成，下一阶段 P06，首任务 SP-0601。
- 已完成修改：新增 `EditorExperience`；`AppPreferences` 持久化；`EditorHost` 打字机模式；`EditorScreen` 全屏、常亮、BackHandler、设置开关。
- 实际运行命令：`./gradlew :core:domain:test`（100 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机验证全屏、返回退出、常亮 flags、重启持久化。
- 验证证据：`research/evidence/SP-0505-*.png`。
- 尚未解决：打字机长文本滚动未验证；全屏下键盘行为未测。
- 下一步最小动作：执行 SP-0601「实现单文档串行保存协调器」。

### 2026-12-12 · SP-0601 完成
- 当前任务与状态：SP-0601 DONE，下一任务 SP-0602（实现安全写入与失败恢复）。
- 已完成修改：新增 `SaveCoordinator`/`SaveResult`；`core:domain` 增加 kotlinx-coroutines-core。
- 实际运行命令：`./gradlew :core:domain:test`（106 个测试通过）。
- 验证证据：`docs/development/evidence/SP-0601-保存协调记录.md`。
- 尚未解决：真机端到端（等 SP-0603 接入）；写盘中断未构造。
- 下一步最小动作：执行 SP-0602「实现安全写入与失败恢复」。

### 2026-12-12 · SP-0602 完成
- 当前任务与状态：SP-0602 DONE，下一任务 SP-0603（实现自动保存触发策略）。
- 已完成修改：新增 `SafeWriteStrategy`；`ChapterContentRepository` 改用安全写入。
- 实际运行命令：`./gradlew :core:domain:test`（114 个测试通过）；`:androidApp:assembleDebug` 成功（本次耗时 8 分 45 秒，异常慢）。
- 验证证据：`docs/development/evidence/SP-0602-安全写入记录.md`。
- 尚未解决：真机端到端（等 SP-0603 接入）；真实空间不足/只读未构造。
- 下一步最小动作：执行 SP-0603「实现自动保存触发策略」。

### 2026-12-12 · SP-0603 完成
- 当前任务与状态：SP-0603 DONE，下一任务 SP-0604（实现自动备份保留策略）。
- 已完成修改：新增 `AutoSaveController`；`EditorScreen` 接入防抖与 flush；`SafeWriteStrategy` 临时/备份文件命名修正；补全加载上下文与位置恢复。
- 实际运行命令：`./gradlew :core:domain:test`（120 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机验证自动保存与切后台保存。
- 验证证据：`research/evidence/SP-0603-自动保存.png`。
- 尚未解决：快速输入写盘次数未真机统计；保存失败 UI 未真机构造。
- 下一步最小动作：执行 SP-0604「实现自动备份保留策略」。

### 2026-12-12 · SP-0604 完成
- 当前任务与状态：SP-0604 DONE，下一任务 SP-0605（实现手动快照及备注）。
- 已完成修改：新增 `AutoBackupService`/`BackupRetentionPolicy`；`EditorScreen` 保存成功后触发备份。
- 实际运行命令：`./gradlew :core:domain:test`（126 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机生成 3 个备份。
- 验证证据：`research/evidence/SP-0604-自动备份.png`。
- 尚未解决：数量/空间上限真机未验证；备份失败真机未构造。
- 数据注意：测试时误插入正文的文本已清理，测试产生的 backups 目录已删除。
- 下一步最小动作：执行 SP-0605「实现手动快照及备注」。

### 2026-12-12 · SP-0605 完成
- 当前任务与状态：SP-0605 DONE，下一任务 SP-0606（实现快照恢复与恢复前保护）。
- 已完成修改：新增 `SnapshotRepository`；编辑器增加快照覆盖层；格式文档补充 `snapshot.json`。
- 实际运行命令：`./gradlew :core:domain:test`（132 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机创建快照。
- 验证证据：`research/evidence/SP-0605-手动快照.png`。
- 尚未解决：损坏快照真机展示、快照恢复（SP-0606）、大项目耗时。
- 下一步最小动作：执行 SP-0606「实现快照恢复与恢复前保护」。

### 2026-12-12 · SP-0606 完成
- 当前任务与状态：SP-0606 DONE，下一任务 SP-0607（实现外部修改检测与冲突保护）。
- 已完成修改：新增 `RestoreUseCase`；编辑器快照列表增加恢复按钮与确认对话框。
- 实际运行命令：`./gradlew :core:domain:test`（138 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机验证恢复与保护副本。
- 验证证据：`research/evidence/SP-0606-快照恢复.png`。
- 尚未解决：恢复中断真机未构造；大项目耗时未测。
- 下一步最小动作：执行 SP-0607「实现外部修改检测与冲突保护」。

### 2026-12-12 · SP-0607 完成 / P06 完成
- 当前任务与状态：SP-0607 DONE；P06 全部完成，下一阶段 P07，首任务 SP-0701。
- 已完成修改：新增 `FileFingerprint`；`EditorState` 增加冲突状态与事件；`EditorScreen` 保存前检测与冲突对话框。
- 实际运行命令：`./gradlew :core:domain:test`（144 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机验证冲突检测与两种选择。
- 验证证据：`research/evidence/SP-0607-冲突保护.png`。
- 尚未解决：外部删除/重命名真机场景、两端修改、冲突内容对比 UI。
- 下一步最小动作：执行 SP-0701「实现卷与章节 CRUD」。

### 2026-12-12 · SP-0701 完成
- 当前任务与状态：SP-0701 DONE，下一任务 SP-0702（实现章节排序与跨卷移动）。
- 已完成修改：新增 `ChapterManager`；目录覆盖层改为真实 CRUD 界面。
- 实际运行命令：`./gradlew :core:domain:test`（152 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机验证 CRUD。
- 验证证据：`research/evidence/SP-0701-卷章CRUD.png`。
- 尚未解决：删除失败真机未构造；跨卷移动与排序属于 SP-0702。
- 下一步最小动作：执行 SP-0702「实现章节排序与跨卷移动」。

### 2026-12-12 · SP-0702 完成
- 当前任务与状态：SP-0702 DONE，下一任务 SP-0703（实现章节批量选择与批量操作）。
- 已完成修改：`ChapterManager` 增加 moveChapter/moveChapterUp/moveChapterDown；章节行改为「操作」下拉菜单 + 移动对话框。
- 实际运行命令：`./gradlew :core:domain:test`（158 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机验证跨卷移动与上移。
- 验证证据：`research/evidence/SP-0702-排序移动.png`。
- 尚未解决：拖动 UI 未实现；并发检测未与指纹联动；跨卷后编辑器正文切换未处理。
- 下一步最小动作：执行 SP-0703「实现章节批量选择与批量操作」。

### 2026-12-12 · SP-0703 完成
- 当前任务与状态：SP-0703 DONE，下一任务 SP-0704（实现自动编号与自定义编号规则）。
- 已完成修改：新增 `BatchChapterUseCase`；目录增加多选模式与批量操作对话框。
- 实际运行命令：`./gradlew :core:domain:test`（164 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机验证多选与批量移动。
- 验证证据：`docs/development/evidence/SP-0703-批量操作记录.md`。
- 尚未解决：批量删除实际执行未真机验证；批量重命名/编号未实现。
- 下一步最小动作：执行 SP-0704「实现自动编号与自定义编号规则」。

### 2026-12-12 · SP-0704 完成 / P07 完成
- 当前任务与状态：SP-0704 DONE；P07 全部完成，下一阶段 P08，首任务 SP-0801。
- 已完成修改：新增 `ChapterNumbering`；`AppPreferences` 持久化编号模式；目录显示编号、设置面板切换。
- 实际运行命令：`./gradlew :core:domain:test`（170 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机验证卷内/全书编号。
- 验证证据：`research/evidence/SP-0704-编号.png`。
- 尚未解决：自定义编号格式与起始值 UI 未实现；编号与统计联动属 P08。
- 下一步最小动作：执行 SP-0801「定义并实现统一字数统计规则」。

### 2026-12-12 · SP-0801 完成
- 当前任务与状态：SP-0801 DONE，下一任务 SP-0802（实现章节/作品字数汇总）。
- 已完成修改：新增 `WordCount` 与 `WordCountPolicy`。
- 实际运行命令：`./gradlew :core:domain:test`（182 个测试通过）。
- 验证证据：`docs/development/evidence/SP-0801-字数规则记录.md`。
- 尚未解决：emoji 字素簇未处理；汇总属 SP-0802。
- 下一步最小动作：执行 SP-0802「实现章节/作品字数汇总」。

### 2026-12-12 · SP-0802 完成
- 当前任务与状态：SP-0802 DONE，下一任务 SP-0803（实现活跃写作会话计时）。
- 已完成修改：新增 `WordCountRepository`；目录显示总字数与章节字数。
- 实际运行命令：`./gradlew :core:domain:test`（188 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机验证字数与外部修改刷新。
- 验证证据：`research/evidence/SP-0802-字数汇总.png`。
- 尚未解决：大项目统计性能；统计历史持久化属 SP-0803/0804。
- 下一步最小动作：执行 SP-0803「实现活跃写作会话计时」。

### 2026-12-12 · SP-0803 完成
- 当前任务与状态：SP-0803 DONE；下一任务 SP-0804（单部小说统计页面）。
- 已完成修改：新增 `WritingSessionTracker`；`AppPreferences` 存写作时长；`EditorScreen` 接入活动上报与后台写入。
- 实际运行命令：`./gradlew :core:domain:test`（195 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机验证显示与写入键。
- 验证证据：`docs/development/evidence/SP-0803-会话计时记录.md`。
- 新发现缺陷：快速打字并删除后误报「检测到外部修改」（并发保存导致），待修复。
- 下一步最小动作：修复该缺陷，再执行 SP-0804。

### 2026-12-12 · SP-0804 完成
- 当前任务与状态：SP-0804 DONE；下一任务 SP-0805（全局统计页面）。
- 已完成修改：新增 `ProjectStatisticsScreen`；导航加统计路由；编辑器底栏加入口。
- 实际运行命令：`./gradlew :core:domain:test`（195 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机验证统计页。
- 验证证据：`research/evidence/SP-0804-统计页面.png`。
- 尚未解决：趋势与累计时长未实现；空项目统计页未真机验证。
- 下一步最小动作：执行 SP-0805「实现全局统计页面」。

### 2026-12-12 · SP-0805 完成
- 当前任务与状态：SP-0805 DONE；下一任务 SP-0806（全文搜索与结果定位）。
- 已完成修改：新增 `GlobalStatisticsScreen`；作品管理页加入口；导航加全局统计路由。
- 实际运行命令：`./gradlew :core:domain:test`（195 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机验证全局统计。
- 验证证据：`research/evidence/SP-0805-全局统计.png`。
- 尚未解决：趋势/今日新增/累计时长未实现；空库与跨日边界未真机验证。
- 下一步最小动作：执行 SP-0806「实现全文搜索与结果定位」。

### 2026-12-12 · SP-0806 完成 / P08 完成
- 当前任务与状态：SP-0806 DONE；P08 全部完成，下一阶段 P09，首任务 SP-0901。
- 已完成修改：新增 `SearchRepository`；编辑器搜索覆盖层；导航支持 chapterId/cursor。
- 实际运行命令：`./gradlew :core:domain:test`（201 个测试通过）；`./gradlew :androidApp:assembleDebug`；真机验证搜索与跳转。
- 验证证据：`research/evidence/SP-0806-搜索.png`。
- 数据事故：多轮真机测试污染了测试项目正文，已清理已知测试字符串；后续测试改用独立测试项目。
- 尚未解决：跨章节搜索跳转未真机验证；全局搜索未实现。
- 下一步最小动作：执行 SP-0901「实现数据健康检查与诊断报告」。

### 2026-12-18 · 数据读写修复 + 工作区清理
- 当前任务与状态：数据安全全面修复完成（保存/冲突/标题持久化/元数据全局锁/创建删除回滚/快照恢复加固/删除恢复清理缓存/导入回滚检查/缓存同步/离开前快速保存）。
- 已完成修改：相关提交 136ca19、97131f1、0b618f4、3a2cea3、1bb4811、554fde4、f2a714c；清理全部调试用 `Log.d`（32 处，保留错误日志 `Log.w`）。
- 实际运行命令：`./gradlew :core:domain:test`（223 个测试通过）；`./gradlew :androidApp:assembleDebug`。
- 尚未解决：今日字数统计口径未定；撤销增强（重做/输入法组合合并/跨章持久化）未做；进程强杀在元数据与正文写之间的极小事务窗口（P09 数据健康）。
- 下一步最小动作：按用户验收结果继续。

### 2026-12-18 · 动态取色主题（B 方案，分支 feature/dynamic-color-theme）
- 决策：采用 B 方案——仅控件/强调色跟随系统主题色（primary/secondary/tertiary），正文与中性色保持固定深灰。
- 实现：`StillpageTheme` 按开关（`AppPreferences.dynamicColorEnabledFlow`，key `dynamic_color_enabled`，默认开）在 API 31+ 使用 `dynamicDarkColorScheme` 的强调色；设置 → 外观新增「动态取色」开关；编辑器加号/顶栏图标/工具栏/光标/选择柄/选区/滚动条三角/目录当前章节条/搜索高亮/设置页开关与滑块/热力图改用 `colorScheme.primary`；搜索片段高亮参数化。
- 验证：`./gradlew :androidApp:assembleDebug` 成功；真机（Android 13，系统 accent `#4F79A8`）安装后编辑器顶栏图标与右下角加号显示为动态主题色，正文保持中性（`本地截图`）。
- 未验证：切换系统壁纸/主题色后的动态跟随（需用户手动切换系统主题色）、动态取色开关关闭回退固定色的真机截图、Android 12 以下回退。
- 分支状态：`feature/dynamic-color-theme` 已提交 `2d7eeb3`，待用户验收后合并 master。

### 2026-12-18 · 动态取色升级为完整 MD3 动态取色风格（分支 feature/dynamic-color-theme）
- 变更：在 B 方案（仅强调色动态）基础上，升级为整套 MD3 动态色：背景/文字/面板/顶栏/菜单/工具栏/描边/错误色全部取 `dynamicDarkColorScheme(context)`；`surface` 映射 `surfaceContainerHigh`、`surfaceVariant` 映射 `surfaceContainerHighest` 以保持层次。
- 硬编码替换：编辑器菜单格/菜单文字/工具栏底/滚动条底/目录标题/遮罩（scrim）、顶栏标题（onBackground）改为动态 token。
- 验证：`./gradlew :androidApp:assembleDebug` 成功；真机（Android 13）安装后编辑器顶栏/正文背景/文字/加号/滚动条与弹出菜单均为 MD3 动态色（`本地截图`、`本地截图`）。
- 分支提交：`c11efa3`（完整 MD3 动态取色）；此前 `2d7eeb3`（B 方案）、`96c7305`（文档）。待用户验收后合并 master。

### 2026-12-18 · 动态取色关闭回退修复（分支 feature/dynamic-color-theme）
- 问题：关闭动态取色后，加号、顶栏图标/标题、工具栏、光标/选择柄/滚动条、目录、菜单、设置开关/滑块等仍显示动态色（上轮统一改成了 colorScheme.primary）。
- 修复：新增 `StillpageAccent` token 层（`LocalStillpageAccent`）：
  - 动态开：映射动态主题色/动态 onBackground 等；
  - 动态关（或 Android 12 以下）：`FixedStillpageAccent` 还原经典固定色（加号白、顶栏图标/标题 #C8C8C8、工具栏 #BBBBBB/#1A1A1A、光标/选择柄/滚动条三角 #D8D8D8、选区 25%、目录标题 #E2E2E2、当前条 #8D8D8D、菜单 #9A9A9A/#2A2A2A、滚动条底 #1F1F1F、搜索高亮 #E2E2E2/#4A4A4A、开关/滑块/字体选中 #8D8D8D/#6E6E6E/#1F1F1F、热力图灰阶）。
  - 涉及文件：`StillpageTheme.kt`、`EditorScreenV2.kt`、`HomeScreen.kt`、`LibraryScreenV2.kt`、`SettingsScreen.kt`、`WriteHeatmap.kt`。
- 验证：真机（Android 13）关闭动态取色（DataStore `dynamic_color_enabled=false`）后：背景 `#2A2A2A`、顶栏 `#1F1F1F`、顶栏图标灰白、加号白色（截图 `本地截图`，像素采样确认）；动态开启时 MD3 动态色保持（`本地截图`、`本地截图`）。
- 提交：`514e181`；待用户验收后合并 master。

### 2026-12-18 · 动态取色主题合并 master
- 合并：`feature/dynamic-color-theme` 已合并回 `master`（fast-forward 至 `b06ed43`），包含 B 方案→完整 MD3 动态取色→关闭回退经典固定配色→去掉外观说明文字。
- 合并后提交：`b06ed43 chore(settings): 去掉外观设置里动态取色的文字说明`。
- 验证：`./gradlew :androidApp:assembleDebug` 通过；真机验证动态开（MD3 动态色）与动态关（经典固定配色）两种模式。

### 2026-12-18 · 字体导入与系统宋体评估
- 系统宋体评估：真机存在 `/system/fonts/NotoSerifCJK-Regular.ttc`，但此前用 `FontFamily.Serif` 时中文实际显示非宋体（回退无衬线），且不同设备字体文件/回退策略不一致、无可靠检测方式；结论：**继续使用内置宋体**（约 4.2MB 子集），不自动改用系统宋体。
- 新功能：设置 → 字体，支持导入自定义字体（`.ttf/.otf/.ttc`，≤30MB，魔数校验，复制到应用私有 `files/fonts/`，原文件不动，可删除）；导入后自动应用到编辑器正文；已导入字体列表可切换；删除当前字体回退内置宋体；字体缺失/损坏自动回退。
- 数据：`EditorPreferences.customFontFile` + DataStore key `editor_custom_font`；仅影响正文显示（不改正文文件），界面/标题仍使用内置宋体。
- 验证（真机 Android 13）：导入 `NotoSansCJK-Regular.ttc`（19.5MB）→ 字体页显示已导入并应用 → 正文变为无衬线黑体；重启/重装应用后仍保持；删除字体 → 自动回退宋体；清理测试字体后私有 `files/fonts/` 为空、偏好无 `editor_custom_font`、设备测试文件已删除。
- 提交：`a05a5ca`（导入字体功能 + 单测）、`36da898`（偏好写入加固：NonCancellable + 导入/删除后立即落盘）。

### 2026-12-18 · 场景分隔线（工具菜单）+ 字体页精简
- 字体页去掉说明文字（「仅正文使用；原字体文件不会被修改。」）；后续界面尽量少用文字解释。
- 编辑器顶栏 ⋮ 工具菜单（搜索/替换/稿纸）新增「分隔」格：点击打开场景分隔线悬浮面板（与搜索/替换/稿纸同款样式）：
  - 预设 7 种：`＊ ＊ ＊`、`— — —`、`※ ※ ※`、`◇ ◇ ◇`、`……`、`──────`、空行；
  - 自定义分隔线输入框（上次自定义文本保存在 DataStore `custom_section_divider`，打开面板时回填）；
  - 点击预设或「插入」→ 在光标/选区处插入（前后各空行），关闭面板并恢复编辑器焦点；插入计入撤销栈、自动保存。
- 验证（真机 Android 13，测试书「测试」）：菜单出现「分隔」；面板显示预设与自定义输入；点 `＊ ＊ ＊` 后正文为「家具 + 空行 + ＊ ＊ ＊ + 空行」，字数 2→5 且自动保存；工具栏 ↩ 撤销恢复「家具」（2/2）；测试书已恢复原样，用户书未改动（9220 字）。
- 提交：`1852b39`（分隔功能 + 字体页去说明）；文档随本记录提交。

### 2026-12-18 · 分隔线面板调整：紧凑、加长、自定义列表
- 面板更紧凑：行距收紧（fontSize 15sp、行 padding 3dp、列表区最大高度 340dp 可滚动），标题/内边距缩小。
- 预设加长：`＊ ＊ ＊ ＊ ＊`、`— — — — —`、`※ ※ ※ ※ ※`、`◇ ◇ ◇ ◇ ◇`、`…… …… ……`、`────────────`、`（空行）`。
- 自定义分隔线改为「添加到列表」：输入框 + 「添加」→ 存入 `custom_dividers`（DataStore，换行分隔）并在列表显示（带 × 可删除）；点击列表项才插入正文；不再直接插入正文。旧单值 key `custom_section_divider` 弃用（历史值未迁移）。
- 验证（真机 Android 13，测试书「测试」）：面板显示紧凑与加长预设；输入 `====` → 点「添加」→ 列表出现 `====`（正文不变 6/6）；点 `====` → 正文插入（10/10）；工具栏 ↩ 撤销恢复 6/6；重开面板仍见 `====`（持久化）；点 × 删除 → `custom_dividers` 从偏好移除。
- 提交：`4a59a56`；文档随本记录。

### 2026-12-18 · 导入首段缩进修复 + 回车自动缩进
- 测试约定：真机测试验收由产品负责人在设备上进行（AI 不再执行 adb 真机 UI 测试）。
- 修复导入顶部缩进：`TxtChapterParser` 不再对整章内容 `trim()`（会去掉首段行首全角空格导致顶格），改为 `trimBlankLines` 只去除开头/结尾空行，保留每行行首缩进；单测 `TxtChapterParserIndentTest`。注意：已导入的旧书首段缩进已在导入时丢失，需重新导入原 TXT 才能恢复。
- 新功能「回车自动缩进」：用户输入单个换行时，在新段行首自动补两个全角空格（`　　`），光标位于缩进后；换行+缩进合并为一次撤销（`lastUndoText` 抑制第二次记录）；粘贴/替换/删除不触发；设置 → 编辑器 →「回车自动缩进」开关（默认开，DataStore key `editor_auto_indent`）；领域逻辑 `AutoIndent` + 单测 `AutoIndentTest`。
- 提交：`242f2d9`。
- 验证：`./gradlew :core:domain:test` 通过（含新增用例）；`./gradlew :androidApp:assembleDebug` 成功；已安装；真机行为验收交由负责人。

### 2026-12-18 · 新章初始缩进
- 新章（空正文）且开启「回车自动缩进」时：编辑器打开空章时自动在行首补两个全角空格（`　　`），光标置于缩进之后；关闭自动缩进时不补。
- 实现：`AutoIndent.initialIndentText(text, enabled)` + 编辑器 `LaunchedEffect(current.chapterId)`（直接读 DataStore 偏好，避免与异步状态竞态）；单测 `AutoIndentInitialTest`。
- 验证：`./gradlew :androidApp:assembleDebug` 成功；`./gradlew :core:domain:test` 通过；已安装；真机验收交由负责人。

### 2026-12-19 · 关于界面按概念图重做
- 排版：大标题「静页」居中（68sp）+ 实际版本号（24sp，来自 versionName=0.1.0）居中；简介、技术栈、开发者、项目地址、检查更新左对齐；底部「文字，超脱飞扬」贴底居中。
- 内容：简介按概念图；技术栈 Kotlin · Jetpack Compose · Material 3；开发者 bibimingming · DeepSeek · ChatGPT；项目地址暂无（仓库无 remote）。
- 检查更新：未接入在线更新（应用无网络权限），点击诚实提示「暂未接入在线更新」，不做假成功。
- 验证：assembleDebug 成功；已安装；真机验收交由负责人。

### 2026-12-19 · 工具菜单「整理」（文本排版整理）
- 编辑器顶栏 ⋮ 工具菜单新增「整理」格（第一行：搜索/替换/整理；第二行：稿纸/分隔）。
- 「整理」悬浮面板（紧凑列表）提供 6 项：自动排版（段首统一两个全角空格 + 清理行尾空白，保留空行结构）、段首缩进、取消段首空格、段间空行（每段之间恰一个空行）、取消段间空行、清理行尾空白。
- 交互：点击某项 → 计算整理结果；无变化提示「无需整理」；有变化弹出确认弹窗（标题「确认整理」+ 操作名）→ 确认后替换当前章节文本（光标位置保持/夹紧、恢复编辑器焦点、Toast「已整理」）；可一次撤销、自动保存；取消则回面板。
- 领域：`TextFormatter`（不合并/拆分段落，仅规范缩进、空行、行尾空白；兼容 CRLF）；单测 `TextFormatterTest`（8 用例）。
- 验证：`./gradlew :core:domain:test` 通过；`./gradlew :androidApp:assembleDebug` 成功；已安装；真机验收交由负责人。

### 2026-12-19 · 工具菜单「朗读」+ 面板去标题
- 面板去标题：整理、分隔、稿纸面板左上角的功能文字（整理/分隔线/稿纸）移除，面板更简洁。
- 工具菜单网格：第一行 搜索/替换/整理，第二行 稿纸/分隔/朗读（朗读在最后一格）。
- 朗读：调用系统 TTS（TextToSpeech）逐句朗读当前章节；`SpeechSegmenter` 按句末标点（。！？；等）与换行分句（省略号不作句末，句末引号并入同一句），保留原文索引；TTS `onStart` 跟踪当前句 → 编辑器 Canvas 以灰色色块（#9A9A9A 32%）覆盖当前句，并自动滚动到该句（上部约 100dp）；最后一读完自动结束、开关复位。
- 朗读面板：朗读开关（开=开始朗读，关=停止）、语速滑块 0.5×~2.0×（实时生效，偏好 `tts_speech_rate` 持久化，默认 1.0×）；TTS 未就绪提示「朗读不可用」、无内容提示「没有可朗读的内容」；TTS 中文不可用时回退系统默认语言；切章/离开编辑器在 onDispose 停止并释放 TTS。
- 验证：`./gradlew :core:domain:test` 通过（新增 `SpeechSegmenterTest` 5 用例）；`./gradlew :androidApp:assembleDebug` 成功；已安装；真机验收交由负责人。

### 2026-12-19 · 朗读面板调整：去语速，改朗读/暂停开关
- 去掉语速滑块与语速偏好（`tts_speech_rate` 清理）；面板只留两个开关：朗读（开=开始/恢复，关=停止并复位）、暂停（开=暂停当前朗读并保留当前句，关=从暂停句继续往下读，不从头开始）；暂停开关仅在朗读中可用。
- 开关选中使用主题特征色：`checkedTrackColor = primary`、`checkedThumbColor = onPrimary`（动态取色开启时跟随动态主题色，关闭时固定蓝灰）。
- 暂停/继续实现：暂停 = `tts.stop()` + `paused=true`（保留句子列表与当前索引）；继续 = 从当前句 `QUEUE_FLUSH` 重新入队剩余句子；`onDone/onError` 在暂停状态下不结束会话。
- 验证：`./gradlew :androidApp:assembleDebug` 成功；已安装；真机验收交由负责人。

### 2026-12-19 · 朗读开关颜色对齐设置页
- 朗读面板「朗读/暂停」开关颜色改为与设置页开关完全一致：`checkedThumbColor = LocalStillpageAccent.current.switchThumb`（固定模式灰白 #8D8D8D，动态取色开启时为动态主题色）；轨道 surface；未选中 onSurfaceVariant/surface/outline。
- 提交：`7156ac1`；已编译安装，真机验收交由负责人。

### 用户追加功能（2026-12-18 ~ 12-19，未纳入原任务书）
- 编辑器：目录折叠卷持久化与样式、搜索/替换（按章分组、范围联动、确认与进度、全书替换前快照保护、单条替换）、稿纸、场景分隔线（预设 + 自定义列表）、整理（自动排版/段首缩进/取消段首空格/段间空行/取消段间空行/清理行尾空白）、朗读（系统 TTS、灰色块跟踪、自动滚动、朗读/暂停开关、开关颜色对齐设置页）、导入首段缩进修复、回车自动缩进（新段与新章，可开关）、字体导入与正文切换
- 界面/主题：设置界面按概念图改版（5 大分类）、动态取色（完整 MD3 动态色 + 开关 + 关闭回退经典固定配色）、存储数据状态、关于界面重做、顶栏/面板样式、全局宋体、开关/滑块主题色
- 详细决策与验证记录见本文件 2026-12-18 / 12-19 各条。

### 2026-12-19 · GitHub 发布前收尾
- 清理旧版/原型代码与路由：删除 `EditorScreen.kt`、`EditorHost.kt`、`LibraryScreen.kt`、`WorksScreen.kt`、`prototype/*`、`data/db/*`（Room 验证用）及对应导航路由；移除未使用的 Room/KSP 依赖。
- 发布工程：`androidApp/build.gradle.kts` 增加 release 签名模板（`signing.properties`，已加入 `.gitignore`；模板 `signing.properties.example`）；`versionName` 更新为 `1.0.0`；应用图标替换为「静」字图标；`.gitignore` 补充 `*.jks/*.keystore/signing.properties/*.hprof/*.log`。
- 仓库文档：重写 `README.md`；新增 `LICENSE`（MIT）、`THIRD_PARTY_NOTICES.md` + `docs/licenses/NotoSerifCJK-copyright.txt`（Noto Serif SC / OFL 1.1）、`CHANGELOG.md`、`CONTRIBUTING.md`、`.github/workflows/android.yml`、Issue/PR 模板、`docs/development/evidence/README.md`。
- 脱敏与通用化：本机路径（JDK/SDK）、设备型号、临时截图路径引用批量通用化/改为「本地截图」；数据事故记录脱敏；历史文档顶部加注。
- 任务状态：P09 更新为进行中（SP-0901 IN_PROGRESS、SP-0902 REVIEW、SP-0905 IN_PROGRESS）；删除已合并分支 `feature/dynamic-color-theme`。
- 验证：`./gradlew :core:domain:test`（256 通过）；`./gradlew :androidApp:assembleDebug`、`:androidApp:assembleRelease`（无正式签名时回退 debug 签名）成功；从干净 clone（`git clone` 后仅补 `local.properties`）运行 `:core:domain:test :androidApp:assembleDebug` 成功，256 测试 0 失败，clone 中无 keystore/签名/正文/research 文件。

### 2026-12-19 · 流畅度专项排查与优化（第一轮）
- 排查发现的主要性能热点（代码分析）：
  1. 输入路径每字符执行重活：全文 `WordCount`、目录摘要（全文 replace/trim）、目录列表重建、`EditorCache.rememberCatalog`；光标字数每次光标变化扫描全文；这些状态更新还会触发巨大的 `EditorScreenV2` 整函数重组。
  2. 选择手柄拖动热区在组合中读取 `layoutResult` → 每次文本布局变化（每字符输入）重组整个编辑器。
  3. 滚动条在组合中读取 `scrollBarX.value` / `scrollState.value`（条件与比例计算）→ 滚动/滑动动画每帧重组整个编辑器。
  4. 搜索结果列表用 `Column + verticalScroll` 全量渲染所有章节与片段 → 结果多时卡顿。
  5. 后续待办：IME inset 在组合中读取（键盘动画每帧重组）、自绘 Canvas 整层每帧重绘（光标呼吸动画/搜索高亮路径）、巨型 composable 拆分、长文本 Compose `BasicTextField` 重排开销（与原生 EditText 的根本差距评估）。
- 第一轮已优化：
  1. 输入节流：字数/目录摘要/目录缓存更新延后到输入停止 150ms（`collectLatest + delay`）；光标字数 120ms；摘要只取前 200 字符；目录缓存改用 `buildCatalogFromSources` 直接由最新 maps 构建。
  2. 正文 `TextStyle` 用 `remember`（字体/字号/行距/颜色变化才重建）。
  3. 滚动条抽为独立子组件 `EditorScrollBar`：滚动位置在 `offset {}` 布局阶段读取；显隐动画只重组该子组件。
  4. 选择手柄热区抽为 `SelectionHandleLayer`（布局/选区在子组件读取），消除每次布局变化重组整个编辑器。
  5. 搜索结果改 `LazyColumn`（每组一个 item，组内保留展开/收起动画与折叠状态）。
- 验证：`./gradlew :androidApp:assembleDebug` 成功；`./gradlew :core:domain:test` 256 通过；已安装；流畅度效果待负责人在真机对比验收（建议场景：长章连续输入、滚动、目录滚动、搜索结果多、键盘弹出/收起、朗读滚动）。
- 提交：`2802e44`（第一轮优化）；图标改为「页」：`42607b4`。

### 2026-12-19 · 流畅度专项 · 第二轮：选择文本卡顿
- 现象：仅滑动正文流畅；一旦选择文本即掉帧卡顿；选择区域划出屏幕后恢复流畅。
- 定位（选择期间每帧触发的开销）：
  1. 整层自绘 Canvas 每帧重绘：Canvas 中绘制选择手柄并读取选区；光标呼吸动画持续运行；光标位置动画 effect 在选区变化时仍每帧计算/启动动画并改写 `cursorAnimating`/`cursorPosAnim`。
  2. 选择手柄 `SelectionHandleDragBox`：`pointerInput` 以选区范围为 key → 拖动时每帧重建手势检测器；`dragOffset` 也随选区每帧重置。
  3. 每帧全文拷贝：选择手柄热区 `textState.text.toString().length`；光标字数 effect 在选区变化时仍 `substring(0, cursor)` 并扫描；光标位置 effect 每帧 `textState.text.toString()`。
- 优化（本轮）：
  1. **选择文本时隐藏光标**：光标呼吸循环检测到选区非空即停止动画（`cursorBlinkAlpha=0` 并挂起等待取消选择），Canvas 不再每帧重绘整层；光标位置 effect 与光标字数 effect 在选区非空时跳过。
  2. **手柄移出大 Canvas**：`HandleDot` 小 Canvas 自绘手柄圆点（仅小区域重绘）；大 Canvas 删除选区读取与手柄绘制。
  3. **拖动手柄 pointerInput 稳定**：以 `Unit` 为 key，用 `rememberUpdatedState` 读取最新选区/布局；每帧重置拖动偏移避免累积；热区文本长度改用布局文本长度（不再全文拷贝）。
- 验证：`./gradlew :androidApp:assembleDebug` 成功；`./gradlew :core:domain:test` 256 通过；已安装；真机流畅度待负责人验收（场景：长按/拖动选择、跨多行/长选区、快速拖动选择柄、取消选择后光标恢复）。
- 若仍不够流畅，后续可选：自绘选择高亮（透明系统选区 + 仅可见区域绘制）、可见区覆盖层渲染自绘层、长文本编辑组件方案评估。
- 提交：本轮提交见 Git 记录（perf(editor): 选择文本性能优化）。

### 2026-12-19 · 流畅度专项 · 第三轮：选择高亮改屏幕级覆盖层 + 修复手柄消失
- 反馈：第二轮后选择柄消失；选择区域在屏幕内滚动仍卡。
- 修复：
  1. **选择柄消失**：上一轮把 `SelectionHandleLayer`（含手柄圆点小 Canvas）放在正文 `Box` 之外（滚动 Column 子项），坐标系错位导致手柄画到文本下方/不可见 → 移回正文 `Box` 内（Canvas 之后、Box 关闭之前），坐标与正文一致，手柄圆点恢复正常显示，拖动热区位置同时修正。
  2. **选择后滚动仍卡**：系统选区底色（Compose 文本内部绘制）在选区可见且滚动时导致文本层每帧重绘（大文本 + 选区路径）→ 将系统 `backgroundColor` 设为透明；新增屏幕级 `SelectionHighlightOverlay`（根 Box 内、滚动内容之后）：读取文本 Box 屏幕位置（`onGloballyPositioned`）与滚动位置，仅按可见行计算选区字符范围并绘制路径（`getPathForRange`），滚动/拖动时只重绘屏幕大小的覆盖层；选区滚出屏幕不绘制。
- 验证：`./gradlew :androidApp:assembleDebug` 成功；`./gradlew :core:domain:test` 256 通过；已安装；真机验收交由负责人（重点：选择柄显示与拖动、选区高亮位置/颜色、选择后滚动、跨屏选区、取消选择）。
- 提交：perf(editor): 选择高亮改屏幕级覆盖层、修复选择柄位置。

### 2026-12-19 · 1.0.0 正式签名发布包与真机安装
- 生成发布用 keystore（保存在仓库外本地目录，**不入库**）；仓库根创建 `signing.properties`（`.gitignore` 已忽略，不入库，模板见 `signing.properties.example`）。
- `./gradlew :androidApp:assembleRelease` 成功：`androidApp/build/outputs/apk/release/androidApp-release.apk`（12.7 MB，APK Signature Scheme v2，证书 `CN=Stillpage`）。
- 校验：`apksigner verify` 通过；`aapt2 dump badging`：`com.stillpage` / versionName `1.0.0` / versionCode 1 / minSdk 26 / targetSdk 36 / 应用名「静页」/ 无网络权限。
- 真机安装（HONOR 真机 / Android 13）：旧 debug 版与发布签名不一致无法覆盖，已卸载旧版后安装正式包成功；`versionName=1.0.0`；启动 `MainActivity` 正常，无崩溃日志。
- 卸载影响：应用私有数据（DataStore 设置、导入字体、目录选择记忆、稿纸/自定义分隔、缓存）重置；小说库文件在 SAF 外部目录不受影响，需在书库重新选择小说库目录；旧 debug 数据已备份到本机（不入库，仅本地参考）。
- 后续：关于页「项目地址」待上传 GitHub 后回填；打 tag `v1.0.0` 发布 Release 并附签名 APK；后续版本升级必须沿用同一 keystore。

### 2026-12-19 · 1.0.0 发布版默认值修复（默认暗色 + 默认宋体）
- 问题：首次打开为动态取色（应为固定暗色经典主题）；编辑器默认正文字体为系统字体（应为宋体）。
- 修复：
  1. `DYNAMIC_COLOR_DEFAULT` 由 `true` 改为 `false`：首次打开默认固定暗色经典主题；设置→外观仍可开启动态取色（Android 12+；用户手动开启过的偏好保留）。
  2. `getEditorPreferences` 字体缺省逻辑由 `else -> SANS` 改为默认 `SERIF`（宋体）；新增一次性迁移 `editor_font_default_migrated`：旧版本默认值写入的 SANS 视为默认值迁移回宋体，之后用户主动选择黑体/系统字体照常保存生效。
- 重新构建 release（同一正式签名）：覆盖安装到真机成功（保留数据，versionName 1.0.0，启动正常无崩溃）；APK SHA-256 `001320e631e2227fcf1c33c65ec7d9ac94f2eb3637ec2f04b4be014727143859`。
- 验证：`./gradlew :core:domain:test` 256 通过；`assembleDebug`、`assembleRelease` 成功；已覆盖安装；真机效果待负责人确认。

### 2026-12-19 · 关于页项目地址 + GitHub 仓库准备
- 关于页：项目地址改为 `https://github.com/bibimingming/StillPage`（主题色、可点击，经系统浏览器打开，失败提示「无法打开链接」）；去掉「检查更新」入口。
- GitHub 仓库准备：已配置 `origin`（https://github.com/bibimingming/StillPage.git）；已 fetch 并合并远程初始提交（远程 LICENSE 与本地相同；远程占位 README 冲突已选本地完整 README）；本地分支由 `master` 改名为 `main` 以对齐远程默认分支。
- 推送：本机无 GitHub 凭据（未安装 gh、无 credential helper、无 SSH key），`git push -u origin main` 需要用户完成认证后执行（PAT / SSH / gh auth login）。
- 重新构建 release（同签名）并覆盖安装到真机成功（保留数据，versionName 1.0.0）；APK 副本已更新。
