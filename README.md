English · [简体中文](./README.zh-CN.md)　|　[AGPL-3.0](LICENSE) · [CC BY-NC-ND 4.0](LICENSE-CC-BY-NC-ND.txt)

# MIAOKATZE Core

<p align="center">
  <img alt="MIAOKATZE Core latest release" src="https://img.shields.io/github/v/release/MIAOKATZE/MIAOKATZE-Core?label=Core&amp;color=green">
</p>

MIAOKATZE Core is the required library for GTSR, GTMB, GTIT and GTSWN. All four mods share its rendering, cameras, interfaces and item tooltips.

## Using several mods together

Install the same `miaokatzecore-v<version>.jar` on the client and the server. Each needs just one copy. Use a version that meets the requirements of all installed mods. Remove the old JAR when updating. Skip the `-dev` and `-sources` files.

- **Quest book** Chapters from installed mods appear at the top of BetterQuesting in the order GTSR, GTSWN, GTIT and GTMB. Other chapters keep their relative order.
- **On-screen hints** The GTMB blueprint projector and GTSWN wireless terminal share the top of the screen. While you use the projector, its controls take priority over the Factory Mode tutorial.

## Holograms

Use `/miaoholo` or `/miaoholo ui` at the desired location. Enter an ID and text, choose a component, preview it and save. Step back to see the result. Dedicated servers require operator level 2 or higher. The local single-player host can edit directly.

Each hologram supports six lines in the game's font. Add an announcement, a log, a progress bar, local or in-game time, a countdown, a stopwatch or a two-option poll. Set the display range between 4 and 96 blocks. To vote, sneak with an empty hand within six blocks and right-click an option. Each player gets one vote. Changing the question or options resets the count.

```text
/miaoholo create gate here Meet at camp
/miaoholo countdown gate 300
/miaoholo ui gate
```

Use `/miaoholo help` for the full command list. Holograms only reach players watching their chunk and keep no chunks loaded.

Mods can show a personal countdown above a block or add two actions beneath floating text. Right-click an action to select it. Arcade games have their own fixed screen with a score, a timer and a bank of keys. Point at a key and right-click to press it.

## Cameras and animation

Core includes a standalone isometric view. Assign **Toggle isometric view** under **Options → Controls → MIAOKATZE Core · Camera**. It starts unbound. Press the same key again or Esc to exit. The gear in the upper right opens settings for automatic cutaways, player tracking, shadow lighting, manual layers and camera speed.

- Right-click to use items or interact with machines. Drag with the right button to rotate. Hold Ctrl before pressing the right button for continuous use.
- Scroll to zoom and use Alt + scroll to change hotbar slots. Drag with the middle button to pan and press F to follow your character again.
- WASD moves relative to the screen. Home restores the isometric angle and End looks straight down. Panning keeps your normal interaction range.

GTMB shares projection data between its first-person view, isometric inset and full isometric view. Core also handles model animation and smooth camera transitions.

The gear in the upper right opens settings in GTMB isometric view and GTSWN Factory Mode. When terrain blocks the view of both the player and the surrounding area, the camera hides the layers above the obstruction across the whole screen. GTMB can also fade the roof of a small room.

## Tooltip charts and tables

<p align="center">
  <a href="README/components/chart-zh.png"><img src="README/components/chart-zh.png" width="468" alt="Core sample graph of output over time at two settings"></a>
  <a href="README/components/table-zh.png"><img src="README/components/table-zh.png" width="330" alt="Core sample table showing quantities and times for eight materials"></a><br>
  <em>Core samples: output curves and materials</em>
</p>

## Instruments and controls

On GTSR’s TCDS Flow Terminal, a gold dot-matrix display shows the dense steam equivalent. The chart plots efficiency against flow, with a dashed line at the selected rate. Fuel use sits alongside it.

<p align="center">
  <a href="README/ui/gtsr-tcds-zh.png"><img src="README/ui/gtsr-tcds-zh.png" alt="GTSR TCDS Flow Terminal: 2,560 L/t dense steam equivalent at 100% flow efficiency"></a>
</p>

## Downloads and development

[Source v1.0.56](https://github.com/MIAOKATZE/MIAOKATZE-Core/tree/v1.0.56) · [Latest release](https://github.com/MIAOKATZE/MIAOKATZE-Core/releases/latest) · [Mod family Wiki](https://miaokatze.com/en/wiki)

**GTNH 2.9.0–2.9.3** (primarily tested on 2.9.3) · Minecraft 1.7.10 · Forge 10.13.4.1614 · Java 8+

Core requires GregTech, GTNHLib and ModularUI 2. It also supports recipe registration and BetterQuesting preflight checks.

[Developer guide: dependencies, builds and modules](./docs/DEVELOPMENT.en.md)

## Developer testing

Maintainers use regular JARs with the private suite in `MiaoTestLab/README.md`. Linux sessions support script hot reload. Resubmit edits without restarting the client or server. Capture frames on demand and verify changes independently from a clean starting state.

## Licensing & credits

Code uses [AGPL-3.0](LICENSE) with [additional terms](AGPL-ADDITIONAL-TERMS.md). Designated independent assets use [CC BY-NC-ND 4.0](LICENSE-CC-BY-NC-ND.txt). See the [asset rules](legal/asset-scope.json), [asset notice](legal/asset-notice.md) and [credits and exceptions](NOTICE.md).

Interface example from [GT-Steam-Reborn](https://github.com/MIAOKATZE/GT-Steam-Reborn). Thanks to the developers of GTNH, GTNHLib and ModularUI 2.
