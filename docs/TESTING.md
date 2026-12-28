# 检出、验证与打包

Windows 三合一的制作和测试请见 [PCL 打包手册](../delivery/README.md)。以下流程仅构建模组和整合包，不需要 PCL 或挂机游戏。

使用 Git、Node.js 24、Python 3.12。建议独立虚拟环境。构建自研 JAR 还需 64 位 JDK 17。以下命令从 TomorrowLoop 根目录执行。PowerShell 的 Gradle 命令将 ./mod/gradlew 替换为 .\mod\gradlew.bat。

## 第一次验证

~~~sh
git submodule update --init --recursive
python -m pip install -r requirements-dev.txt
python tools/check.py
~~~

快速检查使用仓库快照，验证 130 个外部版本、826 条覆盖路径、23 章 537 项任务、稳定语义键、原生成就、七站、星圃与备料。它不会下载玩家依赖。若 git submodule status 以 + 开头，应核对当前提交与锁定提交。如有未提交的修改，先单独提交到核心分支或用干净副本作验证。

## 按变更选检查

| 变更 | 命令或步骤 | 验收 |
| --- | --- | --- |
| 校验任务 | `node pack/parts/quests/build.mjs --dump=pack/qa/reference --strict --check` | 无过期文件、未解析或待核对象 |
| 重建任务 | 去掉上述 --check，随后执行 `node pack/tools/fieldbook.mjs` | 复查 manifest、registry、SNBT 与随身任务书差异 |
| 主线和货运 | `python pack/qa/survival/check.py pack/qa/reference` | 61 标志、20 记忆、9 挑战、24 货单、6 阶段，0 阻塞 |
| 星圃 | `node pack/parts/astral/tools/audit.mjs pack/qa/reference/items.txt pack/qa/reference/recipes.tsv` | 63 道配方，相关章节和部件通过 |
| 多方块 | `python pack/parts/machinery/tools/verify.py` | 7 结构、49 道工序、51 项任务。逻辑变化须用新实测更新证据 |
| 路径与备料 | `python pack/parts/planning/tools/reach.py pack/qa/reference`，另跑 `node pack/parts/planning/tools/check.cjs` | 必要目标没有缺口，820 行材料核算通过 |
| 核心与附属 | `python tools/build.py --jars-only` | 主模组与调度室分成两个生产 JAR，均排除探针与测试类 |

生成新配方先刷新相关分支的 overrides 与 quests 数据。工业部分先处理 generate.mjs，再用 makebook.mjs 产出 lines.json。随后统一重建 FTB 任务及资料。已发布的 537 个语义键保存在 [基线表](../tools/quest-ids-1.0.0.json)。新增内容时审阅计数与差异，禁止通过批量覆盖旧 ID 基线消除兼容性失败。

## 本机打包

~~~sh
python tools/build.py --cache /path/to/verified-mods --out dist/test1 --multi --server
~~~

- 缓存指向已有第三方 JAR 的目录。可使用本地包解压后的 overrides/mods。缺少依赖时，在来源允许的前提下追加 --fetch，按 [锁定表](../pack/libraries.lock.json) 的 URL 获取。若原站暂时不可用，依据记录的 source 从官方页面取对应版本，校验必须一致。
- --gradle-offline 仅用于已完整缓存 Forge、Gradle 和映射的机器。--jei-dir 指向已验证的 JEI 15.75.0.244 common-api 与 forge-api 编译接口目录。它与存放运行时 JAR 的 --cache 不同。
- 默认只生成本地 mrpack 和清单。--multi 再加 MultiMC 格式，--server 生成仅监听本机的专服覆盖包。输出目录内有同名包时请选择另一目录。已有包可通过 `python pack/tools/bundle.py --verify dist/test1/UT-Loop-1.20.1-1.0.0.mrpack` 检查结构及文件数量。完整逐项比对在打包过程执行。
- 独立调试可按顺序执行 `./mod/gradlew -p mod build` 和 `./mod/gradlew -p mod -Prailway jar`，再运行 `python tools/check.py --jars-only`。生产包在 mod/build/libs。专用探针要单独使用 -PpackAudit jar 构建，只放入受控测试实例。

## 更新核心版本

在 UnderneathTime 先验证并推送核心。确认 mod 内没有未提交的变更后，在本仓库执行以下步骤。将示例里的 CORE_COMMIT 替换为已公开的完整提交号。

~~~sh
git -C mod fetch origin
git -C mod checkout --detach CORE_COMMIT
git add mod
python tools/check.py
python tools/build.py --jars-only
~~~

审阅 git diff --cached --submodule 后提交指针和必要的同步改动。CI 不下载 130 个外部运行模组，不替代实机验收。真实多人长时游玩、无辅助跑完全流程及首次账号登录均单列在 [TODO](../TODO.md)。
