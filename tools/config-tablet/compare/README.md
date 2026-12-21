# 回声调谐器 · 数值试调

运行 `python tools/config-tablet/compare/build.py` 生成可离线单独打开的 `out/config-tablet/compare/echo-controls.html`。构建需要 Pillow，网页已内嵌模组贴图、原创背景和 Lucide 图标及许可。

切换上方场景，在六行中分别尝试同一个目标。数字可以直接输入，A 和 D 也可拖动数字。B 按住分档区域连续变化。C 和 D 超出滑条范围时保留自定义值。E 提供预设，F 按指数变化。按住 Shift 或点击底部微调按钮，可减小拖动幅度。星标记录每个场景的偏好。

试用数据只保存在浏览器的 `echo.controls.trial.v1` 项中。等级使用项目已支持的 1 至 1,000,000 范围，其余边界、精度和目标均为对照试验参数。独立网页没有改动模组玩法、玩家文案、游戏配置或原平板，无需更新游戏语言文件及互动百科。

安装 Playwright 和 Chromium 后可运行 `node tools/config-tablet/compare/verify.cjs` 进行离线检查。支持通过 `CHROMIUM_PATH` 指定浏览器位置。
