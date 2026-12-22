# Echo Warrior for Minecraft 1.21.1


## Echo Tuner candidate — 2026-12-21

The creative tab includes the Echo Tuner and two cosmetic debug tools. Both loaders share the [preset format](../../docs/ECHO_TUNER_FILES.md) and the [server permission checks](../../docs/ECHO_TUNER_CONFIG.md). Accessory scaling works. Six armor and weapon options round-trip through storage, presets and network snapshots while the equipment system awaits porting. Their tooltips flag this limitation. The legacy renderer uses four precomputed glass textures.

## Accessory growth candidate — 2026-11-12

Attack accessories now add percentages of the current base attack. Maximum-health
bonuses are +20%, +35%, +60% and -25%, with additive stacking. Day/night healing is
1 + 1% of current maximum health per 50 ticks; Blood Pact Fang retains its 30%
attack-window chance and heals 2 + 5% of current maximum health.
The existing skill update is included. Restart with matching client/server packages;
existing items and worlds remain usable. Implementation and FOXY-NODE results:
[`accessory-update-implementation-2026-11-12.md`](../../docs/research/accessory-update-implementation-2026-11-12.md).

## Skill and Assist candidate — 2026-11-12

The unpublished candidate implements the approved skill scaling, independent bleeding sources,
held-Alt descriptions and three Assist modes. Existing relics default to Protect.
Implementation and FOXY-NODE acceptance are tracked in
[`skill-update-implementation-2026-11-12.md`](../../docs/research/skill-update-implementation-2026-11-12.md).
Restart both client and server with matching candidates; existing worlds remain usable.
Guandao float strength and Aztec reach feel remain the author's tuning pass.

## Pet collar compatibility candidate — 2026-10-27

Optional Pet Home collar state is stored with the authoritative relic,
restored before health assignment, and protected against stale entity generations. Independent
capture, bed resurrection and ownership changes are rejected; restricted enchantments retain their
stored data. This is an unpublished candidate. Exact package coverage, retained failures,
automated results and remaining visual/multiplayer acceptance are tracked in
[`pet-collar-compatibility-2026-10-27.md`](../../docs/research/pet-collar-compatibility-2026-10-27.md).

Follow-up acceptance fixed the missing physical-holder FOLLOW takeover and excluded an
upstream write-only collar marker from deadline migration. Real paired clients exercised
upgrade, transfer, latency, dimensions, reconnect, concurrent requests and representative
combat for all five heroes. Current hashes and remaining visual/audio limits are in
[`pet-collar-acceptance-2026-10-27.md`](../../docs/research/pet-collar-acceptance-2026-10-27.md).


## Archaeology candidate — 2026-10-26

Suspicious red sand now generates on red-sand terrain, uses the existing archaeology loot pools, and returns to red sand after brushing. The optional Lootr adapter preserves shared battlefield rewards and repairs previously converted tracked sand/gravel when their chunk loads. Fabric and NeoForge joint tests pass with Lootr 1.11.38.127. Restart is required; existing worlds remain usable and only newly generated ruins gain red sand. These local candidates are not a published release. Exact hashes, retained failures and manual acceptance: [archaeology report](../../docs/research/archaeology-lootr-red-sand-2026-10-26.md).

## Local battlefield generation fix — 2026-10-13

Replacement and admin generation now prepare one bounded chunk footprint across ticks,
poll ready FULL chunks without waiting, and release their own temporary tickets on completion,
timeout, failure and shutdown. Natural placement only reads ready chunks. Failed replacements
back off while preserving the existing save format and pending work. The production suite now
requires actual remote placement and unload acceptance in addition to the existing self-tests.

This is an unpublished candidate. Exact JARs, original-pack measurements, retained failures and
acceptance limits are recorded in
[`battlefield-generation-fix-2026-10-13.md`](../../docs/research/battlefield-generation-fix-2026-10-13.md).

## 2026-10-07 progression and optional TBF integration

Default maximum level is now 100, configurable at startup with `config/echo_warrior-progression.json` (`schemaVersion: 1`, `maxLevel: 100`). Health and base attack keep the fixed `1 + (L - 1) / 29` multiplier; next-level XP remains `15 + 2L`. Lowering the cap preserves cultivated levels and existing XP. The salvage value remains capped at level 30.

FOXY job `20261007T130957Z-66296` passed both ordinary packaged server loaders and the requested official TBF 0.2.3 integration (NeoForge). The integration keeps the existing binding/UUID/generation transaction intact, supports chest-stored summoners, and passes 100 actual TBF handler cycles with stable list/team identity. Client wheel interaction, previews and real multiplayer remain manual acceptance. Full scope, exact package hashes and collected evidence: [`../../docs/research/tbf-compat-and-growth-2026-10-07.md`](../../docs/research/tbf-compat-and-growth-2026-10-07.md). These are unsubmitted working builds; translation release checks remain pending.


This directory is the isolated Minecraft 1.21.1 compatibility build. Minecraft 26.1.2 remains the feature-development baseline in the repository root.

