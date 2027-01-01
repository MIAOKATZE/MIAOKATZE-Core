简体中文 · [English](./DEVELOPMENT.en.md) · [Core 首页](../README.zh-CN.md)

# MIAOKATZE Core 开发指南

## 构建与校验

构建使用 **JDK 25**（见 [版本文件](../.java-version)），产出 **Java 8** 字节码。以下命令在 Core 仓库根目录运行，Windows 下把 `./gradlew` 换成 `gradlew.bat`。

```sh
./gradlew build --no-configuration-cache
./gradlew check
python -B -X utf8 tools/verify_core_contracts.py
python -B -X utf8 -m unittest discover -s tools/tests
```

在完整 CodeGT 工作区，合同校验还可加 `--with-mod-lint` 调用工作区的模组检查。

## 产物变体

- **普通运行包** `miaokatzecore-v<ver>.jar`：公开发行的客户端与服务端共用包。
- **开发与源码包** `-dev.jar`、`-sources.jar`：供下游模组编译与 IDE 查阅，不是玩家运行包。

## 下游依赖接入

- **并排本地构建**可在 Core 运行 `./gradlew assemble`。运行包和开发包齐全时，`build/local-core/<版本>.txt` 会记录本次构建的文件名前缀。GTMD 用它在 `build/libs` 选取同一次构建的开发包与运行包。此索引不进入发行包。
- 下游构建可以用 `-PmiaokatzeCoreDevJar=<dev.jar>` 固定开发包。
- **指定仓库**：`-PmiaokatzeCoreRepository=<Maven 目录或 URL>` 配合 `-PmiaokatzeCoreVersion=<版本>`，跳过并排目录查找。没有显式路径、指定仓库和匹配的本地开发包时，从本机 Maven 仓库（`mavenLocal()`）解析。

## MiaoUI V8 主题与昼夜切换

V8 提供金猫、夜猫、工业、牛皮、搪瓷和科幻。固定主题可用 `V8Skins.of(BuiltinSkins.KRAFT)`。如需随世界时刻切换，每个客户端主面板各持有一个 `UiSkin.Context`。`V8Skins.nekoAt(worldTime)` 每天从 0 起选金猫，从 12000 起选夜猫。以下是 `ModularPanel` 内的示例。

```java
private static UiSkin worldSkin() {
    World world = Minecraft.getMinecraft().theWorld;
    return V8Skins.nekoAt(world == null ? 0L : world.getWorldTime());
}
private final UiSkin.Context skin = new UiSkin.Context(worldSkin());
private MiaoPageStyle style = new MiaoPageStyle(skin);
{ skin.onChange(next -> style = new MiaoPageStyle(skin)); }
@Override public void onOpen(ModularScreen screen) { skin.setSkin(worldSkin()); skin.attachScreen(screen); super.onOpen(screen); }
@Override public void onUpdate() { super.onUpdate(); skin.setSkin(worldSkin()); }
@Override public void onClose() { skin.attachScreen(null); super.onClose(); }
```

`MiaoPageStyle` 初始化后仅在主题变化时重建。`MiaoSlots.itemSlot` 为新槽位提供浅色主题的数量衬底，拆分与拖动时只绘制一次原生数量。已有槽位用 `MiaoSlots.skinItemSlot` 只改外观，原生槽位和容器负责交互与权限。18 × 18 的标准槽位内，空槽图标回调得到内缩 1 像素的 16 × 16 区域。`PixelFrame.pixels` 只合批纯色几何，文字、纹理和其他控件在批次外绘制。

## MiaoUI 与物品提示的闭合曲线

`TooltipChart.paths` 按输入次序连点。每条线有独立的横纵坐标，允许竖线与回折。要闭合就把起点再写到末尾。数据改变时重建图表，面板与物品提示可共用同一份快照。需要按横坐标探查单值函数时继续使用 `TooltipChart.lines`。

```java
TooltipChart chart = TooltipChart.paths(title, xLabel, yLabel,
    new double[][] { { 15, 78, 78, 15 }, { 34, 58, 57, 34 } },
    Arrays.asList(outer, inner),
    new double[][] { { 28, 47, 80, 28 }, { 40, 46, 55, 40 } })
    .range(100, 100).colors(0xffbb55, 0x62deda);
panel.child(new MiaoPathChart(skin, () -> chart).size(196, 92));
```

