# 1.20.1 Forge RPG 整合包双人战斗与重连验收

测试对象是 `codex/no-sbl` 的 Minecraft 1.20.1 Forge 分支包。包体仍显示 0.4.2，SHA-256 为 `a31145e5b502a3c3326e426a00f1b6044d24eddd355e4f26ce6b57fc26b6f525`。本轮使用 FOXY-NODE 上的两个真实 Forge 客户端、同机回环专服和新建存档。

## Magic And Beyond 的独立登录故障

采用 [Magic And Beyond 1.0.2](https://modrinth.com/modpack/magic-and-beyond/version/jXst6RaA)，Forge 47.4.20、Java 17。Epic Fight 20.14.17、Iron's Spells 'n Spellbooks 3.16.2 和 Cataclysm 3.16 都按作者默认启用，原包停用的两个模组继续停用。原包的 Modrinth 版 GeckoLib 4.8.4 所用 SHA-256 是 `4518779a31b6c2abb92c98b5ad17ef3d60177df68626bfc86c44de2764913c2b`，与内部 Maven 测试缓存不同。两端使用原包文件。

客户端的 58 个顶层模组及嵌套 JAR 共 124 个档案，通过路径和加载器元数据核对，未发现 SmartBrainLib。加入候选后客户端 59 个 JAR。按单模组服务端适用性筛选专服文件后，第一次连接因缺少 `particular:main` 被 Forge 拒绝。保留原版 Particular 1.5.5 在两端后，专服共 44 个 JAR。首次握手失败属于整合包服务端配包，发生在玩家进世界之前。

运行 `rpgedge-20261212T135254Z`（候选）和 `rpgedge-20261212T135849Z`（两端移除英灵回响，仅用独立客户端观察器）的专服都记录了玩家进入后随即断开。两组客户端 JFR 均定位到 `ConnectionProtocol$PacketSet` 在 `PacketDecoder.decode` 中越界，候选读取索引 15680，对照读取索引 111，列表长度同为 111。候选关闭压缩复测 `rpgedge-20261212T140201Z` 仍会断开。此配置未进入战斗验收。该错误可在没有英灵回响时出现，具体引发无效包的组件尚未确定。

## vanilla plus RPG+ 的联机配置

另选作者标注支持客户端和服务端的 [vanilla plus RPG+ 1.0.2-fix-HWU](https://modrinth.com/modpack/vanilla-plus-rpg/version/S9ngyVfE)，沿用 1.20.1、Forge 47.4.20、同一候选与原包 GeckoLib；Epic Fight 和 Iron's Spells 均保留。原包启用的 186 个顶层模组连同嵌套文件共 356 个档案，经路径与加载器元数据检查未发现 SBL。隔离实例使用作者的模组和配置、新世界及独立玩家身份；包中附带的历史日志、旧服务器列表和权限名单不作为测试输入。

首次专服提示 overrides 中捆绑的 `RuOKModForge` 只能在客户端加载。两个客户端保留原文件，专服省略该文件。加上候选后，每个客户端 187 个顶层 JAR、专服 158 个。

第一次让两台客户端同时冷启动，专服在访客进服 30 秒后记录 `Took too long to log in`。后续让第一位玩家先进入，再启动访客。`rpgedge-20261212T141600Z` 双方同队各攻击一次，玩家伤害均为 0，观察期间无人受到英灵报复。两个第三方施法怪都有服务端记录的英灵攻击者，双方玩家分别造成 7.8 和 6.0 点伤害。五个约五秒的 Forge 窗口均为 20 TPS，平均 tick 时间介于 19.297 和 28.732 ms。25 秒观察结束时两只怪还活着，这项检查验证有效命中，之后由夹具清场。

该轮客人退出游戏再进服时，Essential 的两级可选更新提示阻塞了启动。跳过更新后服务器确认重新登录，但夹具等待世界界面的时间耗尽，未执行收回和再召唤。正常关服后单独读磁盘账本，两个召唤器 ID、控制者、实体 UUID、绑定代次和激活标志均与战前相同。后一次验收在访客重启前固定 Essential 的已装版本，并延长回到世界的等待时间。

## 最终结果与人工交接

`rpgedge-20261212T143425Z` 在 vanilla plus RPG+ 中完整通过。第一名玩家进出服各一次，访客进出服各两次，专服保存了全部维度。测试结束后副机游戏 Java 进程为零，节点锁已释放。

| 用例 | 现场结果 |
| --- | --- |
| 友伤关闭，双方各向队友出剑一次 | 两人伤害统计增量均为 0，采样中没有英灵攻击本方玩家或英灵 |
| 混战中识别施法怪 | 双方玩家分别造成 14.4 与 6.0 点伤害；英灵对冰霜术士、高位唤魔者均有服务端命中记录。16.9 秒时两只怪均已清掉 |
| 战斗性能 | 五个 Forge 窗口都是 20 TPS。窗口平均耗时 22.565、21.883、25.415、24.145、22.484 ms/tick，中位数 22.565 ms/tick |
| 访客退出、原身份重进 | 两个召唤器、控制者、英灵 UUID、第一代绑定和激活状态与战前逐项相同。另一名玩家全程在线 |
| 重连后使用原召唤器收回并再召出 | 访客绑定先变为未激活，旧英灵 UUID 清空；再次召唤产生新 UUID，代次从 1 到 2。另一人的第一代英灵原样保留。两端所见一致，服务端各角色恰好一只 |

`build/no-sbl-qa/rpgedge-20261212T143425Z/evidence/result.json` 保存完整数据。独立的 `scripts/check-echo-ai-packages.py` 对四个游戏版本、八个待发 JAR 全部通过。人工包 `build/no-sbl-qa/Echo-Warrior-no-SBL-playtest-20261212.zip` 按游戏版本与加载器分目录，内附说明和八个 JAR 的 SHA-256。归档后逐一验哈希，并核对现代四包与 QA2、旧版四包与已测试候选完全一致。ZIP SHA-256 为 `2851d9c6949935795ae6445920d434b3f50532de792b468fb4d48a5cb9e0e110`。

按作者设定的范围，剥离的分支开发与本轮自动化验收已完成，接下来可由玩家验证多人实网、动画、操作手感和长时间游玩。本轮只增加夹具、报告与本地人工包，游戏逻辑与百科规则未变。

## 复测入口

1. 将上述版本的 `.mrpack` 保存为独立目录中的 `pack.mrpack`，运行 `scripts/prepare-rpg-edges.py <缓存目录>`。脚本校验整包和索引内文件的 SHA-512，生成运行时模组清单和各 JAR 的 SHA-256。
2. 通过 FOXY 已登录的桌面运行 `scripts/test-no-sbl-rpg-edges.py rpgedge-<UTC时间戳> <缓存目录>`。沿用 `scripts/run-test-client.ps1` 和已有 Forge 47.4.20 测试运行时。验收读取客户端动作、服务端伤害统计和 `save-all flush` 后的 `echo_warrior_bindings_1201.dat`。
3. 玩家同队并关闭友伤，各自通过召唤菜单带一名英灵。先尝试双向友军攻击，再挑战冰霜术士与高位唤魔者（实体 ID `irons_spellbooks:cryomancer`、`irons_spellbooks:archevoker`）。战后让访客实际退出客户端、以同一身份重新连接、主动收回并再召出自己的英灵。核对两端看到的 UUID、账本的控制者与代次，以及服务端实体数量。战斗阶段为英灵和玩家加抗性，以保留两组活跃绑定供重连测试；无保护的阵亡行为见 [BMC4 混战记录](no-sbl-bmc4-fight-2026-12-12.md)。
