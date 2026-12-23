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
- **Testlab 替换包** `-testlab.jar`、`-testlab-dev.jar`：仅供本地自动化测试，内置测试驱动与 `/miaotest`。与普通 Core 共用 `modId` `miaokatzecore`，是完整替换包，**严禁与普通 Core 并装**。

## 下游依赖接入

- **并排本地构建**：将 Core 与下游仓并排检出，在 Core 运行 `./gradlew assemble testlabJar`。下游从 `../MIAOKATZE-Core/build/libs` 解析版本精确匹配的开发包。
- **固定构建**：构建下游时同时传入同一提交的 `-PmiaokatzeCoreDevJar=<dev.jar>` 和 `-PmiaokatzeCoreTestlabDevJar=<testlab-dev.jar>`。显式路径优先。
- **指定仓库**：`-PmiaokatzeCoreRepository=<Maven 目录或 URL>` 配合 `-PmiaokatzeCoreVersion=<版本>`，跳过并排目录查找。没有显式路径、指定仓库和匹配的本地开发包时，从本机 Maven 仓库（`mavenLocal()`）解析。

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

## 模块速览

- **渲染与特效**：`api.fx.RisingTrails`、`client.fx.RuneRenderer`、`client.fx.VoxelGeometry`、`client.render.{SolidMesh,PackedVertexStream,GlScope,MatrixAttributeScope,ScreenLineStream,TessellatorSlice}`、`client.itemfx.AtlasGlintRenderer`、`client.preview.{PreviewRenderScope,ModelRendererMesh}`
- **相机与可视场景**：`api.camera.*`、`client.camera.{WorldCameras,WorldCameraHooks}`、`client.camera.slice.SliceBackend`、`api.animation.*`、`api.miaovision.*`、`client.miaovisonlite.*`
- **Tooltip 与 UI**：`api.tooltip.component.*`、`api.ui.*`、`ui.mui2.ScrollEdges`、`com.miaokatze.miaoui.*`
- **通用基础与生态**：`api.recipe.RecipeRegistration`、`api.bq.{QuestDefinitionPreflight,QuestPackPreflight}`、`api.io.AtomicFilePublisher`、`api.items.NativeItemIds`、`api.collection.BoundedMru`、`api.extension.ExtensionCatalog`、`api.work.WorkGovernor`、`api.testlab.*`、`testkit.Deadline`
