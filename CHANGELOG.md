# Changelog

All notable development changes to Echo Warrior are recorded here.

## Unreleased

## 0.6.2 - 2026-12-25

### 修复与兼容性更新

**升级前请退出游戏或停服，备份世界和 `config/`。联机时请将客户端和服务端一起更新到 0.6.2。** 可以沿用原存档。

#### 召唤器与模组联动

- **1.20.1 和 1.21.1 也能给英灵起名字了！** 打开回声召唤器，点击名字旁的编辑按钮，或用眼睛按钮切换头顶名称。最多 32 个字符。名字和显示偏好跟随遗物，更换召唤器也能保留。
- **附魔师（Enchant With Mob）** 联动扩展到 NeoForge 的 1.21.1、26.1.2 和 26.3。用普通生物附魔书给英灵打上的附魔会保存在原遗物上，收回或阵亡后用它重召即可恢复。主动洗除会清空记录。施法者的临时强化随原实体结束，升级前未记录的旧附魔无法追溯。
- 已验证的附魔师版本为 1.20.1 Forge **11.17.1**、1.21.1 NeoForge **22.0.0**、26.1.2 NeoForge **34.5.0 / 35.1.0** 和 26.3 NeoForge **37.1.0**。服主可在英灵回响配置器中开关这项功能，默认开启。
- 在背包里拿着普通物品左击召唤器，可以直接交换位置。燃料、遗物、饰品和装备仍优先尝试装入，放不下的部分留在鼠标上。修复了 1.21.1 创造模式下投入物品时的数量同步问题。
- 在 1.20.1 和 1.21.1 联装「真正的永恒伙伴」时，范围收回的提示会列出成功收回的英灵。支持跳转的版本可以点击名字打开对应条目。

#### 探索、战斗与交易

- 战场遗迹也能在符合条件的模组主世界陆地群系出现。保底方块先刷或后刷，最近完成的 96 处遗址都会参与 512 格间距检查，减少在原地反复生成的情况。旧存档曾经丢失的遗址坐标无法补回。
- 改善关刀战士与阿兹特克勇士在近战距离边缘停手的问题。关刀四段斩会在两刀之间调整朝向，判定也会考虑目标身体边缘。目标仍可躲开挥击，最后一刀伤害最高。
- 黑曜荆棘符的近战反伤会跳过主人、友方和英灵当前无法攻击的目标。
- 修复「口才」打折时按住 Shift 批量交易，关窗后只买到一份的问题。每笔成交都会扣除对应货款和村民库存。

适用于 Minecraft 1.20.1（Fabric、Forge）和 1.21.1、26.1.2、26.3（Fabric、NeoForge）。感谢每一位提供建议、日志和复现步骤的玩家！

### Bug fixes and compatibility

**Close the game or stop the server and back up your world and `config/` before upgrading. Update both the client and server to 0.6.2.** You can keep your existing world.

#### The Echo Summoner and mod integrations

- **You can now name your Echoes on 1.20.1 and 1.21.1 too!** Click the edit button next to an Echo’s name in the summoner, or use the eye button to toggle its nameplate. Names can be up to 32 characters long. The relic remembers both settings, even if you move it to another summoner.
- **Enchant With Mob** support now extends to NeoForge on 1.21.1, 26.1.2 and 26.3. Enchantments applied with regular mob enchantment books stay on the original relic. Summon the Echo from that relic after dismissal or defeat to restore them. Cleansing clears the record. Temporary caster buffs expire with the original entity. The update can only restore enchantments the relic has recorded.
- Tested with Enchant With Mob **11.17.1** on Forge 1.20.1 and **22.0.0** on NeoForge 1.21.1, **34.5.0 / 35.1.0** on NeoForge 26.1.2 and **37.1.0** on NeoForge 26.3. Book preservation is on by default. Server admins can toggle it in the Echo Tuner.
- Left-click a summoner in your inventory while holding an ordinary item to swap them. The summoner still tries to accept fuel, relics, accessories and gear first. Anything that won’t fit stays on your cursor. Fixed item counts falling out of sync in Creative mode on 1.21.1.
- With Truly Best Friends on 1.20.1 and 1.21.1, area recall now lists the Echoes you successfully recalled. On supported versions, click a name to open that Echo’s entry.

#### Exploration, combat and trading

- Battlefield ruins can now appear in suitable land biomes added by other mods in the Overworld. The 512-block spacing check remembers the last 96 completed sites, regardless of which block you brushed first. This helps prevent ruins from reappearing in the same spot. Locations already lost from an older save can’t be recovered.
- Improved pursuit when the Guandao Warrior or Aztec Warrior stops just out of melee range. The Guandao Warrior now adjusts his aim between strikes and can catch the edge of a target’s hitbox. Enemies can still dodge the swings. The final strike hits hardest.
- The Obsidian Thorn Talisman now skips the Echo’s owner, allies and other targets the Echo can’t attack when reflecting melee damage.
- Fixed Shift-clicking a discounted **Eloquence** trade and ending up with only one purchase after closing the window. Every completed trade now counts toward payment and villager stock.

Available for Minecraft 1.20.1 (Fabric and Forge) and 1.21.1, 26.1.2 and 26.3 (Fabric and NeoForge). Thank you to everyone who shared suggestions, logs and steps to reproduce these issues!

## 0.6.1 - 2026-12-24

### 英灵装备更耐用，召唤器燃料由你来定

**升级前请退出游戏或停服，备份世界和 `config/`。联机时请将客户端和服务端一起更新到 0.6.1。** 可以沿用原存档，0.6.0 的燃料数值和旧预设会自动转换。回退版本时请恢复备份。

#### 英灵的武器与盔甲

- 武器和盔甲的耐久消耗默认均为 **50%**，平均损耗减半。在「英灵回响配置器 → 装备饰品」中可以分开调整。设为 100% 恢复正常消耗，设为 0% 则停用该类耐久消耗。模组装备的电量等专属消耗不受影响。
- **耐久**附魔按原版武器和盔甲各自的规则生效。带有**经验修补**的受损装备优先使用英灵本次获得的成长经验，每点经验最多修复 2 点耐久，剩余经验用于升级。满级英灵也能修补，不会拾取地上的经验球。
- 关闭「装备附魔」会同时停用耐久附魔和经验修补。已设置的耐久消耗比例仍然有效。

#### 自定义召唤器燃料

- 单人存档主人和服务器管理员可以在「特殊规则 → 自定义燃料」中从背包选择、搜索物品或输入完整物品 ID。每件可设 **1–1000 点**。登记不消耗样品，加入草稿后确认保存即可生效。
- 默认仍为灵魂沙 50 点、灵魂土 50 点、腐肉 20 点。三项都可改价或移除。其他模组的物品需要自行登记，例如 Knight Lib 的小精华和大精华没有预设燃料值。
- 悬停空燃料槽可查看当前清单。剩余容量装不下一整件时不会消耗物品。移除燃料规则后，已有余额保留，槽内剩余物品可以取回。
- 整合包作者也可在 `config/echo_warrior-tuner.json` 中编辑 `customFuels`。它保存完整清单，填入 `{}` 即可停用所有燃料。

