# 狐狐副机测试节点

2026-10-05 用户指定 `FOXY-NODE`（狐狐副机）长期承担稍长时间的 Minecraft 测试。主机当前仓库是唯一开发源码根，副机只有隔离测试快照。短小检查可留在主机；副机不可用时报告原因，勿自动在主机启动长测试。

## 1.20.1 与 1.21.1 装备检查

复用 `scripts/run-foxy-tests.ps1` 的独占锁、正式 JAR 和临时世界。两个版本的每个加载器都要启动两次，日志应依次出现 `GEAR DISK SELFTEST PASSED boot=1` 和 `boot=2`。第二次从同一世界读到外观 B、完整五件和磨损 17 后清除临时记录。普通游戏和手动自测不启用该记录。

图形端可给副机快照中的 `scripts/run-skill-update-clients.ps1` 传入 `-CaptureGear` 与对应旧版 `-Cases`。需使用同一候选的已正常保存服务端测试世界。脚本复制存档到独立的 `CATTEST`，调用 `scripts/run-test-client.ps1`，真实装备五件、召唤、切换外观、重开、重载资源并自动关服。检查 `GEAR CLIENT SELFTEST PASSED`、`GEAR RELOAD PASSED`、`GEAR ACCEPTANCE PASSED` 及 `screenshots/gear-*.png` 五张新图。若安装 Fantasy Armor / Weapons，另核对日志中的五个物品 ID。普通客户端全套回归需另跑，配置器截图也应分开。

双客户端使用 `scripts/run-26.3-multiplayer-upgrade.ps1 -TunerOnly -VerifyGear` 和已通过的同版本纯净专服快照。先执行管理员保存、撤权、草稿和本地配置隔离，再通过两个客户端实际打开不同召唤器，交错装入钻石与铁制五件套。用服务器物品数据核对外观、物品归属和空槽。对照穿戴前、穿戴后、取下后三次服务端实际护甲，检查两名玩家观察到同一个英灵及收回结果。只可在隔离副机验收世界运行，脚本会清空两名临时测试角色的背包。

## 连接与目录

现有节点管理工作区：`D:\AI-Workshop\60_Infrastructure\desktop-ms-xamanfjjoqzl`。先使用其 `scripts/test-desktop-connection.ps1` 验证 FOXY-NODE、FOXY 账户、SID 和主板，再用 `connect-desktop.ps1`。默认 Tailscale `100.121.97.8`，显式 LAN 备用 `192.168.31.250`。沿用其固定 ED25519 主机公钥和专用 SSH 身份；不要扫描替换公钥或读取/复制私钥。网络、账户、防火墙和节点 Codex CLI 都不属于测试安装范围。

| 用途 | 副机目录 |
| --- | --- |
| 便携完整 JDK | `D:\Tools-Terminal\EchoWarrior\jdk-17`、`jdk-21`、`jdk-25` |
| 当前文件的只读测试快照 | `D:\Workspace-Terminal\EchoWarrior\<RunId>` |
| 测试实例、世界、下载缓存 | `D:\Games-Terminal\EchoWarrior\<RunId>` |
| 状态、逐步日志、证据包 | `D:\Artifacts-Terminal\Reports\EchoWarrior\<RunId>` |
| 上传暂存 | `D:\Download-Terminal\Incoming\EchoWarrior` |
| 主机取回证据 | 仓库 `build/foxy-tests/<RunId>/evidence` |

2026-12-08 实测节点管理脚本的另一个固定 LAN 地址 `192.168.31.233` 可用。可以向 `run-foxy-tests.ps1` 的 Run、Status 和 Collect 传入同一个 `-HostAddress`。脚本沿用固定主机公钥及原有机器身份核验。

首次环境配置从主机已有 JDK 的完整目录制作 ZIP，保留 `legal`、`release`、`jmods` 等文件。经固定公钥 SCP 上传，比较整个 ZIP SHA-256 后解压到全新专用目录，分别检查 `java -version` 与 `javac -version`。不要覆盖别的工具或修改全局 PATH/JAVA_HOME。Java 17 用于 1.20.1 游戏运行，Java 21 用于其 Gradle 和 1.21.1，Java 25 用于主线 26.1.2。新快照的 `.toolchains/jdk-<版本>` 通过目录联接复用这些工具，兼容既有启动脚本。当前副机已有 Python 3.14、PowerShell 7、Git 和 7-Zip。

## 派发与取回

在仓库根 PowerShell 执行：

