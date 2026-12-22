# Echo Warrior · Minecraft 26.3

Fabric／NeoForge 维护线，玩法以根目录 26.1.2 主线为准。`0.4.0` 正式版包含第六名英灵维京狂战士、五件饰品和维京考古。两个加载器的下载链接与校验和见 [0.4.0 发布记录](../../docs/releases/0.4.0.md)。

| 组件 | 固定版本 |
| --- | --- |
| Java | 25 |
| Gradle Wrapper | 9.6.0（此目录独立 Wrapper） |
| Fabric Loader / API | 0.20.1 / 0.166.2+26.3 |
| NeoForge | 26.3.0.103 |
| GeckoLib | 5.5.7 |
| Loom / ModDev | 1.17.21 / 2.0.148 |

从仓库根执行：

```powershell
.\scripts\build-26.3.ps1 -Loader Dual
python scripts/check-26.3-baseline.py
python scripts/test_compatibility_263_baseline.py
python scripts/check-tuner-ports.py --version 26.3
python scripts/check-pet-collar-artifacts.py --version 26.3
```

Java 源码保存在此兼容目录。`common:stageSharedResources` 合并根目录 `common/src/main/resources` 和 `common/src/mainline/resources` 的模型、贴图、动画、声音、数据和语言，再应用本目录的版本覆盖。构建时会把战利品条件和物品修饰器转换为 26.3 的 `condition` 和 `modifier` 格式，以便知识碎片保留条目 ID、回收箱保留内容。`scripts/check-26.3-baseline.py` 对照源资源逐一验证两个候选包。专服自测还会从实际加载的维京普通考古表抽取五种不同的有效知识页，并用刷子从保底方块取得遗物。

长测用狐狸节点。`prepare-26.3-server-runtime.py` 仅准备并校验官方运行时，不在主机开服；随后由 `run-pet-mainline-tests.ps1` 派发。客户端使用 `run-test-client.ps1 -TargetVersion 26.3`，不得把已升级的测试世界交回旧版本打开。

## 0.6.0 英灵回响配置器

配置器与 26.1.2 共用 [五份配置文件和预设格式](../../docs/ECHO_TUNER_FILES.md)，包含 41 项全局设置和 48 项英灵独立属性。26.3 使用 SDL3 的鼠标按键和系统文件选择器，平板玻璃效果使用 26.3 的着色器输入及输出布局。

- 在隔离的快速进入测试中设置 `ECHO_WARRIOR_CAPTURE_TUNER=1`，可执行平板交互及截图回归。额外设置 `ECHO_WARRIOR_TUNER_NATIVE_TEST=1` 时，需要操作系统真实的保存和打开窗口。
- 副机双人验收使用 `scripts/run-26.3-multiplayer-upgrade.ps1`，指定 `-TunerOnly -TargetMinecraft 26.3` 和本轮专服运行时编号。基础流程验证管理员保存、另一位管理员保留草稿、撤权后的拒绝与只读同步，以及双方本地文件隔离。`-TunerRegression xp` 和 `-TunerRegression reach` 分别在独立世界验证经验与短距普攻。
- 2026-12-21 的专服验收 `pet-main-20261221T140149Z-19652` 在两个加载器都通过了配置规则、六英灵成长和召唤器装备自测。同批双人验收 `pet-acceptance-tuner-263-20261221-01` 在两个加载器各通过 28 步，覆盖经验结算与基础权限流程。此后候选包补入了旧版装备提示的语言键，并修正了远端玩家俯仰插值的测试步骤。最终双端专服 `pet-main-20261221T152604Z-64668` 与单机、双人客户端的模组哈希一致，见[验收记录](../../docs/research/tuner-ports-2026-12-21.md)。

## 0.4.0 历史验收

2026-12-01 最终候选在三轮验收中使用了相同的 Fabric 与 NeoForge JAR。

- 专服 `pet-main-20261201T093416Z-16176` 验证六英灵的按量回血、维京战斗和五件饰品。两个加载器都用原版命令确认箱内的维京遗物属于回收箱使用的 `#echo_warrior:recycler/relic` 标签。
- 图形客户端 `viking040-263-gui-art-final` 在两个加载器上都成功渲染了六名英灵的十二个预览实例。雷锤四跳的声音与电弧粒子均在同一客户端游戏刻出现。
- 双人升级 `pet-acceptance-20261201T090824Z-art-263` 复用了 `pet-acceptance-20261201T070639Z-040-263` 中由正式 `0.3.1` 创建的存档。升级前核对了完整世界文件及旧 JAR 的哈希。两个客户端确认五名旧英灵、召唤器内的饰品、0.36 点待扣燃料、知识书与已生成的遗迹均保留。交接召唤器、跨维度、并发菜单、断线重连和整服重启均通过。

移植没有新增玩法／数值，百科不需要改变。自动化证据与剩余人工验收见 [实施记录](../../docs/research/port-26.3-implementation-2026-11-13.md) 和 [验收清单](../../docs/COMPATIBILITY_26.3_TEST_CHECKLIST.md)。
