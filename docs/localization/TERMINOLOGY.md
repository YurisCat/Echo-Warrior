# Echo Warrior 本地化术语表

> 状态：中文／英文核心语义已由作者确认  
> 建立日期：2026-09-18  
> 作者确认日期：2026-09-18  
> 当前源语言：`zh_cn` + `en_us`

## 使用规则

- 中文负责说明设计原意，英文负责国际正式命名与格式；其他语言翻译时必须同时参考二者，不得进行“中文逐字直译”或“只看英文二次转译”。
- `固定` 表示后续翻译必须复用同一概念；任何需要改变固定术语含义的修改，都应先由作者重新确认。
- 第一批目标语言核心术语与中文回译记录在 `docs/localization/TARGET_TERMS_CORE.md`；独立语言审校通过不等于语言基线已接受，仍须满足视觉验收等接受条件。
- 英灵不是亡灵、鬼魂或完整复活的人。它是召唤器根据遗物承载的信息与执念重建出的历史战士回声；其他语言不得擅自翻成 zombie、undead 或普通 ghost。
- 物品名、英雄名和技能名优先简洁；技能描述保持类似成熟动作／策略游戏的直接效果说明，不加入开发策划口吻或无效气氛描写。
- 技能公式展示（2026-11-13）：简版结果为 `A*`，完整版在同一位置写 `（公式）＝A`，无星号。固定比例、时长、数量不标星。公式及等号用 `<gray>`，攻击力／等级用 `<attack>`／`<level>`；`-`补充整行灰色。关刀简版的“短暂控制效果”是概括，不得译成确定的眩晕、定身或缴械；完整版明确为近战攻击距离降低80%，持续2秒。
- Minecraft 原版术语优先沿用该语言的原版官方译法，例如生物群系、护甲、击退、时运和亡灵；生物类别必须与实际标签范围一致，不能将袭击类生物缩成掠夺者或灾厄村民家族。
- 目标外语的作者审阅格式、中文回译和独立审校要求见 `docs/localization/REVIEW_WORKFLOW.md`。

## 配置器新增术语（0.6.1）

| 简体中文 | English | 含义 |
| --- | --- | --- |
| 自定义燃料 | Custom fuels | 按物品 ID 指定召唤器每件燃料的点数 |
| 武器耐久消耗 / 盔甲耐久消耗 | Weapon wear / Armor wear | 耐久损耗百分比，数值越低越耐用 |
| 耐久 / 经验修补 | Unbreaking / Mending | 沿用相应版本的原版附魔名，区别于普通耐久数值 |

## 核心世界观与系统术语

