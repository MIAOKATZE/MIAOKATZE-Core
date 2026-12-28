# MIAOKATZE-Core 约定与能力活地图

## 核心边界
1. `com.miaokatze.miaokatzecore.api.*` 不引入客户端/GL 依赖；保既有公开签名二进制兼容，不下沉单仓专属业务或存档策略。
2. 实机按私仓 `MiaoTestLab/README.md` 核对普通 Core 的提交与 SHA-256。脚本支持热重载，重新提交无需重启客户端或服务器。按需取帧，在隔离新档独立复验并核对恢复。
3. 版本与依赖以 `gradle.properties`（`RELEASE_VERSION`）和 `dependencies.gradle`（GTNH 290/291/292/293）为准。
4. 门禁：`python -B -X utf8 tools/verify_core_contracts.py`（单仓独立检出；CodeGT 全仓工作区加 `--with-mod-lint`）、`python -B -X utf8 -m unittest discover -s tools/tests` 及 `gradlew check`。

## 复用入口（防下游造轮子）
- 配方：`api.recipe.RecipeRegistration`（`registerNativeAssemblyLine` 早挂 `sAfterGTPostload`；`register` 首 tick）
- BQ：`api.bq.QuestDefinitionPreflight` / `QuestPackPreflight`
- 原子写：`api.io.AtomicFilePublisher`（`publishAtomic` 禁普通替换回退）
- 基础：`api.collection.BoundedMru`、`api.work.WorkGovernor`、`api.extension.ExtensionCatalog`、`testkit.Deadline`
- 渲染/UI：`api.animation.*`、`api.camera.*`、`api.miaovision.*`、`api.tooltip.component.*`、`client.render.*`、`miaoui.*`