```powershell
# 默认用仓库 Wrapper 构建两条兼容线，再异步派发。
.\scripts\run-foxy-tests.ps1

# 只测反馈所涉 1.21.1。已核验当前构建产物时可加 -SkipBuild。
.\scripts\run-foxy-tests.ps1 -Versions 1.21.1 -SkipBuild

# 使用派发输出中的 RunId。
.\scripts\run-foxy-tests.ps1 -Action Status -RunId <RunId>
.\scripts\run-foxy-tests.ps1 -Action Collect -RunId <RunId>
```

脚本打包当前文件，包含未提交的源码修复和新增回归守卫，不把 clean HEAD 当作本轮版本。文件清单、源码 HEAD、dirty 状态、四个 JAR 的 SHA-256 写入 `foxy-source-manifest.json`，整个压缩包和逐文件输入都在副机核对。不会上传 `.git`、认证文件、Gradle 用户目录、私人工程或已有玩家存档。

每次 RunId 新建测试实例，通过本机 WMI 创建独立隐藏 Python 工作进程并写 `launch.json`/`status.json`，避免普通 SSH 子进程随连接结束被清理；不增加计划任务或修改 SSH 服务。测试串行执行，全节点使用专用 `active-test.lock` 防止重叠。只停止本轮创建的 Java 子进程，不按进程名结束其他客户端。异常断电/手动结束工作进程后如留有锁，先核验锁内 PID、源目录、报告及相关 Java 子进程，确认该任务已停止后才移除该精确锁文件，不自动清锁。

1.21.1 执行源码守卫、双端 JAR 基线、Fabric 和 NeoForge 发行包专服自测；直接从官方仓库安装固定加载器及依赖。无需 GUI 或 RCON。1.20.1 另执行内容对齐、64 项资源等价/损坏包守卫，以及 Fabric/Forge 各两次启动的存档重启回归。JSON 资源按完整数据树比较，避免 CI 的 LF 与 Windows 源码 CRLF 被误报；PNG 和发布 JAR 哈希仍按字节严格核对。仅回环地址开服，EULA 沿用 `PROJECT.md` 5.4.1 的隔离自动测试授权。

成功必须同时满足步骤退出 0、真实运行日志的性能守卫和完整自测标记、正常保存退出；仅有 `status.json` 或静态源码检查不足以确认修复。性能守卫验证一万条历史区域下锁定查询 1 次、2048 格搜索至多 49 次，以及真实方块移除/属性变更、清场与本区块重载修复。它不衡量反馈者整合包的实际 TPS 改善。

2026-10-13 起，兼容线 production smoke 还通过明确的 JVM 测试开关要求 `BATTLEFIELD GENERATION SELFTEST PASSED`：在隔离世界中跨真实 tick 完成一次远处补位、读取实际可疑方块、确认临时区块随后卸载，并验证周围区域全占用时只退避而不丢弃任务。同步自测另检查区块预算、超时/取消清理、旧格式队列往返及重试公平性。1.21.1 的既有召唤事务夹具要先等待专用 marker 在 `(2, 2)` 区块进入实际实体可见状态，不能仅凭服务器打印 `Done` 就假设同步加载过的区块已经可以查询刚创建的实体；测试结束撤销该夹具加载票。

2026-10-14 增加 `BATTLEFIELD SPACING SELFTEST PASSED` 门禁：在跨负/正坐标考古区域的安全平坦夹具中验证 511 格拒绝、512 格允许。它检查所有生产放置入口共用的最终距离保护；既有单处地形自测不足以发现自然生成入口漏掉全局间距。

Collect 仅取回本轮状态、输入清单、步骤日志、服务端日志/崩溃报告和结果 JSON，不取回世界或配置。证据 ZIP 再次比较 SHA-256。首次真实结果记录在 `docs/FOXY_TEST_2026-10-05.md`。

## 主线与图形测试