## MiaoGun 标准枪械

从 Core 1.0.24 起，在模组双端的 `preInit` 中调用一次 `MiaoGun.builder("range").standard("carbine").register()`。参见[独立 R7 示例](../examples/miaogun/README.md)和[完整脚本](../examples/miaogun/src/main/resources/assets/range/firearms/carbine.json)。除脚本中的 `model` 和可选 `texture` 外，默认图标和音效均取自原版。服务端只读参数。

- `MiaoGun.builder` 默认启用 FPS。左键射击，按住右键瞄准，R 装填，V 切射击模式，B 切弹种。潜行右击从右侧相邻快捷栏装卸一件配件。原 `Firearms.builder` 默认保留右键简易操作。脚本的 `fps` 布尔值可覆盖入口默认值。
- `modes` 按顺序列出 `single`、`auto`、`burst`，首项为初始模式。缺省时 `automatic` 决定单发或连发。点射次数 `burst` 默认 3，范围 2 至 32。开火、装填和空击分别使用 `fireSound`、`reloadSound`、`drySound`。瞄准用 `aimTicks` 在 `first` 和 `aim` 之间过渡，前方为相机负 Z，`zoom` 控制倍率。旁观用 `third`。
- `hipSpread` 和 `aimSpread` 指定腰射和瞄准的半角（0 至 89 度），默认 0。服务端按瞄准时长和距上次射击的刻数计算散布，用 `kit.lastSpread(stack)` 可读上一发的实际半角。客户端按世界投影绘制动态准星。自定义输入用 `AIM`、`LOWER` 表示进入和退出瞄准。
- `variants` 追加本地弹药 ID。弹仓空时可切弹。服务端在装填结束时按实际缺额扣弹，切换武器或中断时不扣。设置 `direct: true` 可逐发直接扣背包弹药。两种供弹都按当前弹种匹配。
- `attachments` 定义本套中共享的配件，每个 ID 只定义一次。`slots` 为每把枪的各槽列出允许安装的 ID，必须匹配配件的 `slot`。可配 `icon`、`model`、`texture`、`pose`（模型局部位移与角度），以及 `damageBonus`、`damageMultiplier`、`capacityBonus`、`recoilMultiplier`、`zoom`。卸下后装不下余弹时先打掉多出的弹药。
- `kit.mode(stack)`、`ammunition`、`capacity`、`zoom`、`recoil` 读取当前配置。自定义客户端通过 `StandardDisplay.send` 提交 `MiaoGun.Button`，服务端集成使用 `MiaoGun.control`。按住时每 4 刻发一次 `KEEP`，松开发 `RELEASE`，切离发 `CANCEL`。服务端在玩家刻末处理，超过 10 刻无心跳则撤销按住状态。
- 自定义 HUD 可用 `FirearmHud.visible`、`layout`、`counts`、`supply`、`heat`、`charge`、`reload` 和 `cooldown`。传入服务端确认后的命中年龄给 `hit`，6 刻淡出。每类弹量独立持有一个 `Warning`，把 `age` 传给 `alert`，仅在跨越阈值或空仓后显示 30 刻。

### 简易操作

使用 Core 1.0.23 及以上版本。在双端 preInit 注册，模型放在 `assets/range/models/firearms/carbine.obj`，动作参数放在 `assets/range/firearms/carbine.json`。

```java
Firearms kit = Firearms.builder("range").standard("carbine").register();
```

```json
{
  "capacity": 30, "rpm": 600, "automatic": true, "reloadTicks": 24,
  "first": [0, 0, 0, 0, 0, 0], "third": [0, 0, 0, 0, 0, 0],
  "scale": 1, "kick": 0.10, "rise": 5, "recoverTicks": 4, "tilt": 38, "lower": 0.28
}
```

