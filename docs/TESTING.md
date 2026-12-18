# 测试与本地验证规范

> 注：本文件为阶段性历史记录；最新功能与状态以 `docs/development/PROGRESS.md` 为准。

> 对应任务：SP-0205 建立测试基线与 CI 可执行命令。
> 原则：命令必须来自项目实际存在的 Gradle task；未运行的验证必须明确写「未运行」。

## 1. 测试分层

| 层级 | 位置 | 当前状态 |
|---|---|---|
| 单元测试 | `core/domain/src/test` | 3 个测试类，18 个用例，全部通过 |
| Android 单元测试 | `androidApp/src/test` | 目录尚未建立，`testDebugUnitTest` 可执行但无测试 |
| UI / 设备测试 | `androidApp/src/androidTest` | 尚未建立 |
| 真机手动验证 | 记录在 `docs/development/evidence/` | 每个技术任务有验证记录 |

## 2. 命令清单（来自 `./gradlew :core:domain:tasks --all` 与 `:androidApp:tasks --all` 的实际输出）

| 命令 | 用途 | Gradle task 描述 |
|---|---|---|
| `./gradlew :core:domain:test` | 领域层单元测试 | `test - Runs the test suite.` |
| `./gradlew :androidApp:testDebugUnitTest` | Android 单元测试 | `testDebugUnitTest - Run unit tests for the debug build.` |
| `./gradlew :androidApp:connectedDebugAndroidTest` | 设备上的 UI 测试（需连接设备） | `connectedDebugAndroidTest - Installs and runs the tests for debug on connected devices.` |
| `./gradlew :androidApp:assembleDebug` | 构建 Debug APK | `assembleDebug` |
| `./gradlew build` | 构建并执行测试（整个项目） | `build - Assembles and tests this project.` |

前置环境：

```bash
export JAVA_HOME="<你的 JDK 17 目录>"
export PATH="$JAVA_HOME/bin:$PATH"
```

## 3. 本次运行记录（2026-12-11）

```
$ ./gradlew :core:domain:test --console=plain
BUILD SUCCESSFUL in 1s
4 actionable tasks: 4 up-to-date

$ ./gradlew :androidApp:testDebugUnitTest --console=plain
BUILD SUCCESSFUL in 1s
22 actionable tasks: 3 executed, 19 up-to-date

$ ./gradlew :androidApp:assembleDebug --console=plain
BUILD SUCCESSFUL in 2s
38 actionable tasks: 38 up-to-date
```

说明：

- `:androidApp:testDebugUnitTest` 目前**没有测试源码**，执行成功只表示测试任务本身可运行，不代表有测试覆盖。
- `:androidApp:connectedDebugAndroidTest` 未运行：没有 androidTest 源码，且需要设备连接。

## 4. 测试规范

1. **新功能必须带测试**：正常路径 + 关键失败路径，至少覆盖输入校验、异常与边界。
2. **Domain 逻辑优先单元测试**：纯 JVM，不依赖设备，最快反馈。
3. **涉及文件、保存、备份、恢复的任务**：必须测失败路径（磁盘满、权限失效、文件被外部修改），不能只测成功路径。
4. **涉及 IME、SAF、生命周期、性能的任务**：必须真机验证并记录设备、系统与输入法信息。
5. **未运行必须声明**：报告里写「未运行」及原因，不得用「代码看起来没问题」替代。
6. **不伪造测试结果**：测试输出必须来自实际执行。
7. **测试数据**：使用合成文本，不使用用户小说正文。

## 5. 失败处理

- 测试失败先看报告（`build/reports/tests/test/index.html`）与 XML 结果。
- 不通过修改断言来「修复」失败，除非断言本身写错且有依据。
- 连续失败时缩小到最小复现，再修实现。

## 6. 后续计划（不在此任务实现）

| 项目 | 引入条件 |
|---|---|
| `androidApp/src/test` 单元测试 | 数据层（DAO、序列化映射）出现可测逻辑时 |
| Robolectric | 需要在 JVM 上测 Android 组件时 |
| `androidTest` + Compose UI 测试 | 作品库与编辑器页面稳定后 |
| CI 服务 | 本地命令稳定并已纳入日常流程后 |

## 7. 已知缺口

- `androidApp` 没有任何自动化测试。
- 没有 UI 测试与 instrumentation 测试。
- 没有 CI 配置（本任务明确不搭建）。
- `connectedDebugAndroidTest` 从未执行过。
