# Echo Warrior

Echo Warrior is a Minecraft mod about recovering relics from ancient battlefields and summoning warrior echoes from the past. Development targets Minecraft 26.1.2. Version 0.4.0 brings the Viking Berserker, five Viking accessories and five Viking knowledge pages to Minecraft 26.1.2, 26.3, 1.21.1 and 1.20.1. Each version has its own Fabric package. The second loader is Forge for 1.20.1 and NeoForge for the other three.

Version 0.2.0 adds the complete Minecraft 1.21.1 Fabric and NeoForge compatibility line alongside Minecraft 26.1.2, while retaining the Echo Compass and renewable battlefield archaeology loop, a portable fuelled summoner, five playable Echo Warriors, relic growth and talents, 25 accessories, 40 collectible knowledge pages, the Echo Salvage Chest, an in-game tutorial manual, and a web-first interactive encyclopedia. The stable technical mod ID is `echo_warrior`.

Version 0.2.1 adds Traditional Chinese, Japanese, Russian, Brazilian Portuguese, European Spanish, and neutral Latin American Spanish translations to both Minecraft lines, with a Hong Kong Traditional Chinese alias and text-layout fixes for longer translations. It does not add gameplay content.

## Requirements

Builds from `codex/no-sbl` run on all four supported Minecraft versions without SmartBrainLib. The published 0.4.2 packages still require it.

Minecraft 26.1.2 packages require Java 25 and GeckoLib 5.5.2.

- Fabric package: Fabric Loader 0.19.3 and Fabric API 0.155.2+26.1.2.
- NeoForge package: NeoForge 26.1.2.100.

Minecraft 1.21.1 compatibility packages require Java 21 and GeckoLib 4.9.2.

- Fabric package: Fabric Loader 0.19.5 and Fabric API 0.116.17+1.21.1.
- NeoForge package: NeoForge 21.1.250.

The 1.21.1 scope includes all five Echo Warriors, their relics, summoner UI and persistence, growth and talents, five Legacies, 25 accessories, recipes, combat behavior, models and animations, plus battlefield archaeology, the Echo Compass, 40 knowledge pages, the 44-page tutorial manual, and the Echo Salvage Chest. It does not implicitly promote deferred post-MVP ideas or promise direct downgrade compatibility for 26.1.2 saves.

Install only the JAR matching the chosen loader. Client and server should use the same loader and matching Echo Warrior version. Dependency JARs remain separate and are not bundled inside Echo Warrior.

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