项圈兼容候选新增 `scripts/run-pet-mainline-tests.ps1`。先准备包含官方 Fabric/NeoForge
运行时、当前候选和 Pet Home 的目录及逐文件 SHA-256 `inputs.json`，然后使用
`-InputDirectory <目录> -Loader both` 派发。该入口沿用固定身份、独立快照、隐藏进程、
Java 25 和全节点互斥锁；`-Action Status|Collect -RunId <编号>` 查询及核验取回证据。
底层 `smoke-test-battlefield-mainline.py --pet-collars` 要求两次独立 JVM 启动，首轮同时跑
原有生成回归，第二轮专门验证前次写入的实际项圈物品 NBT 恢复；不会复用玩家存档。
1.21.1 安装受测宠物模组时同样执行两次启动，1.20.1 继续沿用既有双启动流程。
联装必须同时出现存储 API 启用、真实项圈交互及对应 written/reloaded 标记，禁用兼容后
“仍能启动”不能算通过。该套件不替代客户端观感和真实多人验收。
主线无依赖基线可提供不含宠物模组的独立输入目录并加 `-Baseline`。
1.21.1 的新世界远处生成夹具只在首次启动运行，第二次专测保存恢复；日志仍严格拒绝
未知 ERROR/FATAL。1.20.1 的外部伙伴交互等待真实世界 tick 初始化后执行，专用区块票在
夹具结束时释放，验收必须出现外部伙伴完成标记。通用额外模组输入中识别到 TBF 时也
强制要求 TBF handler 的联装标记，不依赖人工设置开关。

当前入口支持 1.21.1/1.20.1 两条兼容线。26.1.2 长测试使用相同固定 SSH 和独立快照，设置任务的 Java 25 后调用仓库 Wrapper 和既有测试脚本；不要用 Java 17，也不要引入全局 Gradle。运行 1.20.1 Gradle 构建时显式传入 `-Porg.gradle.java.installations.paths=D:\Tools-Terminal\EchoWarrior\jdk-17,D:\Tools-Terminal\EchoWarrior\jdk-21`，让 Java 21 上的 Wrapper 发现 Java 17 编译/运行工具链。2026-10-11 实测只在 `JAVA_TOOL_OPTIONS` 中设置同名 `-D` 系统属性不足以让 Gradle 9.5.1 发现节点 JDK 17；改用上述 Gradle 项目属性后，Minecraft 编译产物生成正常启动。

26.1.2 的生成专项入口为 `scripts/smoke-test-battlefield-mainline.py`。向 `--input` 提供官方安装器准备的 `fabric/`、`neoforge/` 运行时、候选与依赖 JAR，以及逐文件 SHA-256 的 `inputs.json`；另外显式提供 `--games`、`--reports`、节点 Java 25 的 `--java` 和统一 `active-test.lock` 的 `--lock`。脚本只允许 FOXY-NODE、验证输入后创建全新平坦测试世界，串行运行两种发行包并等待真实生成验收及正常保存。准备公共库可以在控制端完成，不在长测期间占用节点做安装或另一轮游戏测试。输入、旧包驻留对照、原存档重启和新地形探索分别记录，不能合并成未经验证的“所有场景通过”。

2026-10-26 起，该主线入口支持 `--loader fabric|neoforge|both`（默认 `both`），日常主线可只验收 Fabric。通过条件另要求 `RED SAND SELFTEST PASSED`；红沙夹具先等待实体区块真正就绪，使用自有、非持久化且限时的测试 ticket，实际刷取后释放。1.21.1 通用联装安装 Lootr 时必须出现 `LOOTR ARCHAEOLOGY SELFTEST PASSED`；模拟玩家在网络监听器边界记录通知包，不把模拟通知当成客户端联网验收。

主线平坦夹具必须提供带 `layers`、`biome` 的完整 `generator-settings`；空对象会记录 `No key layers in MapLike[{}]`，即使默认回退后生成自测通过也不能忽略该错误。主线同样要求距离边界标记，保留失败夹具的日志后在全新世界复查。

需要实际客户端时先读节点 `GUI.md`，通过现有 `invoke-desktop-gui.ps1` 在已登录且解锁的 FOXY 会话执行 `scripts/run-test-client.ps1`，检查已有客户端并串行运行。普通 SSH 验收只证明无界面测试可运行；画面、声音、控制、真实多人和第三方整合包仍需相应实机验收。

1.20.1 正式客户端可通过 `run-test-client.ps1 -TargetVersion 1.20.1 -Loader Forge -Production -ProductionForgeVersion <版本>` 指定隔离实例的 Forge 版本。必须二选一：`-StartupOnly` 执行自动检查并退出；`-PauseOnJoin` 仅在入世后暂停，供实际点击界面验收，完成后从游戏内保存退出。手动模式不自动运行全套客户端自测，不能只凭成功启动登记通过。可选依赖沿用 `ECHO_WARRIOR_TEST_EXTRA_MODS` 并写入产物哈希；`ECHO_WARRIOR_TEST_ARTIFACT_ROOT` 指向已正常保存退出的专服证据/测试世界根。新客户端从该测试世界复制独立 CATTEST，不复用玩家存档，不修改 Gradle 的构建版本。

