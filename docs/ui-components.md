# 保留式组件 UI

`api.ui.component` 是无 Minecraft / OpenGL 依赖的小型通用组件树；`client.ui.MinecraftUiRenderer` 是原生 HUD / GuiScreen 绘制桥。它不解析 HTML、CSS 或 JavaScript。布局与输入参考 MUI2 2.3.92 的 Flow、TextField 和视口机制，但组件核心可以在 JVM 中独立执行；现有 MUI2 和相机 API 不变。

```java
UiNode root = UiNode.panel("root").layout(UiNode.Layout.COLUMN).padding(6).gap(4);
UiNode value = new UiNode("status", UiNode.Kind.VALUE).text("Ready").size(-1, 18);
root.add(UiNode.button("action", "Run", action).size(-1, 20));
root.add(value);
UiScene scene = new UiScene(root);
scene.layout(guiWidth, guiHeight);
scene.render(new MinecraftUiRenderer(fontRenderer, guiWidth, guiHeight, displayWidth, displayHeight));
```

宿主持有并复用 scene 和 node。数据变化调用 `text` / `enabled` / `selected`；结构变化才 add/remove。`layout` 同尺寸且未 dirty 时直接返回。`bounds` 同值不触发布局，文本发生变化才 dirty；渲染不重建组件树。

- `RECT`：子项 bounds 相对于父内区；`ROW` / `COLUMN`：主轴依序布局，固定尺寸和 gap 扣除后的剩余空间均分给主轴 `-1` 子项；交叉轴 `-1` 填满父内区。minSize 是下限，空间不足允许溢出，配合 overflowClip 或 scrollable。
- `GRID`：固定列数、均分单元宽度，每行高为该行最高项；未给高度的项为至少 24。visible(false) 折叠占位，disabled 保留占位。
- `bounds()` 是布局后的 scene-local 绝对矩形；`clip()` 是同坐标系的可见交集。绘制、命中共用它们；右边与下边不包含。scrollable 自动裁剪父内区、位移 children，并在内容减少时钳制位置；滚轮正 delta 向下，以 GUI 像素为单位。滚动边缘不消费无位移的默认事件。
- 主题 `UiStyle` 为不可变的 normal / hover / pressed / selected / disabled 调色板；disabled 优先级最高。LABEL/VALUE 默认只画文字、指针透明；其他默认实体背景。TAB 使用按钮的行为与 selected 状态，具体页面显隐由宿主控制。

所有 pointer / hitTest 入参是屏幕 GUI 坐标，scene.transform(CanvasTransform) 同时控制绘制变换和命中逆变换。`UiRenderer` 的绘制和裁剪入参保持 scene-local；begin(transform) 由绘制桥应用变换。Minecraft 桥复用 GlScope 和 ViewportCoordinates，以原始外层 scissor 的交集裁剪并在 end 恢复 GL 状态。自绘回调中自行修改 GL 的宿主也需成对恢复自己的状态。

事件 `node.on(Type, handler)` 从最深命中项向父级冒泡，consume 停止传播。事件 x/y 为 scene-local 绝对坐标，localX/localY 相对于当前冒泡节点。custom canvas 用 onDraw 绘制，用 DOWN 内 capturePointer 获取捕获；MOVE 与匹配 UP 即使离开视口也送到捕获项。其他按钮释放不会结束捕获。默认按钮主键按下时捕获，匹配释放且仍命中原按钮时调用 onClick。

宿主须转发 pointerDown / pointerMove / pointerUp / scroll；失去系统焦点或输入租约调用 blur。Esc、blur、取消捕获、禁用/隐藏/移除节点以及 close 都发送 CANCEL 并清理捕获。业务拖动在 CANCEL 回滚自己的预览。`captured()!=null`、`focused()!=null` 可用于宿主的输入租约；改变页面时可以显式 cancelCapture。

keyTyped 使用 LWJGL 2 key code，支持 Tab / Shift-Tab、按钮 Enter/Space、文本光标/Home/End、Shift 选择、Ctrl-A、Backspace/Delete。文本为单行、实时 onChange；Enter 结束焦点，Esc 清焦点但保留已编辑内容。复制/剪切/粘贴或输入法由宿主通过 selectedText / insertText 接入；Core 无操作系统剪贴板依赖。onChange 不因程序性 text 更新而触发。maxLength 限制用户插入；程序性 text 可用于显示权威数据。

id 在一个 scene 内唯一，重复会拒绝；child 只属于一个 parent。remove/clear 永久销毁对应子树，先取消其捕获/焦点，再执行 onDispose；不影响其他分支的捕获。close 幂等、销毁所有节点并解除回调。node/scene 均只允许宿主 GUI 线程访问。

`runUiComponentContracts` 覆盖布局、dirty、共享命中/变换/clip、滚动、捕获按钮匹配、Esc/失焦/移除清理、冒泡、焦点/文本、销毁以及绘制异常收尾。无头契约不证明字体、IME、GPU 裁剪或游戏内视觉；这些需要客户端验收。

## 被动引导与调用侧配色

`GuidanceRenderer` 复用已经 begin 的 `UiRenderer`；`MinecraftGuidanceRenderer` 为屏幕 GUI 坐标提供 begin/end 桥，并复用 `MinecraftUiRenderer` / `GlScope`。宿主提供锚点、视口与预留矩形；标题卡避让目标、点击指针和预留区域，没有可读位置时省略。点击指针与扩张角仅为动画，不派发模拟输入。资格、翻译、完成条件及持久化均由宿主拥有。

