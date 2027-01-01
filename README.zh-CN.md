[English](./README.md) · 简体中文　|　[AGPL-3.0](LICENSE) · [CC BY-NC-ND 4.0](LICENSE-CC-BY-NC-ND.txt)

# MIAOKATZE Core

<p align="center">
  <img alt="MIAOKATZE Core 最新版本" src="https://img.shields.io/github/v/release/MIAOKATZE/MIAOKATZE-Core?label=Core&amp;color=green">
</p>

MIAOKATZE 系列模组的必装前置库。GTSR、GTMB、GTIT 和 GTSWN 共用一套渲染、相机、界面和物品提示组件。

## 一起安装多个模组

客户端和服务端各装一份相同版本的 `miaokatzecore-v<版本号>.jar`。比较各模组要求的最低 Core 版本，选能同时满足所有要求的普通包。更新前先移走旧包，`-dev` 和 `-sources` 包无需安装。

- **任务书** 已安装模组的章节按 GTSR、GTSWN、GTIT、GTMB 的顺序排在 BetterQuesting 列表顶部。其他章节之间的顺序不变。
- **屏幕顶部提示** GTMB 蓝图投影仪和 GTSWN 无线终端共用一处提示。操作投影仪时，当前可用的按键优先于工厂模式的入门提示。

## 全息文字

输入 `/miaoholo` 或 `/miaoholo ui` 打开编辑器。在想放置提示的位置填入 ID 和文字，选择组件，预览后保存。退后几步就能看到提示。专服需要 OP 2 级或以上，单机本地玩家可直接使用。

每条提示最多六行，使用游戏原生字体。支持公告、日志、进度条、本地时钟、游戏时间、倒计时、秒表和双选投票。可见距离可调为 4 到 96 格。投票时在 6 格内空手潜行，准星对准选项并右击。每名玩家限投一次，改题或改选项会清空原有票数。

```text
/miaoholo create gate here 营地集合
/miaoholo countdown gate 300
/miaoholo ui gate
```

用 `/miaoholo help` 查完整指令。全息文字只发给正在观察对应区块的玩家，不会强加载区块。

接入全息功能的模组可以在方块上方显示个人倒计时，也可以在悬浮文字下方提供两个选项。用准星对准选项并右击。小游戏使用固定朝向的大屏，顶部显示得分和剩余时间，右击下方的按键操作。

## 相机与动画

只装 Core 也能使用等距视角。在「选项 → 控制 → MIAOKATZE Core · 相机」为「切换等距视角」指定按键，默认未绑定。再次按下该键或按 Esc 退出。右上角的齿轮可以调整自动避挡、跟随、暗部补偿、手动切层和镜头速度。

- 右键单击使用物品或操作机器，按住右键拖动旋转。按住 Ctrl 再按右键可持续使用物品。
- 滚轮缩放，Alt + 滚轮切换快捷栏物品。中键拖动平移，F 重新跟随人物。
- WASD 按画面方向移动。Home 恢复等距角度，End 切换俯视。平移镜头不会增加交互距离。

GTMB 的第一人称视角、等距小窗与完整等距视角共用同一份投影。Core 还提供模型动画和镜头平滑过渡。

在 GTMB 等距视角和 GTSWN 工厂模式中，都能从右上角的齿轮打开设置。当山体或大片顶板挡住玩家和周围区域时，相机会在整个画面中按同一高度移开上方的方块。GTMB 还可以单独淡化小屋的屋顶。

## 物品提示里的图表

<p align="center">
  <a href="README/components/chart-zh.png"><img src="README/components/chart-zh.png" width="504" alt="Core 曲线示例：两档产出随时间的变化"></a>
  <a href="README/components/table-zh.png"><img src="README/components/table-zh.png" width="290" alt="Core 表格示例：八种材料的用量与耗时"></a><br>
  <em>Core 原生组件示例 · 两档产出曲线与材料用量表</em>
</p>

## 仪表与界面

GTSR 的热化学致密蒸汽发生器流量终端把燃料消耗、蒸汽当量和效率曲线放在同一屏。金色点阵显示产量，图上的虚线标出试算流量。

<p align="center">
  <a href="README/ui/gtsr-tcds-zh.png"><img src="README/ui/gtsr-tcds-zh.png" alt="GTSR 流量终端：致密蒸汽当量 2,560 L/t，流量效率 100%"></a>
</p>

## 下载与开发

[源码 v1.0.56](https://github.com/MIAOKATZE/MIAOKATZE-Core/tree/v1.0.56) · [最新发布版](https://github.com/MIAOKATZE/MIAOKATZE-Core/releases/latest) · [系列模组 Wiki](https://miaokatze.com/wiki)

**GTNH 2.9.0–2.9.3**（主测 2.9.3） · Minecraft 1.7.10 · Forge 10.13.4.1614 · Java 8+

Core 依赖 GregTech、GTNHLib 和 ModularUI 2，提供配方注册和 BetterQuesting 任务预检。

[开发指南：依赖、构建与模块](./docs/DEVELOPMENT.md)

## 开发测试

维护者按 `MiaoTestLab/README.md` 使用独立私有套件和普通 Jar。Linux 会话中测试脚本支持热重载，重新提交无需重启客户端或服务器。按需取帧，独立复验从干净初态开始。

## 许可与来源

代码采用 [AGPL-3.0](LICENSE) 及[附加条款](AGPL-ADDITIONAL-TERMS.zh-CN.md)，指定独立素材采用 [CC BY-NC-ND 4.0](LICENSE-CC-BY-NC-ND.txt)。详见[素材范围](legal/asset-scope.json)、[素材许可说明](legal/asset-notice.zh-CN.md)和[署名与例外](NOTICE.zh-CN.md)。

界面示例来自 [GT-Steam-Reborn](https://github.com/MIAOKATZE/GT-Steam-Reborn)。感谢 GTNH、GTNHLib 与 ModularUI 2 的开发者。