Read `../../docs/VERSION_PORTING_PLAYBOOK.md` before extending or auditing this compatibility line. Current manual acceptance is tracked in `../../docs/COMPATIBILITY_1.21.1_TEST_CHECKLIST.md`.

Current release: `0.2.3` (server-performance fix). The exact CI JARs passed four-loader production-server regression on FOXY-NODE. GitHub Release and all six CurseForge files are public; all six Modrinth versions are verified while that project remains under review. Final release checks, file IDs and acceptance boundaries are recorded in `../../docs/releases/0.2.3.md`. Earlier evidence remains tied to its recorded JAR hashes.

## Local Guandao animation fix — 2026-10-07

The combo-to-idle/walk handoff now explicitly restores the root and avoids blending
the movement controller from the action's equivalent half-turn Euler pose. Authored
actions and combat rules are preserved. Both loader builds and artifact baselines
passed. FOXY-NODE's Fabric client failed the new actual-processor regression before
the fix and passed all six handoff cases afterwards. NeoForge shares the fix but
has not received a separate graphical run in this task. See
`../../docs/research/guandao-combo-handoff-2026-10-07.md` for evidence and remaining
manual acceptance. This is an unpublished local fix; release 0.2.3 above is unchanged.

## Local battlefield performance fix — 2026-10-05

Locked compass targets now use one region lookup; a 2048-block search uses at most 49 lookups,
independent of explored-world history. Gameplay queries no longer iterate all saved regions.
Archaeology removals use the actual server `BlockBehaviour.onRemove` callback instead of a
once-per-second scan of all active/salvage positions. Chunk-load repair reads only registered
positions in the supplied chunk, including sites crossing region boundaries. Save format,
compass range, sound timing and replacement cooldowns are unchanged; restart to apply the Mixin,
with no new world/chunks required. No wording or encyclopedia change is needed.

Both loader builds and the source/JAR baseline passed. Both isolated **development** dedicated
servers ran `BattlefieldPerformanceSelfTest1211` and shut down normally. The test rejects full Map
iteration with 10,000 historical regions, checks 1/49 lookups and negative/boundary coordinates,
then exercises real block replacements, stage-update negatives, salvage cleanup and chunk-load
entry repair. Logs: `run-fabric-server/logs/latest.log` and `run-neoforge-server/logs/latest.log`
(15:06 Asia/Shanghai); both contain `BATTLEFIELD PERFORMANCE SELFTEST PASSED`.
Fabric retains its existing six data-fixer ERROR messages accepted by the smoke script.
No graphical client or original reporter's pack was tested; Spark improvement in that pack is
still pending. Classify the reusable porting omission as PORT-030. No publishing/version bump.

| Local 0.2.2 JAR (not the published file) | SHA-256 |
| --- | --- |
| Fabric | `8c88646a9c4f70e77328d2a9af25c96b7782c700dd5fd0b97e84a379a730d1b8` |
| NeoForge | `c7f98a9177033b095d4c20931d54bd65eb9695e1dd12c0a02dbcdffc5dcd7569` |

## Historical snow-cover implementation checkpoint — 2026-09-20

Battlefield generation now preserves 1–8 snow layers and their thickness, placing archaeology in the
natural ground below them instead of clearing snow as vegetation. Solid snow blocks are not excavated.
Only new sites change; previously removed snow is not reconstructed. This shared fix also applies to
26.1.2 and 1.20.1. Both loader builds and the artifact baseline passed. `check-battlefield-snow.py`
guards equal terrain policies/call sites across versions; real placement under all eight layer thicknesses
passed on both 1.20.1 production servers. **1.21.1 in-game snow behavior was not run this task**;
manual acceptance remains pending. No publishing or version-number change.

Snow checkpoint SHA-256:

- Fabric: `7098b5f8780ef10dcba3c19e58ef41aa80e49ca7dcdd27a26e6df00071da838d`
- NeoForge: `7b0fd086714ec28bb9d10bdf8bbaabb9f3b0bc88fead941a608fa958725ef2c6`

## Historical departure-effect fix — 2026-09-20

Actual dismissal, relic replacement, summoner destruction and successful reconstruction now call the hero's
`dismiss()` instead of bypassing soul particles/sound with `discard()`. All five heroes additionally send
24 SOUL particles at death tick 20, before vanilla removal; the binding still expires immediately on death.
Vanilla mobs and silent rollback/cleanup remain unchanged. 26.1.2 is untouched, and this version retains
its native wind/mace Guandao finisher sounds; only the 1.20.1 anvil fallback changes to a critical-hit sound.

Both loader builds and the artifact baseline passed. Both isolated **development** dedicated servers ran
`DepartureEffectsSelfTest1211` through the normal selftest command and shut down normally. It captures
real outgoing particle packets for all five heroes across item dismissal, ID dismissal, destruction and death,
including exact count, position, no duplicate playback and vanilla/silent negative cases.
Logs: `run-fabric-server/logs/latest.log` and `run-neoforge-server/logs/latest.log` (11:42–11:43 local).
Fabric still logs its existing six “No data fixer registered” messages; this is not a claim of zero ERROR logs
or a fresh production-client/visual acceptance pass. No graphical client was launched for this targeted task.

