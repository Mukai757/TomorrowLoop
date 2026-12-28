# Windows 三合一玩家包制作

这里维护《第十三刻》《明日环线》和《回声群岛》的本机打包程序、初次准备窗口、PCL 自定义主页、离线说明与测试。需要制作 Windows 合集时再走这条路径。只开发任务、构建模组或导出可导入实例，按[整合包的常规流程](../docs/TESTING.md)即可。

**发布边界**　仓库只有打包工具和自研内容。运行时文件、账号、世界和含第三方模组的 ZIP 放在仓库外。每次用新的暂存目录，避免把登录后的配置放入发行物。遵守[来源和许可说明](../NOTICE.md)，不在公共 Release 发布含第三方运行时的整套导出物。工具不处理登录，不代替玩家接受 EULA。

## 先验证源码

从 TomorrowLoop 根目录运行。已递归检出 mod 时，前三条无需 Windows 或游戏缓存。最后两条用于包含挂机游戏的版本。可以把 EchoIsles 放在任意位置，示例中它与 TomorrowLoop 同级。

~~~sh
python -B delivery/check_sources.py
python -B delivery/build.py --help
node --check delivery/verify-ui.cjs
git clone https://github.com/Mukai757/EchoIsles.git ../EchoIsles
python -B delivery/check_sources.py --echo ../EchoIsles
~~~

首次复验对应 [EchoIsles 的窄屏修订](https://github.com/Mukai757/EchoIsles/commit/57f7429171549a6692547e0a27364471b1ca7d74)。用旧版本复验时，在新克隆的 EchoIsles 目录执行 `git switch --detach 57f7429171549a6692547e0a27364471b1ca7d74`。使用更新的版本时，先按该仓库说明重建 dist，确认手册章节标题和图册文件名仍然匹配。

## 准备本机输入

使用 Windows x64、.NET Framework 4.8、JDK 17、Python 3.12 及 [requirements-dev.txt](../requirements-dev.txt)。在有访问权的来源取得下列输入。固定版本与校验值集中在 [build.py](build.py)。构建不会扫描玩家的启动器目录。

1. 运行 `python tools/build.py --cache <模组缓存> --server`。在没有缓存时，按[整合包说明](../README.md)使用 `--fetch`。保留同一次构建的客户端、服务端、实例哈希表与模组来源 CSV。独立版从这份客户端内提取核对过的相同核心 JAR。星图工坊资源包根据 mod 子模块中的生成器构建。
2. 另建与源码、缓存、已玩实例分开的短路径，作为 `--stage`。放入以下三件文件。程序会校验 PCL 源仓库提交、许可、原始启动器以及 JRE 的摘要。
3. 准备只读的 Forge 1.20.1 环境，作为 `--cache`。这里的缓存与上一步的第三方模组缓存不同。需要干净的、按官方安装流程生成的客户端库、服务端库、版本文件、映射和资源索引。切勿直接使用登录过的实例来制作新包。

| 参数下的相对路径 | 内容 |
| --- | --- |
| `stage/pcl-full.zip` | [PCL 固定提交](https://github.com/Meloong-Git/PCL/tree/7076393d4d9b1181e6f0fc17b53dd076d308192d) 的 GitHub 源码归档，保留 ZIP 的提交注释和目录结构 |
| `stage/mainver/Plain Craft Launcher 2.exe` | 上面归档内“最新正式版.zip”中的原始 EXE，2.99.2.0 |
| `stage/temurin.zip` | [Eclipse Temurin](https://adoptium.net/temurin/releases/?version=17) Windows x64 JRE 17.0.21.1+2 的原始 ZIP |
| `cache/installer.jar` | [Forge 1.20.1 47.4.10](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html) 安装器 |
| `cache/loader/versions/1.20.1/` | 版本元数据 1.20.1.json 和合法取得的 1.20.1.jar |
| `cache/loader/libraries/` | 原版和 Forge 安装产生的客户端运行库、映射及安装工具 |
| `cache/server/libraries/` | 干净的同版本 Forge 服务端库。可用 `--server-libs` 指定此目录 |
| `cache/gradle/caches/forge_gradle/assets/` | 含 indexes/5.json 和 objects 的资源根。可用 `--assets` 指向实际地址 |

版本文件、映射和游戏资源用于制作校验表。玩家包中保留官方获取地址和摘要。来自不同版本的输入应先核对版本与许可，避免直接跳过校验。

## 构建与复验

以下命令在 Windows PowerShell 中执行。先把 `$stage` 和 `$cache` 设为上述绝对路径。默认读取 dist。若打包输出位于其他目录，增加 `--pack-dir`。不要开启 Python 优化模式。

~~~powershell
python -B delivery/build.py --stage "$stage" --cache "$cache" --echo ../EchoIsles fresh compile qa books check
~~~

- `fresh` 生成 player 下三个文件夹。`compile` 编译玩家使用的三个 Windows 入口。`qa` 另外构建三个测试程序，只有测试程序包含 [Tests.cs](Tests.cs)。
- `books` 生成离线首页、各作品使用说明与 17 篇手册。`check` 检查文件摘要、许可、运行库、路径、链接和个人数据排除规则。适合在未启动过的暂存目录重复执行。
- 首次准备逻辑见 [Prepare.cs](Prepare.cs)。[Desk.cs](Desk.cs) 和 [window.xaml](window.xaml) 定义窗口。[home.xaml](home.xaml) 是原版 PCL 读取的主页模板。未改写 PCL 程序。
- [manuals.py](manuals.py) 维护允许复制的图册和手册。[books.py](books.py) 生成离线页面。更新文章标题、目录名、模组数量或发行文件名称时，检查 [welcome.html](welcome.html)、[seal.py](seal.py) 和自动测试。

要检查窗口、手册和离线游戏，先在 EchoIsles 的检出目录执行 `npm ci` 安装测试依赖。下面的命令使用本机 Chrome，或通过 `UT_CHROMIUM` 指定 Chromium 可执行文件。测试仅渲染准备窗口并用独立浏览器打开本地页面，不启动 PCL。

~~~powershell
$env:NODE_PATH = (Resolve-Path ../EchoIsles/node_modules).Path
& "$stage/compile/qa/0/check.exe" ui "$stage/player/01 独立模组" "$stage/core"
& "$stage/compile/qa/1/check.exe" ui "$stage/player/02 整合包" "$stage/loop"
node delivery/verify-ui.cjs "$stage/player" "$stage/browser-check"
~~~

确认页面、内容和分发范围后，在同一暂存目录进行本地封包。传过 `--assets`、`--server-libs` 或 `--pack-dir` 时，这里使用相同参数。

~~~powershell
python -B delivery/build.py --stage "$stage" --cache "$cache" --echo ../EchoIsles zip
~~~

输出为 `时空深渊-三合一-PCL版.zip`、`package.sha256` 和 `player-sealed.sha256`。封包后逐条读回 ZIP 与源文件摘要进行比较。工具拒绝覆盖已有压缩包。测试真实启动时使用新的解压副本。单人首次登录与多人建档需要测试者参与，跟进 [TL-004](https://github.com/Mukai757/TomorrowLoop/issues/4) 和 [TL-001](https://github.com/Mukai757/TomorrowLoop/issues/1)。
