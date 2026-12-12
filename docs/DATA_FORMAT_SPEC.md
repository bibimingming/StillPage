# 静页项目文件格式规范 v1

> 状态：**已冻结（v1）**
> 对应任务：SP-0401
> 适用平台：Android、Linux 桌面（未来 Windows 复用同一格式）
> 变更规则：任何字段、目录或语义变更必须先更新本文档，并说明兼容性影响与迁移方案。

## 1. 设计目标

- 正文以普通 UTF-8 TXT / Markdown 文件存放，用户可直接用文件管理器查看与备份。
- 元数据（`library.json`、`project.json`）只描述结构，不承载正文。
- 稳定 ID 与标题、文件名解耦，重命名不破坏身份。
- 项目在 Android 与桌面之间可通过普通文件复制迁移。
- 未知字段不得被旧版本静默丢弃。

## 2. 小说库目录结构

```text
Stillpage/                          # 用户选择的库根目录（SAF 或普通路径）
├── library.json                    # 库索引（可重建缓存，非权威）
└── 星海之下/                        # 项目目录（名字可改，身份以 project_id 为准）
    ├── project.json                # 项目元数据（权威结构）
    ├── chapters/
    │   ├── <chapter_id>.txt        # 章节正文，UTF-8
    │   └── <chapter_id>.md         # Markdown 章节（如启用）
    ├── backups/
    │   ├── automatic/
    │   │   └── <chapter_id>/
    │   │       └── <timestamp>.txt # 自动备份的历史版本
    │   └── snapshots/
    │       └── <timestamp>/        # 手动快照：项目级完整副本
    │           ├── project.json
    │           └── chapters/...
    └── assets/                     # 预留资源目录，v1 可为空
```

约定：

- 项目目录名不参与身份判定；重命名项目文件夹后仍通过 `project.json` 的 `project_id` 识别。
- 同名项目允许，目录名冲突时由实现追加区分后缀，`project_id` 仍是唯一身份。
- `backups/` 与 `assets/` 由应用维护，用户删除它们不影响正文恢复（正文在 `chapters/`）。

## 3. 通用编码与路径规则

| 项目 | 规则 |
|---|---|
| 文本编码 | UTF-8，写入不带 BOM；读取兼容 BOM |
| 换行 | 写入使用 `\n`；读取兼容 `\r\n` |
| 路径 | 项目内使用相对路径，统一正斜杠 `/`；禁止绝对路径与 `..` |
| 时间 | ISO 8601 UTC，如 `2026-12-11T15:30:00Z` |
| 数字 | 排序字段为从 0 开始的非负整数 |
| ID | UUID 字符串（小写，带连字符） |

## 4. `library.json`

小说库索引，**只是缓存**：删除后可通过扫描项目目录重建。

```json
{
  "format_version": 1,
  "projects": [
    {
      "project_id": "123e4567-e89b-12d3-a456-426614174000",
      "folder": "星海之下",
      "last_opened_at": "2026-12-11T16:45:12Z"
    }
  ]
}
```

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `format_version` | int | 是 | 当前为 1 |
| `projects` | array | 是 | 可为空数组 |
| `projects[].project_id` | string(UUID) | 是 | 与 `project.json` 的 `project_id` 一致 |
| `projects[].folder` | string | 是 | 相对库根的目录名 |
| `projects[].last_opened_at` | string(ISO8601) | 否 | 最近打开时间 |

重建规则：索引缺失或损坏时，扫描库根下含 `project.json` 的目录，读取每个项目的 `project_id` 与标题重建。

## 5. `project.json`

```json
{
  "format_version": 1,
  "project_id": "123e4567-e89b-12d3-a456-426614174000",
  "title": "星海之下",
  "created_at": "2026-12-11T15:30:00Z",
  "updated_at": "2026-12-11T16:45:12Z",
  "volumes": [
    {
      "id": "223e4567-e89b-12d3-a456-426614174111",
      "title": "第一卷 雨夜",
      "order": 0
    }
  ],
  "chapters": [
    {
      "id": "323e4567-e89b-12d3-a456-426614174222",
      "title": "第一章 雨夜",
      "volume_id": "223e4567-e89b-12d3-a456-426614174111",
      "order": 0,
      "file": "chapters/323e4567-e89b-12d3-a456-426614174222.txt"
    }
  ]
}
```

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `format_version` | int | 是 | 当前为 1 |
| `project_id` | string(UUID) | 是 | 稳定项目 ID，不由标题或目录名派生 |
| `title` | string | 是 | 作品标题，可为空字符串 |
| `created_at` | string(ISO8601) | 是 | 创建时间 |
| `updated_at` | string(ISO8601) | 是 | 最近编辑时间（元数据或正文变化时更新） |
| `volumes` | array | 是 | 可为空 |
| `volumes[].id` | string(UUID) | 是 | 稳定卷 ID |
| `volumes[].title` | string | 是 | 卷标题 |
| `volumes[].order` | int | 是 | 卷内排序，从 0 开始 |
| `chapters` | array | 是 | 可为空 |
| `chapters[].id` | string(UUID) | 是 | 稳定章节 ID |
| `chapters[].title` | string | 是 | 章节标题 |
| `chapters[].volume_id` | string(UUID) \| null | 是 | null 表示不属于任何卷 |
| `chapters[].order` | int | 是 | 在所属卷（或无卷区域）内的排序 |
| `chapters[].file` | string | 是 | 相对项目根的正文路径 |

