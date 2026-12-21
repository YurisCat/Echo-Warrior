# 英灵回响 · 配置器与装备内测

**Minecraft Java 26.1.2 · Fabric · 2026 年 12 月 21 日**

[下载实测 JAR](https://github.com/YurisCat/Echo-Warrior/raw/refs/heads/codex/tuner-files-20261221/testing/tuner-files/echo-warrior-fabric-26.1.2-0.5.0-tuner-files.20261221.jar) · [下载示例 JSON](https://github.com/YurisCat/Echo-Warrior/raw/refs/heads/codex/tuner-files-20261221/testing/tuner-files/echo-test-1.25-2000.json) · [更新日志](../../CHANGELOG.md) · [文件与恢复指南](../../docs/ECHO_TUNER_FILES.md)

请用独立游戏实例和测试世界。实测环境为 Java 25、Fabric Loader 0.19.5、Fabric API 0.155.2+26.1.2、GeckoLib 5.5.2。将本页 JAR 和依赖放进 `mods`，移走旧版英灵回响。联机时服务端和客户端使用同一份 JAR。

**确认保存会真正修改配置。** 单机同实例下的其他世界也会使用新设置。联机时只修改服务器配置，导出文件保存在操作者本机。请先备份原配置和存档。避免用旧版打开已经装有装备的测试世界。

## 先试导入导出

1. 在创造栏取出「英灵回响配置器」，或执行 `/give @s echo_warrior:echo_tuner`，手持右键打开。
2. 点左下角上箭头，选「导出当前生效配置」。在系统窗口挑一个文件夹，输入「我的备份」，检查是否生成 `我的备份.json`。
3. 点下箭头，选择 `echo-test-1.25-2000.json`。也可以直接拖进平板。默认配置下应看到攻击力变为 1.25 倍、等级上限变为 2000。示例包含全部 89 项，原先调过其他选项时请逐项核对。
4. 点「载入草稿」，尝试导出当前草稿，再按 `Ctrl + Z`。这次导入的改动应一起撤销。只测试界面可以到此结束。
5. 若要验证保存，重新载入示例，按 `Ctrl + S` 核对，点「确认保存」。退出并重进游戏复核。最后导入自己的备份并确认保存，恢复原值。

## 模型和界面检查

- [ ] 给英灵换上盔甲与武器，切换外观 A、B、隐藏，对照召唤器预览和场上实体。留意头盔穿模、盔甲遮挡、手持物方向以及攻击动作。
- [ ] 手持配置器转头或抬头，检查第一人称、第三人称和旁观者看到的倾斜。停止转动后应回正。
- [ ] 切换游戏语言、改变 GUI 缩放，用 `Ctrl + 滚轮` 调整平板。检查分类名、倍率、悬浮说明、文件名是否被截断。简中可搜 `gongjili`。
- [ ] 联机时让另一名玩家查看保存后的数值。普通玩家只能查看。遇到管理员同时保存的情况，请留意草稿是否保留，旧弹窗是否拦住误触。

反馈请附英灵种类、装备、外观模式、视角、游戏语言、GUI 缩放和复现步骤。穿模问题请附正面与侧面截图。崩溃时请附排除个人信息后的日志与崩溃报告。

## 从源码运行

已有项目和 `CATTEST` 存档的模型师可切换到 `codex/tuner-files-20261221`，双击 `tools/windows/Launch Tuner Preview.bat`。启动后会自动打开配置器。只想进游戏测试模型时，使用 `tools/windows/Launch Test Client.bat`。请先保留自己的本地改动。

使用 JDK 25 执行 `gradlew.bat :fabric:jar` 可自行构建。上方实测 JAR 的 SHA-256 为 `82e653ae9ea16dc38e86b752c9949ff85dfaabd68c83bbaa38b6d48afb1f1618`。
