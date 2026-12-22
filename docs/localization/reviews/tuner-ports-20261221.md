# 配置器兼容版装备提示独立审校

2026 年 12 月 21 日。审校范围为 `gui.echo_warrior.tuner.equipmentPending`。对照简中、英文、[项目术语表](../TERMINOLOGY.md)、[配置器与预设术语](../TARGET_TERMS_CORE.md)及旧版 `EchoTunerScreen.drawTip` 的显示条件，逐一核对各语种译文。

**审校通过，无需作者裁决。** 在 1.20.1 和 1.21.1 悬停盔甲继承、武器攻击力继承、武器攻速继承、武器群攻特效、装备附魔和模组特殊效果时，提示先说明当前版本可保存该设置，待装备系统接入后才生效。饰品效果倍率已经生效，不显示这行。提示没有承诺具体版本或日期，也没有改变载入草稿和确认保存的边界。

简中原文为「此版本只保存这项设置，需等装备系统接入后才生效。」英文原文为 “This version saves the setting. It will take effect once equipment support is added.” 英文第二句明确生效条件，和简中含义一致。

| 语言 | 译文 | 术语和中文回译 |
|---|---|---|
| 繁中 `zh_tw` | 此版本只會儲存這項設定，待裝備系統加入後才會生效。 | 「儲存」「設定」符合既定用词。当前只能保存，加入装备系统后才起效。 |
| 日语 `ja_jp` | このバージョンでは設定の保存のみ可能です。装備システムの実装後に反映されます。 | `設定の保存` 指保存设置，`実装後に反映` 指装备系统实装后才应用。 |
| 俄语 `ru_ru` | В этой версии настройка только сохраняется. Она начнёт действовать после добавления системы экипировки. | `настройка` 为这项设置，当前只保存，加入 `система экипировки` 后才生效。 |
| 巴西葡语 `pt_br` | Esta versão apenas salva a configuração. Ela só terá efeito quando o sistema de equipamentos for adicionado. | `configuração` 指设置。此版本只保存，加入装备系统后才有效。 |
| 西班牙西语 `es_es` | En esta versión solo se guarda el ajuste. Se aplicará cuando se añada el sistema de equipo. | `ajuste` 指设置，当前只保存，加入 `sistema de equipo` 后才应用。 |
| 拉美西语 `es_mx` | En esta versión solo se guarda el ajuste. Se aplicará cuando se agregue el sistema de equipamiento. | `ajuste` 指设置，`se agregue el sistema de equipamiento` 指加入装备系统后，保留地区表达。 |

主线和 1.21.1 各 14 份语言文件，每份 953 个键，同语种内容逐项一致。`zh_hk` 与 `zh_tw` 字节一致，`es_ar`、`es_cl`、`es_ec`、`es_uy` 和 `es_ve` 与 `es_mx` 字节一致。该提示没有参数、百分号、控制字符或文化专名。登记前的 `python scripts/check-localization.py` 报告 0 个硬错误，12 个目标语言各有这一个新增键待登记。

登记后核对 `state.json`，12 个目标语言的源文摘要变化均只有该键。`python scripts/check-localization.py --release-gate` 报告 0 个硬错误、0 个待处理项。已逐项对照本轮 1.20.1 Fabric、Forge 和 1.21.1 Fabric、NeoForge 四份 `0.5.0` 成品包，14 个语种各 953 个键均与源文一致，四份包的配置器均包含新提示和饰品例外。

文字审校接受的剩余风险是旧版小窗口和自定义字体下的换行与缩放。葡语 108 个字符、俄语 103 个字符，叠加「疯狂派对」风险提示后最需检查。实机验收应悬停该选项并核对全文、边缘裁切和当前高亮行，再确认饰品效果倍率未误显提示。此记录只签收文字和结构。