适用于 Minecraft 1.20.1（Fabric、Forge）和 1.21.1、26.1.2、26.3（Fabric、NeoForge）。

### Longer-lasting Echo equipment and custom summoner fuels

**Close the game or stop the server and back up your world and `config/` before upgrading. Update both the client and server to 0.6.1.** You can keep your world. Existing 0.6.0 fuel values and older presets migrate automatically. Restore your backup if you downgrade.

#### Weapons and armor

- Echo weapons and armor now wear out at **50%** of the usual rate on average. Adjust them separately under **Echo Tuner → Equipment**. Set either value to 100% for normal wear or 0% to disable it. Mod-specific costs such as energy use stay the same.
- **Unbreaking** follows vanilla rules for weapons and armor. An Echo spends newly earned XP on damaged gear with **Mending** before leveling up. Each point repairs up to 2 durability. Max-level Echoes can still mend their equipment. Echoes leave XP orbs on the ground for players.
- Turning off **Enchantments** disables both Unbreaking and Mending. Your wear settings still apply.

#### Custom summoner fuels

- World owners and server admins can open **Rules → Custom fuels** in the Echo Tuner. Pick an item from your inventory, search by name, or enter its full item ID. Set **1–1,000 points per item**, add it to the draft, then save and confirm. Registering an item keeps the sample intact.
- The defaults are still Soul Sand (50), Soul Soil (50) and Rotten Flesh (20). You can change or remove all three. Items from other mods, including Knight Lib’s Small Essence and Great Essence, have no preset value. Register them to use them as fuel.
- Hover over the empty fuel slot to see the current list. The summoner only consumes an item if its full value fits. Removing a fuel keeps the stored balance and lets you retrieve any items left in the slot.
- Modpack authors can also edit `customFuels` in `config/echo_warrior-tuner.json`. This is the complete list. Use `{}` to disable all fuels.

Available for Minecraft 1.20.1 (Fabric and Forge) and 1.21.1, 26.1.2 and 26.3 (Fabric and NeoForge).

## 0.6.0 - 2026-12-22

### 英灵装备与英灵回响配置器

**升级前请先退出游戏或停服，备份世界和 `config/`。** 联机请同步更新客户端和服务端，再重新启动。可以沿用原存档，召唤器原有物品会保留，新增五槽初始为空。旧版无法保存这些新槽位，回退时请恢复升级前的备份。

本次更新覆盖 Minecraft 1.20.1（Fabric、Forge）以及 1.21.1、26.1.2、26.3（Fabric、NeoForge）。所有版本都可以给英灵穿戴装备，也可以在游戏内调整配置。

#### 打开回声召唤器，给英灵换装

- 左侧可放入头盔、胸甲、护腿、靴子和一把武器，支持 Shift 快速装入。装备跟随召唤器保存，换遗物也会保留。战斗会消耗耐久或装备资源，英灵阵亡不会额外扣除耐久。
- 英灵会按装备图标的配色改变外观。点击预览左上角，在方案 A、方案 B 和隐藏之间切换。隐藏后仍保留装备效果。
- 默认继承 50% 的护甲与护甲韧性、50% 的武器额外攻击力，以及武器相对长剑（攻速 1.6）快慢差异的 50%。攻速差只影响近战普攻。相应技能会计入折算后的攻击力。饰品效果默认 100%。
- 弓弩强化射击，近战武器强化近战。遇到不适用的搭配，查看武器槽上的感叹号。将鼠标移到装备加成图标上，可查看服务器实际采用的倍率。
- 26.1.2 和 26.3 还可以在召唤器里给英灵改名、切换头顶名称显示。名称和显示偏好随遗物保存。

#### 在游戏里调好，确认保存就生效

- 从创造物品栏取出**英灵回响配置器**，手持右键打开。单机存档主人和服务器管理员可以保存，其他玩家可以查看。保存后配置写入磁盘并同步给在线玩家，无需重启服务器。单机同一游戏实例下的存档共用配置。
- 六类共 41 项全局设置，另有六名英灵各 8 项独立属性。可以调整成长、召唤与阵亡、燃料与恢复、掠夺、战场和 PvP 规则，也可以只调整某一名英灵。在场英灵刷新属性时保留生命比例。
- 四个版本的盔甲属性、武器攻击力和攻速继承、群攻特效模式、装备附魔及模组特殊效果设置均已生效。装备加成与英灵自身倍率分开计算。第三方装备的特殊机制取决于具体模组和版本。
- 按 `/` 搜索，简体中文还支持拼音。点数字可直接输入，按 Ctrl + 滚轮调整界面大小。支持导入、导出 JSON 预设，四个版本可以互用。导入后先核对差异，确认保存才会应用。

#### 其他修复

- 修复部分旧存档加载英灵时的报错，以及近战距离调低后英灵可能停在攻击范围外的问题。
- 修正击杀和助攻经验归属。换灵前造成的延迟伤害不会把击杀经验或桂冠回血给新的英灵。
- 修正鹿角梳的燃料折扣取整。1.20.1 和 1.21.1 的英灵升级时会保留驻守位置和当前目标，召唤器也能正确显示极高倍率下的数值。

### Echo equipment and the Echo Tuner

**Close the game or stop the server and back up your world and `config/` before upgrading.** Update both client and server, then restart. You can keep your world. Existing summoner contents stay in place and the five new slots start empty. Older versions cannot save these slots. Restore your backup if you downgrade.

Equipment and in-game configuration are available on Minecraft 1.20.1 (Fabric and Forge) and 1.21.1, 26.1.2 and 26.3 (Fabric and NeoForge).

#### Equip your Echo in the Echo Summoner

- Add a helmet, chestplate, leggings, boots and one weapon in the slots on the left. Shift-click to equip items quickly. Gear stays in the summoner when you swap relics. Combat uses durability or other resources as applicable. Death costs no extra durability.
- Echoes take their colors from the equipped item icons. Click the top-left button in the preview to cycle through styles A, B and Hidden. Hidden keeps the gear bonuses active.
- By default, Echoes inherit 50% of armor and armor toughness, 50% of bonus weapon damage and 50% of the weapon’s speed difference from a sword (1.6 attack speed). The speed adjustment affects basic melee attacks only. Relevant skills use the scaled weapon damage. Accessory effects default to 100%.
- Bows and crossbows improve ranged attacks. Melee weapons improve melee attacks. Check the exclamation mark for mismatches and hover over the gear bonus icon to see the server’s current multipliers.
- On 26.1.2 and 26.3, you can also rename Echoes and toggle their nameplates in the summoner. Both settings stay with the relic.

#### Save changes in game without restarting the server

- Right-click the **Echo Tuner** from the Creative inventory. Singleplayer world owners and server admins can save changes. Other players can view the settings. Saving writes to disk and syncs changes to online players immediately. Singleplayer worlds in the same game instance share settings.
- Adjust 41 global settings across six categories, plus eight individual attributes for each of the six Echoes. Customize progression, summoning, death penalties, fuel, recovery, plunder, battlefields and PvP. Active Echoes keep their health percentage when stats refresh.
- All four Minecraft versions apply armor inheritance, weapon damage and speed inheritance, area effect rules, enchantments and modded gear settings in combat. Gear bonuses scale independently of base stats. Support for special effects varies by mod and version.
- Press `/` to search, click a number to type a value and use Ctrl + scroll to resize the tablet. Import and export JSON presets across all four versions. Review imported changes before saving to apply them.

