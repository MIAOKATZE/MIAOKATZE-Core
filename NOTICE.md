# MIAOKATZE Projects: License Scope, Attribution, and Legal Compliance

## Project identification and material scope

- Original project: **MIAOKATZE-Core** (`miaokatzecore`).
- Author/publisher: **MIAOKATZE**, subject to the actual authorship and upstream records.
- Canonical source: https://github.com/MIAOKATZE/MIAOKATZE-Core
- The independent asset terms apply from **v0.2.10**. No earlier effective grant is withdrawn.
- Exact resource designations: [legal/asset-scope.json](legal/asset-scope.json). Later matching rules override earlier rules.
- Project code from v1.0.40 uses [BSD-3-Clause + Additional Terms](LICENSE) (`LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms`).

| Resource path | License | Scope / notice |
| --- | --- | --- |
| `assets/miaokatzecore/textures/**/*.png` | CC-BY-NC-ND-4.0 | independent project artwork |
| `assets/miaoui/textures/**/*.png` | CC-BY-NC-ND-4.0 | original MiaoUI icons, skins and controls |

The MiaoUI designation applies only to original artwork in distributions carrying this notice. The earlier AGPL grant for rune_glyphs.png and glow_soft.png remains available. The LED character table by David Madison and QR Code generator by Project Nayuki retain their MIT notices in `META-INF/licenses/LED-Segment-ASCII.txt` and `META-INF/licenses/qrcodegen.txt`.

## Retained project provenance

### Shared-code origins

MIAOKATZE 系列作者授权的公共底层迁移，历史版本的有效授权继续保留。

- GT-Steam-Reborn：GL 作用域、符文、体素、辐照粉 glint，以及 rune_glyphs.png / glow_soft.png。
- GT-Miao-Blueprint：预览状态隔离、第三方渲染上下文清理、滚动边缘与注册生命周期。
- GT-Interesting-Thing：五种上升轨迹；原队列、颜色及状态控制保留在原仓。
- GT-Funny-Idea：几何原语；金色量子核心、吊坠和紫色圆盘的造型与动画编排保留在原仓。
- GT-Omni-Over-Sight / GT-Outpost：世界等距投影、缩放与旋转缓动及通用相机挂钩；模式、战斗、Support 业务与专属资源保留原仓。蓝图消费侧选点与编辑策略继续由 GT-Miao-Blueprint 拥有。

Forge/Minecraft、LWJGL、ModularUI2 等依赖不打包进本库，不改变其各自许可。

Related upstream: GT-Interesting-Thing (https://github.com/MIAOKATZE/GT-Interesting-Thing) is retained wherever code actually originated there. This distribution is the separately identified project above.

## 1. Code and assets

The [custom code license](LICENSE) applies to project code and functional material that the rights holders place under it. All seven sections apply together. Public redistribution requires attribution, the project source and identification of changes. Section 6 restricts commercial use. Section 6.2 allows covered code to be used as data for training, fine-tuning and evaluating models, including commercial models.

Designated independent assets retain [CC BY-NC-ND 4.0](LICENSE-CC-BY-NC-ND.txt) under the [asset notice](legal/asset-notice.md). Third-party materials, external dependencies and Minecraft retain their own terms.

## 2. Authorship and Provenance Records

MIAOKATZE is the author/publisher identification used for this project family. The actual copyright holders of particular material are determined by its genuine copyright and provenance records.

Use the original project name and canonical source address for this distribution, and retain applicable records of other authors, upstream projects, and asset sources.

An adopted project's records must identify at least its original project name, canonical source address, actual author attributions, directories or files designated as independent assets, and third-party or other licensing exceptions. Directory-level scope with specified exceptions is permitted; an individual license file for every image is not required.

Preserve genuine upstream provenance. Identify modifications reasonably, do not misrepresent an unofficial version as an official MIAOKATZE release, and do not imply endorsement that has not been given.

## 3. Scope, Existing Grants, and Adoption

This scheme applies only to new grants that authorized rights holders expressly adopt. It does not retroactively revoke effective previous permissions, override rights in third-party fonts, audio, models, or other material.

When maintaining a distribution, reconcile the repository and JAR license files, provenance records, and asset scope. Preserve genuine third-party notices and keep source and binary scope declarations consistent.
