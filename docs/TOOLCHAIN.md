# 工具链与构建记录

版本信息以 `gradle/libs.versions.toml` 与各模块 `build.gradle.kts` 为准，修改版本时同步更新本文件。

## 1. 版本矩阵

| 组件 | 版本 | 说明 |
|---|---|---|
| JDK | 17（示例 17.0.21，Eclipse Temurin） | 本机路径示例：`<你的 JDK 17 目录>` |
| Gradle | 8.14 | 由 wrapper 固定 |
| Android Gradle Plugin | 8.13.2 | 最低要求 Gradle 8.13、Build Tools 35.0.0、JDK 17 |
| Kotlin | 2.3.21 | KGP 2.3.20–2.3.21 支持 Gradle 7.6.3–9.3.0、AGP 8.2.2–9.0.0 |
| compileSdk / targetSdk | 36 | AGP 8.13 支持上限 API 36.1 |
| minSdk | 26 | Android 8.0 |
| Android SDK | 本机 Android SDK 目录 | 通过 `local.properties` 的 `sdk.dir` 或 `ANDROID_HOME` 指定 |
| build-tools | 35.0.0 / 36.0.0 | AGP 默认 35.0.0 |
| Jetpack Compose BOM | 2025.12.01 | 含 Material 3 |
| DataStore | 1.3.0 | 偏好存储 |
| kotlinx.serialization | 1.13.0 | 项目元数据/缓存 JSON |
| JUnit | Jupiter 5.10.2 / Platform 1.10.2 | 仅 `:core:domain` 单元测试使用 |

补充：

- 不再使用 Room / KSP（早期预研验证后已移除；当前无数据库，见 `docs/ARCHITECTURE.md`）。
- 应用无网络权限；不依赖任何在线服务。

## 2. 构建与测试命令

```bash
export JAVA_HOME="<你的 JDK 17 目录>"
export PATH="$JAVA_HOME/bin:$PATH"

./gradlew --version                   # 校验 Gradle 与 JVM
./gradlew projects                    # 期望：:core:domain、:androidApp
./gradlew :core:domain:test           # 领域层单元测试
./gradlew :androidApp:assembleDebug   # 构建 Debug APK
./gradlew :androidApp:assembleRelease # 构建 Release APK（需 signing.properties）
```

正式发布的签名配置见根目录 `signing.properties.example`（`signing.properties` 与 keystore 不入库）。

## 3. 已验证记录

| 日期 | 检查项 | 结果 |
|---|---|---|
| 2026-12-11 | 初始工程：`:core:domain:test`、`assembleDebug` | 5 测试通过；APK 853 KB；真机安装/冷启动正常 |
| 2026-12-19 | `:core:domain:test` | 256 测试，0 失败（38 个测试类） |
| 2026-12-19 | `:androidApp:assembleDebug` / `:androidApp:assembleRelease` | 均成功；Release 为正式签名（APK Signature Scheme v2），约 12.1 MB |
| 2026-12-19 | 干净 clone 验证 | clone 后仅补 `local.properties`，`:core:domain:test :androidApp:assembleDebug` 成功（256 通过） |
| 2026-12-19 | 真机安装启动（Android 13） | 正式签名包安装成功，启动正常，无崩溃日志 |

## 4. 环境说明

- 构建需要访问 Google Maven / Maven Central；如网络受限，按环境配置 Gradle 代理（`~/.gradle/gradle.properties`）。
- `settings.gradle.kts` 优先使用阿里云镜像，失败时回退 google / mavenCentral。
- `local.properties`（SDK 路径）不入库；也可使用 `ANDROID_HOME` 环境变量。
- 可复现性依赖本机 SDK 位置与网络可达性；跨机器重建时需安装对应 SDK/build-tools 包。

## 5. 已知限制

- 尚未建立 Android 模拟器系统镜像的自动化验证；真机验证由人工完成。
- 大项目性能基准与多机型/低版本兼容验收仍在进行。
