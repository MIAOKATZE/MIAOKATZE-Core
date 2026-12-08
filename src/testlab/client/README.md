# Core Tooltip 原生客户端探针

1. `audit/CoreTooltipInteractionFixture.java` 是显式启用的 GTNH 2.9.2 客户端 fixture，不属于 Gradle main/testlab 源集，不进入普通或完整 testlab JAR。
2. 复用登记的 GTSR 原生客户端宿主与共享 `tools/testlab/host.py`（`scriptOnly=core-tooltip-interaction-v1`），先执行 catalog/doctor，并用 bundle 配对 Core 普通/testlab 来源。
3. 编译时复用 `GT-Steam-Reborn/tools/testlab/client_qa/compile.py`，将同名 fixture 替换为本目录绝对路径；编译前备份原生 helper 缓存与同名 class，结束逐字节恢复。
4. 探针借用进程内 lwjgl3ify 队列快照注入事件并在 `finally` 恢复，不使用操作系统键鼠；失败保留恢复材料，不将未完成恢复标为 PASS。
