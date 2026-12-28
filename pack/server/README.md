# 明日环线 · 本机专服构建

使用仓库的 `pack/libraries.lock.json` 和本包 **完整本地版** `.mrpack`。构建端需要 Python 3.11 或更高版本，仅用标准库。玩家解压后按 [本机联机说明](本机联机说明.md) 操作，无需安装 Python。

```powershell
python pack/server/build_server.py UT-Loop-1.20.1-1.0.0.mrpack --check
python pack/server/build_server.py UT-Loop-1.20.1-1.0.0.mrpack server.zip
```

可用 `--lock` 指定另一处同版清单。脚本拒绝覆盖已有输出，调用者应为每次构建选择新路径。它只读入完整本地包的 `overrides/` 与项目锁文件，不会访问账号或现有游戏实例，不下载依赖，也不执行 JAR。

- 输入为 Minecraft 1.20.1、Forge 47.4.10、130 个锁定依赖与两个自研 JAR。逐项对比第三方 JAR 大小和 SHA-256，检查自研 JAR 的 Forge 标识，并拒收 QA 探针与额外文件。
- 根据 `build_server.py` 中的 `OMIT` 排除 17 个以客户端渲染、界面及检索为主的 JAR。保留带有同步能力或显式依赖的 JEI、MezzConfig、JourneyMap、AppleSkin、Jade、FindMe、GuideME、Cloth Config、SuperMartijn642 Config Lib 等。`athena` 与 `fusion` 分别被 Chipped 与 Connected Glass 作为 CLIENT 前置声明。各项所用名称和理由在产物 `客户端保留项.tsv` 内。
- 递归扫描 `META-INF/jarjar/metadata.json` 及 `META-INF/mods.toml`，验证标记为 BOTH 或 SERVER 的强依赖 ID 存在。Forge 自身负责版本范围、实际装载顺序、网络通道、Mixin 和运行时代码。`displayTest` 只影响握手兼容判断，不作为单独筛选依据。可参阅 [Forge 物理端文档](https://docs.minecraftforge.net/en/1.20.1/concepts/sides/) 和 [游戏测试配置](https://docs.minecraftforge.net/en/1.20.1/misc/gametest/)。
- 仅导出服务端使用的任务、KubeJS 逻辑和数据、观测站机器及原生配方，剔除客户端 `options.txt`、材质与界面脚本。额外生成仅监听回环地址的配置、两份清单和说明。成品禁止混入存档、游戏本体、安装器、启动库与许可文件。

本构建面向用户已有本地实例的离线整理。第三方文件的来源和声明许可随包记录。其他机器或其他玩家请通过各自授权的原站渠道取得相应内容。

## 1.0.0 本地验证

| 项目 | 结果 |
| --- | --- |
| 导入 132 个 JAR | 115 个保留，17 个仅在客户端保留。包括 114 个顶层 Forge 模组 JAR 和 KotlinForForge 的内嵌入口 |
| 数据与配置 | 579 个数据文件、4 个脚本、25 个任务配置、7 种自定义结构、49 份原生加工和 1 份机械总配置 |
| 输入与输出比对 | 780 个选入的文件与完整包逐字节一致。另生成 4 个配置或说明文件 |
| 静态扫描 | 123 个 Forge 标识、289 条服务器端强制依赖声明，按声明逐条检查，含内嵌包 |
| 实际专服启动到许可提示 | Java 17，官方安装器 47.4.10。Forge 的 ModSorter 合并、筛选后报告 350 项要求，其中 283 强制、67 可选，缺失两类均为 0 |
| 标准停点 | 返回码 0，许可仍未接受，未建立世界。没有进入完整模组初始化、建档、登录或多人验收 |

日志中有一条专服物理端错误。CoFH Core 把 `MultiPlayerGameModeMixin` 列在通用注入列表，Forge 在专服拒绝访问其客户端目标。Mixin 随后记录目标缺失，进程继续到官方许可提示。另有可选 Wireless Chargers 和 CraftTweaker 的目标类缺失提示等警告，未记录 FATAL。未修改第三方 JAR。发行版的官方 GameTestServer 启动路径同样先执行许可检查，因此没有继续运行这些测试。
