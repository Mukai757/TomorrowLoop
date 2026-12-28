# 时空深渊 · 明日环线任务书

任务数据供 Minecraft 1.20.1、Forge、FTB Quests 2001.4.14、FTB Library 2001.2.10 和 FTB Teams 2001.3.1 使用。书名、组名、章节、目标及教程直接以 UTF-8 中文写入 SNBT。`ftbquests:book` 由整合包首次登录脚本发放，也能用书与石头无序合成。打开后点击左侧小三角展开章节。

## 两本书如何配合

- 游戏内按 `/ut` 看时之书并登记身份。核心模组自行判定 61 个主线节点并自动给付时间和物品。每条主线指引末尾的灰字列出这笔给付。
- FTB 任务书记录团队进度，额外补给由每位玩家手动领取。持有类检测不消耗物品。已获得的进度可追认，单纯核对库存的节点则需要身上仍有对应物品。
- 第一至七章每章有 16 到 20 项。沿内圈从大菱形出发，外侧是自选实践。三种结局都能走到 `main7.end`，后续章节可直接依赖它。
- 装备篇核验装备上实际出现过的模块组合。原版 NBT 列表匹配允许任意顺序和额外模块，装配说明中的顺序影响实战。改装后若检测尚未亮起，把装备放回物品栏再取一次。
- 旧日底片篇有六处三城实地走访、二十条回忆和九项挑战。最后一排专为挑战者保留，其他身份无需补齐。

## 从源文件构建

在工作区根目录运行。脚本使用 Node.js 内置模块，已用 Node.js 24 验证。先生成各子项目的配方与隐藏进度，再生成整本书。各部分的 `overrides` 需要一起并入整合包。

```powershell
node pack/parts/quests/build.mjs --dry
node pack/parts/quests/build.mjs
node pack/parts/quests/build.mjs --check
```

`--dry` 只做内存校验。默认构建扫描 `pack/parts/*/quests/` 下的全部非下划线开头的 JSON 和 MJS 文件。`--check` 逐字节比较应生成的文件。调试时可用 `--dry --parts=machinery,astral` 或 `--dry --own` 检查子集。子集构建不会清理其他章节，正式包务必全量生成。删除或改名章节时应核对输出目录，避免残留旧文件。

用独立测试实例导出的 `items.txt`、`advancements.txt` 和 `dimensions.txt` 可检查实际 ID。下面使用随源码保存的发行版注册表快照，也可改为最新的完整导出目录。

```powershell
$dump = 'pack/qa/reference'
node pack/parts/quests/build.mjs "--dump=$dump" --strict --dry
node pack/parts/quests/build.mjs "--dump=$dump" --strict
node pack/parts/quests/build.mjs "--dump=$dump" --strict --check
```

新增章节若使用较新物品，开发时可先省略 `--strict`，查看 `review/registry.json` 的 `pending` 和 `generated`。正式核验时指定最新 `--dump` 并加 `--strict`，三项 `unresolved`、`pending`、`generated` 应全部为零。`--check` 应与生成时使用同一份导出，否则报告中的导出目录名也会参与差异比较。

| 内容 | 位置 |
| --- | --- |
| 章稿格式与节点字段 | `INTERFACE.md` |
| 七章、装备、回忆 | `chapters/*.mjs` |
| 章节自动发现、依赖图、稳定 ID、SNBT 序列化 | `schema.mjs` |
| 核心主线顺序、回忆、挑战、全部模块及注册表校验 | `verify.mjs` |
| 任务书配置与章节 | `overrides/config/ftbquests/quests/` |
| 68 条收集与装配进度 | `overrides/kubejs/data/underneathtime/advancements/line/` |
| 原创像素章饰 | `art.mjs` 统一绘制三个子项目的 22 张章饰。当前目录提供主线、装备与旧日的九张。运行 `node pack/parts/quests/art.mjs` 只更新章饰及预览，保持任务位置和命名 |
| 合并统计、语义键到 FTB ID、引用索引 | `review/manifest.json` |
| 章饰预览 | `review/tickets.png` |

`stamp: {x:0, y:0, width:3, height:1.25}` 为章节图的中心位置和宽高。外部章节的图片放在该部分自身的 `overrides/kubejs/assets/underneathtime/textures/quests/<章节键>.png`。`links: [{key:"main1.end", x:-4, y:0, shape:"rsquare"}]` 显示跨章快捷入口，生效条件另写在节点 `deps` 中。单个章节不要重复链接同一条任务。

同一语义键保持相同 FTB ID。已发布后避免改动章节键、节点键和已有任务条件、奖励的数组下标，否则旧存档中的完成和领取标记可能失去对应关系。新增字段或任务前应检查 `schema.mjs` 的校验和 `FTBReadAudit.java` 的读取分支。

## 实际 FTB 解析与临时存档测试

用 Java 17 和本次 ForgeGradle 开发环境生成的参数文件执行独立解析。参数文件最后一行是分号分隔的开发类路径，第一项是映射后的 Forge 依赖。脚本会定位同一次构建的 SRG 文件，读取指定目录的 FTB 两个发行版 JAR。

```powershell
& './pack/parts/quests/audit.ps1' -ModDir './test-instance/mods' -DevArgs './dev.args' -Java (Get-Command java.exe).Source
```

这项测试不启动客户端。它用实际 FTB Library 解析、重写并重新读取全部 SNBT，检查分组、图标、前置、奖励、坐标、目标和唯一 ID。另用原版 `NbtPredicate` 对 34 组真实装备条件分别做正反例。颠倒顺序并添加自定义名应通过，少一个指定模块应失败。

集成测试辅助代码 `pack/qa/java/cn/mukai/utprobe/QuestCheck.java` 仅用于单独的临时测试模组，不能打进发布包。只有 `-Dua.enabled=true` 且世界名和目录都以 `Audit-` 开头的本地单人实例才会执行。签约抵达一城后在服务端线程调用 `QuestCheck.run(p)`。测试读取已加载的数据，提交已满足的首章检测，领取首章的经验和火把并验证重复领取无效。客户端完成同步后可在渲染线程调用 `QuestCheck.show("main1")` 或 `QuestCheck.show("main1","start")` 打开指定章节或详情。

发行版实测加载 23 章、537 项任务、549 个检测、614 份奖励。498 个进度目标均能解析。实际领取 22 经验点、12 根火把，重复领取均为零。测试没有将全部任务直接标记为完成。