两个 renderer 原有 `render` / `card` 签名保留，默认使用 `GuidanceStyle.DEFAULT`，颜色与原 GTMB 引导一致。新重载在 renderer / Minecraft 参数之后接收 `GuidanceStyle`。宿主可在静态字段构建一次不可变调色板，两个入口共用，不在逐帧绘制时建 builder：

```java
private static final GuidanceStyle GUIDE = GuidanceStyle.builder()
    .background(0xF0102538).titleText(0xFFE1F2F5).detailText(0xFF90AEBF)
    .highlight(0xFF68E1E8).pointerFill(0xFFE1F2F5).pointerOutline(0xFF101F32)
    .pressedHint(0x7068E1E8).clickCorner(0xFF68E1E8).fadedClickCorner(0x8868E1E8)
    .build();

GuidanceRenderer.render(renderer, GUIDE, anchor, viewport, title, detail, elapsedMillis, true, reservedHud);
GuidanceRenderer.card(renderer, GUIDE, box, title, detail, elapsedMillis);
```

所有颜色为 ARGB；未设角色沿用默认颜色。高亮保留原来约 165–255 的 alpha 脉冲，再与调色板的 alpha 相乘并向下取整，RGB 不变，不会提高宿主配置的 alpha；点击角的普通/末相颜色分别可调。文字 alpha 0–3 被省略，避免 Minecraft 1.7 字体将这种近透明色自动当作不透明色；alpha 4–255 原样交给绘制桥。该局部边界不改变共享 `UiRenderer.text` 的合同。

`GuidanceContracts` 包含旧重载/显式默认绘制序列一致、自定义九个颜色角色、alpha 边界、预留避让及绘制异常时 clip 收尾。无头合同不证明真实客户端的字体或 GL 视觉。

## MUI2 五皮肤窗口与 V10 数显

从 Core 1.0.1 起，简体中文的 V9 窗口会以半个逻辑像素加粗文字。主窗和子面板各自使用当前主题。字宽、换行、光标及点击范围仍由原控件计算。客户端支持原生 Unicode 字体和 Angelica 批量字体。

Core 1.0.0 收录了工作台 V9 的 48 个共用组件源码，沿用 0.2.34 的皮肤上下文和主题 ID。Mod 建立窗口时选定猫猫、科技、工业、搪瓷或牛皮纸皮肤，把同一上下文传给窗口、按钮、读数、表单和槽框。在已有主屏上打开子窗时，可以只给子面板设置主题。蓝图工作区的猫猫编辑面板使用以下写法。

```java
UiSkin.Context skin = new UiSkin.Context(V8Skins.of(BuiltinSkins.NEKO));
editorPanel.themeOverride(skin.skin().themeId());
```

同一布局可以换用 `BuiltinSkins.SCIFI`、`INDUSTRIAL`、`ENAMEL` 或 `KRAFT`。皮肤的资源名保留 `neko` 等原标识，V8 面板主题使用 `miaoui:v8_neko` 等独立 ID。皮肤 API 位于 `com.miaokatze.miaoui.skin`，读数、表单和通用外观位于 `codegt.mui2.v7.modules`。

窗口把现有按钮动作、物品或流体槽、输入草稿和服务器回执接到控件上。库存与流量应分别传库存单位和每秒单位。槽位索引、网络同步键、权限和提交动作仍由各 Mod 的原容器或会话持有。编译选择同版 Core 的 dev 工件，玩家实例安装普通运行包。

Core 1.0.3 提供 V10 的点阵、LED、辉光管、机械翻牌、VFD 和 CRT。原有备用液晶接口已退役。数值显示空间较少时，可用 72×24 迷你表盘或保持字高的 160×24 长条。按字段最大合法读数留足宽度，大数需要缩写时使用 K、M、G、T。同一组可比较的指标共用表面、字号、精度和单位位置。纠缠装置的核心读数共用 `HeroReadoutCard`。钻井节点的产出和深度含义不同，主屏显示上次产出，单独的 `SplitFlapCounter` 显示当前深度。CRT 的双通道可以用 `subChannelRatios` 分别绑定量程，避免两条进度共用一个比例。文字标签放在屏框上，数值、单位和可显示的符号交给数显组件排版。

辉光管可用 `themedHousing()` 让管座随五种皮肤换装，用 `fieldLabel('X')` 把轴名和冒号与数值放进同一管架。CRT 作为多功能屏时，为趋势、主数值、两路副数据和模式键预留高度。普通钱包余额使用现有 5×7 字形的单色笔画。点阵屏、LED 与 VFD 的光效由各仪表自行绘制。

对已有物品、虚拟物品和流体槽，使用 `MiaoSlots` 包装原控件。原生输入框使用 `V8ControlSurfaces.skinInput`，选中、文本草稿和键盘监听由原控件持有。原版容器也可以在自己的 GUI 原点调用 `SplitFlapCounter.drawFace(width, height)`。为每个读数保留一个计数器实例，前一帧的字形和翻页进度就能接续。选做动作的亮灯可由业务条件驱动 `OptionalActionLight`。绘制遵循 `UiClock` 的着色器开关。停用着色器或系统未提供 GL20 时，组件使用像素回退。
