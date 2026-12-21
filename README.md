# Echo Warrior

> **26.1.2 Fabric · 配置器内测**　[下载测试包、示例预设和测试清单](testing/tuner-files/README.md) · [中英文更新日志](CHANGELOG.md)
>
> This playtest writes live settings. Back up your config and use a separate instance.

Echo Warrior is a Minecraft mod about recovering relics from ancient battlefields and summoning warrior echoes from the past. Development targets Minecraft 26.1.2. Version 0.4.0 brings the Viking Berserker, five Viking accessories and five Viking knowledge pages to Minecraft 26.1.2, 26.3, 1.21.1 and 1.20.1. Each version has its own Fabric package. The second loader is Forge for 1.20.1 and NeoForge for the other three.

Version 0.2.0 adds the complete Minecraft 1.21.1 Fabric and NeoForge compatibility line alongside Minecraft 26.1.2, while retaining the Echo Compass and renewable battlefield archaeology loop, a portable fuelled summoner, five playable Echo Warriors, relic growth and talents, 25 accessories, 40 collectible knowledge pages, the Echo Salvage Chest, an in-game tutorial manual, and a web-first interactive encyclopedia. The stable technical mod ID is `echo_warrior`.

Version 0.2.1 adds Traditional Chinese, Japanese, Russian, Brazilian Portuguese, European Spanish, and neutral Latin American Spanish translations to both Minecraft lines, with a Hong Kong Traditional Chinese alias and text-layout fixes for longer translations. It does not add gameplay content.

## Installing 0.5.0

**As of Echo Warrior 0.5.0 (December 13, 2026, 08:07 UTC), [SmartBrainLib (SBL)](https://www.curseforge.com/minecraft/mc-mods/smartbrainlib) is no longer required.** Keep SBL installed if you use Echo Warrior 0.4.2 or another mod in your pack still needs it.

SBL did nothing wrong. I haven’t received any bug reports that clearly identify SBL as the cause. I’m trying a simpler setup to make installation easier and see whether fewer dependencies can help the game run more smoothly.

[Read the author’s note and upgrade instructions](CHANGELOG.md) · [Download 0.5.0](https://github.com/YurisCat/Echo-Warrior/releases/tag/v0.5.0)

Choose the JAR for your Minecraft version and loader. Install GeckoLib separately. Fabric also needs Fabric API. Use matching versions on the client and server. Back up your world before updating and restart both sides.

| Minecraft | Loaders | Java | GeckoLib | Fabric API (Fabric only) |
| --- | --- | --- | --- | --- |
| 26.1.2 | Fabric / NeoForge | 25 | 5.5.2 | 0.155.2+26.1.2 |
| 26.3 | Fabric / NeoForge | 25 | 5.5.7 | 0.166.2+26.3 |
| 1.21.1 | Fabric / NeoForge | 21 | 4.9.2 | 0.116.17+1.21.1 |
| 1.20.1 | Fabric / Forge | 17 | 4.8.4 | 0.92.12+1.20.1 |

The tested loaders are Fabric Loader 0.19.3 and NeoForge 26.1.2.100 for 26.1.2, Fabric Loader 0.20.1 and NeoForge 26.3.0.103 for 26.3, Fabric Loader 0.19.5 and NeoForge 21.1.250 for 1.21.1, and Fabric Loader 0.19.5 and Forge 47.4.10 for 1.20.1. Keep each world on its matching Minecraft version.

## License

Echo Warrior uses a mixed license:

- Original Java code and technical tooling are licensed under Apache License 2.0.
- Original models, textures, animations, shaders, audio, UI art, icons, writing, documentation, and promotional material are governed by the custom Echo Warrior Creative Assets License 1.0.
- Attributed fan works and commercial derivative works are broadly permitted. Direct or only lightly modified use of covered assets on a platform where Minecraft content can be sold or placed behind mandatory payment requires prior explicit written permission, even when the particular upload is free.
- Contributor and third-party material is licensed only to the extent its rightsholder has authorized.

See [`LICENSE`](LICENSE), [`LICENSE-CODE`](LICENSE-CODE), [`LICENSE-ASSETS.md`](LICENSE-ASSETS.md), and [`CREDITS.md`](CREDITS.md) for the complete terms and attribution requirements.

## Development

- Shared gameplay code and resources live in `common/`; loader adapters live in `fabric/` and `neoforge/`.
- Daily development remains Fabric-first: build with `gradlew.bat fabricBuild`.
- Double-click `tools\windows\Launch Test Client.bat` to compile Fabric and quick-play into the existing `CATTEST` world.
- Use `scripts\run-neoforge-test-client.ps1` or double-click `tools\windows\Launch NeoForge Test Client.bat` only when an explicit NeoForge check is needed. Its separate world is `CATTEST_NEOFORGE`.
- Build both packages with `gradlew.bat dualBuild`.
- Build both Minecraft 1.21.1 packages with `scripts\build-1.21.1.ps1 -Loader Dual`; validate their archive contents with `scripts\check-1.21.1-baseline.ps1`.
- Run the isolated Minecraft 1.21.1 dedicated-server checks with `scripts\smoke-test-1.21.1-servers.ps1 -Loader Dual` and the sequential Quick Play client checks with `scripts\run-test-client.ps1 -TargetVersion 1.21.1 -Loader <Fabric|NeoForge> -StartupOnly -RequireExistingWorld`.
- Prepare the two Minecraft 26.1.2 tester JARs, shared checklist, and generated handoff document with `scripts\build-dual-candidate.ps1` or `tools\windows\Build Dual Package.bat`. Formal CurseForge releases use the eight-file matrix documented in `docs/CURSEFORGE_RELEASE.md`.
- The interactive encyclopedia lives in `encyclopedia/`; run it with `tools\windows\Start Local Encyclopedia.bat`.
- Runtime worlds under `run/` and `run-neoforge/`, plus `temporary-delivery/`, are intentionally not tracked by Git.
- Minecraft 1.21.1 runtime worlds under `versions/1.21.1/run-*` are also intentionally not tracked by Git.

## Tester handoff

Testers receive exactly four files: both loader-specific JARs, the latest HTML test checklist, and a generated handoff document containing versions, dependencies, commit information, SHA-256 values, test priorities, and return requirements. They do not receive a source checkout, JDK, Gradle caches, test worlds, or development launchers.

## Model artist workflow

Model artists clone the same repository as developers and use the shared Windows Fabric test launcher under `tools/windows/`. No separate model-artist updater or force-update package is maintained.

See [`docs/MODELER_PREVIEW.md`](docs/MODELER_PREVIEW.md) before preparing a preview for another computer.