#### Other fixes

- Fixed errors when loading Echoes in some older worlds and a case where melee Echoes stopped out of reach after reducing their attack range.
- Corrected kill and assist XP attribution. Delayed damage from a previous summon no longer grants kill XP or laurel healing to its replacement.
- Fixed rounding for the Carved Antler Comb fuel discount. On 1.20.1 and 1.21.1, Echoes retain their guard position and target when leveling up, and the summoner displays very large stat values correctly.

## 0.5.0 - 2026-12-13

### 去除 SBL 更新

从 0.5.0 起，英灵回响的所有版本都不再需要 **SmartBrainLib（SBL）**。GeckoLib 仍是必需前置，Fabric 版还需要 Fabric API。如果整合包里的其他模组仍然需要 SBL，留着它就好。

#### 我想多说几句

去年，我请了一位程序员帮我做熔炉精灵。他向我推荐了 SBL，说用它能做得快一些，我欣然同意了。后来熔炉精灵跑得好好的，我们结清了报酬，那次合作也就暂时告一段落了。今年我开始自己用 AI 辅助做模组，想起上次用得挺顺手，自然而然又选了 SBL。

大约一个月前，我试着做了英灵回响的 PE 版。一路磕磕绊绊，总算勉强做完了。做完以后我才想，咦，我这次真的需要 SBL 吗？回头一看，选它多少有点惯性。其实我一直希望前置能少一个是一个，大家装起来、玩起来都更方便，我自己也能更好地掌握英灵的行为逻辑。

后来，有几位玩家在我的视频评论区和 MC 百科问我，能不能去掉 SBL 这个前置。他们听说 SBL 可能带病毒，或是会让游戏变卡，所以不太愿意装英灵回响。我觉得这可是很严重的指控，就追问了一句，有没有更具体的证据？他们说没有。

我也特地去查了，还把 SBL 和英灵回响一起放进大型整合包和几个 RPG 包里玩。我没有查到支持病毒说法的证据。在我测试的这些整合包里，日志也没有显示卡顿是由 SBL 或英灵回响引起的。我能确认的就这么多。

所以我想把这件事说清楚。**我决定去掉 SBL 前置，是为了让大家安装起来更方便，也让自己对项目有更多掌控。这个决定和上面那些关于病毒或卡顿的说法无关。**

我怕自己一声不吭地把它去掉，反倒让大家以为我也发现了 SBL 有问题。万一那只是谣言，我不想在旁边干看着，更不想自己也成了传播谣言的人。

朋友说我太敏感了。我只是不想伤害别人 :3

#### 其他修复与升级说明

- **1.21.1** 修复关刀战士追到静止目标附近后，有时停在约两格外不出刀的问题。
- **26.1.2 和 26.3** 修复等待或闲逛的英灵在区块重载或服务器重启后可能消失的问题。旧存档中符合条件的英灵会在原区块加载后恢复，无需再次消耗燃料。
- 可以沿用原存档。请先备份世界，再同步更新客户端与服务端并重启。1.20.1 Forge 已处理移除 SBL 后旧存档遗留的记忆类型注册项。

### One fewer dependency in Echo Warrior 0.5.0

All eight builds now run without **SmartBrainLib (SBL)**. You still need GeckoLib and, on Fabric, Fabric API. If another mod in your pack needs SBL, keep it installed.

#### A note from me

Last year, I hired a programmer to make the Furnace Sprite. He recommended SBL because it would speed up his work. I was happy to give it a try. The little guy ran just fine, I paid the programmer, and we wrapped up that project for the time being. This year, when I started making mods myself with help from AI, I reached for SBL again almost without thinking.

About a month ago, I tried making a Pocket Edition version of Echo Warrior. It was a bumpy ride, but I got it working in the end. That was when I finally asked myself whether I actually needed SBL this time. I’d picked it partly out of habit. I’ve always wanted to keep the list of dependencies short so it’s easier for people to install the mod and get playing. I’d also like more direct control over how my Echoes behave.

Later, a few people in my video comments and on MC百科 (mcmod.cn) told me they were reluctant to install Echo Warrior because they’d heard SBL might contain a virus or slow down the game. They asked if I could remove it. Those are serious claims. When I asked if they had any concrete evidence, they told me they didn’t.

I looked into it myself. I also played with SBL and Echo Warrior together in a large modpack and several RPG packs. I found no evidence to support the virus claim, and nothing in my test logs traced the lag to either mod. That’s as far as my findings go.

**I made this change to give you one less thing to install and to take more of the project into my own hands. Those unverified claims about security or performance had nothing to do with it.**

I worried that if I quietly dropped SBL, people might take that as confirmation. If it’s a rumor, I don’t want to stand by and watch it spread or help it along myself.

A friend says I’m too sensitive. I just don’t want to hurt anyone :3

#### Other fixes and upgrading

- **1.21.1** fixes a case where a Guandao Warrior would stop about two blocks from a stationary target and never swing.
- **26.1.2 and 26.3** fix waiting and wandering Echoes disappearing after a chunk reload or server restart. Eligible Echoes in older saves return when their original chunk loads, at no extra fuel cost.
- You can keep your world. Back it up, update both client and server, and restart them. Forge 1.20.1 also handles the old memory type registrations left in existing saves when SBL is removed.

## 0.4.2 - 2026-12-08

### Supported versions

- Version 0.4.2 is available for Minecraft 1.20.1 (Forge and Fabric), 1.21.1, 26.1.2, and 26.3 (Fabric and NeoForge). The enchantment fix below applies to Forge 1.20.1. The other seven builds bring modpacks up to the same version and retain the gameplay of 0.4.1.

### Fixed

- Fixed a 0.4.1 issue on **Minecraft 1.20.1 Forge with Enchant With Mob 11.17.1**. If an Echo falls in battle, enchantments applied with a mob enchantment book now stay on its relic. Summon it again with the same relic, through either the Echo Summoner or Truly Best Friends, and Protection IV still reduces damage.
- A disenchanting book still removes the enchantments. Destroying the relic also loses them. Temporary caster effects expire normally. Updating preserves book enchantments still on your relic, but cannot restore any already lost on death in 0.4.1.

## 0.4.1 - 2026-12-08

### Fixed

- Echoes now respect FTB Teams membership and alliances when choosing targets. An accidental hit from a teammate no longer triggers retaliation if that player leaves the team immediately afterward.
- Legion Endures now damages and knocks back a player only if they damaged that Roman Legionary during the current shield stance and are still a valid enemy when it ends. Bystanders and allies are safe from the counterattack.
- On Minecraft 1.20.1 and 1.21.1, Roman Legionaries near the same owner now take turns using Legion Endures. Each legionary's cooldown starts when it raises its own shield.
- On Minecraft 1.20.1 Forge with Enchant With Mob 11.17.1, enchantments applied to an Echo with an ordinary mob enchantment book now stay with its relic when recalled and resummoned, including through Truly Best Friends. Temporary caster effects expire normally. The book enchantments are cleared when the Echo dies or is disenchanted. Servers can turn off book preservation with `preserveEnchantWithMobBooks` in `config/echo_warrior-bindings.json`.