图形验收的外层 PowerShell 包装器应分别重定向标准输出和标准错误，并检查子进程退出码；不要在 Windows PowerShell 5.1 的 `ErrorActionPreference=Stop` 下把原生进程的标准错误提示直接合并到错误流。2026-10-10 Forge 游戏正常保存退出后，临时包装器误把 `Picked up JAVA_TOOL_OPTIONS` 记为任务失败；原记录保留，游戏结果以截图、游戏日志和归属进程退出核验为准，不能覆盖失败状态冒充包装器通过。

整合包复现可设置 `ECHO_WARRIOR_TEST_PROFILE_OVERRIDES=<导入实例>`，只复制 `config`、`defaultconfigs`、`datapacks` 并记录启动前 SHA-256，不导入玩家世界、mods 或启动凭据，不覆盖既有文件。`ECHO_WARRIOR_TEST_REQUIRED_MODS=<原包mods目录>` 要求 GeckoLib/SBL 等基础依赖直接来自该目录；缺文件/损坏即失败，不能静默替换为 Maven 同名包。`ECHO_WARRIOR_TEST_CLIENT_HEAP_MIB` 可为大型包指定 1024～16384 MiB（默认 3072）。这些输入只影响测试实例。第三方首次入服界面需要实际处理，超时不算崩溃复现；大包中某项自测断言不适用时保留失败，不放宽整个 ERROR 日志过滤。

2026-10-13 的明确指定分享包复现使用 `run-test-client.ps1 -TargetVersion 1.21.1 -Loader NeoForge -Production -PreparedProductionLaunch <隔离实例/launch.json> -RequireExistingWorld`。此入口仅供手动/外部诊断控制，不接受 `StartupOnly` 或 `PauseOnJoin`，不会把启动登记为自测通过。描述文件须与参数文件同处实例目录，记录 production、Minecraft/加载器、固定测试用户名、所选 Java 21 路径、参数文件 SHA-256 及非空模组哈希清单；启动前复核文件和单客户端约束。运行时由官方安装器准备，不使用开发映射替代正式 JAR。

本次用户明确要求继续复现其提供的整合包，因故障状态在分享包所附世界的补位队列中，诊断工具将该世界复制到全新节点实例的 `saves/CATTEST`，保留原 ZIP 和启动前逐文件哈希；这是本次指定反馈材料的隔离诊断，不改变默认打包脚本排除玩家世界的规则。对照世界再次从原 ZIP 复制，仅移除原有三条 `ReplacementJobs`，其余 NBT 原始字节不变；不得将对照文件当作玩家修复包。工具、平台差异、采样干扰和结果见 `docs/research/memory-reproduction-2026-10-13.md`。

## 可选联装测试与官方服务端缓存（2026-10-07）

- 工作进程把 `ECHO_WARRIOR_VANILLA_CACHE` 指向节点工具目录的 `vanilla-server-cache`。只缓存 1.20.1/1.21.1 官方服务端 bundle，使用 Mojang 对象 SHA-1 校验后复制到 Fabric 安装器路径；不复用世界、模组或玩家数据。用于避免官方 CDN 下载超时掩盖运行测试。
- 两条 production smoke 脚本支持 `ECHO_WARRIOR_TEST_EXTRA_MODS=<目录>`，按 `<目录>/<MC版本>/<加载器>/*.jar` 加入可选测试依赖，所有 JAR 均写入测试报告哈希；与已有文件重名即失败。
- 联装 TBF 时同时设置 `ECHO_WARRIOR_TBF_JOINT=1`，强制要求适配层启用及真实 TBF handler 自测通过，不能把“禁用适配也正常启动”计为兼容成功。仍通过同一副机串行测试工作流，不与普通回归或图形客户端抢占节点。

