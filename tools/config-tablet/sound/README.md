# 平板音效试听

[打开离线试听页](../../../out/config-tablet/sound/echo-sound.html) · [屏内外试听](../../../out/config-tablet/sound/zones.wav) · [加减与开关音量对比](../../../out/config-tablet/sound/level-check.wav) · [试听选定搭配](../../../out/config-tablet/sound/demo-B.wav) · [下载选定的 14 个 WAV](../../../out/config-tablet/sound/selected-sounds.zip) · [全部 47 个 WAV 和许可原文](../../../out/config-tablet/sound/tablet-sounds.zip)

网页内嵌手绘版平板和音频，双击即可使用。试听选择只保存在当前浏览器中。26.1.2 游戏内的回声调谐器使用下方选定的搭配，网页操作不会更改游戏配置。

## 试听

默认使用作者选定的 **B 机械按键**，总音量 75%，悬停开启。打开平板、关闭平板、切换分类和按键确认使用 D，滑动刻度与越过中点使用 C，其余八项沿用 B，包括悬停。已在浏览器内保存的选择、总音量和悬停开关继续生效。

点「屏内外试听」可听到悬停、滑动、加减和开关选项。到 2.4 秒时，切换为打开平板、底栏按键、撤销、保存和关闭平板。独立录音使用选定的 B 搭配和 75% 总音量。

| 选定搭配的动作 | 单次响度，LUFS |
| --- | ---: |
| 悬停 | −48.6 |
| 滑动刻度 | −45.0 |
| 加减数值、开关选项、单项还原 | −44.2 |
| 切换分类、屏幕内按键确认 | −43.5 |
| 底栏按键、打开和关闭平板、撤销、保存成功、操作驳回 | −42.2 |
| 越过中点 | −40.8 |

底栏按钮和打开平板的物品仅在操作时发声，鼠标移入时保持安静。底栏的悬浮说明和高亮仍然显示。

屏幕外反馈以 B 的四项连续操作为基准，高 2 dB。底栏和屏内确认共用 `push.wav`，仅底栏调用时使用 `measurements.json` 里对应音色的 `footer_db` 增益，选定的 D 为 +1.29 dB。单项还原使用 `undo.wav` 的 `row_db` 增益（−2 dB），底栏撤销直接使用原文件。其余音量调整均已写入单项 WAV，接入游戏时只需再应用一次总音量。

点「音量对比」可连续听两轮，每轮依次播放确认、加、减、开、关。第一轮是原版，第二轮是调整版，两轮的确认音完全相同。对比期间沿用当前总音量，不改变个人搭配。独立的 [4.4 秒对比录音](../../../out/config-tablet/sound/level-check.wav)使用 75% 音量。下载的单项 WAV 已包含各自的音量修正，总音量另计。

| 动作 | 音量修正 | 调整前 | 调整后 |
| --- | ---: | ---: | ---: |
| 增加数值 | −9.1 dB | −35.1 | −44.2 |
| 减少数值 | −9.0 dB | −35.2 | −44.2 |
| 开启选项 | −1.1 dB | −43.1 | −44.2 |
| 关闭选项 | −1.3 dB | −42.9 | −44.2 |

表中数值均在应用总音量前测量。选定搭配的单项 WAV 在末尾补静音至 400 毫秒后，用 FFmpeg 的 `ebur128` 复测 LUFS。统一时长便于比较一次按键的声音，实际听感仍受音色和播放设备影响。C 备选开关机声超过 400 毫秒，校准时计入整段尾音。

**D 轻触面板**有五个专用样本。打开平板用 74 毫秒的触点声，关闭时音调降低，声音持续 86 毫秒。分类切换保留 C 的起音，混入和 B 开关同源的轻触声，42 毫秒内收尾。按键确认沿用 B 的素材，降两个半音，减弱高频，从 77 毫秒缩到 38 毫秒。当前 B 搭配已选用这四项，整套 D 与整套 B 的默认搭配只差悬停声，D 的悬停比 B 低 3 dB。

选 D 后点「只听五项」，可听到[打开平板、连续悬停、切换分类、再次悬停、按键确认和关闭平板](../../../out/config-tablet/sound/quick-D.wav)。波形右侧的 A、B、C、D 和静音只作用于当前动作。右侧可以逐项触发，或用「连播演示」比较四套方案下的同一组操作。「还原搭配」恢复当前方案的默认音色。「复制搭配」可把选项贴回对话。