## 0.4.0 - 2026-12-01

### Added

- Discover Viking battlefields through the Echo Compass. One in six newly placed battlefields belongs to the Vikings. Brush the guaranteed spot for the Viking Berserker relic. Other spots can yield another relic, a finished Viking accessory, or one of five Viking Knowledge Fragments.
- Summon the Viking Berserker, the sixth Echo. He sweeps nearby enemies with paired axes, reels enemies in with Hook Axe, and gains attack speed as he deals or takes damage. At full Rage he repels nearby enemies and enters a frenzy that strengthens his skills. Hook Axe can pull a target up a ledge up to two blocks high if there is room to land.
- Five Viking accessories can also be crafted and worn by any Echo. Thor’s Hammer chains lightning, the Oath Arm Ring rewards attacking the owner’s target, the Penannular Cloak Pin increases knockback resistance, the Tortoise Brooch grants Resistance after taking damage, and the Carved Antler Comb reduces fuel costs.
- The knowledge collection now has 45 pages. The five Viking pages can also turn up in cartographers’ chests, dungeons, mineshafts and stronghold libraries. The summoner shows the Berserker’s Rage and skill cooldowns. Server settings control boss plunder and whether Berserkers share each target’s plunder history.

### Changed

- New battlefields can span connected gentle slopes. Buried finds stay on the same walkable patch of ground. Streams separate sites, and flowers, their supporting blocks and snow depth are preserved.
- Bringing an Echo Compass within 24 blocks of a battlefield starts searching for the next site while you excavate. The compass reuses a nearby active site or starts a new search 640–720 blocks away. After uncovering the guaranteed find, keep digging or leave the 48-block area for three seconds to pick up the next signal.
- Natural recovery now charges for the health actually restored. With Lazy and the Carved Antler Comb, healing half a health point costs 0.68 fuel. Recovery pauses when the available balance cannot cover the heal.

## 0.3.1 - 2026-11-13

### Added

- Added a Minecraft 26.3 Fabric/NeoForge compatibility line, including the current five heroes, skills, accessories, Assist controls and shared translations.

### Fixed

- Skill tooltips now expand each starred value into its adjacent formula and result, without stars in the full description. Guandao combo damage lines are clearer and show current attack damage before Growing Valor's separate combat bonus.
- Fixed Roman Legionaries on Minecraft 1.20.1 and 1.21.1 teleporting directly to an airborne owner and falling. They now use the shared safe-ground follow logic and stay put when no safe destination is available.

### Notes

- Updated skill descriptions in all shipped languages. Existing combat damage and balance values are unchanged.
- Restart the game and server after updating. Back up your world before upgrading Minecraft from 26.1.2 to 26.3.

## 0.3.0 - 2026-11-13

### Added

- Added Off, Protect and All modes to the Echo Summoner's Assist controls. Protect is the default and prevents Echoes from harming villagers, iron golems and tamed creatures, including retaliation and area damage.
- Added short skill descriptions with current values. Hold Alt for formulas and concise notes; release it to return. Skill body text is white, formulas and notes gray, attack terms red and level terms green.

### Changed

- Updated Roman, Aztec and Egyptian skills with level- and attack-based scaling, including Legion Endures, direct-hit curse damage, bleeding and armor-piercing arrows. Bleeding sources expire independently; only the strongest active source deals damage.
- Extended Aztec melee and sweep reach. Guandao's first three combo hits now apply a small vertical lift and briefly reduce the target's melee reach.
- Converted selected accessory attack and maximum-health bonuses to percentages. Day/night healing now restores 1 health plus 1% of maximum health; Blood Pact Fang restores 2 health plus 5% of maximum health when triggered.
- Updated the summoner GUI, encyclopedia and Simplified Chinese/English text across Minecraft 26.1.2, 1.21.1 and 1.20.1.
- Updated skill formulas, Assist controls and accessory descriptions in all shipped languages, preserving localized terminology and formula colors.
- Long accessory effect tooltips now wrap to the window width while preserving their benefit/penalty colors.

### Notes

- Existing worlds are supported. Restart the client and server after updating; no new world or chunks are required.

## 0.2.11 - 2026-10-28

### Added

- Added optional Pet Home collar support across all six packages, plus Domestication Innovation support on Minecraft 1.20.1 Forge. Collars, enchantments, names and supported cooldowns stay with the Echo Relic through dismissal, death, resummoning and relic transfers.
- Added localized feedback for unsupported pet-management actions and relic tooltips explaining saved collars and enchantment limits. All shipped languages are updated.

### Fixed

- Restored Minecraft 1.21.1 Follow takeover when another player holds the bound summoner. Successful takeover preserves health and collar attributes without charging extra fuel; a failed transfer keeps the previous Echo and controller.
- Stopped unnecessary repeated saves of idle collar data. Active enchantment cooldowns still retain their intended timing.
- Long pet-management and pet-compass failure messages now wrap above the hotbar at large GUI scales instead of being cut off at the screen edges.
- Long saved-collar explanations in relic tooltips also wrap to the available width while keeping their original text and colors.
- Protected collar replacement, attribute restoration and pet-compass actions against duplicate returns, stale Echo instances and unauthorized control. Ordinary pets retain their original behavior.

### Notes

- Echo Summoner ownership, fuel and active-Echo limits remain authoritative. Pet beds, capture nets and external ownership contracts cannot independently store, revive or transfer Echoes. Total Recall and Curse of Afterlife remain on the collar but their independent storage/revival effects are inactive.
- On Minecraft 26.1.2, Curse of Immaturity is also retained but inactive because Echoes have no baby form. Pet-compass recall on this version requires carrying the corresponding Echo Summoner.
- Verified Pet Home versions: 1.1.4 on 1.20.1 Fabric/Forge and 1.21.1 Fabric; 1.1.3 on 1.21.1 NeoForge and 26.1.2 Fabric/NeoForge. Domestication Innovation 1.7.1 was verified with Citadel 2.6.3 on 1.20.1 Forge. These mods remain optional and are not bundled.
- Representative multiplayer, save/reload and combat cases passed; this does not certify every enchantment combination, audiovisual effect or third-party modpack.
- Existing worlds are supported. Restart the game and server after updating; no world reset or new chunks are required. This is not a promise of arbitrary dependency removal or downgrades.

## 0.2.10 - 2026-10-26

### Added

- Added Suspicious Red Sand for battlefields generated on red sand across all supported Minecraft versions. Brushing it restores red sand instead of ordinary sand.
- Updated all shipped translations for the new red-sand block and item.

### Fixed

- Fixed a Minecraft 1.20.1 startup crash when Echo Warrior and LOL-new both modify attribute handling, including the tested combination with Apothic Attributes. Echo growth and LOL-new's own attribute handling are preserved.
- Fixed battlefield suspicious sand and gravel remaining as Echo Compass targets after rewards were collected with Lootr on Minecraft 1.21.1 Fabric and NeoForge. Battlefield archaeology follows Echo Warrior's shared, one-time reward rules; other Lootr containers and unrelated archaeology keep their normal behavior.
- Existing battlefield blocks converted by Lootr are reconciled when their chunks load. Completed rewards release the old compass target without dropping another reward; unfinished blocks retain their loot table and seed and return to shared archaeology.