- `-TbfForgeJar <jar> -TbfNeoForgeJar <jar>` 可把明确指定的官方包加入源码快照并核对哈希；默认先做无 TBF 回归，再做两个指定加载器的联装。`-TbfOnly` 仅补跑联合测试，不能宣称包含未执行的无 TBF 检查。
- TBF 专用联装也支持 `-JointForgeVersion 47.4.20`，只覆盖 1.20.1 Forge 的联装实例，满足新版第三方包的加载器要求；基础回归仍使用项目固定加载器。参数必须伴随明确的 Forge 第三方输入，输入校验与命令传递由 `test_foxy_joint_inputs.py` 覆盖。
- 通用联装使用 `-ExtraModsDirectory <目录>`，只接受 `<目录>/<选定MC版本>/<合法加载器>/*.jar`，全部随快照核对哈希；默认先跑无额外模组套件，再逐个运行有依赖输入的加载器。`-ExtraModsOnly` 仅跑所选联装，不代表无模组回归通过；通用联装与专用 TBF 模式分开派发。`-SkipBuild -ArtifactRoot <目录>` 可从同样的 `versions/<MC>/<loader>/build/libs/` 层级读取已发布原包，不覆盖本地构建产物；证据以实际包哈希为准，不把当前源码 HEAD 等同于外部原包源码。`-JointForgeVersion 47.4.20` 只覆盖 1.20.1 Forge 联装实例的加载器，不修改项目构建版本。输入校验与损坏缓存拒绝由 `scripts/test_foxy_joint_inputs.py` 覆盖。
- 2026-10-08 首次使用新的 Forge 版本时，安装器的 Mojang 下载停留在零字节；1.20.1 测试脚本现会把已核验官方 SHA-1 的原版服务端缓存复制到 Forge 的正常下载路径。仍由正式安装器安装库文件，不把缓存命中当作 Minecraft 已启动或联装已通过。
- 可选 `fabric-server-cache/<MC>/<loader版本>` 与 `loader-server-cache/<MC>/<加载器>/<版本>` 仅含先前成功官方安装的公共库、启动 JAR/参数文件及 SHA-256 清单，逐文件复核后复制到新实例；无玩家、模组或世界数据。节点工作进程自动传入相应缓存目录。缓存来源为 2026-10-05 的 1.20.1 成功实例和 `20261007T112007Z-27188` 的 1.21.1 成功实例。

- Fabric 通用启动器也可作为 SHA-256 清单中的根目录 JAR 复用；2026-10-07 追加来自成功快照 `20261007T123558Z-43952` 的 `fabric-server-<MC>-0.19.5-1.1.1.jar`。1.20.1 SHA-256 `084080ff36433a56fb26b90e8e5392d6daf4883586ec7198179476a0e184b6a7`；1.21.1 `e25c50698e0c05f07c230fe05c663022c9a675fbca15b81a5d49cac81ca6689c`。

## Windows 控制台收尾修复（2026-10-07）

本轮三个 cmd /c exit -1 遗留错误窗口，发生时间与自动客户端通过检查点后强制收尾一致。原启动器将 conhost.exe / OpenConsole.exe 也纳入按 PID 大小强制结束的集合；这是控制台关闭顺序风险，不应据此认定 Windows DLL 文件损坏。Win32 层实际失败的 DLL/句柄没有进一步跟踪。

自动 StartupOnly 路径改为 -NoNewWindow，沿用启动器控制台，保留标准输出/错误日志。清理遍历继续经过控制台节点寻找真实子进程，但不强制终止控制台宿主；宿主由 Windows 回收。手动客户端路径不变。scripts/test-client-console-cleanup.ps1 校验宿主排除、宿主下子进程保留、其他进程排除、空根拒绝认领、自动路径保留控制台及日志重定向。

FOXY Session 1 / Windows PowerShell 5.1 下，使用新的独立 CMD-CLEANUP-e85a67eb 世界进行 1.21.1 Fabric 启动、检查点和收尾回归，全部通过，未留新 cmd/Java 或错误窗口。之前的发布测试和证据不修改；当前只补签控制台收尾这一范围，没有据此扩展到其他游戏。

基础设施记录：D:\AI-Workshop\60_Infrastructure\desktop-ms-xamanfjjoqzl\operations\2026-10-07-cmd-startup-errors\README.md。微软说明控制台连接尚未完成就关闭时可出现 0xc0000142：https://learn.microsoft.com/en-us/windows/console/creating-a-pseudoconsole-session 。

项圈客户端复核补充（2026-10-27）：`run-test-client.ps1` 对正式 1.20.1 Fabric 的 Pet Home
1.1.4 只按已复核的官方 JAR SHA-256 排除八条精确的 Render thread datafixer 注册诊断，
不按文件名、模糊消息或未知版本放宽门禁。`test-client-smoke-log.ps1` 的 31 项正反例覆盖未知
哈希、消息后缀、其他线程和 FATAL 拒绝。原失败与新快照复核分别保留；不能回改旧状态冒充原轮通过。