| 方案 | 设计 | 6.7 秒演示 | 响度 | 真峰值 |
| --- | --- | --- | --- | --- |
| A 复古终端 | 短电子音叠加轻微按键触感 | [试听](../../../out/config-tablet/sound/demo-A.wav) | −36.3 LUFS | −9.0 dBTP |
| B 机械按键 | 选定搭配，四项 D、两项 C、其余 B | [试听](../../../out/config-tablet/sound/demo-B.wav) | −42.0 LUFS | −14.6 dBTP |
| C 像素街机 | 音高变化和双音提示 | [试听](../../../out/config-tablet/sound/demo-C.wav) | −35.8 LUFS | −13.8 dBTP |
| D 轻触面板 | 选定搭配的轻悬停版本 | [试听](../../../out/config-tablet/sound/demo-D.wav) | −42.0 LUFS | −14.6 dBTP |

演示按相同时间安排，包含操作间的停顿。响度用于方案间比较。短音效逐条按 32 毫秒内的最大均方根电平和峰值控制。成品为 48 kHz、24 位、单声道 WAV。网页内嵌 48 kHz、16 位 PCM，启动时不依赖网络、插件或音频解码器。

悬停默认开启。以加减数值和选项开关的平均加权电平为基准，B 与游戏内悬停声的线性音量为 60%（约 −4.44 dB）。首次点击或按键激活浏览器音频后，鼠标移入分类、选项名高亮区、滑条、加减键、数字、翻页箭头、搜索框、可拖动的滚动条和弹窗按钮时立即发声。禁用控件和固定滚动条保持安静。滑轨和把手共用一次反馈，同一分类内从图标移到文字、提示框弹出或跟随鼠标、按钮重绘均不重复发声。快速划过多项时，每次移入都会触发，上一次悬停声的尾音会淡出。按住鼠标拖动时暂停悬停声。

拖动滑块分 16 个区间，每 76 毫秒至多一次普通刻度声。跨越默认值、到达端点时使用更明确的提示，连续越过的最短间隔为 150 毫秒。长按加减键只在实际改变数值时发声。只有收到本地保存成功的反馈才播放保存音。

## 素材许可

从用户本地 Soundly 的 Kenney 3.7.0 素材库筛选，使用随附的 `sfx-sources` 脚本复制本地素材。2026 年 12 月 21 日核对了三个包的许可原文、Kenney 各包页面和作者的商用与署名说明。三个包均为 CC0 1.0，可商用、改编，署名自愿。仅音效素材适用该授权，平板手绘美术和项目其他内容保留各自的许可。

| 原作者页面 | 包内许可 |
| --- | --- |
| [Kenney Interface Sounds](https://kenney.nl/assets/interface-sounds) | [原文](samples/Interface%20Sounds/License.txt) |
| [Kenney UI Audio](https://kenney.nl/assets/ui-audio) | [原文](samples/UI%20Audio/License.txt) |
| [Kenney Digital Audio](https://kenney.nl/assets/digital-audio) | [原文](samples/Digital%20Audio/License.txt) |

[Kenney 的商用与署名说明](https://kenney.nl/support) · [CC0 1.0](https://creativecommons.org/publicdomain/zero/1.0/)

## 重新生成和验证

游戏资源可独立生成。运行 `python tools/config-tablet/sound/export-game.py` 会重建试听音频，并将选定的 14 个样本写入 `common/src/mainline/resources/assets/echo_warrior/sounds/tuner/`。脚本会回读每个 Ogg Vorbis 文件，检查采样率、声道、长度、波形相关性和响度，并更新 `sounds.json` 中的平板条目。首次安装需要重启客户端。后续仅替换音频可用 F3 + T 重载。试听页使用的 Digital Audio 备选音色没有进入游戏。

在项目根目录运行下列命令。生成器读取已经构建的手绘预览，依赖 Python、NumPy、SciPy、SoundFile、FFmpeg 和 ffprobe。网页测试使用 Playwright，可用 `CHROMIUM_PATH` 指定浏览器。

```powershell
python tools/config-tablet/sound/render.py
node tools/config-tablet/sound/verify.cjs
```

`render.py` 负责去除录音前后空白、重采样、变调、滤波、淡出和分层混音。配方由原文件、半音偏移、相对增益和起点毫秒数组成。[配方与原始文件哈希](../../../out/config-tablet/sound/measurements.json)和[实际导出文件测量记录](../../../out/config-tablet/sound/probe.json)随 WAV 一起打包。脚本用 `ffprobe -show_entries stream=sample_rate,channels,bits_per_sample,duration` 检查文件，使用 `ffmpeg -af ebur128=peak=true` 复测响度和真峰值。试听页把全局音量初始设为 75%。实际听感仍待作者确认。
