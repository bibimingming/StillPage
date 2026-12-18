# 测试与本地验证

> 原则：命令必须来自项目实际存在的 Gradle task；未运行的验证必须明确写「未运行」。

## 1. 测试分层与当前状态

| 层级 | 位置 | 状态 |
|---|---|---|
| 领域层单元测试 | `core/domain/src/test` | 38 个测试类、256 个用例，全部通过（2026-12-19） |
| Android 单元测试 | `androidApp/src/test` | 尚未建立，`testDebugUnitTest` 可执行但无测试 |
| UI / 设备测试 | `androidApp/src/androidTest` | 尚未建立 |
| 真机手动验证 | 本地记录（未随公开仓库发布） | 编辑器输入/选择/滚动、保存/恢复、导入、设置等人工验证 |

## 2. 常用命令

```bash
export JAVA_HOME="<你的 JDK 17 目录>"
export PATH="$JAVA_HOME/bin:$PATH"

./gradlew :core:domain:test          # 领域层单元测试
./gradlew :androidApp:assembleDebug  # 构建 Debug APK
./gradlew :androidApp:assembleRelease # 构建 Release APK（需 signing.properties，见 README）
./gradlew :androidApp:testDebugUnitTest         # 可执行但暂无测试源码
./gradlew :androidApp:connectedDebugAndroidTest # 需要设备与 androidTest 源码（当前无）
```

## 3. 运行记录

**2026-12-19（v1.0.0 发布前）**

- `./gradlew :core:domain:test`：BUILD SUCCESSFUL，256 个测试，0 失败（38 个测试类）
- `./gradlew :androidApp:assembleDebug`：BUILD SUCCESSFUL
- `./gradlew :androidApp:assembleRelease`：BUILD SUCCESSFUL（正式签名；APK Signature Scheme v2）
- 干净 clone 验证：`git clone` → 仅补 `local.properties` → `:core:domain:test :androidApp:assembleDebug` 成功（256 通过）
- 真机：HONOR 真机 / Android 13 安装正式签名包成功，启动正常，无崩溃日志

**2026-12-11（项目初期）**

- `:core:domain:test` 5 个测试通过；`assembleDebug` 853 KB；真机安装/冷启动正常

## 4. 测试规范

1. **新功能必须带测试**：正常路径 + 关键失败路径，至少覆盖输入校验、异常与边界。
2. **Domain 逻辑优先单元测试**：纯 Kotlin，不依赖设备，反馈最快。
3. **涉及文件、保存、备份、恢复的改动**：必须覆盖失败路径（磁盘满、权限失效、文件被外部修改等），不能只测成功路径。
4. **涉及 IME、SAF、生命周期、性能的改动**：必须真机验证，并记录设备、系统与输入法信息。
5. **未运行必须声明**：报告里写「未运行」及原因，不得以「代码看起来没问题」替代。
6. **不伪造测试结果**：测试输出必须来自实际执行；不通过修改断言来「修复」失败。
7. **测试数据**：使用合成文本，不使用用户小说正文。

## 5. 持续集成

`.github/workflows/android.yml`：push/PR 时在 GitHub Actions 上使用 JDK 17 + Android SDK 执行
`./gradlew :core:domain:test` 与 `./gradlew :androidApp:assembleDebug`。

## 6. 已知缺口

- `androidApp` 没有自动化测试；没有 UI/instrumentation 测试。
- 大项目性能基准（长文本/大量章节/搜索替换/导入）尚未固化为脚本或记录。
- 多机型、低版本（Android 8–12）兼容与生命周期验收仍在进行。
