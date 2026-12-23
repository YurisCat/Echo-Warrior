# 英灵回响 0.6.1 · 自定义燃料与装备耐久审校

2026 年 12 月 24 日。对照简体中文、英文、[术语表](TERMINOLOGY.md)及平板操作，独立审校了 48 个变动键。六组译文没有未解决的玩法、数值、占位符或专名问题，也没有需要作者裁定的语义问题。12 份目标文件各 48 项，共核对 576 项。香港繁中沿用台湾繁中，五个拉美地区文件沿用墨西哥西语。别名逐份比对一致。

## 操作与画面

在 1.21.1 NeoForge 和 26.1.2 Fabric 两个客户端分别切换八种语言，检查燃料清单、选取物品、核对更改、空表提示，共 64 张实机画面。未见明显截断、遮挡或缺字。俄语、巴西葡语和西语的背包按钮字号偏小，实测可辨认。八个构建也已检查装备页及实际保存。自定义字体和其他窗口尺寸仍可能影响小字显示。

英文草稿提示原先把 `Save` 写成 `Save Changes`。已按审校建议改为 `Added to draft. Select Save, then confirm.`，对应先保存再确认的操作。其余目标语言指向正确的按钮。此处只改英文提示，不改变草稿或保存流程。

## 术语与回译

| 语言 | 配置器 | 自定义燃料 | 耐久附魔 / 经验修补 | 审校结论 |
| --- | --- | --- | --- | --- |
| `zh_tw`，含 `zh_hk` | 英靈回響調校器 | 自訂燃料 | 耐久 / 修補 | 用「耐久度」表示装备余量，附魔名用引号区分。关闭后消耗百分比仍有效。 |
| `ja_jp` | エコー調整器 | 燃料のカスタマイズ | 耐久力 / 修繕 | 「耐久値」是装备数值，「耐久力」是附魔。升级前先修复，每点经验最多恢复两点。 |
| `ru_ru` | Калибратор отголосков | Настройка топлива | Прочность / Починка | 「износ」表示损耗。单件燃料放不下便不消耗，未加载的物品仍在列表中。 |
| `pt_br` | Configurador de Ecos | Combustíveis personalizados | Inquebrável / Remendo | 英灵升级前用经验修补。关闭附魔后，损耗设置仍生效。 |
| `es_es` | Calibrador de Ecos | Combustibles personalizados | Irrompibilidad / Reparación | `objeto` 和 `añadir` 前后一致。空表禁止补充，已有余额仍能用。 |
| `es_mx`，含五个美洲别名 | Calibrador de Ecos | Combustibles personalizados | Irrompibilidad / Reparación | 用 `ítem` 和 `agregar`。名称、附魔和其他数据都不影响 ID 匹配。 |

## 逐键中文回译摘要

各行摘录六组译文共同表达的操作含义。完整键须加 `gui.echo_warrior.` 前缀。

| 序号 | 键 | 译文的中文含义 |
| --- | --- | --- |
| 1 | `summoner.fuel_input.entry` | 此物品增加指定点数的燃料。 |
| 2 | `summoner.fuel_input.none` | 此时没有可用的燃料物品。 |
| 3 | `summoner.fuel_input.more` | 还有指定数量的种类，完整清单可在配置器查看。 |
| 4 | `summoner.fuel_input.full` | 只有剩余容量足以容纳整件物品的燃料值，才消耗它。 |
| 5 | `tutorial.page.summoner.body.3` | 鼠标停在空燃料槽上，可看可用物品和每件提供的点数。 |
| 6 | `tuner.fuel.manage` | 管理或设置本页燃料。 |
| 7 | `tuner.fuel.view` | 查看燃料列表。 |
| 8 | `tuner.fuel.count` | 已登记的种类数。 |
| 9 | `tuner.fuel.none` | 当前列表没有登记项。部分语言简写为没有燃料。 |
| 10 | `tuner.fuel.name` | 物品名称和 ID。 |
| 11 | `tuner.fuel.perItem` | 每件物品对应的点数。 |
| 12 | `tuner.fuel.action` | 可执行的操作。 |
| 13 | `tuner.fuel.remove` | 移除此条登记。 |
| 14 | `tuner.fuel.empty` | 燃料列表为空。 |
| 15 | `tuner.fuel.emptyWarning` | 无法再补充，储存的燃料仍可使用。 |
| 16 | `tuner.fuel.limit` | 列表已满，先移除部分条目。 |
| 17 | `tuner.fuel.range` | 请输入 1 至 1000 的整数。 |
| 18 | `tuner.fuel.capacity` | 单件产生的燃料超过上限，这件物品不会转化。 |
| 19 | `tuner.fuel.unloaded` | 物品没有加载。 |
| 20 | `tuner.fuel.missing` | 登记会保留，安装相应模组后可用。 |
| 21 | `tuner.fuel.help` | 每件提供 1 至 1000 点，登记本身不消耗物品。 |
| 22 | `tuner.fuel.addFuel` | 添加燃料。 |
| 23 | `tuner.fuel.defaults` | 恢复初始设置。 |
| 24 | `tuner.fuel.back` | 返回。 |
| 25 | `tuner.fuel.draft` | 把编辑结果放入草稿。 |
| 26 | `tuner.fuel.drafted` | 修改已进草稿，还要保存才应用。英文按钮名已核对并修正。 |
| 27 | `tuner.fuel.bag` | 查看身上的物品栏。 |
| 28 | `tuner.fuel.all` | 查看全部物品。 |
| 29 | `tuner.fuel.search` | 按名称搜索或粘贴物品 ID。 |
| 30 | `tuner.fuel.noMatches` | 无匹配，可输入完整物品 ID。 |
| 31 | `tuner.fuel.emptyBag` | 背包里没有可选物品，试试全部。 |
| 32 | `tuner.fuel.invalidId` | 请用小写命名空间和路径，以冒号分隔，空气不允许登记。 |
| 33 | `tuner.fuel.pick` | 选择。 |
| 34 | `tuner.fuel.selected` | 已选中。 |
| 35 | `tuner.fuel.used` | 此项已在登记清单中。 |
| 36 | `tuner.fuel.byId` | 按 ID 添加。 |
| 37 | `tuner.fuel.pickHelp` | 选一个物品，仅记录物品 ID。 |
| 38 | `tuner.fuel.selectedItem` | 显示已选物品，只保存其 ID。 |
| 39 | `tuner.fuel.each` | 点数按单件计算。 |
| 40 | `tuner.fuel.add` | 添加。 |
| 41 | `tuner.fuel.absent` | 此项未登记。 |
| 42 | `tuner.field.weaponWear` | 武器的耐久度损耗。 |
| 43 | `tuner.field.armorWear` | 盔甲的耐久度损耗。 |
| 44 | `tuner.field.customFuels` | 定制燃料清单和点数。 |
| 45 | `tuner.hint.weaponWear` | 50% 平均减半，100% 正常，0% 不耗，独立于武器伤害和攻速继承。 |
| 46 | `tuner.hint.armorWear` | 英灵受击时按相同比例处理盔甲损耗，独立于盔甲属性继承。 |
| 47 | `tuner.hint.customFuels` | 每个物品 ID 每件 1 至 1000 点，命名和附魔等数据不影响匹配，可以删除全部默认项。 |
| 48 | `tuner.hint.equipmentEnchantments` | 伤害附魔跟随装备倍率，耐久遵循原版，修补先于升级，每点英灵经验至多修复两点。总开关关闭时这两个附魔都失效，消耗比例继续生效。 |
