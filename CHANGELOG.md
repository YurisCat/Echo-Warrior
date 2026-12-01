# Changelog

All notable development changes to Echo Warrior are recorded here.

## Unreleased

### Added

- Added the Viking Berserker to the Minecraft 26.1.2 Fabric and NeoForge playtest. Equip his Creative inventory relic in the Echo Summoner to try five skills, including a hook that pulls enemies into an immediate strike, a retaliatory leap and a rage burst that pushes nearby enemies away.
- The Berserker gains attack speed as Rage rises. His sweeping axes can build Rage from several enemies in one swing. At full Rage his eyes glow red, the summoner switches skill icons, and each enemy damaged can heal him. Server settings control boss plunder and whether Berserkers share each creature's plunder history.
- Five craftable Viking accessories are available to all six Echoes on 26.1.2. Thor’s Hammer arcs between enemies, the Oath Arm Ring rewards attacking the owner’s target, the Penannular Cloak Pin resists knockback, the Tortoise Brooch grants Resistance after a hit, and the Carved Antler Comb saves fuel.
- Collect five Viking Knowledge Fragments on 26.1.2, including the longship that returned to Dublin and the horned helmet from Wagner’s stage. Find them in cartographers’ chests, dungeons, mineshafts and stronghold libraries, or read all 45 pages in the Creative collection.

### Changed

- The Viking Berserker’s normal attacks and side sweeps now reach 75% as far. Hook Axe can pull enemies up a ledge up to two blocks high when there is room to lift them and a surface to land on.
- Added translations for the Viking Berserker, five knowledge pages, accessory tooltips, lightning subtitle and the Echo Compass’s next-battlefield message across all supported languages. The hammer and brooch each show two effect lines.
- The Berserker’s axes leave a short white trail during swings, hooks and leaping strikes. Each jump of Thor’s Hammer now has its own flash and crackle.
- Coastal Raider now deals 50% bonus damage to raiders and piglin-aligned mobs. Plunder chances are halved at every attack value. With 7 Attack, the roll is 5% before the first successful plunder and 0.625% afterward.
- Viking skill tooltips now use short descriptions. Hold Alt to see the repeat-plunder rule, Hook Axe’s current armor reduction, or the duration of Blood Rush’s speed burst.
- Hook Axe now casts automatically when an enemy is in reach and has an eight-second cooldown. During frenzy, each attack that damages one or more enemies reduces the remaining cooldown by either half a second or one second, with an equal chance of each. The summoner right-aligns Rage and skill charges at their normal size.
- Blood Rush grants 80% movement speed on injury and fades over two seconds. The summoner now shows separate cooldowns for Hook Axe and Blood Rush. The rage icon shows current Rage in orange while building and red during frenzy. The number disappears at zero.
- The Viking Berserker turns toward his target during the windup. Hook Axe starts within 4 blocks. Enemies caught during the windup can still be reeled in if they close the gap, sidestep or retreat up to 5.5 blocks away. Each attack or injury that builds Rage now sends two or three vanilla angry-villager particles above his head, one tick apart. They float gently upward. Full-bright red anger marks drift up around the body as Rage builds.
- During frenzy, small red glow crosses appear at both eyes and leave a brief trail as the Berserker turns or moves. The floating anger marks and overhead rage feedback now match the pixel size and size variation of potion particles seen on a character in third person.
- Across Minecraft 1.20.1, 1.21.1, 26.1.2 and 26.3, new battlefields can span connected gentle slopes. Buried finds stay on the same walkable patch of ground. Streams separate sites, and flowers, their supporting blocks and snow depth are preserved.
- Bringing an Echo Compass within 24 blocks of a battlefield now starts the search for the next site while you excavate. The compass reuses an active site within 896 blocks when available. Otherwise the first search is 640–720 blocks away. Players visiting the same site share one search.
- After uncovering the guaranteed find, you can keep digging or leave the 48-block area for three seconds to pick up the next signal. The compass tells you when the next site is still forming. Existing sites keep their locations, and pending searches resume after a restart.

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