| ID | 中文正式名称 | 当前英文 | 含义与翻译约束 | 状态 |
|---|---|---|---|---|
| CORE-001 | 英灵回响 | Echo Warrior | 模组正式名称；英文品牌不改写为 Echo Warriors。 | 固定 |
| CORE-002 | 英灵 | Echo | 历史武士留下、并被召唤器重建出的“回声投影”，不是灵魂本人、亡灵或鬼魂。复数按目标语言语法处理。 | 固定 |
| CORE-003 | 回声召唤器 | Echo Summoner | 一件召唤装置，不是“负责召唤的人”。其他语言应优先表达装置含义。 | 固定 |
| CORE-004 | 回声罗盘 | Echo Compass | 定位战场遗迹与考古回声的罗盘。 | 固定 |
| CORE-020 | 英灵回响配置器 | Echo Tuner | 创造物品。可查看设置，单机主人或管理员确认后可保存配置。「回声调谐器」为旧称。 | 固定 |
| CORE-021 | 调试工具A／调试工具B | Debug Tool A / Debug Tool B | 创造栏中的两件开发物品，保留大写标记 A、B，不附加用途说明。 | 开发预览 |
| CORE-022 | 配置预设 | preset | 客户端可分享的完整 JSON 快照。导出到本机，导入先预览差异。 | 固定 |
| CORE-023 | 草稿 | draft | 当前平板中尚未提交的设置。载入草稿可整批撤销，确认保存后才生效。 | 固定 |
| CORE-005 | 战场遗迹 | Battlefield Ruins | 自然生成的古战场考古地点；不是普通建筑废墟。 | 固定 |
| CORE-006 | 英灵遗物／遗物 | Echo Relic / Relic | 决定召唤哪名英灵、保存等级与天赋的核心物品；不是普通饰品。英雄专名采用 Roman Legionary Relic 等格式。 | 固定 |
| CORE-007 | 英灵饰品／饰品 | Echo Accessory / Accessory | 安装在召唤器内、为英灵提供加成的装备；与遗物严格区分。 | 固定 |
| CORE-008 | 传承 | Legacy | 记载英雄事迹或高尚品质的可消耗典籍，也可作为饰品材料；不是血统继承。 | 固定 |
| CORE-009 | 天赋 | Talent | 遗物随机生成的被动特质。代码键使用 `trait`，玩家文本统一使用 Talent。 | 固定 |
| CORE-010 | 技能 | Skill | 英灵固有、可在召唤器中启用或禁用的能力；与随机天赋区分。 | 固定 |
| CORE-011 | 状态效果 | Status Effect | 显示在 Minecraft 状态栏中的效果。优先使用目标语言的原版术语。 | 固定 |
| CORE-012 | 英灵燃料／燃料 | Echo Fuel / Fuel | 召唤和自然恢复消耗的召唤器资源。 | 固定 |
| CORE-013 | 召唤 | Summon | 让装入遗物的英灵在世界中出现。 | 固定 |
| CORE-014 | 收回／遣散 | Dismiss | 让当前英灵退出世界但保留遗物数据；不是杀死或删除。 | 固定 |
| CORE-015 | 知识碎片 | Knowledge Fragment | 单页历史知识收藏物。 | 固定 |
| CORE-016 | 知识碎片集 | Knowledge Fragment Collection | 保存多个知识页面的合集物品，不直接称普通 Book。 | 固定 |
| CORE-017 | 英灵杂物回收箱 | Echo Salvage Chest | 回收重复或不需要的英灵物品，等待午夜后返还材料。英文名称、动词及可回收属性统一采用 Salvage / salvage / salvageable。 | 固定 |
| CORE-019 | 协助战斗 | Assist | 独立于警戒与行动模式。Off／Protect／All 对应关闭／保护／全部；Protect 为默认，保护村民、铁傀儡和所有玩家的已驯服生物，不译为“所有中立／被动生物”。 | 2026-11-12确认 |
| CORE-018 | 《回声、战士与你》 | Echoes, Warriors, and You | 教程手册正式书名；标点按目标语言书名习惯处理。 | 固定 |

## 考古地表

| 中文 | 当前英文 | 约束 |
|---|---|---|
| 可疑的红沙 | Suspicious Red Sand | `echo_warrior:suspicious_red_sand`；与原版可疑沙子同属可刷取沙类，刷完恢复红沙，不译为红砂砾。 |

红沙目标语言词汇（2026-10-26；独立审校通过，见[本批审阅记录](REVIEW_RED_SAND_2026-10-26.md)）：

| 基准语言 | 可疑的红沙 | 原版红沙 / 可疑的沙子对应词 |
|---|---|---|
| zh_tw | 可疑的紅沙 | 紅沙 / 可疑的沙 |
| ja_jp | 怪しげな赤い砂 | 赤い砂 / 怪しげな砂 |
| ru_ru | Подозрительный красный песок | Красный песок / Подозрительный песок |
| pt_br | Areia Vermelha Suspeita | Areia Vermelha / Areia Suspeita |
| es_es | Arena roja sospechosa | Arena roja / Arena sospechosa |
| es_mx | Arena roja sospechosa | Arena roja / Arena sospechosa |

`zh_hk` 沿用 `zh_tw`；`es_ar`、`es_cl`、`es_ec`、`es_uy`、`es_ve` 沿用 `es_mx`。方块名与同名物品名使用完全相同的译文。

## 可选宠物模组兼容术语

2026-10-27 项圈兼容候选沿用第三方官方中英文键的名称；不按内部字段自行重新命名。

| 中文 | 英文 | 稳定标识与约束 |
|---|---|---|
| 项圈标签 | Collar Tag | `collar_tag`；说明中可简称“项圈”。 |
| 全面召回 | Total Recall | `total_recall`；第三方低生命收纳效果，不等于本体“召回在场英灵”。 |
| 来世诅咒 | Curse of Afterlife | `undead_curse`；第三方死亡后产生敌对实体的效果，不能译成本体复活。 |
| 变小诅咒 | Curse of Immaturity | `immaturity_curse`；26.1.2 英灵不是可成长动物，保留附魔但不切换幼体。 |
| 宠物床 | Pet Bed | 第三方独立复活入口，不等于回声召唤器。 |
| 所有权契约 | Deed of Ownership | 第三方归属变更物品，不改变本体的当前控制者校验。 |

