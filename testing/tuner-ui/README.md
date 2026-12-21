# 英灵回响配置器 · 2026 年 12 月 21 日界面测试

[下载 Fabric 测试包](https://github.com/YurisCat/Echo-Warrior/raw/refs/heads/codex/tuner-ui-preview-20261221/testing/tuner-ui/echo-warrior-fabric-26.1.2-0.5.0-tuner-preview.20261221.jar) · [中英文更新日志](../../CHANGELOG.md)

本次使用 Minecraft Java 26.1.2、Java 25、Fabric Loader 0.19.5（模组声明最低 0.19.3）、Fabric API 0.155.2+26.1.2 和 GeckoLib 5.5.2。用单独的测试存档，把下载的 JAR 放入 `mods`，请勿同时保留其他版本的英灵回响。多人测试时双方使用同一测试包。

在创造栏搜索“英灵回响配置器”或执行 `/give @s echo_warrior:echo_tuner`。右键打开。**本次只验收操作与画面，设置断开连接后清空。**

- [ ] 缩放界面、切换语言，检查小字、分类名、工具提示和搜索。简中输入 `gongjili` 应能找到攻击力。
- [ ] 分别试调全体和单个英灵。拖动经过默认值，观察星号及还原箭头是否闪烁。试填 0.0125 倍和 2000 级。
- [ ] 输入后点旁边的加号，第一次只结束输入。试撤销、恢复默认、检查变更、导出和重新导入。
- [ ] 按 F6 切换两种效果，F7 只看玻璃，F8 只试回弹。注意悬停、按住加减键、拖动和保存时的音量。
- [ ] 持有配置器左右转头，检查第一人称、第三人称及旁观者看到的倾斜是否自然。

请记录语言、分辨率、GUI 缩放和复现步骤。若崩溃，请附 `latest.log` 和对应崩溃报告，分享前遮掉个人信息。

## Build

`gradlew.bat :fabric:jar -Pmod_version=0.5.0-tuner-preview.20261221`

SHA-256 `8a9a900cde71fcd6ec4cc7b5a06bd6d285d52a9986dc02c7bea80878f18a64a5`
