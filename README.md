# MIAOKATZE Core

<p align="center">
  <img alt="MIAOKATZE Core latest release" src="https://img.shields.io/github/v/release/MIAOKATZE/MIAOKATZE-Core?label=Core&amp;color=green">
</p>

为 MIAOKATZE 系列模组提供共享渲染、相机、界面、配方注册、BQ 预检与 Testlab 能力的基础库。

A shared library for rendering, cameras, UI, recipe registration, BQ preflight and Testlab support across MIAOKATZE mods.

## 版本与依赖 / Versions & Requirements

| Core | GTNH | Minecraft / Forge | Java | 下载 / Download |
| --- | --- | --- | --- | --- |
| 见 `gradle.properties` / [Releases](https://github.com/MIAOKATZE/MIAOKATZE-Core/releases) | 2.9.0–2.9.2 | 1.7.10 / 10.13.4.1614 | 8+ | [最新发布版 / Latest release](https://github.com/MIAOKATZE/MIAOKATZE-Core/releases/latest) |

- 请将普通运行 JAR 放入客户端和服务端的 `mods` 目录，两端保持同一版 Core；`testlab` 变体为完整替换包，切勿与普通 Core 并装。
- 按键默认 **V / Tab / C**（切图 / 选图 / 固定，换档 **Alt+切图键**），可在「选项 → 控制 → MIAOKATZE Core Tooltip 组件」修改；偏好保存于 `config/miaokatzecore/tooltip.properties`。

## 开发依赖 / Development dependency

将 Core 与下游仓并排检出。在 Core 运行 `./gradlew assemble testlabJar` 后，下游从 `../MIAOKATZE-Core/build/libs` 解析开发包。
固定构建请同时传入同一提交的 `-PmiaokatzeCoreDevJar=<dev.jar>` 和 `-PmiaokatzeCoreTestlabDevJar=<testlab-dev.jar>`。
也可用 `-PmiaokatzeCoreRepository=<Maven 目录或 URL>` 指定仓库，配合 `-PmiaokatzeCoreVersion=<版本>`。无本地开发包和指定仓库时，使用本机 Maven 仓库。

## 模块速览 / Modules

- **渲染与特效**：`api.fx.RisingTrails`、`client.fx.RuneRenderer`、`client.fx.VoxelGeometry`、`client.render.{SolidMesh,PackedVertexStream,GlScope,MatrixAttributeScope,ScreenLineStream,TessellatorSlice}`、`client.itemfx.AtlasGlintRenderer`、`client.preview.{PreviewRenderScope,ModelRendererMesh}`
- **相机与可视场景**：`api.camera.*`、`client.camera.{WorldCameras,WorldCameraHooks,SliceBackend}`、`api.animation.*`、`api.miaovision.*`、`client.miaovisonlite.*`
- **Tooltip 与 UI**：`api.tooltip.component.*`、`api.ui.*`、`ui.mui2.ScrollEdges`、`com.miaokatze.miaoui.*`
- **通用基础与生态**：`api.recipe.RecipeRegistration`、`api.bq.{QuestDefinitionPreflight,QuestPackPreflight}`、`api.io.AtomicFilePublisher`、`api.items.NativeItemIds`、`api.collection.BoundedMru`、`api.extension.ExtensionCatalog`、`api.work.WorkGovernor`、`api.testlab.*`、`testkit.Deadline`

## 构建与校验 / Build & Verification

- 构建（JDK 25，产出 Java 8 字节码）：`gradlew build --no-configuration-cache`
- 合同与边界检查：`gradlew check`、`python -B -X utf8 tools/verify_core_contracts.py`、`python -B -X utf8 -m unittest discover -s tools/tests`

## License

**Code:** [AGPLv3](LICENSE) with [reasonable additional terms](AGPL-ADDITIONAL-TERMS.md). **Designated independent assets:** [CC BY-NC-ND 4.0](ASSET-LICENSE.md). See [NOTICE](NOTICE.md) for scope and compliance details.
