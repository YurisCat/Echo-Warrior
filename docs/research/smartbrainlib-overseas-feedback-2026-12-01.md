# SmartBrainLib 在英文社区的评价与英灵回响的剥离成本

2026-12-01。对照英灵回响正式版 `v0.4.0` 和工作树 `e8a5208`。本次调查没有发现能把 SmartBrainLib 的官方发行文件与恶意行为联系起来的英文一手材料。英文讨论提供了具体的兼容问题和 AI 行为缺陷，也有开发者明确推荐它。若英灵回响希望减少必装前置，可以独立实现当前用到的 AI 行为，值得先在单条版本线上验证。

## 英文社区怎么评价

| 说话者 | 具体评价或经历 | 能得出的结论 |
| --- | --- | --- |
| 开发者 ChampionAsh5357 | 在 1.19.2 → 1.19.3 的移植指南中，他建议多数需要实现原版 `Brain` 的开发者考虑 SBL，理由是更容易理解和使用。 | 这是关于开发体验的正面评价，比较对象是原版 `Brain`。[移植指南的 Behaviors 小节](https://gist.github.com/ChampionAsh5357/c21724bafbc630da2ed8899fe0c1d226/3a78ac9709d761a4b4b7db5de8b92a96e267f013#behaviors-by-datafixerupper) |
| 开发者 Fuzss、Fowl Play 作者 aqario | Fuzss 在实际使用后肯定这个库，同时指出速度回调不方便、诱导行为与原版幼年动物有差异、示例缺少近战追击。Fowl Play 的 1.21.1 Fabric 版本记录了主动迁入 SBL。 | 开发者认可这套 API 的便利，也会遇到行为与预期不一致。迁入本身不能证明性能收益。[Fuzss 原帖 #95](https://github.com/Tslat/SmartBrainLib/issues/95) · [Fowl Play 发布记录](https://modrinth.com/mod/fowlplay/version/TkwpwEYv) |
| 玩家与整合包制作者 | CurseForge 玩家报告了 TacZ 联装启动崩溃、NeoForge 1.21.1 与 Create 联装崩溃。Create 那条有另一位玩家称似乎已经修好，未给出修复版本或日志。另有 Reddit 整合包制作者为了保留 Forge 47.1.3，遇到 SBL 与另一依赖要求更高 Forge 版本的问题。 | 安装组合会给玩家带来实际成本。前两条仍属个人报告，后者有具体加载器限制。[CurseForge 评论](https://www.curseforge.com/minecraft/mc-mods/smartbrainlib/comments)（`7248626`、`8051177`、`8157272`）· [整合包作者原帖](https://www.reddit.com/r/feedthebeast/comments/1j1izkz/) |
| Occultism 玩家与维护者 | Minecraft 1.20.1 的召唤仪式确实会在最后一步崩溃。维护者最初建议降级，随后修正了判断。玩家在 NeoForge 上装了 Forge 版 SBL，换成同版本号的 NeoForge 1.13 后回报成功。 | 可以用日志、加载器和玩家复测区分故障原因。这个案例有完整更正记录。[Occultism #1029](https://github.com/klikli-dev/occultism/issues/1029) · [上游 #57](https://github.com/Tslat/SmartBrainLib/issues/57) |
| AI 行为开发者及 SBL 维护者 | thomasglasser 描述了换主人后继续跟随旧主人、飞行实体在某些地形重复传送。我们使用的 26.3／2.0.3 的官方更新日志还明确记载了目标比较错误、半径查询只搜到一半、追踪移动和活动调度的修复。 | 这些是与召唤物直接相关的工程问题。历史报告需要按具体版本核对。[跟随旧主人 #80](https://github.com/Tslat/SmartBrainLib/issues/80) · [飞行跟随 #79](https://github.com/Tslat/SmartBrainLib/issues/79) · [26.3 Fabric 2.0.3 更新日志](https://modrinth.com/mod/smartbrainlib/version/cwerutUM) |
| 反馈卡顿的服主、玩家 | Reddit 有低 TPS 和卡顿帖列出 SBL 1.15。其中一帖分析到了实体总体耗时，模组清单与分析均未把耗时单独测到 SBL。SBL 作者在 CurseForge 表示它供依赖方编写实体 AI 使用。 | 这批资料不足以估算英灵回响去掉前置后的性能变化。[服主与分析者讨论](https://www.reddit.com/r/admincraft/comments/1lfylei/) · [1.20.1 低 TPS 原帖](https://www.reddit.com/r/feedthebeast/comments/1h1tfu8/) · [上游项目说明](https://modrinth.com/mod/smartbrainlib) |

此次读取了 SBL 自己的 CurseForge 评论，包括两页共 37 条主楼与回复。上游 GitHub 的公开问题与 PR 列表共 109 项，检查标题并选读相关正文及回复。仓库公开安全公告接口返回空列表。这里的结论限于上述公开材料，私有 Discord 与未公开报告没有计入。[CurseForge 评论区](https://www.curseforge.com/minecraft/mc-mods/smartbrainlib/comments) · [上游问题单](https://github.com/Tslat/SmartBrainLib/issues) · [公开安全公告接口](https://api.github.com/repos/Tslat/SmartBrainLib/security-advisories)

## 我们实际使用的文件

对本地 Gradle 缓存中的八份原始 SBL 依赖计算 SHA-512，向 Modrinth 按哈希查询，项目 ID 为 `PuyPazRT`。构建固定依赖版本，加载器清单声明的是最低版本，所以此表只覆盖核验文件。

| Minecraft | SBL | Fabric 发行文件 | 第二加载器发行文件 | 核验结果 |
| --- | --- | --- | --- | --- |
| 26.1.2 | 2.0.0 | [HpQ9kHqS](https://modrinth.com/mod/smartbrainlib/version/HpQ9kHqS) | [NeoForge myLm4Jwr](https://modrinth.com/mod/smartbrainlib/version/myLm4Jwr) | 两份完整文件的 SHA-512 均一致 |
| 26.3 | 2.0.3 | [cwerutUM](https://modrinth.com/mod/smartbrainlib/version/cwerutUM) | [NeoForge 7Lf18LcC](https://modrinth.com/mod/smartbrainlib/version/7Lf18LcC) | 两份完整文件的 SHA-512 均一致 |
| 1.21.1 | 1.16.11 | [87gX12Yj](https://modrinth.com/mod/smartbrainlib/version/87gX12Yj) | [NeoForge O5EpeqI3](https://modrinth.com/mod/smartbrainlib/version/O5EpeqI3) | 两份完整文件的 SHA-512 均一致 |
| 1.20.1 | 1.15 | [ft0ElRBl](https://modrinth.com/mod/smartbrainlib/version/ft0ElRBl) | [Forge YkeJNm33](https://modrinth.com/mod/smartbrainlib/version/YkeJNm33) | 两份 Maven 文件与平台文件的整包哈希不同。下载平台原包、验证平台 SHA-512 后逐项展开比对，见下文 |

1.20.1 的 Fabric 包双方各 128 个文件条目，Forge 包各 125 个。文件名集合及所有 `.class`、资源内容逐项相同。两包均仅有 `META-INF/MANIFEST.MF` 内容不同，差异都是 `Implementation-Timestamp` 和 `Timestamp` 两个构建时间字段。Fabric 前后相差约 31 秒，Forge 约 33 秒。此核验说明本地依赖与公开发行件的对应关系，未对库的全部行为做安全审计。

## 剥离可行性

英灵回响已有六名英灵。四条线各有五名近战英灵实现 `SmartBrainOwner`。埃及弓手已有独立的服务端 AI 更新逻辑；在两个旧版仍直接调用 `BrainUtils` 清攻击目标，在两条现代线也会经过仍引用 SBL 的共享移动逻辑。GeckoLib 的八份对应 JAR 中，均未发现加载器元数据声明 SBL 依赖或包含按 SBL 命名的内嵌 JAR。保留现有模型和动画库具备可行性。

| Minecraft | 直接出现 `net.tslat.smartbrainlib` 的 Java 文件，含自测 | 要接管的入口 |
| --- | ---: | --- |
| 26.1.2 | 10 | SBL 2 接管的大脑创建与更新、附近生物感知、战斗追踪、自有跟随行为的父类、部分近战延迟动作 |
| 26.3 | 10 | 与 26.1.2 同类，独立源码目录和 SBL 小版本需要分别验收 |
| 1.21.1 | 12 | 显式的 `SmartBrainProvider`、`tickBrain`、活动组、随机空闲行为和近战适配器 |
| 1.20.1 | 14 | 另有初始化时的 SBL 类型检查、针对特殊武器攻击距离和伤害帧的回归测试 |

这些是源码文件数，不能直接换算成工时。现有的英雄技能、目标选择规则、安全落点、等待／游荡控制、弓手射击状态机可以复用。剥离的主要工作是让跟随、救水、追击与技能位移在同一时刻有明确的寻路控制者，并在失去目标、换主人和打断动作时清理状态。旧版近战还要区分起手、命中帧和挥空后的冷却。[主线军团兵](../../common/src/main/java/com/yuriscat/echowarrior/entity/RomanLegionaryEchoEntity.java) · [移动控制](../../common/src/main/java/com/yuriscat/echowarrior/entity/behavior/EchoActivityMovement.java) · [跟随和安全传送](../../common/src/main/java/com/yuriscat/echowarrior/entity/behavior/EchoFollowOwner.java) · [旧版近战适配](../../versions/1.20.1/common/src/main/java/com/yuriscat/echowarrior/compat/entity/behavior/EchoAnimatableMeleeAttack1201.java)

### 建议的验证顺序

1. 在 26.1.2 Fabric 做一个军团兵原型，用原版 `Goal`、`Navigation` 和项目已有服务端逻辑接管跟随、敌我识别、追击与动作打断。先取与 0.4.0 相同的场景数据。其余英雄仍依赖 SBL，这一步只能验证单个实体。
2. 补一个使用延迟近战的英雄，再覆盖主线六名英灵与共享移动辅助类，实际把 SBL 移出运行目录。对照跟随／等待／游荡、悬空主人、安全落点、攻击距离、命中次数、挥空冷却和换主人。以相同世界、实体数量、模拟距离测服务端 tick 耗时；另用零英灵和多英灵场景看库全局开销和单位成本。
3. 对照 `v0.4.0` 有活跃英灵和已收回遗物的旧档，在没有 SBL 的副本上验证加载、收回重召、主人绑定、跨维度及再次保存重启。再同步 26.3 和两条旧版，逐一检查加载器元数据、Gradle 依赖、测试运行时下载脚本和 CurseForge／Modrinth 的必需关系。最终八份生产包都应在未安装 SBL 的环境启动，并抽测有其他模组仍需 SBL 时的共存。长测遵循仓库既有的 FOXY-NODE 流程。[现有架构与 Goal 备选方案](../../PROJECT.md) · [移植经验](../VERSION_PORTING_PLAYBOOK.md) · [0.4.0 发布与旧档验收](../releases/0.4.0.md)

此项仍为评估，实际性能差值、迁移工时和无 SBL 的旧档表现需由原型验证。
