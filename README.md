# MIAOKATZE Core

<p align="center">
  <img alt="MIAOKATZE Core latest release" src="https://img.shields.io/github/v/release/MIAOKATZE/MIAOKATZE-Core?label=Core&amp;color=green">
</p>

MIAOKATZE 系列模组（GTSR / GTMB / GTIT / GTSWN）的必装前置库，提供共享渲染、相机、界面、物品提示组件、配方注册、BQ 预检与 Testlab 能力，兼容 **GTNH 2.9.0–2.9.3**（主测 2.9.3）。

Required core library for the MIAOKATZE mod family (GTSR / GTMB / GTIT / GTSWN), providing shared rendering, cameras, UI, tooltip components, recipe registration, BQ preflight, and Testlab support for **GTNH 2.9.0–2.9.3** (primarily tested on 2.9.3).

## 玩家安装与版本 / Player Installation & Versions

| Core | GTNH | MC / Forge | 运行 Java / Runtime | 下载 / Download |
| --- | --- | --- | --- | --- |
| 推荐 `v1.0.7`（[Releases](https://github.com/MIAOKATZE/MIAOKATZE-Core/releases)） | 2.9.0–2.9.3 | 1.7.10 / 10.13.4.1614 | 8+ | [最新发布版 / Latest](https://github.com/MIAOKATZE/MIAOKATZE-Core/releases/latest) |

**中文安装步骤：**

1. **选对普通运行包**：打开 [最新发布版](https://github.com/MIAOKATZE/MIAOKATZE-Core/releases/latest)，只下载无后缀的 `miaokatzecore-v<版本号>.jar`（例如 `miaokatzecore-v1.0.7.jar`）。带 `-dev.jar`、`-sources.jar` 的文件仅供开发使用，不要放进游戏。
2. **客户端与服务端同版安装**：单人游戏放入客户端 `mods/`；联机游戏需在**客户端和服务端**的 `mods/` 目录放入**同一版本**的普通运行包。所需底层依赖 `gtnhlib` 与 `modularui2` 已随 GTNH 2.9.0–2.9.3 自带。
3. **升级先删旧包**：更新 Core 前先删除 `mods/` 中旧版 `miaokatzecore-*.jar`（以及任何 `-testlab` 变体），目录中只能保留一个普通运行包，否则 Forge 会因重复 Mod ID 报错退出。
4. **下游最低与推荐版本**：四个系列模组均推荐搭配 Core **1.0.7**（最低要求：GTSR ≥ 1.0.5，GTMB ≥ 1.0.4，GTIT ≥ 1.0.3，GTSWN ≥ 1.0.3）。
5. **常见排错**：启动报重复 `miaokatzecore` 时检查 `mods/` 是否残留旧包或 `-testlab` 包；下游模组提示前置版本不足时，将客户端和服务端同步更新到最新正式版。

**English Installation:**

1. **Pick the normal runtime JAR**: Open [Latest release](https://github.com/MIAOKATZE/MIAOKATZE-Core/releases/latest) and download only the plain `miaokatzecore-v<version>.jar` (for example, `miaokatzecore-v1.0.7.jar`). Skip `-dev.jar` and `-sources.jar`—those are for developers only.
2. **Install on both client and server**: Place the JAR in `mods/` on your client (singleplayer), or in both **client and server** `mods/` with the **exact same version** (multiplayer). Required runtime libraries (`gtnhlib`, `modularui2`) are already bundled with GTNH 2.9.0–2.9.3.
3. **Remove old JARs when upgrading**: Delete any previous `miaokatzecore-*.jar` (or `-testlab` build) from `mods/` before copying the new JAR; keeping multiple copies causes a duplicate-mod startup crash.
4. **Minimum & recommended versions**: Core **1.0.7** is recommended for all MIAOKATZE mods (minimum required: GTSR ≥ 1.0.5, GTMB ≥ 1.0.4, GTIT ≥ 1.0.3, GTSWN ≥ 1.0.3).
5. **Troubleshooting**: If Forge reports a duplicate `miaokatzecore`, remove leftover older or `-testlab` JARs so only one normal JAR remains; if a mod requests a newer Core, update both client and server to the latest release.

## 物品提示键位 / Tooltip Controls

| 默认键位 / Default Key | 中文功能 | English Function |
| --- | --- | --- |
| **V** | 切换当前图表 / 展开或收纳原稿说明 | Cycle current chart / toggle legacy details |
| **Alt + 切图键**（默认 `Alt+V`） | 切换提示详略档位（简略/常规/详细）；在旧版可折叠提示上开关动态提示 | Switch detail tier (Quick/Common/Detailed); toggle animation on legacy tooltips |
| **Tab** | 在多个图表间选择图表 | Select chart |
| **C** | 固定 / 解除固定物品提示窗口（需 Chromatic Tooltips，GTNH 2.9.0–2.9.3 自带） | Pin / unpin tooltip window (requires Chromatic Tooltips, bundled in GTNH 2.9.0–2.9.3) |

- **改键与冲突处理**：可在「选项 → 控制 → MIAOKATZE Core Tooltip 组件」修改键位。在 NEI 搜索框或界面输入框打字时快捷键会自动暂停；若与其他模组冲突，可借助 GTNH 自带的 Controlling 模组绑定组合键（如 `Ctrl`/`Shift`/`Alt` + 按键）。客户端偏好保存于 `config/miaokatzecore/tooltip.properties`。
- **Rebinding & Conflicts**: Rebind under `Options → Controls → MIAOKATZE Core Tooltip components`. Shortcuts pause automatically while typing in NEI or GUI text fields; if a key conflicts with another mod, bind a modifier chord (e.g., `Ctrl`/`Shift`/`Alt` + key) via GTNH's Controlling mod. Client preferences are saved in `config/miaokatzecore/tooltip.properties`.

## 开发者指南 / Developer Guide

### 产物变体 / Artifact Variants

- **普通运行包** `miaokatzecore-v<ver>.jar`：公开正式版，供玩家客户端与生产服务端使用（Java 8 字节码）。/ Public release JAR for players and production servers (Java 8 bytecode).
- **开发与源码包** `-dev.jar` / `-sources.jar`：供下游模组编译与 IDE 查阅，不可直接放进玩家 `mods/`。/ Compile-time and IDE source attachments for mod developers; not for normal gameplay.
- **TestLab 替换包** `-testlab.jar` / `-testlab-dev.jar`：仅本地构建用于自动化测试（内置测试驱动与 `/miaotest`），与普通 Core 共用 `modId`（`miaokatzecore`），为**完整替换包，严禁与普通 Core 并装**。/ Local-only full replacement builds for automated testing (bundles the test driver and `/miaotest`); shares `modId` `miaokatzecore` and **must never be installed alongside normal Core**.

### 依赖接入 / Dependency Setup

- 旧公开 GitHub Maven 分支已退役，不再用于下游依赖解析。请改用以下本地或显式仓库方式：
  - **并排本地构建**：将 Core 与下游仓并排检出，在 Core 运行 `./gradlew assemble testlabJar` 后，下游自动从 `../MIAOKATZE-Core/build/libs` 解析开发包。
  - **固定构建**：同时传入同一提交的 `-PmiaokatzeCoreDevJar=<dev.jar>` 和 `-PmiaokatzeCoreTestlabDevJar=<testlab-dev.jar>`。
  - **指定仓库或本机 Maven**：可用 `-PmiaokatzeCoreRepository=<Maven 目录或 URL>` 配合 `-PmiaokatzeCoreVersion=<版本>`；无本地开发包和指定仓库时，回退到本机 Maven 仓库（`mavenLocal()`）。
- The old public GitHub Maven branch is retired. Resolve Core using one of the following:
  - **Side-by-side local build**: Check out Core next to the downstream repo and run `./gradlew assemble testlabJar`; downstream builds resolve from `../MIAOKATZE-Core/build/libs`.
  - **Pinned build**: Pass both `-PmiaokatzeCoreDevJar=<dev.jar>` and `-PmiaokatzeCoreTestlabDevJar=<testlab-dev.jar>` from the same commit.
  - **Custom or local Maven**: Pass `-PmiaokatzeCoreRepository=<Maven dir or URL>` with `-PmiaokatzeCoreVersion=<version>`, or fall back to `mavenLocal()` when no local dev JAR or custom repository is set.

### 构建与校验 / Build & Verification

- **构建要求 / Build requirements**：需要 **JDK 25**（见 `.java-version`），产出 **Java 8** 字节码。/ Requires **JDK 25** (see `.java-version`), emits **Java 8** bytecode.
- **构建命令 / Build**：`./gradlew build --no-configuration-cache`（Windows PowerShell / CMD 可用 `gradlew.bat build --no-configuration-cache`）
- **合同与边界检查 / Contracts & checks**：`./gradlew check`、`python -B -X utf8 tools/verify_core_contracts.py`、`python -B -X utf8 -m unittest discover -s tools/tests`

### 模块速览 / Modules

- **渲染与特效 / Rendering & FX**：`api.fx.RisingTrails`、`client.fx.RuneRenderer`、`client.fx.VoxelGeometry`、`client.render.{SolidMesh,PackedVertexStream,GlScope,MatrixAttributeScope,ScreenLineStream,TessellatorSlice}`、`client.itemfx.AtlasGlintRenderer`、`client.preview.{PreviewRenderScope,ModelRendererMesh}`
- **相机与可视场景 / Camera & Visual Scenes**：`api.camera.*`、`client.camera.{WorldCameras,WorldCameraHooks}`、`client.camera.slice.SliceBackend`、`api.animation.*`、`api.miaovision.*`、`client.miaovisonlite.*`
- **Tooltip 与 UI / Tooltip & UI**：`api.tooltip.component.*`、`api.ui.*`、`ui.mui2.ScrollEdges`、`com.miaokatze.miaoui.*`
- **通用基础与生态 / Common Foundations**：`api.recipe.RecipeRegistration`、`api.bq.{QuestDefinitionPreflight,QuestPackPreflight}`、`api.io.AtomicFilePublisher`、`api.items.NativeItemIds`、`api.collection.BoundedMru`、`api.extension.ExtensionCatalog`、`api.work.WorkGovernor`、`api.testlab.*`、`testkit.Deadline`

## License

**Code:** [AGPLv3](LICENSE) with [reasonable additional terms](AGPL-ADDITIONAL-TERMS.md). **Designated independent assets:** [CC BY-NC-ND 4.0](ASSET-LICENSE.md). See [NOTICE](NOTICE.md) for scope and compliance details.