两组姿势分别控制第一人称和旁观视角，前三项为 XYZ 位移（格），后三项为 XYZ 旋转（度）。kick、rise 和 recoverTicks 控制后坐、上抬和回正，tilt 和 lower 控制装填时的转角与下沉。可用带命名空间的 model、texture、icon、fireSound 和 reloadSound 指定 OBJ、PNG、物品图标和两种音效。省略贴图时使用纯色。默认伤害 6、射程 64 格（上限 96），弹药 ID 默认为 carbine_round。要复用已有弹药，先用 .ammo 绑定物品，再在脚本的 ammo 中填写相同的本地 ID。双端脚本须一致。空仓右键装填。标准枪自带准星、短暂命中叉和右下弹药栏。特殊枪在自己的事件中调用 client.firearm.FirearmHud 即可。

独立 Forge 工程可在 Gradle 的 `dependencies` 中加入 `implementation(files("libs/core-dev.jar"))`，将路径改为包含 `api.firearm.Firearms` 的开发包。游戏两端使用同次构建的普通包。每次注册的枪、弹和配件只在本套内匹配。两端都在 `preInit` 中用当前模组 ID 注册。下例会在战斗标签页添加三件物品。

```java
import com.miaokatze.miaokatzecore.api.firearm.Firearms;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

@Mod(modid = "range", name = "Range", version = "1", dependencies = "required-after:miaokatzecore")
public final class Range {
    private Firearms kit;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        kit = Firearms.builder("range")
            .ammo("round")
            .attachment("barrel", "muzzle", 2, 1.5)
            .gun("carbine", "round", 6, 300, 5, 40)
            .allow("carbine", "barrel")
            .register();
    }
}
```

这把枪含膛可装 6 发，射速上限为每分钟 300 发，基础伤害 5 点，射程 40 格。装上枪管后伤害为 `(5 + 2) × 1.5 = 10.5`。支持每分钟 1 至 1200 发，射程大于 0 且最多 96 格。右键空枪会从背包扣弹，20 刻后再右键射击。服务器按玩家视线命中首个可碰撞目标，方块和未加载区块会截断射线。

需要按住右键连发时，在枪的声明之后加上 `.automatic("carbine")`。持续使用物品期间，服务端按设定射速和余弹结算。松手或切换快捷栏即停止。

已有弹药物品时，把 `.ammo("round")` 换成 `.ammo("round", sample)`，其中 `sample` 是一份 ItemStack。登记只保存一发样品，精确匹配物品、子类型和 NBT，保留原物品的注册和属性。配方可用 `kit.stack("round")` 取得带有完整数据的独立副本。

原版按住右键约每 4 刻触发一次。把配件放在持枪快捷栏右一格，潜行点按右键安装。第九格的右一格是第一格。右一格留空时，潜行点按右键按安装逆序取回配件。每槽限一件。两次换件输入至少间隔 7 刻，避免长按时反复装卸。用 `kit.item("carbine")` 获得原生物品供配方使用，用 `loaded(stack)`、`damage(stack)` 和 `installed(stack, "muzzle")` 读取当前装配。

自定义输入时先选 `FireMode` 并创建 `Trigger`，把按下、松开和心跳交给它。当 `wantsShot()` 与 `ShotClock.ready(tick)` 均成立时，先用 `Magazine.fire` 扣弹。成功后调用 `Trigger.paid()` 和 `ShotClock.advance`，空击则调用 `discard()`，换手调用 `cancel()`。`ShotTimeline` 叠加已确认的射击动作，`AimResponse` 平滑开镜权重，两者均可脱离客户端使用。

默认使用原版图标。可在注册前追加 `.texture("carbine", "range:carbine")`，把图片放在 `assets/range/textures/items/carbine.png`，语言文件中的名称键为 `item.range.carbine.name`。需要自行处理输入、弹道或存档的模组可直接使用 `FirearmCatalog`、`Magazine`、`ShotClock` 与 `Modifiers`。运行 `./gradlew runFirearmContracts` 可验证两套独立注册、装卸与射击。
Core 1.0.35 起，标准枪自动支持穿甲、燃烧、空尖、弹药节约和原版抢夺。三种弹头互斥。独立枪械可按以下步骤接入。

