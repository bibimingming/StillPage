# 静页 DeepSeek 开发 Skill

**版本：2.0**  
**主要开发环境：DeepSeek Harness + DeepSeek V4.1 Flash**  
**当前开发起点：Android**

这是一套项目级 AI 开发行为规范，不是可执行程序，也不会自动安装到 DeepSeek Harness。需要将目录复制到 Harness 当前版本支持的 Skill/项目规则位置，并按其官方说明启用。

## 文件结构

```text
stillpage-development/
├── SKILL.md
├── README.md
└── references/
    └── PRODUCT_ARCHITECTURE.md
```

- `SKILL.md`：强制开发规范、DeepSeek/ Harness 工作流、数据安全、测试和审查规则。
- `references/PRODUCT_ARCHITECTURE.md`：静页产品与工程架构基线。

## 推荐接入方式

1. 在静页代码仓库中建立项目级规则文件 `AGENTS.md`（可先将本 Skill 的核心约束摘要放入其中，避免重复维护两套互相冲突的规则）。
2. 将 `stillpage-development` 目录复制到 DeepSeek Harness 当前版本支持的 Skills 目录。
3. 在每次新任务中明确要求使用 `stillpage-development` Skill。
4. 确保模型能读取本 Skill、产品架构文档、仓库代码和测试。
5. 首次接入先让模型只检查仓库并给出开发计划，不要直接修改代码。

> Harness 的 Skill 目录、加载机制和命令可能随版本变化。本包不假定某个固定路径或命令；请以你安装版本的官方说明为准。

## 推荐首条指令

```text
请加载并严格遵守 stillpage-development Skill。
本次只做项目勘察，不修改任何文件。
请阅读产品架构和仓库规则，检查当前 Git 状态、Android 工程结构、Gradle/Kotlin/AGP 版本、现有代码和测试。
最后给我：
1. 当前工程状态；
2. 与静页产品规范的差距；
3. 技术风险；
4. 最适合开始的一个最小任务；
5. 该任务的验收标准和真实可用的测试命令。
不要猜测不存在的文件、依赖、命令或 API。
```

## 推荐任务粒度

优先拆成 0.5～2 天内可验证的小任务，例如：

- 创建空白 Android 工程并成功构建。
- 建立主题与导航骨架。
- 实现作品库空状态页面。
- 建立项目元数据模型和序列化测试。
- 验证 SAF 目录选择与持久 URI 权限。
- 单独验证 EditText 中文输入、撤销和长文本。

不要把“开发完整作品库”“实现完整编辑器”“完成整个应用”作为一个任务。

## 版本维护

产品决策变化时，先更新 `references/PRODUCT_ARCHITECTURE.md`，再同步更新 `SKILL.md`。项目文件格式、正文存储和数据安全规则的变更必须有迁移与回滚方案。
