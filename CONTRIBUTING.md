# 贡献指南

感谢关注静页！贡献前请先阅读：

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)：技术架构与包结构
- [docs/DATA_FORMAT_SPEC.md](docs/DATA_FORMAT_SPEC.md)：项目文件格式与数据安全基线
- [docs/PRODUCT_ARCHITECTURE.md](docs/PRODUCT_ARCHITECTURE.md)：产品定位与工程规范
- [docs/TESTING.md](docs/TESTING.md)：测试与验证要求

## 开发流程

1. 先读相关规范与现有代码，再提计划；大改动先建分支
2. 一次只做一个小任务，保持改动可回退
3. 开发前确认工作区干净；提交信息使用 `feat/fix/docs(<scope>): 摘要`；大改动先建分支、验证后再合并
4. 提交前运行：

```bash
./gradlew :core:domain:test
./gradlew :androidApp:assembleDebug
```

5. 汇报/PR 说明中区分：已实现 / 已编译 / 已测试 / 已真机验证

## 数据安全底线（摘要）

- 不把正文仅存入数据库；不吞保存错误、不假成功
- 不静默覆盖外部修改；恢复前先保护当前版本
- 应用卸载不删除用户小说库；不提交任何用户正文或密钥

## 问题反馈

请使用 GitHub Issues，附带：版本号、Android 版本/机型、复现步骤、期望与实际结果。
**请勿在 issue 中粘贴你的小说正文或任何隐私信息。**
