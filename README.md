# 时空深渊 · 明日环线

[![检查](https://github.com/Mukai757/TomorrowLoop/actions/workflows/verify.yml/badge.svg)](https://github.com/Mukai757/TomorrowLoop/actions/workflows/verify.yml)　[开发入口](AGENTS.md) · [待办清单](TODO.md) · [上次交接](docs/HANDOFF.md) · [代码地图](docs/ARCHITECTURE.md) · [构建与测试](docs/TESTING.md) · [设计取舍](docs/DECISIONS.md)

**系列项目**　[第十三刻 · 核心模组](https://github.com/Mukai757/UnderneathTime) · [回声群岛 · 挂机游戏](https://github.com/Mukai757/EchoIsles)

![列车出发时的夜色](pack/docs/screens/27_transit.png)

Minecraft Java 1.20.1 · Forge 47.4.10 · Java 17 · 整合包 1.0.0

跟着任务书修复七座观测站，跑通三城的货运，最后让列车驶向第十三刻。八章主线 146 项，十五章支线 391 项。任务书共 537 项，含旧城探索、模块搭配、星圃和工厂自动化。

[玩家手册](pack/README.md) · [任务编写接口](pack/parts/quests/INTERFACE.md) · [七站装配](pack/parts/machinery/guide/装配手册.md) · [始发站备料](pack/parts/planning/始发站备料与分工.md) · [星圃](pack/parts/astral/README.md)

## 完整检出

**需要连同 mod 子模块一起克隆。** GitHub 的源码 ZIP 不带子模块内容。使用 Git、Python 3.12、Node.js 24。下列命令检查全部任务、注册表快照、七站、星圃、备料和版本清单，无需运行 Minecraft。

~~~sh
git clone --recurse-submodules https://github.com/Mukai757/TomorrowLoop.git
cd TomorrowLoop
python -m pip install -r requirements-dev.txt
python tools/check.py
~~~

已有克隆缺少 mod 时，在仓库根运行 `git submodule update --init --recursive`。生成的任务、结构和配方文件随仓库保存，普通检出无需重绘。

## 在本机生成可导入的包

设置 JDK 17 后，在仓库根运行。默认不会下载第三方模组，下面的 --fetch 显式请求从锁定来源取得缺少的依赖。已有缓存可用 --cache 指向含 130 个对应第三方 JAR 的目录，去掉 --fetch。

~~~sh
python tools/build.py --fetch --multi --server
~~~

依赖取决于上游访问和使用条件。默认输出在 dist，包含本地 mrpack、可选 MultiMC 压缩包与本机专服配置包。需要自己的游戏账号与相应版本的 Forge。源码仓库不包含启动器、预置账号、Minecraft 文件或第三方模组 JAR。Windows 三合一的[制作脚本与复验步骤](delivery/README.md)已随源码保留。制作 PCL 玩家包还需另备官方运行时缓存和 EchoIsles 检出目录。

只构建两个自研 JAR 用 `python tools/build.py --jars-only`。修改源码前阅读 [协作约定](CONTRIBUTING.md)，分发范围见 [NOTICE](NOTICE.md) 和 [第三方清单](pack/libraries.lock.json)。
