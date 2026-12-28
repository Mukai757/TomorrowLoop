# 代码地图与跨仓依赖

## 拼装关系

[UnderneathTime](https://github.com/Mukai757/UnderneathTime) 以 Git 子模块固定在 mod。其 Gradle 项目负责两个独立生产构建。普通 build 输出核心，-Prailway 使用相邻的 pack/parts/railway 源码，仅打包 utline 类与资源。-PpackAudit 只编译隔离实例使用的探针。三种模式要分别运行，避免把测试代码带入实例。

[tools/build.py](../tools/build.py) 先核验子模块和任务，然后分次构建、检查两个 JAR，交给 [bundle.py](../pack/tools/bundle.py) 合并各分支 overrides。按目标路径去重，同一路径的不同内容会报错。130 个外部 JAR 逐个核对大小、SHA-256 和 SHA-512。整合包有 132 个顶层 JAR，Forge 内嵌模组数与此不同。最后可由 [专服生成器](../pack/server/build_server.py) 剔除 17 个客户端文件。

## 谁负责哪些文件

| 领域 | 修改入口 | 与其他部分的关系 |
| --- | --- | --- |
| 七章核心故事、能力和物品 | mod/src/main，改动提交到核心仓库 | chronicle.txt 中的 flag、图标与奖励被任务书读取 |
| 第八章、工业与物流 | [foundry](../pack/parts/foundry)，generate.mjs、makebook.mjs | 配方、21 处替换、lines.json、调度部件和备料 |
| 观测站 | [machinery/tools](../pack/parts/machinery/tools)，architecture.py、processes.py、assembly.py | MMC 原生结构、49 道工序、KubeJS 注册、51 项任务，改动需同步说明与验证 |
| 星圃、天幕与魔法 | [astral](../pack/parts/astral/README.md)，tools 与 quests/stargarden.mjs | 63 道配方、54 项任务。部分产物进入终章 |
| FTB 任务与生成 | [quests](../pack/parts/quests/README.md)，chapters、schema.mjs、build.mjs | 主线一至七、装备与旧城在这里，其他分支由外部章节动态合入 |
| 备料与玩家手册 | [planning](../pack/parts/planning/tools/核算说明.md)、[fieldbook](../pack/tools/fieldbook.mjs) | 读取任务和物料，离线完成勾选不回写游戏 |
| 附属 utline | [Java 源码](../pack/parts/railway/src/main/java/cn/mukai/utline) | RingLine 注册，Freight 结算，DeskWire 通信，Dispatch 界面，Platform 负责始发站 |
| 按键和外观 | [boarding](../pack/parts/boarding)、[railway](../pack/parts/railway) | 客户端设置、星图主菜单、资源与任务主题 |
| 兼容与实机探针 | [qa](../pack/qa)、[生存核验](../pack/qa/survival/README.md) | 快照来自历史隔离实例，含 QA 的额外标志。公开构建不携带探针 |

## 进度与迁移

1. 核心的时之书由玩家持久化数据驱动，结局选择只影响个人。FTB 使用语义键生成稳定的十六位十六进制 ID，承担团队任务、说明和额外奖励。已有检测和奖励的数组位置也是身份的一部分。
2. 工业任务覆盖主线第八章。三座主城各有 8 张货单。Freight 用 punches 的 24 个位记录个人交付种类。每城两种拿站印，全 24 种另有奖励。换单序等于改变历史位的意义。
3. 始发站需要个人结局和三枚站印。37 格结构分六次装车，站台检查物料、缓冲与动力。不能仅依据任务书团队完成状态提前放行。
4. 改版本时同时核对 mod/build.gradle、两个 mods.toml、pack/tools/bundle.py、pack/server/build_server.py、tools 下的版本与基线、CI 文件和玩家说明。确认旧实例离线备份可恢复，再测试升级。
