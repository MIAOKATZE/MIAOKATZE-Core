# MiaoModel 资源包构建

消费仓原样复制 `gradle/miaomodel.gradle`，Core 不应用脚本。只依赖 Gradle 9.3.1 自带能力。

```kotlin
extra["miaoNamespace"] = "gtmd"
extra["miaoGroups"] = listOf("turret", "aircraft", "firearm")
extra["miaoPackDir"] = file(providers.gradleProperty("miaomodel.packDir").getOrElse("modelpack"))
extra["miaoMode"] = providers.gradleProperty("miaomodel.mode").getOrElse("pack")
extra["miaoCompilerVersion"] = "1" // 可省略，改变输出协议时递增
// 多个外部源目录可通过 extra["miaoSourceDirs"] 传入 Provider<List<File>>
apply(from = "gradle/miaomodel.gradle")
```

消费仓先注册 `stageModelPack`，清理并生成完整的 `build/miaomodel/candidate/<组>/<资源路径>`，同名输入须失败。部分更新先依赖 `verifyBaseModelPack`，复制未选资源。各组非空，资源路径跨组忽略大小写唯一。编译器负责确认预期资源齐全，脚本只验证交付树与清单的一致性。

- `pack` 的资源任务依赖 `validateModelPack`，直接使用正式包各组，不需要源工程。
- `dev` 和 `rebuild` 依赖 `prepareModelPack`，使用候选树各组。普通、Testlab 和 sources 预览包写到 `build/miaomodel/libs`，不覆盖 `build/libs`。清单位于候选树旁的 manifest.json，按组名和路径排序，包含命名空间、版本、SHA-256 和字节数。清单不放进游戏资源。
- `verifyModelPack` 重建候选并与正式包比对。首次发布或更新执行 `./gradlew -Pmiaomodel.mode=rebuild updateModelPack validateModelPack`。只有显式调度 updateModelPack 才会修改正式包。
- 目标须为空或是当前命名空间及组集合的完整包。损坏时先恢复已知正确版本。切勿并发写入。更新按文件备份差异并在异常时回滚，无法保证断电恢复。正式清单须保留生成格式，允许 LF 和 CRLF。