- 在枪物品上实现 `EnchantableGun`，设置非零附魔能力和 `isItemTool`。同一物品承载多种类型时，用 `isGun(stack)` 排除弹药与配件。将 `supportsBulletEnchantments(stack)` 设为 `false` 可只接受抢夺。
- 在服务端发射时按枪栈读取 `FirearmEnchantments.damage`、`penetration` 和 `fireSeconds`，连同抢夺等级保存到弹体。穿甲按基础穿甲值每级提升 20%，标准枪的基础穿甲为零，附魔后仍为零。命中成功后才点火。接口只声明适用性，独立伤害逻辑需主动使用这些值。
- 确认有弹后，在实际扣弹时调用一次 `saveRound`。整匣支付可用 `paidUnits`，卸弹只退实付部分。沿用 GregTech 的 `IDs.cfg` 中 `GTSR.*` 四个配置项，默认编号 240–243。

## 等距镜头进出

使用 `WorldCameras.tryActivate` 的客户端，可将相机标识 `mod:mode` 对应到按键描述 `key.mod.mode`。Core 仅在该键按下的事件内匹配实际键码。成功开启时拉升，按键关闭或按 Esc 关闭时回落。改键立即生效。重复事件、程序调用、世界切换和相机抢占均不会为旧相机播放回落。

自行轮询按键的客户端，在按下边沿成功取得租约后调用 `WorldCameraHooks.enterFromKey(lease)`，主动退出时调用 `exitFromKey(lease)`。其他情况沿用 `tryAcquire` 和 `lease.close()`。回落开始时租约已释放。过渡期间请用 `transitioning(ownerId)` 暂停自定义输入，世界拾取必须检查 `frame.pickReady()`。

在正交视图内，滚轮输入会将当前帧和左下角起算的像素坐标传给 `CameraControls.zoomAt`。默认沿用 `zoom`。用 `OrthographicMove.zoom` 保持指针射线不动，用 `frame` 切换构图。连续输入从最后显示的姿态开始，缩放目标可按 `targetScale()` 累乘。每次采样用同一时刻读取姿态和比例。用 `CardinalHeading` 稳定方向键跨对角线时的映射，用 `RayInterval.horizontalDistance` 在可见射线上求工作面交点。

相机可通过 `WorldCameras.Source.overlay()` 提供常驻的 `CameraOverlay`。用同一份 GUI 逻辑像素布局绘制和命中测试。Core 在 Forge 之前接管按下、拖动和松开，结束捕获后才调用 release。失焦、隐藏 HUD 和撤销租约时 cancel。用 `FloatingDock` 处理拖放、靠边与分辨率变化，将 `MinimapBounds.sample` 的可选矩形传给 layout 即可避开 JourneyMap。

只有面板和内置 HUD 均未命中时，Core 才会在导航前询问 `CameraOverlay.worldGesture(button)`。只接管所需按钮并复用同一捕获与取消流程，滚轮仍归相机。

拖动时每个轴使用一个 `BoxFaceSnap`，传入按下时冻结的移动与固定半开包围盒。网格间距传 0 时只吸附相邻面。

## 小窗相机与鼠标接管

`client.camera.hud.WorldInset` 自动借用可用的 Angelica 地形。用物理像素调用 `resize`，折叠时暂停 `render` 和 `present`。展开后可继续贴出缓存画面。`sharedSections()` 统计当前借用的区段，`sharedDraws()` 统计完成两遍绘制的次数，`presentations()` 也计入缓存画面的贴图。换世界、重载资源或销毁窗口时调用 `close()`。

自定义透视窗口可以在渲染线程使用 `InsetCamera.create()`。逐帧先调用 `begin(world)`，从近到远将可见区段坐标交给 `include(x,y,z)`。没有相机、返回 false 或区段缺失时使用原有 `InsetSection` 路径。保持自己的帧缓冲、投影、模型视图、方块图集和光照贴图，在同一帧依次调用 `draw(eyeX,eyeY,eyeZ,0)` 和 `draw(eyeX,eyeY,eyeZ,1)`。传入方块单位的视点坐标。区段内透明面沿用主视角的排序。自定义剖面应走独立绘制路径。

`HudPointerScreen` 子类通过 `walkWithPointer()` 启用移动键。绘制世界时用 `pointerRay` 获取鼠标射线，调用方负责遮挡、距离和目标权限。

## MiaoBlockMotion 临时方块动画

