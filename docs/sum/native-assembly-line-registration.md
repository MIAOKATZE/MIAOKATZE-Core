# 原生装配线研究和制造配方注册

1. Core 0.2.33 起，排在 GT 前的消费 Mod 可在自己的 `PostInit` 调用 `RecipeRegistration.registerNativeAssemblyLine(modId, callback)`。回调内由各 Mod 使用 GT 的 `RESEARCH_ITEM`、`SCANNING` 和 `AssemblyLine` 或 TecTech 的 `TTRecipeAdder.addResearchableAssemblylineRecipe` 登记成对的研究与制造配方。消费 Mod 须确保回调所需物品、流体和矿辞已准备好。
2. Core 在自己的 `PostInit` 把队列接入 `GregTechAPI.sAfterGTPostload`，在 GT 执行该回调时封闭提交。GT 依序执行登记，每个 JVM 执行一次。GTNH 2.9.2 的这个钩子位于 GT 自身 PostInit 末段，早于 TST 0.8.5 的 LoadComplete 导表和服务器读档。 [GT 5.09.54.277 执行点](https://github.com/GTNewHorizons/GT5-Unofficial/blob/5.09.54.277/src/main/java/gregtech/GTMod.java#L588) · [TST 0.8.5 导入点](https://github.com/Nxer/Twist-Space-Technology-Mod/blob/938f098a8110dc5d6e7602565c0ab870b294d25c/src/main/java/com/Nxer/TwistSpaceTechnology/loader/RecipeLoader.java#L104-L144)
3. 早阶段的重复 ID、过期提交、GT 钩子不可用或回调异常报告阶段与登记方。回调异常停止后续登记并保留原异常。由消费 Mod 对原生配方添加失败负责定位具体配方。原生登记已产生的局部修改由同一启动失败一并处置，队列不做回滚或重试。
4. 普通配方和依赖最终配方表的派生继续用 `RecipeRegistration.register`。该流水线在全部 Mod 的 `LoadComplete` 后开始，顺序为主回调、GT NonCell 差量转换、消费方派生、缓存收尾。登记方可用相同 ID 分别提交到两个阶段。`registeredIds()` 与 `isComplete()` 描述首 tick 流水线。
5. `runRecipeRegistrationContracts` 定向覆盖早队列的执行顺序、封闭窗口、失败停止与两个阶段的公开合同。实际 GT 钩子及各消费者研究数据的验收由对应 GTNH 平台的 Testlab 场景记录。
