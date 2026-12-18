# 第三方组件与许可声明

静页（Stillpage）使用以下第三方组件；各自版权归其作者所有。

## 内置字体

- **Noto Serif SC（思源宋体）子集** — `androidApp/src/main/res/font/noto_serif_sc.otf`
  - 来源：Google Noto Fonts（https://github.com/notofonts/noto-cjk）
  - 许可：**SIL Open Font License 1.1**（OFL-1.1）
  - 版权声明与许可全文：[docs/licenses/NotoSerifCJK-copyright.txt](docs/licenses/NotoSerifCJK-copyright.txt)（内容来自字体包版权文件，含 OFL 1.1 全文与版权信息）
  - 本项目仅使用该字体的子集（常用中文与标点），未修改字形。

## 框架与库

| 组件 | 许可 |
|---|---|
| Kotlin / kotlinx.coroutines / kotlinx.serialization | Apache License 2.0 |
| Jetpack Compose（UI / Foundation / Material 3 / Material Icons） | Apache License 2.0 |
| AndroidX Activity / Navigation / DataStore / Lifecycle | Apache License 2.0 |
| Gradle | Apache License 2.0 |
| Android Gradle Plugin | Apache License 2.0 |

具体依赖与版本见 `gradle/libs.versions.toml` 与各模块 `build.gradle.kts`。
各依赖的完整许可文本可在其发布包或源码仓库中查看。
