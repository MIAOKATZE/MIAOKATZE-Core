# MiaoGun · R7

把 `src/main` 放到一个空的 Forge 1.7.10 模组中，在开发环境引用 Core 1.0.24 或更新的 dev 包。游戏双端各装普通 Core 与样例，不需要 GTMD 或 GTSR。单个入口是 `example.range.Range.preInit`。复制到自己的模组时替换命名空间 `range`，同步改资源路径、物品翻译和 JSON 中的资源引用。

也可以在 Core 仓库根目录使用已构建的开发包单独编译。Gradle 初始化脚本仅给示例注册任务，正式包不含示例。

```bash
./gradlew --offline --no-configuration-cache -I examples/miaogun/build.init.gradle -PrangeCoreDev=build/libs/miaokatzecore-v1.0.25-dev.jar reobfRangeJar
```

输出在 `build/range/range.jar`。靶场样枪使用原创分块 OBJ 和色板，演示脚本控制后坐、瞄准、装填与原版声效。标准弹和训练弹分开结算。四类配件演示兼容关系与属性，不含独立美术模型。瞄准镜将倍率从 1.5 提至 2.5，枪口制退器将伤害提高 10%，垂直握把将模型后坐幅度降至 75%，扩容弹匣增加 5 发。卸弹匣时余弹须不超过 7 发。

腰射和瞄准时的基础散布半角分别为 0.9°、0.12°，按住右键 4 刻收束。连续射击会扩大散布，停火 3 刻后恢复。默认姿势把枪口沿相机负 Z 放置。枪声用原版爆炸音，装填和空击用不同音调的原版点击音。

在新世界用创造栏取 R7 和 9 发标准弹。默认按 R 装入 7 发，剩 2 发。右键瞄准，左键打出一发，余 6 发。V 切换单发、连发和三连发。空仓时按 B 切换训练弹。把配件放在枪右边的快捷栏槽位，潜行右击安装，右槽空着时潜行右击卸下。