项圈限制提示的目标语言术语（2026-10-27）：

| 基准语言 | Total Recall | Curse of Afterlife | Curse of Immaturity |
|---|---|---|---|
| zh_tw | 全面召回（晶球保護） | 來世詛咒 | 變小詛咒（幼稚詛咒） |
| ja_jp | トータルリコール | 来世の呪い | 未熟の呪い |
| ru_ru | Отзыв | С того света | Проклятие незрелости |
| pt_br | Chamamento total | Maldição do vivo-morto | Maldição da Imaturidade |
| es_es | Retiro total | Maldición del más allá | Maldición de Inmadurez |
| es_mx | Retiro total | Maldición del más allá | Maldición de Inmadurez |

日语、西班牙西语三项及俄语、巴西葡语前两项沿用受测驯养革新 1.7.1 JAR 的实际语言资源；
繁中同时保留 Pet Home 1.20.1 两加载器实际使用的「晶球保護」「幼稚詛咒」名称，方便对照；
俄语、葡语缺少的变小诅咒按英文语义补译，中性拉美西语沿用上述通用西语专名。
受测 Pet Home 1.21.1 与 26.1.2 的四个包均未提供这些目标语言文件，可能仍显示英文名称；
本表不表示已为第三方模组补充语言文件。
俄语「Отзыв」在引号内指附魔，在普通动词语境中才指本体收回操作；葡语「Maldição do vivo-morto」
是第三方专名，不把英灵解释为亡灵。别名沿用基准语言，审校记录见 `REVIEW_PET_COLLAR_2026-10-27.md`。

## 召唤器模式

| 中文 | 当前英文 | 约束 |
|---|---|---|
| 跟随 | Follow | 跟随主人，过远时安全传送。 |
| 等待 | Wait | 留在指定地点附近。 |
| 闲逛 | Wander | 在当前位置附近自由活动。 |
| 主动出击 | Aggressive | 主动攻击附近敌人并响应主人目标。 |
| 被动防御 | Defensive | 只为自身、主人或主人的攻击进行反击。 |
| 和平模式 | Peaceful | 不主动索敌，但受到攻击时仍可自卫；不是 Minecraft 难度。 |

## Minecraft 生物类别

| 中文正式名称 | 英文 | 含义与翻译约束 |
|---|---|---|
| 袭击类生物 | raider mobs | 对应 `EntityTypeTags.RAIDERS` 整个标签，不要求当前正在参加袭击；不能缩成 Pillager 单一实体或仅 Illager 家族。相关天赋名为“袭击者杀手／Raider Slayer”。 |

## 英雄与文明

| 中文正式名称 | 当前英文 | 文化／命名规则 | 状态 |
|---|---|---|---|
| 罗马军团兵 | Roman Legionary | `legionary`，不简化成普通 Roman Soldier。实体名为 Roman Legionary Echo。 | 固定 |
| 阿兹特克勇士 | Aztec Warrior | 玩家英雄名保留大众熟悉的 Aztec；具体历史条目使用更准确的 Mexica。 | 固定 |
| 埃及弓箭手 | Egyptian Archer | 实体名为 Egyptian Archer Echo。 | 固定 |
| 中国关刀战士 | Chinese Guandao Warrior | Guandao 保留专名，不泛化为普通 spear 或 sword。 | 固定 |
| 日本武士 | Japanese Samurai | 英雄名使用 Samurai。 | 固定 |
| 维京狂战士 | Viking Berserker | 实体全称为 Viking Berserker Echo。 | 主线试玩 |
| 誓约臂环 | Oath Arm Ring | 主人与英灵集火用的维京饰品。 | 主线试玩 |
| 雷神之锤 | Thor’s Hammer | 释放连环闪电的维京饰品。 | 主线试玩 |
| 环状斗篷针 | Penannular Cloak Pin | 开口环形斗篷针。 | 主线试玩 |
| 龟形胸针 | Tortoise Brooch | 椭圆拱背的维京胸针。 | 主线试玩 |
| 雕刻鹿角梳 | Carved Antler Comb | 节省召唤与自然恢复燃料。 | 主线试玩 |
| 维京 | Viking Age | 知识碎片的文明标签，涵盖维京时代及后世对它的描绘。 | 主线 |
| 古罗马 | Ancient Rome | 知识条目的文明分类。 | 固定 |
| 墨西加 | Mexica | 特诺奇蒂特兰相关历史文化的精确称呼；与英雄展示名 Aztec Warrior 并存。 | 固定 |
| 古埃及 | Ancient Egypt | 知识条目的文明分类。 | 固定 |
| 古代中国 | Ancient China | 知识条目的文明分类。 | 固定 |
| 日本武家 | Samurai-Era Japan | 知识条目的文明分类；不再使用不自然的 Warrior Japan。 | 固定 |

