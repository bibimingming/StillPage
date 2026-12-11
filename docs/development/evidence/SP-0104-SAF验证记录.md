# SP-0104 SAF 目录选择与持久权限验证记录

## 测试环境

| 项目 | 值 |
|---|---|
| 设备 | HONOR RMO-AN00 |
| 系统 | Android 13（API 33） |
| 测试目录 | `/sdcard/Documents/StillpageTest`（临时目录，非用户小说库） |
| 存储提供者 | `com.android.externalstorage.documents`（本地主存储） |
| 原型 | `androidApp/src/main/kotlin/com/stillpage/app/saf/SafPrototype.kt` |

## 验证结果

| 步骤 | 结果 |
|---|---|
| 打开系统目录选择器（`ACTION_OPEN_DOCUMENT_TREE`） | 通过 |
| 选择 `Documents/StillpageTest` 并确认授权 | 通过，系统弹出「要允许静页访问…」确认框 |
| `takePersistableUriPermission` 保存持久权限 | 通过，界面显示 `content://com.android.externalstorage.documents/tree/primary%3ADocuments%2FStillpageTest` |
| 检查持久权限 | 通过：`读=true 写=true` |
| 列目录（空目录） | 通过：「（空目录）」 |
| 写入测试文件 | **首次失败，修复后通过**（见下） |
| 读取测试文件 | 通过：读回内容「静页 SAF 测试内容」 |
| 强制停止并重启应用 | 通过 |
| 重启后列目录 | 通过：列出 1 项 `stillpage-saf-test-*.txt (text/plain)` |
| 重启后写入 | 通过：写入成功，持久权限仍然有效 |

## 发现并修复的 Bug

**现象**：首次写入返回 `写入失败：Invalid URI: content://.../tree/primary%3ADocuments%2FStillpageTest`。

**原因**：`DocumentsContract.createDocument()` 的 `parentDocumentUri` 参数必须是 **document URI**，不能直接传 `ACTION_OPEN_DOCUMENT_TREE` 返回的 tree URI。

**修复**：

```kotlin
val parentDocument = DocumentsContract.buildDocumentUriUsingTree(
    treeUri,
    DocumentsContract.getTreeDocumentId(treeUri),
)
DocumentsContract.createDocument(resolver, parentDocument, "text/plain", name)
```

修复后写入成功。这个坑对所有 SAF 目录内创建文件的实现都适用，后续正式文件访问层必须使用 document URI。

## 未验证项

1. **权限撤销场景**：需要在系统设置中撤销静页的目录授权，或卸载重装后重选。当前代码在读写失败时会显示「失败（权限可能已失效）」，并始终保留「选择目录」入口作为恢复路径，但该路径尚未实测。
2. **第三方 DocumentProvider**：设备上有 OneDrive、BaiduNetdisk、123 云盘等 provider，需要登录与网络，未测试。不同 provider 对 `createDocument`、重命名、原子替换的支持差异需要在后续任务中覆盖。
3. **大文件与并发写入**：未测试。
4. **原子替换与重命名能力**：SAF 不保证所有 provider 支持，未验证。

## 结论

- 本地主存储提供者上，目录选择、持久权限、列目录、写入、读取、重启后访问均可用。
- 持久权限在应用进程重启后保持有效。
- 权限失效的错误提示与恢复入口已实现，但撤销场景需后续实测。

## 状态

标记 `REVIEW`：主验收通过，等待用户确认是否接受「权限撤销场景未实测」这一未完成项。