### Notes

- Lootr integration was verified with 1.21.1-1.11.38.127. The attribute fix was verified with LOL-new 1.0.6, both with and without Apothic Attributes 1.3.7 / Placebo 8.6.3, on Forge 47.4.26. These mods remain optional and are not bundled.
- Partial brushing progress on old Lootr battlefield blocks resets when they return to shared archaeology. Existing personal Lootr inventory records are not deleted.
- Existing worlds are supported. Red sand applies to newly generated battlefields, including replacements; existing ordinary-sand battlefields are not repainted. No world reset or new chunks are required.
- Restart the game and server after updating. Echo growth formulas, experience, fuel costs and summoner save data are unchanged.

## 0.2.9 - 2026-10-16

### Fixed

- Aligned the three rightmost accessory slots in the Echo Summoner on Minecraft 1.20.1 and 1.21.1. Item icons, hover highlights and click areas now match the slot artwork.
- Empty accessory slot tooltips now follow the actual slot positions.

### Notes

- Verified in-game at GUI scales 2, 3 and 4. No textures or gameplay values were changed.
- Minecraft 26.1.2 receives the matching version number; its accessory slots were already aligned.
- Existing worlds and installed accessories are supported. Restart the game and server after updating; no world reset is needed.

## 0.2.8 - 2026-10-14

### Fixed

- Fixed a source of server stuttering during battlefield generation and replacement, especially when exploring new terrain. These tasks no longer block the server tick while waiting for chunks to load or generate.
- Battlefield replacements and administrator generation requests now prepare chunks gradually and check terrain only when the required chunks are ready. Failed attempts retry less often, and temporary chunk tickets are released when an attempt finishes, times out, or the server stops.
- Natural battlefield generation now checks only ready chunks without requesting neighboring chunks. Empty queues for unloaded areas are removed.
- Restored the intended minimum distance of 512 blocks between active battlefield centers for natural generation on Minecraft 1.20.1 and 1.21.1. Existing battlefields are preserved.

### Notes

- Applies to all six packages across Minecraft 26.1.2, 1.21.1, and 1.20.1. New battlefields may take longer to appear while chunks are being prepared or unsuitable positions are retried.
- Existing worlds and pending replacement tasks are supported. Restart the game and server after updating; no world reset is needed.
- This update addresses a confirmed chunk-waiting performance issue. Reports of memory usage continuing to grow are still under investigation; this is not a claim that every memory or GC issue has been resolved.

## 0.2.7 - 2026-10-11

### Fixed

- Restored manual tracking of Echoes after untracking them in Truly Best Friends Forever: right-click your active Echo with TBF's configured registration item (a feather by default), or use `/tbf load` with its existing operator requirement.
- Manual registration restores the stable companion entry without changing the Echo's owner, entity identity, health or fuel. TBF's item-consumption settings and ordinary-pet behavior are preserved.

### Notes

- Applies to the optional TBF integration on Minecraft 1.20.1 Forge and 1.21.1 NeoForge. Verified with official TBF 0.2.3 and 0.2.4.1 packages, plus client checks for untracking, both registration methods, team assignment, recall and wheel summoning.
- TBF remains optional and is not bundled. Restart the game and server after updating; existing worlds do not require a reset or new chunks.

## 0.2.6 - 2026-10-10

### Changed

- Truly Best Friends Forever integration now checks versions 0.2.3 and later automatically instead of requiring each version to be added to an allowlist. The adapter enables when its required interfaces are compatible; otherwise, it stays disabled and explains why in the log.

### Fixed

- Protected Echo companion entries and team slots from the optional missing-pet cleanup in newer TBF versions. Ordinary pets keep TBF's normal cleanup behavior.
- Updated compatibility with TBF's newer ownership and snapshot-restoration interfaces, preventing an extra Echo from being restored from a companion-list snapshot.

### Notes

- Verified official TBF 0.2.3 and 0.2.4.1 packages on Minecraft 1.20.1 Forge and 1.21.1 NeoForge. TBF 0.2.4.1 also passed client checks for previews, list recall and summoning, teams, the summon wheel, chest-stored summoners, and untracking.
- TBF remains optional and is not bundled. Passing startup checks does not guarantee compatibility with every future TBF release; no new TBF support is claimed for other Minecraft/loader combinations.
- Echo growth, summoner bindings, fuel costs and saved data are unchanged. Existing worlds are supported; restart the game and server after updating. No new world or chunks are required.

## 0.2.5 - 2026-10-10

### Fixed

- Fixed a Minecraft 1.20.1 Forge crash that could occur when previewing or summoning an Echo in modpacks containing Apothic Attributes.

### Notes

- Verified with Apothic Attributes 1.3.7 and Placebo 8.6.3 on Forge 47.4.20, including the reported modpack. Apothic Attributes remains optional and is not bundled.
- Existing worlds and cultivated relics are supported. Growth formulas, fuel costs and saved data are unchanged. Restart the game and server after updating; no new world or chunks are required.
- Minecraft 1.21.1 and 26.1.2 receive the matching 0.2.5 version number with no gameplay changes. Install the file for your exact Minecraft version and loader.

## 0.2.4 - 2026-10-07

### Added

- Raised the default Echo level cap from 30 to 100. Configure `maxLevel` in `config/echo_warrior-progression.json` and restart the game or server to change it; supported values are 1 through 1,000,000, including 1,000 and 5,000.
- Added optional Truly Best Friends Forever 0.2.3 integration for Minecraft 1.20.1 Forge and 1.21.1 NeoForge. Manage your Echoes through its list, teams, and summon wheel, including when their summoners are stored in chests.
- Echoes keep one stable companion entry across dismissals and new summons. Recalling an active Echo preserves its health and costs no new summon fuel; summoning a dismissed or defeated Echo follows Echo Warrior's normal fuel and full-health rules.

### Changed

- Health and base attack continue growing beyond level 30 using the same formula: `1 + (level - 1) / 29` times their level-1 values. Level 30 keeps its previous strength; level 100 reaches approximately 4.414 times base values. Other attributes do not directly scale with level.
- Experience requirements continue at `15 + 2 × current level`: 1,305 total XP from level 1 to 30 and 11,385 from level 1 to 100. Lowering the configured cap preserves previously earned levels and within-level XP; no new overflow XP accumulates while capped.
- Growth settings synchronize from the server. High-level attributes and summoner-menu values support values beyond the previous limits. Relic salvage rewards remain capped at their level-30 value.

### Fixed

- Fixed the Chinese Guandao Warrior's brief whole-body spin after finishing its four-hit combo on Minecraft 1.21.1. The existing 1.20.1 correction is retained; the 26.1.2 animation path was checked separately.
- Reapplying relic attributes on Minecraft 1.20.1 and 1.21.1 no longer grants unintended healing when the maximum health increases.
- TBF untracking removes only the companion entry, without restoring an extra Echo from an old entity snapshot. TBF healing is unavailable for Echoes and displays an explanation; other pets keep TBF's normal behavior.