## 文化专名

| 中文／音译 | 拉丁字母基准 | 说明 |
|---|---|---|
| 羽蛇神／克察尔科亚特尔 | Quetzalcoatl | 技能名当前使用 Quetzalcoatl's Curse。 |
| 维齐洛波奇特利 | Huitzilopochtli | 技能名当前使用 Huitzilopochtli's Blessing。 |
| 马夸威特 | Macuahuitl | 墨西加黑曜石刃武器；不翻成普通 sword。 |
| 关刀 | Guandao | 中国长柄刀专名。 |
| 踏込 | Fumikomi | 日本武术用语；其他语言可音译并在描述中解释效果。 |
| 残心 | Zanshin | 日本武术概念；优先保留文化专名。 |
| 斩 | Zan | 当前技能英文保留日语读音。 |
| 狸奴 | linu | 古人对猫的爱称；外语保留音译或文化专名，不追加“浣熊仆人”的字面解释。作者于 2026-09-19 确认独立审校问题 A1。 |

## 技能正式名称

| 英雄 | 中文 | 当前英文 |
|---|---|---|
| 罗马军团兵 | 军团阵列 | Legion Formation |
| 罗马军团兵 | 军团壁垒 | Legionary Bulwark |
| 罗马军团兵 | 举盾冲锋 | Shield Charge |
| 罗马军团兵 | 军团永存 | The Legion Endures |
| 阿兹特克勇士 | 羽蛇神的诅咒 | Quetzalcoatl's Curse |
| 阿兹特克勇士 | 维齐洛波奇特利的祝福 | Huitzilopochtli's Blessing |
| 阿兹特克勇士 | 黑曜石创口 | Obsidian Wound |
| 阿兹特克勇士 | 追猎 | Pursuit |
| 阿兹特克勇士 | 马夸威特 | Macuahuitl |
| 埃及弓箭手 | 赞美猫神 | Praise the Cat God |
| 埃及弓箭手 | 战车与齐射之魂 | Spirit of Chariot and Volley |
| 埃及弓箭手 | 后撤步 | Backstep |
| 埃及弓箭手 | 普通箭 | Normal Arrow |
| 埃及弓箭手 | 叶形箭 | Leaf-shaped Arrow |
| 埃及弓箭手 | 锥锋箭 | Cone-point Arrow |
| 中国关刀战士 | 甲胄傍身 | Armor-Clad |
| 中国关刀战士 | 关刀连段招式 | Guandao Combo |
| 中国关刀战士 | 偃月刀 | Crescent Blade |
| 中国关刀战士 | 越战越勇 | Growing Valor |
| 日本武士 | 踏込 | Fumikomi |
| 日本武士 | 刺 | Stab |
| 日本武士 | 斩 | Zan |
| 日本武士 | 残心 | Zanshin |
| 维京狂战士 | 海岸掠夺者 | Coastal Raider |
| 维京狂战士 | 钩斧 | Hook Axe |
| 维京狂战士 | 怒血奔腾 | Blood Rush |
| 维京狂战士 | 乌勒尔之舟 | Ullr’s Ship |
| 维京狂战士 | 狂战士之怒 | Berserker’s Rage |

维京技能中，“怒气”是面板上 0～100 的数值，“狂战士之怒”是怒气满时激活的技能状态。2026-11-30 审定的显示名称如下。

| 语言 | 怒气 | 狂战士之怒 | 乌勒尔之舟 | 雷神之锤 |
|---|---|---|---|---|
| 繁中 | 怒氣 | 狂戰士之怒 | 烏勒爾之舟 | 雷神之錘 |
| 日语 | 怒気 | 狂戦士の怒り | ウルの舟 | トールの槌 |
| 俄语 | Ярость | Неистовство берсерка | Ладья Улля | Молот Тора |
| 巴西葡语 | Fúria | Frenesi do Berserker | Navio de Ullr | Martelo de Thor |
| 西班牙／中性拉美西语 | Furia | Frenesí del berserker | Nave de Ullr | Martillo de Thor |