Local build hashes (same filenames/version as 0.2.1, **not** the previously published files; no upload):

| Local JAR | SHA-256 |
| --- | --- |
| `fabric/build/libs/echo-warrior-fabric-1.21.1-0.2.1.jar` | `b37137fdfb9d149b8f16a7e2b172fac2db4732ed62764f64818afbc56f0764b1` |
| `neoforge/build/libs/echo-warrior-neoforge-1.21.1-0.2.1.jar` | `447a3554eca50c40156aec696e522662dda10f02a6944294b973816aecb85032` |

Presentation-only restoration/addition; no player wording or gameplay values changed, so no localization or
encyclopedia change is needed. Reusable lifecycle guidance is PORT-028; visuals and sound remain on the manual checklist.

Build both loader packages from the repository root:

```powershell
.\scripts\build-1.21.1.ps1
```

Build one loader only:

```powershell
.\scripts\build-1.21.1.ps1 -Loader Fabric
.\scripts\build-1.21.1.ps1 -Loader NeoForge
```

Build and validate both loader JARs without launching Minecraft:

```powershell
.\scripts\check-1.21.1-baseline.ps1
```

Run the isolated dedicated-server startup and five-hero compatibility self-test for both loaders:

```powershell
.\scripts\smoke-test-1.21.1-servers.ps1
```

Run an automated client startup and resource-loading smoke test for either loader:

```powershell
.\scripts\run-test-client.ps1 -TargetVersion 1.21.1 -Loader Fabric -StartupOnly
.\scripts\run-test-client.ps1 -TargetVersion 1.21.1 -Loader NeoForge -StartupOnly
```

The compatibility runtime directories are isolated under this directory and must never reuse the 26.1.2 `CATTEST` worlds.

## Current five-hero compatibility line

The initial Roman Legionary vertical slice has expanded into the current five-hero compatibility line. Implemented on both loaders:

- Roman Legionary relic, Echo Summoner, and Roman Legionary entity registration.
- Server-authoritative binding SavedData with duplicate-generation rejection, fuel, mode, skill, charge, cooldown, dimension, position, and health persistence.
- Functional summoner menu with relic/fuel insertion, 1000-point fuel store, 100-point summon cost, activity/alert controls, and four skill toggles.
- Six open accessory slots with duplicate-item rejection and the five Roman accessories: Plate Armor, Hawkeye Lens, Feast Ham, Light-Gathering Magnet, and Victor's Laurel. Installed state is server-authoritative, persists across restart, immediately refreshes a loaded Echo, and decorates health, armor, movement, targeting, kill XP, and kill healing.
- Shift-right-click summon, loaded-entity recall, and unloaded/cross-dimension reconstruction.
- Echo goal and movement logic for follow/wait/wander and alert behaviours, target retention, friendly-fire filtering, and a two-stage melee attack with bounded safe tracking that stops at walls, hazards, fluids, ledges, and activity boundaries.
- Soldier Formation, Legionary Bulwark, Shield Charge, The Legion Endures, and fuel-powered out-of-combat healing. Shield Charge includes moving-segment projectile interception, shulker-bullet rehoming, and 40-tick creeper target/fuse suppression.
- GeckoLib 4 renderer and idle, walk, two-stage attack, hurt, and shield animation states.
- The Roman procedural visual-life layer: server-synchronized world-space attention, combat/damage/creeper/rapid-approach priority, forward locomotion gaze with the 15-degree head and 10-degree residual-eye limits, natural and double blinks, hurt blink and pupil contraction, safe-idle curious tilt, player-initiated mutual gaze, owner-caught-watching reactions, safe look/turn/walk-away exits, post-exit owner avoidance, animated-parent compensation, and a 70%-strength shadow.
- Dedicated-server assertions for registry IDs, item components, authoritative fuel/relic/accessories, duplicate accessory rejection, accessory calculations, modes, skill state, charges, cooldown, binding generations, complete binding NBT round-trips, attributes, entity NBT round-trips, procedural blink/gaze and mutual-gaze acquisition math, attack-tracking hazard rejection, moving interception geometry, shulker-bullet rehoming, and persistent creeper suppression.
- Automated Fabric and NeoForge client startup checks through title-screen resource loading.
- Aztec Warrior, Egyptian Archer, Chinese Guandao Warrior, and Japanese Samurai entities, relics, skills, combat state, renderers, models, animations, and persistence.
- Battlefield archaeology, the Echo Compass, knowledge fragments and collection, the 44-page tutorial manual, the Echo Salvage Chest, five legacies, 25 accessories, relic growth, and 22 relic talents.
- Source/JAR regression checks for localization parity, resources, recipes, tags, client feedback, stale-menu protection, safe summoning, and loader metadata isolation.

The current candidate is intended to match the approved existing 26.1.2 gameplay scope, with target-version-specific implementations where APIs and resource formats differ. Automated builds, JAR audits, and dedicated-server checks do not replace manual acceptance of GUI, animation, sound, controls, and multiplayer feel; use the compatibility checklist for final sign-off.

Compatibility-only engineering does not change player-visible design or balance values, so it does not require an encyclopedia update unless a port also changes actual gameplay behavior.