### Notes

- Existing worlds and cultivated relics are supported. Restart after updating; no new world or chunks are required. Multiplayer uses the server's level cap.
- TBF remains optional and is not bundled. The two integrations above were tested with the author's official 0.2.3 files. No TBF compatibility is claimed for other Minecraft/loader combinations.
- Moving a relic into a different summoner creates a new companion entry. Unidentified legacy lost entries are not automatically merged and can be untracked manually.
- Updated all shipped translations for the new compatibility messages and configurable level display.

## 0.2.3 - 2026-10-05

### Fixed

- Reduced server tick load from the Echo Compass and battlefield maintenance on Minecraft 1.21.1 and 1.20.1, especially in worlds with many explored regions.
- Compass target checks now use a direct region-index lookup. Nearby searches check at most 49 regions instead of traversing every known battlefield region.
- Archaeology records now update when a registered suspicious block is removed. Chunk reloads reconcile only that chunk's registered positions, replacing periodic checks across all battlefield records without loading other chunks.
- Preserved correct target and cleanup tracking at negative coordinates and across region boundaries.

### Notes

- Existing worlds are supported; restart the game and server after updating. No new world or new chunks are required for this fix.
- Minecraft 26.1.2 retains its existing indexed lookups and removal notifications and receives the matching 0.2.3 version number.
- Battlefield generation rules, compass range, sounds, and cooldowns are unchanged. Install the file for your exact Minecraft version and loader with its required dependencies.

## 0.2.2 - 2026-09-20

### Added

- Added Minecraft 1.20.1 support for Fabric and Forge, including all five Echo Warriors, the summoner, relic progression and talents, accessories, archaeology, Echo Compass, tutorial, knowledge collection, and Echo Salvage Chest.
- The 1.20.1 packages include the same translations as 26.1.2 and 1.21.1. Choose the file for your exact Minecraft version and loader; 1.20.1 uses Forge, not NeoForge.

### Fixed

- Battlefield sites now preserve existing snow layers and place suspicious ground beneath them on all three supported Minecraft versions. Previously removed snow is not restored.
- Restored Echo Warrior death and dismissal particles on the older versions, including dismissal when a summoner is destroyed on 1.21.1.
- Fixed jittering arms in 1.20.1 summoner previews, misplaced Guandao blade particles, and the Guandao Warrior's body rotation at the end of a combo.
- Aligned 1.20.1 Aztec Warrior melee reach with the main version to prevent missed attacks at valid distances.
- Fixed missing insertion sounds, the complete knowledge collection in the creative tab, and Echo Compass status and directional text on 1.20.1.

### Notes

- Minecraft 1.20.1 uses compatible vanilla sound and particle replacements where newer effects are unavailable. The Guandao combo finisher uses a critical-hit sound instead of an anvil sound.
- Required dependencies: SmartBrainLib and GeckoLib; Fabric also requires Fabric API. Install dependency versions matching your Minecraft version and loader.
- Back up worlds before updating. Do not open a newer Minecraft world's save in an older version.

## 0.2.1 - 2026-09-19

### Added

- Added Traditional Chinese, Japanese, Russian, Brazilian Portuguese, Spanish (Spain), and Latin American Spanish translations to both Minecraft 26.1.2 and 1.21.1.
- Added a Hong Kong Traditional Chinese option using the Traditional Chinese translation, plus Latin American Spanish regional options for Argentina, Chile, Ecuador, Uruguay, and Venezuela.

### Changed

- Refined translations and terminology across the tutorial, skills, item descriptions, and Echo Compass. The Chinese summoner item is now named “回声召唤器”.
- Adjusted the tutorial, knowledge collection, summoner, and Echo Salvage Chest screens so longer translated text fits without covering nearby controls.
- The new translations passed structural and terminology checks and targeted in-game spot checks; broader visual review is ongoing.

## 0.2.0 - 2026-09-18

### Added

- Added complete Minecraft 1.21.1 compatibility packages for both Fabric and NeoForge, carrying the five Echo Warriors, summoner, relic growth and talents, accessories, archaeology, Echo Compass, knowledge collection, tutorial manual, Echo Salvage Chest, recipes, models, animations, and persistent bindings.
- Added a four-file CurseForge release matrix that builds Minecraft 1.21.1 with Java 21 and Minecraft 26.1.2 with Java 25 from the same tagged commit, validates every loader-specific JAR and publishes independent metadata for each target.
- Added reusable compatibility baselines, dedicated-server smoke tests, scripted client interaction checks, and a maintained version-porting playbook for future Minecraft and loader migrations.

### Fixed

- Fixed creative-inventory summoner insertion and destruction edge cases that could consume relics or accessories, restore removed contents, or leave bound Echo Warriors alive after the last summoner copy was destroyed.
- Fixed summoner UI scaling, localized status text, health display, skill toggles, skill and talent tooltips, item-transfer feedback, and first-person hand animations across supported loaders.
- Fixed Egyptian Archer aiming and bow-animation resets, Roman Legionary attack animation timing, missing effect icons, inheritance charge presentation, and several cross-version GeckoLib animation differences.
- Fixed the tutorial manual and knowledge collection page layout, tooltip layering, pagination, related-item illustrations, localized skill descriptions, and accidental repeated use animations while turning pages.
- Fixed Echo Compass needle animation and color, suspicious grass biome tint and transparent side rendering, and Echo Salvage Chest inventory rendering and chest-latch presentation.
- Fixed version-specific client registration, Mixin class-loading, menu synchronization, resource packaging, and NeoForge startup failures found during the 1.21.1 port.

### Changed

- Restored concise localized skill descriptions and complete talent-effect hints for all five Echo Warriors.
- Release artifacts now identify both the Minecraft version and loader in their CurseForge display names and filenames.

## 0.1.1 - 2026-09-03

### Added

- Added an official NeoForge 26.1.2 package alongside Fabric, backed by one shared common module, loader-specific test clients, and a reproducible dual-package delivery flow.
- Added fail-closed CurseForge automation that builds and validates both loader packages from the same tagged commit before uploading either release pair.

### Fixed

- Fixed summoner attribute colors covering only increased armor and reduced movement; health, attack, armor, movement, and active targeting range now consistently compare accessory-adjusted values with the loaded Echo's current base values.
- Fixed Echo Warriors disappearing immediately on lethal damage instead of completing Minecraft's red-flash and falling death presentation.
- Fixed poison and other attacker-less damage snapping some Echo Warriors' heads toward an invented low rear target, most visibly on the Chinese Guandao Warrior.
- Fixed NeoForge battlefield chunk loads being indexed before the chunk reached its usable full state, stale compass tracking surviving integrated-server changes, and one-shot compass status text depending solely on the custom HUD layer.

### Changed

- Rebalanced every culture's five Echo accessories to exactly two common, two uncommon, and one rare item, and synchronized archaeology weights, recycling tiers, the tutorial manual, and the interactive encyclopedia.

## 0.1.0 - 2026-09-01

### Added