## 作者确认记录

### D1：其他语言如何理解“英灵”——已确认

英文 `Echo` 是概念基准，解释为“历史武士的回声投影”，不改成 Heroic Spirit、Soul、Ghost 或 Undead。其他语言优先寻找“回声／残响”词根，同时保证玩家能看出它是可召唤伙伴。

### D2：`Echo Summoner` 是否继续作为装置名——已确认

正式英文名保留 `Echo Summoner`，正式中文名为“回声召唤器”。教程和其他语言应明确它是装置，不在翻译时擅自改成职业名称。

### D3：Aztec 与 Mexica 的边界——已确认

英雄名保留 `Aztec Warrior`，因为辨识度高；历史知识、文明分类和具体文物继续使用 `Mexica`。采用“玩家名称通俗、百科内容精确”的双层规则。

### D4：日本文明分类英文——已确认

英文统一使用 `Samurai-Era Japan`，中文仍为“日本武家”。不再使用 `Warrior Japan`。

### D5：回收系统统一使用 Salvage 还是 Recycle——已确认

英文统一使用 `Salvage`：方块为 `Echo Salvage Chest`，动词为 `salvage`，可回收属性为 `salvageable`。技术 ID 和数据标签路径继续保留既有 `recycler`／`recyclable`，避免破坏兼容性。

### A1：狸奴的文化释义——已确认（2026-09-19）

作者同意将“狸奴”统一解释为古人对猫的爱称；外语保留音译或文化专名，删除英文、俄语、葡语及西语中的“浣熊仆人”字面解释。画作“传统归属”的史实限定维持不变。

## 后续维护

- D1～D5 与 A1 已确认；生成目标语言术语时必须遵守上述固定含义。
- 新增英雄、技能、物品系统或反复出现的机制词时，先更新本文件，再进行批量翻译。
- 普通一次性句子无需全部进入术语表；只有会反复出现、容易产生文化或机制歧义的词才收录。

## 第三方伙伴兼容（2026-10-07）

- 真正永恒的伙伴：官方英文名 `Truly Best Friends Forever`，缩写 `TBF`；其他语言保留官方英文专名，不另造译名。
- 取消追踪 / Untrack：解除第三方面板管理，不销毁英灵遗物、不恢复旧实体快照。
- 已培养等级 / Stored level：遗物已保存的培养进度；生效等级 / Effective level：受当前服务器上限约束的实际属性等级。

## 技能说明格式（2026-11-12）

默认简版显示白色正文和当前计算值；按住Alt展开，松开恢复，展开后的普通正文仍为白色。不添加按键提示。仅展开有公式的结果标星号。`<gray>` 标示灰色公式和短补充，`<attack>` 标示红色攻击力项，`<level>` 标示绿色等级项；其他语言保持语义标记和 `{armor}` 等值占位符，不按源语言字面顺序重新拼接公式。

### 协助战斗目标语言词汇

2026-11-12 双源与独立语言审校确认；详细回译见 [本批审阅记录](REVIEW_SKILL_ACCESSORY_2026-11-12.md)。分区标题可按实际宽度缩放，三档名称用于图标悬浮提示。

| 基准语言 | 协助战斗 | 关闭 | 保护 | 全部 |
|---|---|---|---|---|
| zh_tw | 協助戰鬥 | 關閉 | 保護 | 全部 |
| ja_jp | 戦闘支援 | オフ | 保護 | すべて |
| ru_ru | Помощь | Выкл. | Защита | Все |
| pt_br | Apoio | Desligado | Proteger | Todos |
| es_es | Asistencia | Desactivada | Proteger | Todos |
| es_mx | Asistencia | Desactivada | Proteger | Todos |

关闭只关闭协助攻击，不表示完全停战；保护名单不缩成主人的宠物，也不扩成所有被动或中立生物；全部仍受合法攻击目标限制。香港繁中及五个拉美地区别名沿用各自基准文件。

属性公式沿用各语言既有攻击力、最大生命值、护甲、追猎及越战越勇译名。百分号前的普通空格／不换行空格属于目标语言排版，不改变数值或星号；动态值仍由同一运行时代码填入。
