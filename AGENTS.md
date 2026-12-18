# AGENTS.md

本文件是静页（Stillpage）仓库的协作约定，供人与 AI 助手共同遵守。
完整产品与工程规范见 [docs/PRODUCT_ARCHITECTURE.md](docs/PRODUCT_ARCHITECTURE.md)。
开发行为规范见 [.dsh/skills/SKILL.md](.dsh/skills/SKILL.md)。
分阶段任务书与进度见 [docs/development/PROGRESS.md](docs/development/PROGRESS.md)。
工具链与构建记录见 [docs/TOOLCHAIN.md](docs/TOOLCHAIN.md)。

## 规则来源与更新策略

1. 产品与数据格式基线：`docs/PRODUCT_ARCHITECTURE.md`（唯一权威副本）。
2. 开发行为规范：`.dsh/skills/SKILL.md`（Harness 加载）。
3. 本文件只提炼必须常驻的红线与流程，不复制完整规则，避免出现第二份会分叉的规范。
4. 三者冲突时以用户最新确认的决策为准，并同步更新相关文件。
5. 每次规则变更记录到 `docs/development/PROGRESS.md` 的决策日志。

## 产品定位（摘要）

静页是一款本地优先、专注长篇小说创作的写作工具。

- 用户正文归用户所有，以普通 UTF-8 TXT / Markdown 文件为主要持久化载体。
- 核心写作功能离线可用，不依赖账号、云服务或联网激活。
- 深色、极简、低干扰；正文始终是界面中心，目录与管理工具按需呼出。
- 不加入 AI 续写、账号、会员、广告、社区、社交、复杂世界观数据库等功能。

## 不可违反的底线

1. 不得把正文仅存入数据库；数据库只能保存索引、统计和缓存。
2. 不得吞掉保存错误，也不得在写入未成功时提示保存成功。
3. 不得静默覆盖外部修改；必须进入冲突保护流程。
4. 项目、卷、章节必须有稳定且唯一的 ID，不得由标题或文件名推导。
5. 项目格式必须有 `format_version`；格式变更需迁移、备份与回滚方案。
6. 自动备份与手动快照是两种功能，不能互相替代。
7. 恢复前先保护当前版本，校验失败不得恢复。
8. 应用卸载不得删除用户小说库。
9. 编辑器行为优先于视觉效果：中文输入、光标、选区、撤销重做、长文本性能必须实测。
10. 不得用空实现、硬编码假数据或 TODO 冒充已完成功能。

## 实时反馈原则（强制）

1. **所有数据更新必须实时反映到界面**：保存、重排、重命名、删除等操作完成后，界面立即更新（本地内存状态先更新，写盘后台进行）。
2. **禁止"需重新进入页面/重启应用才看到变化"**的实现；数据变更后 UI 必须立即重绘。
3. 拖拽排序、字数、标题、编辑时间等显示项，变更后同一帧/下一帧内更新。
4. 写盘仍以文件为唯一权威：本地显示先更新，写盘失败时以下次加载的文件为准。

## 分层边界

- `core/domain`：纯 Kotlin，不依赖 Android SDK 或 Compose。
- 后续 `core/application`、`data/*`：通过接口访问文件与数据库。
- `androidApp`：Compose 外壳、原生 `EditText` 编辑器适配、SAF 文件访问。
- 文件读写与数据库操作必须异步执行，不得阻塞主线程。
- 避免巨型 ViewModel、巨型 Compose 页面和无关抽象。

## Git 版本管理规范（强制）

1. **每次改动前确认工作区干净**：`git status` 无未提交改动；有则先说明再处理。
2. **每完成一个可验证的小功能就提交**：先 commit（清晰 message：`feat/fix/docs(<scope>): 摘要`），再编译/真机验证，再汇报。
3. **回退必须用 Git**：`git revert <commit>` 或 `git checkout <commit> -- <file>`；禁止用手写代码「改回去」冒充回退。
4. **数据测试前先提交**，并额外备份目标文件（`/tmp` 或项目目录），测试后恢复。
5. **大改动先建分支**（如 `feature/<主题>`），验证通过再合并回主线。
6. 禁止 `reset --hard`、`clean -fd`、强制推送；不提交 `build/`、`research/`、`local.properties`。

## 开发流程

1. 先读规范相关章节和现有代码，再提出计划。
2. 一次只做一个小任务，并给出验收标准。
3. 修改前列出将改动的文件；修改后列出真实改动。
4. 运行真实存在的 Gradle 任务与测试，未运行就明确写"未运行"。
5. 汇报区分"已实现 / 已编译 / 已测试 / 已在真机验证"。
6. 不经授权不提交 Git，不执行 `reset --hard`、`clean -fd`、强制推送。

## 本地环境（本机）

- JDK：`<你的 JDK 17 目录>`
- Android SDK：使用本机 Android SDK 目录（通过 `local.properties` 中的 `sdk.dir` 指定，不入库）
- 构建工具：AGP 8.13.2、Gradle 8.14、Kotlin 2.3.21（见 `gradle/libs.versions.toml`）
- 网络：构建需访问 Google Maven / Maven Central；如网络受限，按环境配置 Gradle 代理。
- 仓库：`settings.gradle.kts` 优先使用阿里云镜像，并保留 google / mavenCentral 回退。

命令行构建前需要 JDK 在 PATH 中：

```bash
export JAVA_HOME="<你的 JDK 17 目录>"
export PATH="$JAVA_HOME/bin:$PATH"
```

## 常用命令

```bash
./gradlew :core:domain:test      # 领域层单元测试
./gradlew :androidApp:assembleDebug   # 构建 Debug APK
./gradlew projects               # 查看模块
```

## 当前阶段

- P00–P08（基线、预研、骨架、书库、文件访问、编辑器、保存/恢复、卷章、统计与搜索）已完成。
- P09（数据健康、性能/生命周期验收、发布配置与首发签收）尚未完成。
- 另有一批用户追加功能已实现（设置改版、动态取色、字体导入与正文切换、替换、稿纸、分隔、整理、朗读、回车/新章自动缩进等），记录见 `docs/development/PROGRESS.md`。