- Added the formal 0.1.0 release metadata, in-game project icon, contributor credits, and mixed code/creative-assets licensing files.
- Added server-authoritative persistent Echo bindings, including container-safe summoner state, controller transfer, follow-mode cross-dimension reconstruction, duplicate UUID handling, configurable population limits, and operator diagnostics.
- Added the 44-page in-game tutorial manual "Echoes, Warriors, and You" with chapter tabs, recipes, skill and accessory references, persistent reading position, credits, and source attribution.
- Added the Roman Legionary's Legionary Bulwark passive, reducing direct attack and projectile damage from the front hemisphere by 50% after armor.
- Added terminal item-destruction hooks and nested vanilla-container inspection so confirmed summoner destruction terminates its binding without treating ordinary storage as destruction.
- Added the first complete Echo Compass and battlefield-archaeology gameplay loop: toggleable audio navigation, persistent renewable battlefield sites, guaranteed relic targets, biome-matched suspicious blocks, and exact weighted archaeology rewards.
- Added placeholder Small Knowledge and five Legacy materials, plus functional Plate Armor, Full Chainmail, and Spiked Armor Echo modules with live stat updates, duplicate-name limits, summoner display integration, recipes, localization, and encyclopedia documentation.
- Added a guaranteed journeyman-cartographer Echo Compass trade and the compass recipe using one compass, four amethyst shards, and four copper ingots.
- Added gamemaster-only battlefield generate, locate, and safe 32–50-block annulus teleport commands for archaeology playtesting; batch generation is spread across server ticks and reports progress instead of synchronously freezing the server.
- Added a two-stage Echo Compass: a 2048-block exterior needle, a 320-block optional travel reminder, 24/48-block hysteresis, and directional inner-site archaeology echoes.
- Added persistent per-player post-relic cleanup tracking with shared remaining-block counts and automatic handling for brushed, broken, exploded, replaced, or fallen suspicious blocks.
- Added the first playable Japanese Samurai Echo prototype, including its relic, model and split combat animations, summoner integration, localization, hand-drawn skill icons, encyclopedia entry, and repeatable BBModel export pipeline.
- Added Zanshin health-scaled dodge, attack-window dodge bonus, Fumikomi charges and invulnerable forward dash, branching two-slash normal attacks, and the automatic two-hit Stab skill.
- Added client-only frozen-pose Samurai afterimages with neutral/themed color modes, optional UV-anchored dissolve, performance limits, and temporary visual debug commands.
- Added the first playable implementation of the Chinese Guandao Warrior Echo, including its relic, model, five normalized animations, summoner preview, localization, and four hand-drawn skill icons.
- Added projectile resistance, Growing Valor stacks, low-health damage reduction, full-damage crescent-blade sweeps, and the four-stage advancing Guandao combo with launch and projectile deflection windows.
- Added Chinese Guandao Warrior documentation and interactive encyclopedia content, plus a repeatable BBModel-to-GeckoLib asset export script.
- Added the complete server-synchronised visual-life system to the Chinese Guandao Warrior: natural and double blinks, layered eye/head attention, player mutual gaze, caught-watching reactions and exits, locomotion focus, creeper awareness, approaching-entity reactions, and damage-source attention.
- Added command-toggleable Guandao animation diagnostics. Server logs cover action boundaries, hit windows, opening correction, and retaliation; client logs sample key-bone deltas around attack and combo release. Diagnostics now default to off after logs confirmed stable action release.
- Restored Guandao animation diagnostics to default-off after the rear-retaliation regression pass, and moved Egyptian Archer action, gaze, and bone diagnostics from INFO to DEBUG for release-quality logs.
- Added the modeler's updated Aztec and Egyptian relic icons to runtime, summoner, and encyclopedia assets; archived the future Japanese Samurai relic icon without registering that unreleased hero.
- Head-centred player-gaze acquisition with distance-scaled timing, two-tick mouse tolerance, line-of-sight validation, multiplayer owner priority, and close-range handling for invisible players.
- A mutual-gaze state with randomized hold and renewal durations, occasional glance-away breaks, last-seen-position persistence, combat suppression, and threat interruption.
- Independent pupil, head, and body attention layers with explicit threat priorities and minimum target-hold windows.
- Modeler-authored full-body attack and hurt animations, plus imported shield raise/lower previews.
- Gamemaster-only `/echo_warrior animation` commands for attack, hurt, shield raise, shield lower, and reset previews.
- A repeatable `.bbmodel` import path that normalizes animation and bone names, protects code-owned face bones, extracts the embedded texture, and validates geometry compatibility.
- An owner-only caught-watching reaction with delayed guaranteed activation during sustained mutual gaze, a restrained startle, rapid double blink, eyes-first glance-away, head follow-through, and a final covert look back at the owner.
- Three post-reaction exit behaviours: continued observation, a stationary patrol turn, or a short path-validated walk-away, each with an optional one-time profile glance back at the owner.

### Fixed

- Fixed Shift-clicking the creative inventory trash slot clearing every summoner item before all matching Echo bindings could be dismissed; creative trash confirmation now waits for the complete slot-update batch and verifies that no visible copy remains.
- Fixed long-lived aura effects and permanent attribute modifiers surviving without a valid source; periodic server audits now remove stale state, restore missing modifiers, and avoid multi-source stacking.
- Fixed fast projectiles crossing the Legionary's shield-charge interception path between ticks; interception now uses continuous relative trajectories and updates homing projectile targets after reflection.
- Fixed active Echo growth and summoner state depending on the physical item being loaded in a player's inventory; binding SavedData now remains authoritative while the item is stored or unloaded.
- Fixed the Chinese Guandao Warrior committing a normal attack against a newly selected rear target before its body had turned, causing the animation and sector damage to continue along the previous forward direction. Rear retaliation now queues across committed actions, turns at up to 30 degrees per tick, waits for a 25-degree alignment threshold, and locks one target yaw for the full swing.
- Fixed lethal damage leaving the Chinese Guandao Warrior's committed attack or combo windows active long enough to produce a post-death strike.
- Fixed the Guandao combo opener stacking its custom launch on top of vanilla hurt knockback and pushing targets out of the second strike; it now replaces the result with a restrained, resistance-scaled short float.
- Fixed the Echo Compass using vanilla random no-target wobble inside battlefield sites; it now spins continuously clockwise, accelerates from roughly 1.6 seconds to 0.4 seconds per revolution near its archaeology target, and uses a fixed fast spin when no site is available.
- Fixed suspicious grass and dirt being visually identical to ordinary blocks in every brushing stage; both now have visible echo markings and four progressive brushing textures while suspicious grass retains biome tinting.
- Fixed custom suspicious grass and dirt crashing the client when placed because the vanilla brushable block entity type did not yet recognize the two mod blocks.
- Fixed ready battlefield regions stalling behind a single unloaded candidate chunk; generation now rotates through currently loaded chunks without force-loading any of them.
- Fixed module-adjusted summoner values becoming invisible because their green and red text colors were missing an opaque alpha channel.
- Fixed suspicious grass rendering with a fixed color instead of using the surrounding biome's grass tint.

### Changed

