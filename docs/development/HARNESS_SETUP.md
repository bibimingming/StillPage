# Harness 与 Skill 接入记录

本文件是 SP-0002「接入 DeepSeek Harness 与 Skill」的交付物，记录模型实际读取规范的方式与证据。
规范内容本身不在此重复，避免出现第二份会分叉的规则。

## 1. 接入位置

| 内容 | 位置 | 说明 |
|---|---|---|
| 开发 Skill | `.dsh/skills/SKILL.md` | Harness 项目级 Skill 目录，会话中通过 skill 工具加载 |
| 产品与工程规范 | `docs/PRODUCT_ARCHITECTURE.md` | 唯一权威副本（产品架构第 31 节要求的位置） |
| 仓库协作规则 | `AGENTS.md` | 位于仓库根，Harness 会作为工作区指令自动注入 |
| 任务书 | `docs/development/` | 阶段、任务、进度与模板 |
| 工具链记录 | `docs/TOOLCHAIN.md` | 版本与构建命令 |

- Skill 的 `name` 为 `stillpage-development`，描述覆盖静页产品决策、Kotlin/Android、项目文件、编辑器、持久化、备份、统计、搜索与跨平台。
- 三处规则的关系：`SKILL.md` 是行为规范主源；`AGENTS.md` 是必须常驻的精简红线；`PRODUCT_ARCHITECTURE.md` 是产品与数据格式基线。三者冲突时以用户最新确认的决策为准，并同步更新三处。

## 2. 本次会话的加载证据

- 通过 `skill` 工具加载 `stillpage-development`，返回内容包含 15 个二级节（强制规则、产品定位、平台策略、架构边界、文件与数据规则、保存备份恢复、编辑器门槛、统计搜索、Flash 工作方式、开发循环、独立审查、Git、沟通、报告模板、Definition of Done）。
- `AGENTS.md` 在工作区中被识别为项目指令并注入会话。
- 模型在真实任务中已按规范行动：先只读勘察、区分 MUST/RECOMMENDED/UNDECIDED/LATER、不猜版本与命令、未运行测试明确标注。
- 模型已能准确复述以下三点（对应 SP-0002 验收标准）：
  1. 项目定位：本地优先、专注长篇小说创作、正文为普通 TXT/Markdown 文件、核心功能离线可用。
  2. Android 技术路线：Kotlin + Jetpack Compose 外壳 + 原生 EditText 正文编辑器 + SAF 文件访问 + Room 索引 + DataStore 偏好。
  3. 最高数据安全原则：保护用户正文优先于编辑正确性，再优先于功能与视觉；保存不得假成功、恢复前保护当前版本、不静默覆盖外部修改。

## 3. 加载方式与限制

- Harness 的 Skill 目录与加载机制随版本变化。本仓库只依赖「Skill 文件位于 `.dsh/skills/`、会话中按名称加载」这一实际可用方式，不假定其他命令。
- 任务文件中出现的 `.dsh/skills/SKILL.md` 与 `docs/PRODUCT_ARCHITECTURE.md` 均为仓库根相对路径，供人机直接读取。
- 若 Skill 加载失败，应按 Harness 当前版本官方说明排查，不臆造安装命令。

## 4. 更新策略

1. 产品决策变化：先更新 `docs/PRODUCT_ARCHITECTURE.md`，再同步 `SKILL.md` 与 `AGENTS.md` 中受影响条目。
2. 行为规范变化：更新 `SKILL.md`，并检查 `AGENTS.md` 是否仍与之一致。
3. 每次更新在 `docs/development/PROGRESS.md` 的「决策与风险日志」记录日期、原因与影响。
4. 不为通过任务而弱化数据安全规则；规则冲突时暂停并请用户裁决。