适用于冲击、机关等短时交互。原有动画、世界渲染和 Angelica 管线保持独立。客户端收到事件时用 `client.animation.render.BlockMotionSample.capture` 采一次所在格、邻格与上方净空。缺块、液体、方块实体及不支持的形状返回空。完整立方体、半砖和台阶的子盒共用一个 `api.animation.MiaoBlockMotion`，按原格锚点作刚体变换。碰撞只限制视觉副本的高度和转角，世界方块和实体运动保持原状。

在世界末尾渲染、尚未平移视点时，每个场景复用一个 `BlockMotionRenderer`。调用 `begin` 后按相对时间计算位移和角度，逐块 `add`，在 `finally` 中调 `end` 取实际顶点数。可选 `MiaoBlockMotion.pulse(t)` 在归一化时间内提供急起、回落和一次轻弹。每个盒占 24 个顶点，整块预算不足则跳过。结束、取消、资源重载及切换世界时丢弃快照。玩法命中与实体抬升由调用方的技能逻辑负责。

## 多方块结构动画

`MiaoStructureAnimation.Models` 按几何、材质、绘制层和已烘焙的朝向共享资源，首次加载时调用 `MiaoStructureAnimation.capture(emit)`。移除时关闭租约，图集重载后重新获取。保留方块渲染器的顶点色。自定义表面在建模时用单位法线调用 `MiaoStructureAnimation.shade(nx, ny, nz)`。GTNHLib 顶点格式不含光照贴图坐标。局部姿态使用 JOML 矩阵，转角用弧度，位移用格。

```java
try (MiaoStructureAnimation batch = MiaoStructureAnimation.begin()) {
    batch.render(lease.resource(), pose, MiaoStructureAnimation.Layer.OPAQUE);
}
```

## 模块速览

- **渲染与特效**：`api.fx.RisingTrails`、`client.fx.RuneRenderer`、`client.fx.VoxelGeometry`、`client.render.{SolidMesh,PackedVertexStream,GlScope,MatrixAttributeScope,ScreenLineStream,TessellatorSlice}`、`client.itemfx.AtlasGlintRenderer`、`client.preview.{PreviewRenderScope,ModelRendererMesh}`
- **相机与可视场景**：`api.camera.*`、`client.camera.{WorldCameras,WorldCameraHooks}`、`client.camera.slice.SliceBackend`、`api.animation.*`、`api.miaovision.*`、`client.miaovisonlite.*`
- **Tooltip 与 UI**：`api.tooltip.component.*`、`api.ui.*`、`ui.mui2.ScrollEdges`、`com.miaokatze.miaoui.*`
- **通用基础与生态**：`api.recipe.RecipeRegistration`、`api.bq.{QuestDefinitionPreflight,QuestPackPreflight}`、`api.io.AtomicFilePublisher`、`api.items.NativeItemIds`、`api.collection.BoundedMru`、`api.extension.ExtensionCatalog`、`api.work.WorkGovernor`、`testkit.Deadline`

## MiaoTopHUD 顶部提示

从 1.0.42 起，客户端用 `api.ui.hud.MiaoTopHUD` 提交顶部提示。每个来源持有独立句柄。仅在内容、语言或键位改变时重建卡片，按键说明和输入判断使用同一份业务状态。

```java
private static final MiaoTopHUD.Handle GUIDE = MiaoTopHUD.open("example:guide");

static MiaoTopHUD.Card guide(String title, String binding, String action) {
    return MiaoTopHUD.card().title(title).actions(MiaoTopHUD.key(binding, action)).build();
}
```

- 在世界 HUD 或目标界面绘制时调用 `GUIDE.offer(MiaoTopHUD.Priority.ACTIVE, card, dockBounds)`。仅本帧有效。占位使用 GUI 坐标的 `UiRect`。独立组件可调用 `MiaoTopHUD.reserve(rect)`。
- 优先级从高到低为 CRITICAL、ACTIVE、RESULT、TOOL、PASSIVE。同级按来源 ID 字典序选择一张。可省略的说明放在 `hint`，退出操作放在 `actions`。
- 常驻世界提示可用 `show(card)`，切换世界或重载资源后重新提交。`hide()` 暂时隐藏，`close()` 释放句柄。独占局部画布调用 `suppressFrame()` 后用 `MinecraftTopHudRenderer.draw` 在当前变换下绘制。