- Identified Echo relic tooltips now show talent names by default with a localized Shift hint; holding Shift expands the existing description beneath each talent.
- Echo Warriors no longer expire because of a lifetime timer or disappear when their controller logs out or dies; explicit dismissal, death, relic removal, confirmed summoner destruction, or operator action now ends the binding.
- Follow-mode Echoes can reconstruct near their controller across dimensions, while wait and wander modes remain in their original dimension without force-loading chunks.
- Raised the Roman Legionary conditional combo's second hit from 50% to 75% damage and expanded shield charge to redirect projectiles and punish primed creepers without granting ongoing Creeper pursuit.
- English knowledge and tutorial pages now scale text only when needed to remain inside their safe layout bounds, while Chinese pages retain the default size.
- Growing Valor now keeps red-orange weapon flames at every stack. Five stacks are marked by denser flame and a periodic red-gold spark pulse instead of blue soul fire.
- Reduced suspicious grass and dirt markings to low-contrast dark-only details; removed bright highlights and color shifting so untouched pixels remain identical to the vanilla terrain texture.
- Echo Compass right-click now mutes only that individual compass's exterior reminder; it never disables navigation or inner-site echoes, and multiple enabled compasses resolve to one sound emitter by inventory priority.
- Echo summoner combat values now display their actual module-adjusted values, with increases shown in green and decreases shown in red.
- Japanese Samurai normal attacks now use limited safe target tracking before each hit so small target movement does not routinely make the committed slash miss. The first slash can travel up to 1.5 blocks and the follow-up up to 0.75 blocks without gaining Fumikomi invulnerability or afterimages.
- Samurai afterimages now default to original-texture dissolve with no extra tint; saturated cyan/gold coloring is opt-in through the neutral visual command. Removed forced full-bright lighting and the separate full-model white edge pass because GeckoLib rendered it over the detailed body; the proposed outline mode remains disabled for the same filled-silhouette limitation.
- Samurai advanced afterimages now combine UV dissolve with genuine age-based opacity decay, and dash snapshots are emitted only from positions the body has already traversed so they cannot visually overtake the Samurai during Fumikomi.
- Chinese Guandao Warrior passive skills are permanently enabled; only the automatic combo can be toggled. Its cooldown now lasts twelve seconds from combo start, retains uncapped 0.5-second reductions from real melee or projectile hits during the combo, and uses a radial GUI mask without a charge number.
- Guandao combo swings now play keyframe-bound, progressively weighted sweep sounds even when they miss. The fourth strike layers a strong attack with a wind-charge burst and creates a small directional gust in front without adding damage or knockback.
- Reinforced the Guandao combo finisher with the larger Breeze wind-charge burst and a restrained heavy-mace impact layer while preserving the existing directional gust and gameplay values.
- Guandao normal attacks and combos now hold their final GeckoLib pose until the server explicitly releases the trigger, preventing stale cached clips from flashing during recovery. Full-body hurt animation is suppressed whenever a target or attack is active, while damage, pain blinking, facial reaction, and attacker attention remain intact.
- Guandao action release now keeps an idle movement layer beneath full-body clips and uses a zero-tick action-controller transition to avoid stale walk phases and long-path Euler blending at attack/combo boundaries.
- The Guandao combo keeps its 4.5-block trigger range but can add up to 0.75 blocks of safe, target-tracking opening correction so the first strike prioritizes the committed primary target.
- Idle Chinese Guandao warriors now acquire, face, and counter legal melee attackers immediately within normal attack reach; ranged or distant attackers are acquired for pursuit while the current hurt animation is allowed to finish without repeated restarts.
- Mutual gaze now moves pupils first, then the head, and gently aligns the body only when the player lies well outside the forward cone.
- Removed SmartBrainLib's generic always-running look behaviour so it no longer competes with the code-owned visual-attention layer.
- Moved mutual-gaze body correction to the end of the entity tick so vanilla body-rotation control cannot overwrite it.
- Player-to-head visibility now uses a direct block ray to the model's measured head centre instead of the living-entity line-of-sight helper.
- Added `/echo_warrior visual status` to expose gaze acquisition and suppression state during playtesting.
- Mutual-gaze hold time now begins after the echo finishes facing the player, so a rear-facing turn cannot consume most of the visible eye-contact duration.
- Owner-follow navigation pauses during mutual gaze, and body alignment now converges within five degrees instead of relying on a visibly offset head correction.
- Pupil tracking now recalculates the target in head-local space every rendered frame, with larger safe travel, faster eye-leading response, and roll compensation during curious head tilts.
- Corrected the Blockbench head-bone yaw and pitch mapping so left/right and up/down tracking match the target while preserving the intentional roll-based curious tilt.
- Primed creepers and recent damage sources now override visual attention immediately; nearby unprimed creepers lead with the pupils, delay the head slightly, and only turn the non-combat body under close or rapidly approaching conditions.
- Nearby unprimed creepers now pause mutual gaze for up to one second instead of causing alternating-frame target flicker; a cleared distraction resumes player eye contact, while a persistent one ends it.
- `/echo_warrior visual status` now reports distraction state and the active eye, head, and body attention categories.
- Corrected horizontal pupil translation so the eyes lead toward the target instead of briefly moving in the mirrored direction.
- Updated the Roman legionary idle, walk, texture, and corrected bone pivots from the August 8 modeler delivery.
- SBL melee attacks now trigger the one-second attack animation while retaining the existing sixth-tick damage timing.
- Non-attacking echoes play the half-second full-body hurt animation; attacks retain body priority while code-driven pupil contraction, source tracking, and a short pain blink still communicate damage.
- Stabilized code-driven gaze against subtle modeler-authored idle torso rotation, while preserving larger full-body action motion; idle/walk changes now use a short stop delay and transition to filter navigation micro-movement.
- Ordinary attention now holds a living target or random world-space glance for its full intended duration instead of restarting every awareness scan or treating every anonymous point as the same target.
- Owner following now begins beyond fifteen blocks, settles within five, and reserves safe teleport recovery for distances beyond thirty-two blocks; visual-interaction navigation temporarily owns movement without competing with SBL follow paths.
- Rebalanced caught-watching exits to favour a staged short walk-away, require exit targets to differ clearly from the owner's direction, raise the one-time covert-glance chance, and suppress immediate owner reacquisition for 4-7 seconds after completion.

## 2026-08-07 - Legionary visual prototype baseline

### Added

- Code-driven shared visual attention for the Roman legionary echo.
- Head tracking, pupil tracking and contraction, randomized blinking using the existing eyebrow bone, curious head tilts, hurt and startled reactions, and an entity shadow.
- Visual debug commands for blink, double blink, curious, startled, and reset states.
- Dedicated SmartBrainLib owner-follow behaviour with walking, stopping, and safe teleport recovery.
- One-step `CATTEST` playtest launchers and model-artist preview documentation.
- Runtime GeckoLib model and animation assets plus an authoritative Blockbench source and modeler handoff copy.

### Changed

- Summoned and recalled legionaries now initially face their owner.
- The model source was restored to its original geometry and bone hierarchy. The old idle eyebrow blink track was removed because blinking is now code-owned; no eyelid geometry is present.
- Runtime worlds and temporary delivery packages remain excluded from Git.

### Known issue

- The initial mutual-gaze implementation reacts immediately and can visually oppose the player because normal gaze does not align the body while other AI systems can still change its base facing. The approved replacement is listed under Unreleased.
