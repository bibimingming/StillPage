# 静页 Android 模块化开发任务手册

**版本：1.0**  
**目标模型：DeepSeek V4.1 Flash**  
**执行环境：DeepSeek Harness**  
**首发平台：Android**

## 本包用途
把静页开发拆成小型、可独立执行、可暂停恢复、可验收的 Markdown 任务。任务设计遵循随包提供的 DeepSeek 开发 Skill 与产品架构基线。

## 目录结构（已并入仓库 `docs/development/`）
```text
stillpage/
├── docs/
│   ├── PRODUCT_ARCHITECTURE.md    # 产品与工程规范（唯一权威副本）
│   └── development/
│       ├── README.md              # 本文件
│       ├── TASK_INDEX.md
│       ├── PROGRESS.md
│       ├── TASK_TEMPLATE.md
│       ├── phases/                # 阶段入口与阶段出口条件
│       └── tasks/                 # 每个任务一个独立 MD
└── .dsh/skills/SKILL.md           # 开发 Skill（Harness 实际加载位置）
```

> 任务书中引用的 `.dsh/skills/SKILL.md` 与 `docs/PRODUCT_ARCHITECTURE.md`
> 都是仓库根相对路径，不再保留重复副本，避免规则分叉。

## 任务数量
共 55 个原子任务，分为 10 个阶段。任务预估按专注工作时间估算，不包含等待下载、设备调试和返工时间。

## 推荐使用方法
1. 任务书已放在仓库 `docs/development/`，无需再复制；Skill 位于 `.dsh/skills/SKILL.md`，按 Harness 当前版本支持的方式加载。
2. 确保仓库根目录有 `AGENTS.md`，并保持它与 `.dsh/skills/SKILL.md` 一致。
3. 从 `TASK_INDEX.md` 选择当前阶段最早且依赖已满足的任务。
4. 在 Harness 中指定任务文件，例如：

```text
请加载 stillpage-development Skill，并阅读：
docs/development/TASK_INDEX.md
docs/development/PROGRESS.md
docs/development/tasks/SP-0001.md
本次只执行 SP-0001。严格遵守任务文件的范围和验收标准。
先检查，不要直接修改；先给我实施计划。
```

5. 任务验收通过后，由你确认更新 `PROGRESS.md` 和任务状态。
6. 每次结束时保留交接记录，方便下一次会话继续。

## 并行开发规则
默认串行推进。只有当任务依赖已满足、修改文件集合不重叠、没有共享数据格式/接口变更时才考虑并行。初期不建议多个 Agent 同时修改同一仓库。

## 任务粒度
多数任务预估 1–5 小时专注时间；复杂任务允许拆成更小任务。若单次任务超出 1–2 个工作日，应先新增子任务，不要让模型一次性完成。

## 变更管理
- 产品需求变化：先更新产品架构，再调整相关任务。
- 技术决策变化：记录到 `TECHNICAL_DECISIONS.md`，并检查下游任务。
- 文件格式变化：必须补充迁移、备份、回滚和兼容测试任务。
- 不删除已完成任务的验收证据。
- 所有状态由真实验收结果驱动。

## 初始执行顺序
第一项从 `SP-0001` 开始。初期建议只推进 P00 与 P01，完成技术验证后再大规模实现产品功能。