项圈真实联机验收（2026-10-27）：作者明确要求补测多人、旧世界升级和附魔战斗。
`prepare-pet-acceptance-client.py` 使用官方生产运行时、校验后的候选包与固定测试身份；
`run-pet-acceptance-node.ps1 -Cases ...` 可选择六个版本/加载器组合，默认仍为四个现代客户端，
通过 `run-test-client.ps1 -Production -PreparedProductionLaunch ... -StartupOnly` 串行运行。
`-ArtifactRoot` 允许单独指向逐文件校验的六包快照，不覆盖已有测试输入。
`pet-acceptance-server.py` 只在 FOXY-NODE 全新隔离目录启动回环专服，并持有统一互斥锁；
双人客户端通过有哈希清单的 `-MultiplayerTestManifest` 显式限定同版本、同回环端点、
两个不同身份与至多两个实例。该例外不放开普通开发客户端的单实例约束。
测试客户端的动作队列须同时开启专用系统属性和本地目录，默认关闭；发送原版物品、
实体交互及菜单包，服务端结果与双客户端视图分别保存。
`pet-acceptance-cases.py` 记录升级、物理转交、双向延迟、跨维度、断线重连、同时操作、
五英雄代表性效果及普通狼换装。1.21.1 菜单发送不等于操作成功，必须等待反馈；
仅明确的过期状态回复可有限重试，其他失败不能当作成功。旧世界、失败用例和最终
成功用例分开保留，日志、代理流量和产物哈希归档；听感和所有特效观感仍需人工签收。
1.20.1 的首次暂停只是完整自测的起点，prepared 入口必须等内置控制器完成后自行退出，
不能使用现代版本的外部 stop 队列提前关服；退出归属由 `test-client-console-cleanup.ps1`
验证五种入口组合，缺少既有检查点仍然失败。

## 技能候选验收（2026-11-12）

- 2026-11-13 起，成长／技能自测还执行 `EchoFollowSafetySelfTest*`；兼容线生产专服和主线 `-Baseline -SkillUpdate` 必须出现 `FOLLOW SAFETY SELFTEST PASSED heroes=5`。它验证实际安装的跟随行为、军团兵活动边界、悬空地表落点、落下状态清理及活动模式；模拟 owner 查询不等于真实客户端或反馈者整合包验收。失败前后快照分别保留，见[空中跟随修复记录](research/airborne-follow-fix-2026-11-13.md)。
- 同日饰品成长更新沿用这些入口：成长自测新增 `AccessoryGrowthSelfTest*`，兼容线生产专服及主线 `-Baseline -SkillUpdate` 还必须出现 `ACCESSORY GROWTH SELFTEST PASSED`。覆盖真实属性、重复换装、与军团阵列叠加、伤害触发治疗、昼夜与维度限制及未召唤菜单预览；结果见[饰品实施记录](research/accessory-update-implementation-2026-11-12.md)。不得用上一轮技能包的结果代替新饰品包验收。
- `run-foxy-tests.ps1 -SkipBuild` 使用已构建的四个兼容包；源码守卫增加 `check-skill-copy.py`，正式专服必须出现 `SKILL UPDATE SELFTEST PASSED`。
- 主线预备运行时继续逐文件核验 `inputs.json`，通过 `run-pet-mainline-tests.ps1 -InputDirectory <目录> -Baseline -SkillUpdate` 运行两个加载器；该选项不要求安装宠物模组。
- `run-skill-update-clients.ps1` 只在节点交互会话执行，参数为新 `-RunId`、已通过的 `-CompatRunId` 和 `-MainRunId`；`-Cases` 可选择六个合法组合。输入快照必须包含候选JAR、源码哈希清单及公开的Python启动依赖，不复制用户认证目录。
- 客户端复制已正常保存的隔离测试世界，仍通过 `run-test-client.ps1 -Production -PreparedProductionLaunch ... -StartupOnly` 串行运行并使用全局节点互斥锁；同时要求原有退出／清理检查点与 `SKILL TOOLTIP CLIENT SELFTEST PASSED`。客户端准备使用官方资源哈希，可复用校验通过的公开缓存。
- 服务端结果不代替图形验收，自动字体／颜色断言不代替作者保留的浮空和攻击距离手感调整。精确候选与本轮证据见[实施记录](research/skill-update-implementation-2026-11-12.md)。

## 26.3 兼容线（2026-11-13）

