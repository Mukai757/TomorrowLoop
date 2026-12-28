# 明日环线 · 开发入口

这是整合包源码和 utline 附属项目。先看 [上次交接](docs/HANDOFF.md) 和 [任务清单](TODO.md)。核心是 [UnderneathTime](https://github.com/Mukai757/UnderneathTime) 的固定版本，在 mod 子模块中。日常构建不依赖挂机游戏。仅在维护 [Windows 三合一打包工具](delivery/README.md) 时另外检出 EchoIsles。

## 开始工作

1. 核对 git status、git submodule status 和 git -C mod status。mod 为空时执行 `git submodule update --init --recursive`。已有修改先保留，别直接切走或重置。
2. 参考 [代码地图](docs/ARCHITECTURE.md) 按模块认领一个 TL 编号。Python 3.12、Node.js 24，安装 requirements-dev.txt 后运行 `python tools/check.py`。普通任务无需 Java 客户端、真实存档或外部模组。编译两个模组需 JDK 17。
3. 按 [测试手册](docs/TESTING.md) 跑对应检查。涉及核心接口时，在核心仓另开分支并先推送核心提交，再把 mod 指针更新到可公开检出的提交。子模块不得留下未提交的独立修改。

## 共同约定

- 只修改负责的生成源，勿并行手改同一个 SNBT、图标、manifest 或物料表。任务由 [schema](pack/parts/quests/schema.mjs) 和各分支 quests/ 合成，统一由一位集成人生成。保持章节键、任务键、奖励和检测数组索引稳定，老存档依赖这些 ID。
- 每人角色、三城印章和装车状态与 FTB 团队进度分开。个人剧情不可因团队已交付就重复发奖。每城两种不同货单取得车站印章，24 单全收集是附加目标。
- 资源消耗、结构判定和发车在服务端处理。不要把 QA 探针放入发行实例。pack/qa/reference 是离线基线。实际注册表变化后需在专用测试实例重新导出，再跑严格核对。
- 130 份外部依赖按清单锁定，另外构建两个自研 JAR。禁止将含外部依赖的整包、PCL、真实玩家世界、账号、缓存或整机日志加入本仓库。专服包只监听本机，不替玩家接受许可。
- 提交前检查生成差异，更新 TODO、交接记录、兼容影响和已验证范围。参见 [协作方式](CONTRIBUTING.md) 与 [设计取舍](docs/DECISIONS.md)。
