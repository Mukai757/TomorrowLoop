# 时空深渊任务书接口

每位作者在自己的 `pack/parts/目录名/quests/` 里放任意数量的 `.mjs` 或 `.json`。一个文件返回单个章节或章节数组。ES 模块写 `export default ...`。JSON 文件只放数据。构建从上述各目录按文件名扫描，任务、检测、奖励和分组以语义键生成稳定的 16 位十六进制 ID。已经发布的键不要改名。

```js
export default {
  key: "basic_storage",
  group: "industry",
  order: 20,
  title: "仓库里的第一夜",
  icon: "minecraft:chest",
  summary: "学会整理第一批战利品。",
  quests: [{
    key: "start",
    title: "先装一个箱子",
    subtitle: "先收好会用到的物资",
    icon: "minecraft:chest",
    x: 0, y: 0,
    desc: ["用八块木板围成空心方框。", "将箱子放在背包里等候检测，完成后再放到地上。"],
    deps: ["main1.start"],
    tasks: ["minecraft:chest"],
    rewards: [{ item: "minecraft:torch", count: 4 }, { xp: 15 }],
    shape: "hexagon", size: 1.25
  }, {
    key: "end",
    title: "二层库房",
    icon: "minecraft:barrel",
    x: 2, y: 0,
    desc: "木桶顶上贴着方块也能打开。把它嵌到墙里试试。",
    deps: ["start"],
    tasks: [{ item: "minecraft:barrel", count: 2 }],
    rewards: [{ xp: 20 }],
    optional: true
  }]
};
```

## 字段

- 章节必填 `key group title icon quests`。可填 `summary`（短说明）、`order`（整数）、`shape`（默认节点形状）。分组可用 `main` 主线、`industry` 工业、`arcana` 魔法、`explore` 探索、`life` 生活、`legacy` 旧日、`gear` 装备。主线第 1 至 7 章的 order 是 1 至 7。
- 节点必填 `key title icon x y desc tasks`。键用小写字母、数字、下划线。x 和 y 是任务图上坐标，向右、向下为正，间距建议至少 1.5。正文用字符串或数组，每段分开排。支持原版 `&b`、`&6` 和 `&r` 等颜色标记。
- 可填 `deps`（全部依赖），同章用短键，跨章用 `章节键.节点键`。主线各章入口和出口稳定为 `main1.start`、`main1.end` 至 `main7.start`、`main7.end`。上游可用各章出口作为跨章锚点。第一章入口是完成核心模组的身份登记。
- 可填 `subtitle`、`optional`（可选任务）、`size`（建议 1～1.6）、`shape`（circle / square / rsquare / diamond / heart / pentagon / hexagon / octagon / gear）、`rewards`（无则空）。
- 图标用实际物品 ID。所有 ID 推荐完整命名空间。仅核心模组可简写，如 `time_sand` 等价于 `underneathtime:time_sand`。

## 检测和奖励

`tasks` 是非空数组，多项需全部完成。检测不吞物，不强制 NBT。关键耗材尽量用进度检测，避免要求玩家重复制作。

| 可用写法 | 含义 |
| --- | --- |
| `"minecraft:iron_ingot"` 或 `{item:"minecraft:iron_ingot",count:2}` | 身上持有，数量默认 1 |
| `{advancement:"minecraft:story/smelt_iron"}` | 游戏进度，可追认已完成进度 |
| `{kill:"minecraft:zombie",count:3}` | 击杀，数量默认 1 |
| `{dimension:"minecraft:the_nether"}` | 到达维度 |
| `{location:[15,70,-8],dimension:"minecraft:overworld",radius:8}` | 到达方块坐标周围，半径可用整数或三轴 [8,5,8]，默认 6 |
| `"check"` | 手动确认，仅适合无法自动检测的实践 |

`rewards` 接受物品 ID 字符串、`{item:"minecraft:bread",count:3}` 或 `{xp:15}`（经验点）。默认每位玩家可领取一次。检测与奖励对象可加自定义 `title`。

## 生成

从仓库根执行 `node pack/parts/quests/build.mjs`。输出 `pack/parts/quests/overrides/config/ftbquests/quests/` 和清单。生成器由任务书负责人统一运行。其他作者只写自己的章节文件，避免并行改动输出。