- 先在主仓库用 `scripts/build-26.3.ps1 -Loader Dual` 构建，再运行 `python scripts/prepare-26.3-server-runtime.py --output build/<新目录> --loader both` 准备官方公开运行时。该脚本仅安装／校验依赖，不在主机开服。
- 通过 `run-pet-mainline-tests.ps1 -InputDirectory <目录> -Baseline -SkillUpdate` 派发双专服；该历史入口也支持 26.3，具体版本由已哈希校验的 `runtime.json` 固定。删除 `-Baseline` 时要求已安装指定 Pet Home，执行两次独立 JVM 的真实项圈存盘／重载测试。
- `run-skill-update-clients.ps1` 增加 `26.3-fabric` 和 `26.3-neoforge` 两个 case，继续使用专属快照、正式包、已正常保存的测试世界副本和全节点锁。内部调用 `run-test-client.ps1 -TargetVersion 26.3`，Java 25 不变。
- 可以在输入清单中提供 `acceptance-runtime/` 的公开 Minecraft JAR／库，预备器还会与 Mojang/Maven SHA-1 比较；不传用户 Gradle 目录或认证文件。当前正式客户端按 26.3 属性选择 Fabric Loader 0.20.1。
- 26.3 保存门禁验证正常退出、退出阶段各维度保存记录和当轮 `level.dat` 更新时间；旧版尾句不再适用。阴性测试及详细范围见 PORT-043，不能仅删除旧检查。

### 0.4.0 维京回归

四条版本线在生产包验证六英灵的跟随与自然回血，以及维京饰品和雷锤。对应日志分别包含 `FOLLOW SAFETY SELFTEST PASSED heroes=6`、`NATURAL HEALING FUEL SELFTEST PASSED heroes=6`、`VIKING ACCESSORIES SELFTEST PASSED`。启动器等待雷锤链跨越的两个实体区块就绪后才执行命令。图形客户端由 `run-skill-update-clients.ps1` 运行，在 `VIKING HAMMER CLIENT FEEDBACK PASSED` 中记录四跳粒子与声音的最大刻数差。

26.1.2 或 26.3 同版本升级可向 `run-26.3-multiplayer-upgrade.ps1` 传入相同的 `-LegacyMinecraft` 与 `-TargetMinecraft`，指定 `-LegacyVersion 0.3.1` 及已核对的运行时。1.20.1、1.21.1 使用 `check-legacy-save-upgrade.py` 分别检查旧包建立的存档、权威绑定小数余额、饰品和教程数值书签。回归运行记录见 [0.4.0 候选验收](releases/0.4.0.md)。

### 26.3 双人联机与旧档升级

- 节点入口为 `scripts/run-26.3-multiplayer-upgrade.ps1 -RunId pet-acceptance-<唯一编号>`，默认串行测试 Fabric、NeoForge。输入快照必须有逐文件 SHA-256 清单、正式 0.3.1 两包、公开客户端安装依赖及官方 NeoForge 安装器；节点已有官方运行时位置由脚本固定。仍通过已解锁的图形会话和 `run-test-client.ps1` 启动客户端，服务端持有全节点锁。
- 先用已发布且哈希固定的 0.3.0 原包在 26.1.2 建立旧版测试存档，再复制给 26.3。五英雄、不同等级／经验／协助模式、饰品、知识页与书签、绑定、实际生成的遗迹分别读取原版 NBT 核对；不编辑 NBT 修复测试数据。`acceptance_nbt.py` 只读解析，损坏／截断／尾随数据有拒绝测试。
- 两个正式客户端分别使用固定的不同测试身份，经回环代理实际连接。用例包括五英雄收回重召、双客户端属性、物理转交及 FOLLOW 接管、150 毫秒双向延迟下同时操作各自召唤器、跨维度、全新客户端进程重连、第二个服务端 JVM 重启。菜单发包成功不等于服务端接受：等待同一连接上的命令屏障，并读回服务端数据。
- 转交使用生存模式的原版背包 THROW 操作，核对恰好一个掉落物、转交后双方物品数量与五个唯一遗物身份。两个独立实物召唤器用于同时开菜单；不能复制同一个 UUID 冒充共享物品，因为现代绑定系统会给物理副本重新分配身份。和平难度和抗性仅用于全新隔离测试世界，不改变玩家世界。
- 可传 `-LegacyFixtureRunId <已有编号>` 复用已经通过、正常保存且原档哈希仍匹配的旧版夹具；不复用失败的升级世界。缺少某加载器夹具时仍新建该加载器旧档。每次复测使用新编号，失败记录不覆盖。
- 完成后在主机运行 `scripts/collect-26.3-multiplayer-evidence.ps1 -RunId <编号>`，只接受最终状态及已退出的本轮游戏进程，取回并逐文件核验日志、客户端动作、代理流量、数据快照与产物哈希；不回传整个世界或认证目录。详细发行证据见 `docs/releases/0.3.1.md`。

### 配置器跨版本验收

