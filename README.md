# 静页（Stillpage）

本地优先、专注长篇小说创作的写作工具。用户正文始终是普通 UTF-8 TXT / Markdown 文件，
核心写作功能离线可用，不依赖账号、云服务或联网激活。

当前处于 **P00 项目接入与基线勘察** 完成、即将进入 **P01 关键技术预研** 的阶段。
产品功能尚未开始实现，现有工程只包含可构建骨架与一个领域基础对象。

## 目录结构

```text
stillpage/
├── AGENTS.md                      # 仓库协作规则（红线、流程、Git 约束）
├── .dsh/skills/SKILL.md           # stillpage-development Skill（Harness 加载）
├── docs/
│   ├── PRODUCT_ARCHITECTURE.md    # 产品与工程规范（唯一权威副本）
│   ├── TOOLCHAIN.md               # 工具链版本与构建说明
│   └── development/               # 分阶段任务书（P00–P09，55 个任务）
│       ├── README.md
│       ├── TASK_INDEX.md
│       ├── PROGRESS.md            # 任务状态（唯一状态来源）
│       ├── phases/
│       └── tasks/
├── core/domain/                   # 纯 Kotlin 领域层（不依赖 Android）
├── androidApp/                    # Android 应用模块
├── gradle/libs.versions.toml      # 版本集中锁定
├── settings.gradle.kts
└── build.gradle.kts
```

`research/` 为本地调研资料，已在 `.gitignore` 中排除；`local.properties` 记录本机 SDK 路径，同样不入库。

## 快速开始

环境要求：JDK 17、Android SDK（platform 36、build-tools 35/36）。详细版本见 [docs/TOOLCHAIN.md](docs/TOOLCHAIN.md)。

```bash
export JAVA_HOME="$HOME/.jdks/jdk-17.0.21+9"
export PATH="$JAVA_HOME/bin:$PATH"

./gradlew :core:domain:test          # 领域层单元测试
./gradlew :androidApp:assembleDebug  # 构建 Debug APK
./gradlew projects                   # 查看模块
```

## 文档索引

| 文档 | 用途 |
|---|---|
| [AGENTS.md](AGENTS.md) | 协作红线与开发流程，人机共同遵守 |
| [docs/PRODUCT_ARCHITECTURE.md](docs/PRODUCT_ARCHITECTURE.md) | 产品定位、功能规格、数据格式、架构与验收基线 |
| [.dsh/skills/SKILL.md](.dsh/skills/SKILL.md) | 开发行为规范（数据安全、测试、审查、Git 规则） |
| [docs/TOOLCHAIN.md](docs/TOOLCHAIN.md) | 工具链版本、构建命令、已验证记录 |
| [docs/development/TASK_INDEX.md](docs/development/TASK_INDEX.md) | 阶段路线图与 55 个任务索引 |
| [docs/development/PROGRESS.md](docs/development/PROGRESS.md) | 任务状态与交接记录 |

## 数据安全底线（摘要）

- 正文以 TXT/Markdown 文件为主要持久化载体，数据库只能保存索引、统计与缓存。
- 保存成功必须以底层写入成功为依据；失败不得提示成功。
- 不静默覆盖外部修改；恢复前保护当前版本。
- 项目、卷、章节使用稳定 ID，不得由标题或文件名推导。
- 完整规则见 AGENTS.md 与产品架构文档。