### 校验规则

1. `volumes[].id` 在项目内唯一。
2. `chapters[].id` 在项目内唯一。
3. `chapters[].volume_id` 必须为 null 或指向存在的卷。
4. `order` 必须为非负整数。
5. `file` 必须是以正斜杠分隔、不以 `/` 开头的相对路径，且不得包含 `..`。
6. 章节 `file` 指向的文件实际存在性由读取方在运行时校验，缺失时必须报可诊断错误，不得静默丢章。

### 排序规则

阅读顺序：无卷章节（`volume_id` 为 null）在最前，按 `order`；随后按卷的 `order`，卷内按章节 `order`。

> 「无卷章节排最前」已在 v1 冻结；若未来调整，属于语义变更，需要升级 `format_version`。

## 6. 章节正文文件

- 文件名：`chapters/<chapter_id>.txt`（Markdown 为 `.md`），扩展名与内容格式一致。
- 文件内容只含正文，**不写章节编号**，标题保存在 `project.json`。
- 文件命名使用稳定 ID，避免插入/删除章节时批量重命名，也避免标题重名与非法字符。
- 删除章节时，实现应先确认是否同时删除正文文件，不得静默删除用户数据（规范 4.2）。

## 7. 备份与快照

### 自动备份（`backups/automatic/`）

```text
backups/automatic/<chapter_id>/<timestamp>.txt
```

- 按章节保存历史正文版本。
- `<timestamp>` 使用 ISO 8601 UTC 的紧凑形式，如 `2026-12-11T16-45-12Z.txt`（冒号在部分文件系统不可用，用连字符）。
- 保留数量、频率与空间上限由备份策略决定（P06 实现，本规范只约定目录与命名）。

### 手动快照（`backups/snapshots/`）

```text
backups/snapshots/<timestamp>/
├── project.json
└── chapters/...
```

- v1 只支持**项目级**快照：完整复制 `project.json` 与 `chapters/`。
- 快照默认不自动清理。
- 快照目录内另有 `snapshot.json`（快照元数据，不属于项目主数据）：

```json
{
  "format_version": 1,
  "created_at": "2026-12-12T09:18:51.208880Z",
  "note": "第三卷初稿完成"
}
```

- `note` 可为空字符串；备注只影响快照元数据，不修改正文。
- 恢复前必须保护当前版本；恢复失败不得破坏现有正文。

## 8. `format_version` 与迁移

- 当前版本：**1**。
- 版本号是整数，表示**破坏性**结构变更；仅新增可忽略字段不升级版本。
- 读取规则：
  - `format_version == 1`：正常读取。
  - `format_version > 1`：不得按 v1 写回；进入只读或提示升级，避免破坏新数据。
  - 缺失或非法：报可诊断错误，不猜测。
- 迁移规则（未来版本）：
  1. 迁移前备份整个项目目录。
  2. 逐项目迁移，记录旧版本与迁移时间。
  3. 迁移后校验：所有章节文件存在、ID 唯一、字段合法。
  4. 校验失败时保留备份并停止，不覆盖原项目。
  5. 迁移不得改变正文字节内容。

## 9. 未知字段策略

- 读取时保留完整的原始 JSON 树。
- 写回时以原始树为基底：已知字段用新值覆盖，未识别字段原样保留。
- 嵌套对象（卷、章节）中的未识别字段同样保留：按 `id` 匹配原对象后合并。
- 删除的卷/章节不保留其旧字段（以新列表为准，避免「已删除的章节复活」）。
- 冲突规则：同名键以已知字段的新值为准。

## 10. 示例项目

完整示例见 `docs/format-example/`：

```text
docs/format-example/
├── library.json
└── 星海之下/
    ├── project.json
    ├── chapters/
    │   └── 323e4567-e89b-12d3-a456-426614174222.txt
    └── backups/
        ├── automatic/
        └── snapshots/
```

## 11. 兼容性检查清单

- [ ] 项目内没有绝对路径
- [ ] 所有 ID 为 UUID，且项目/卷/章节内唯一
- [ ] 每个章节的 `file` 指向存在的文件
- [ ] 正文为 UTF-8，不含 BOM
- [ ] `format_version` 存在且为 1
- [ ] 未知字段在读取-写回后仍然存在
- [ ] `library.json` 删除后可重建
