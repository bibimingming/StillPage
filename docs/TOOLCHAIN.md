# 工具链与构建记录

本文件是 SP-0004「建立 Android 空工程并记录工具链」的交付物，用于复现构建环境。
版本信息以 `gradle/libs.versions.toml` 为准，修改版本时必须同步更新本文件。

## 1. 版本矩阵

| 组件 | 版本 | 说明 |
|---|---|---|
| JDK | 17.0.21（Eclipse Temurin） | 路径 `~/.jdks/jdk-17.0.21+9` |
| Gradle | 8.14 | 通过 wrapper 固定，分发包缓存在 `~/.gradle/wrapper/dists` |
| Android Gradle Plugin | 8.13.2 | 最低要求 Gradle 8.13、Build Tools 35.0.0、JDK 17 |
| Kotlin | 2.3.21 | KGP 支持 Gradle 7.6.3–9.3.0、AGP 8.2.2–9.0.0 |
| compileSdk / targetSdk | 36 | AGP 8.13 支持上限 API 36.1 |
| minSdk | 26 | 当前技术假设，尚非最终产品决策 |
| Android SDK | `~/Android/Sdk` | 通过 `local.properties` 的 `sdk.dir` 指定 |
| cmdline-tools | 24.0.0（Android CLI） | `~/Android/Sdk/cmdline-tools/latest` |
| platforms | android-36 | |
| build-tools | 35.0.0 与 36.0.0 | AGP 默认使用 35.0.0 |
| platform-tools | 37.0.3 | `adb` |
| JUnit | Jupiter 5.10.2 / Platform 1.10.2 | 仅 `:core:domain` 单元测试使用 |

### 版本组合的依据

- Android 官方 AGP 发布说明：AGP 8.13 最低 Gradle 8.13、Build Tools 35.0.0、JDK 17，最高支持 API 36.1。
- Kotlin 官方 KGP 兼容表：KGP 2.3.20–2.3.21 支持 Gradle 7.6.3–9.3.0、AGP 8.2.2–9.0.0。
- 未采用最新 AGP 9.5.0：它要求 Gradle 9.6.0，属于更大的升级，留待单独评估。

## 2. 构建与测试命令

```bash
export JAVA_HOME="$HOME/.jdks/jdk-17.0.21+9"
export PATH="$JAVA_HOME/bin:$PATH"

./gradlew --version                  # 校验 Gradle 与 JVM
./gradlew projects                   # 期望：:core:domain、:androidApp
./gradlew :core:domain:test          # 领域层单元测试
./gradlew :androidApp:assembleDebug  # 构建 Debug APK
```

## 3. 已验证记录

| 日期 | 检查项 | 结果 |
|---|---|---|
| 2026-12-11 | `./gradlew :core:domain:test` | BUILD SUCCESSFUL，5 个测试，0 失败 |
| 2026-12-11 | `./gradlew clean :core:domain:test :androidApp:assembleDebug` | BUILD SUCCESSFUL（从 clean 状态重建） |
| 2026-12-11 | APK 产物 | `androidApp/build/outputs/apk/debug/androidApp-debug.apk`，853 KB |
| 2026-12-11 | APK 元信息 | `com.stillpage` v0.1.0，minSdk 26、targetSdk 36，无任何权限 |
| 2026-12-11 | 真机安装与启动 | HONOR RMO-AN00 / Android 13（API 33）：安装 Success，冷启动 416 ms，无崩溃 |

## 4. 本机环境说明

- 当前网络下直连 Google Maven / Maven Central 可通，构建不需要代理。
- `~/.gradle/gradle.properties`（不在仓库内）只保留 HTTP 超时与重试配置；如需代理再另行添加，代理关闭后必须移除对应 `systemProp.*proxy*`。
- `settings.gradle.kts` 优先使用阿里云镜像，失败时回退 google / mavenCentral。
- `ANDROID_HOME`、`ANDROID_SDK_ROOT` 与工具 PATH 已写入 `~/.bashrc`（交互终端生效）。
- 若曾添加过代理，代理不可用时构建会连接失败，需先移除代理配置再构建。

## 5. 已知限制

- 尚未安装 Android 模拟器系统镜像；SP-0004 的「模拟器可启动应用」目前由真机验证替代，需在 PROGRESS 中记录并由用户确认。
- 可复现性依赖本机 SDK 位置与网络可达性；跨机器重建时需要重新执行 `sdkmanager` 安装对应包。