先通过项目 Wrapper 构建四条开发线。主机运行 `python scripts/check-tuner-ports.py`、`python scripts/test-tuner-storage.py`、`python scripts/test-legacy-tuner-json.py` 和 `python scripts/test-tuner-sessions.py`。前两项分别从实际 JAR 读回配置契约和测试写入事务，后两项覆盖旧 Gson 与跨连接回包。八个 JAR 的 SHA-256 随记录保存。

1. 对 1.20.1 与 1.21.1 使用 `scripts/run-foxy-tests.ps1 -SkipBuild -Versions All`。两条 26.x 线各自使用带正确版本依赖的输入目录，运行 `scripts/run-pet-mainline-tests.ps1 -Baseline -SkillUpdate -InputDirectory <目录>`。只使用验收通过并正常存盘的运行时。每个版本、加载器的启动日志都应包含 `TUNER CREDIT SELFTEST PASSED`。
2. 单机在隔离快照内给 `scripts/run-skill-update-clients.ps1` 添加 `-CaptureTuner`。仍由 `scripts/run-test-client.ps1` 启动生产客户端并进入复制的 CATTEST。该模式请求 1920 × 1080、GUI 4 倍和简体中文，检查八组平板日志。加 `-NativeTunerFiles` 可改用真实文件窗口，建议每次只验一个加载器。另存为当前隔离客户端目录下的 `配置 验收 1.25`，再从原目录打开 `配置 验收 1.25.json`。不要覆盖此前的文件。常规自动检查也会真实写盘，仅在选路径时使用固定输入。
3. 取回每个实例的日志与截图，使用 `python tools/config-tablet/handdrawn/verify-game.py <screenshots 目录> --gui 4` 复核图标、颜色、拖动和玻璃范围。`LANGUAGES PASSED` 覆盖八套独立文本，语言门禁另查全部 14 份文件。检查 `FILES PASSED native=true` 才能将该实例计为原生窗口通过。
4. 双人验收使用下方 `-TunerOnly` 流程。四条线都可传 `-TargetMinecraft`。1.x 的 `-TargetRuntimeId` 必须是兼容线专服成功编号，26.x 使用相应的 `pet-main-` 运行时。1.20.1 支持 Fabric 与 Forge，其他三条线支持 Fabric 与 NeoForge。仅 26.x 使用 `-TunerRegression xp` 或 `reach`。各测试均核对实际装载的产物哈希，保留全局锁。必须等待上一批最终状态和锁释放后再派下一批，不能把两个加载器交接时的短暂空档当作完成。

### 26.1.2 配置器双人专服验收

沿用上面的隔离控制台、成对启动清单和产物哈希检查。先把当前候选 JAR、依赖、脚本及逐文件 SHA-256 清单准备到新的 `pet-acceptance-` 快照，保证快照的 `gradle.properties` 与 JAR 名称一致。通过已解锁的副机图形会话运行 `scripts/run-26.3-multiplayer-upgrade.ps1 -RunId <新编号> -TargetMinecraft 26.1.2 -TargetRuntimeId <已核验的主线运行时编号> -Loaders fabric -TunerOnly`。这个模式只在新的回环专服上验证平板，不读取旧世界。

两个客户端起初都有权限。来宾先改攻速但不提交，另一人改攻击力并保存。验证服务端文件和来宾的生效数值，检查来宾的攻速草稿仍在。控制台撤销来宾权限，再让来宾提交并检查服务器拒绝。重新打开只读平板，确认管理员还原时来宾同步，双方本机文件不变。必须正常关服保存，取回 `upgrade-fabric-tuner-evidence-1/result.json` 和两端启动清单，核对服务端和两端实际运行的模组哈希。单人自动截屏与文件回归独立执行，见[服主文件指南](ECHO_TUNER_FILES.md)。

战斗回归还要把 `scripts/tuner_regression.py` 放入快照和哈希清单。保留 `-TunerOnly`，每组用独立编号串行运行，沿用测试锁。每组都会从平板修改并读回服务端配置。

- 加 `-TunerRegression xp` 验证玩家补刀、英灵击杀、幼年僵尸、助攻顺序、导师、环境收尾和关闭生物掉落。对照玩家存档中的遗物成长与击杀当刻的经验球总值。随后在同一对客户端复测保存、同步、撤权和本地文件隔离。取回 `upgrade-fabric-tunerxp-evidence-1/result.json`。
- 加 `-TunerRegression reach` 复现两处撤销提示误触，检查仅锁定、正常命中、半程追击、斜向接近和五种近战英灵的贴身攻击。取回 `upgrade-fabric-tunerreach-evidence-1/result.json`，保留距离、目标生命和两种经验的记录。
