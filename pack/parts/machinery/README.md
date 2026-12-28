# 七座观测站

时空深渊 · 明日环线的模块化机械分支。第一座塔只要求水和 8 FE/t，最后的天仪要把六站的产品、时空合金与两枚至点时标同时接入。七站共有 1,884 个实际方块，含控制器。49 道机器工序、50 项工作台合成、36 项隐藏进度、51 个 FTB 任务与 30 款原创像素纹理共同组成这条生产线。

## 给玩家

- 打开 [七座观测站](guide/七座观测站.html) 查看离线交互蓝图。切换站点，拖动旋转，滚轮缩放，用滑条选择楼层。选择右侧的材料可在整机中高亮。单击导出得到该站的纯文本备料单，切换摆轮可以重算工期、用电量和能源仓等级。
- [装配手册](guide/装配手册.md) 列出了首台开工、各站精确材料、全部工序、供电与故障排查。游戏内请打开 FTB 任务书的工业分组，选择「七座观测站」。
- 七站的主产品依次是时间玻片、锚定环、相位丝、记忆矩阵、视差透镜、视界核、子午天枢。每站还可制作一种灯。集齐七盏能在末站制造一座环线纪念碑，不消耗天枢。

## 和新星工程的关系

[新星工程 · 世界](https://www.mcmod.cn/modpack/784.html) 的科技与魔法贯穿同一条生产线。[更新日志](https://www.mcmod.cn/modpack/version/784.html) 将其核心框架列为模块化机械社区版。查看本地 1.18.1 发行包时，结构在 `config/modularmachinery/machinery`，机器配方主要由 `scripts/modularmachinery` 的脚本定义。可替换的结构方块会改变加工表现。

明日环线在 Minecraft 1.20.1 Forge 上采用 [Modular Machinery: Continuum 2.0.3](https://github.com/MagicYiMoon/Modular-Machinery-Continuum/releases/tag/v2.0.3)。参照其[作者指南](https://github.com/MagicYiMoon/Modular-Machinery-Continuum/blob/v2.0.3/docs/PACK_AUTHOR_GUIDE_ZH.md)和[专属控制器说明](https://github.com/MagicYiMoon/Modular-Machinery-Continuum/blob/v2.0.3/docs/DEDICATED_CONTROLLERS_ZH.md)，用 MMC 原生 JSON 声明结构、工序与升级，用 KubeJS 注册物品和方块。七站布局、工序和图标独立设计。玩家可把控制器正上方的摆轮换成回收型或超频型，直接改变机器的功率与工期。

## 给整合包维护者

- 将本目录 `overrides/` 合入全新客户端和服务端的实例根目录。两端启动前都需要七台机器 JSON。MMC 发现该配置目录后跳过默认演示机的首次释放。不要混入别的实例自动生成的控制器缓存。
- FTB 任务输入在 `quests/machinery.json`，由整包的任务构建器统一转换。入口依赖 `main1.end`。各站的主产物任务键、控制器和进度见 [INTERFACE.tsv](INTERFACE.tsv)。配方注册名与批次数值见 [PROCESSES.tsv](PROCESSES.tsv)。
- MMC 核心组件来自 MagicYiMoon 等维护者的 [2.0.3 官方构建](https://github.com/MagicYiMoon/Modular-Machinery-Continuum/releases/download/v2.0.3/modularmachinerycontinuum-2.0.3-1.20.1-all.jar)，SHA-256 为 `b9d784097fdb44d580c016dfb8367c3849249ac8cc674ca323c6b05d231d8192`。保留原作者及其 [GPL-3.0 授权文本](https://github.com/MagicYiMoon/Modular-Machinery-Continuum/blob/v2.0.3/LICENSE)和[第三方声明](https://github.com/MagicYiMoon/Modular-Machinery-Continuum/blob/v2.0.3/THIRD-PARTY-NOTICES.md)。官方 JAR 内置 GeckoLib。此目录只含设计、数据、脚本和自身资源。
- 生产依赖包括本体、KubeJS 及其前置、Applied Energistics 2、Thermal Foundation 与 Thermal Expansion。建议保留 JEI。控制器中文名称由 MMC 根据物品栈动态产生。静态注册表可能只显示「控制器」，游戏内按站名、位置和提示辨认。
- 每次修改生成源后，在本目录运行以下两条命令。需要 Python 3.11 或更高版本与支持 WebP 的 Pillow。在源码树中保留 `mod/tools/lunarblocks`、`mod/tools/atlas`、本体材质与 `pack/docs/observatory.png`。若修改生产配置，请在隔离环境重做实测并更新结果摘要。

```text
python -B tools/build.py
python -B tools/verify.py
```

只更新 30 张贴图和离线装配图时，可运行 `python -B tools/illustrate.py`。生成的 HTML 内嵌图像，可独立打开。选中材料后，点「定位材料」可跳到该材料所在层，再点「下一处」轮换。视图使用本体与本分支 32 像素原图的首帧，通用组件使用单独绘制的示意图。

装有 Node.js 与 Playwright 时，执行 `node tools/smoke.cjs` 可离线验证七站的 63 层、118 项分站用料、三档能耗和 18 档屏宽。设置环境变量 `CHROME` 可选择浏览器可执行文件。浏览器测试只打开当次生成的本地页面。

[验证记录](QA.md) 说明了实测范围及未覆盖事项。`tools/`、`evidence/` 和任务输入均不属于游戏运行目录。
