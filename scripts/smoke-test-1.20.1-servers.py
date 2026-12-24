"""Run the built JARs in isolated, headless production servers on loopback only.

Local test EULA acceptance is authorized in PROJECT.md 5.4.1. No player world,
client process, global Java setting, firewall rule or release pipeline is changed.
"""

from __future__ import annotations

import argparse
from datetime import datetime, timezone
import gzip
import hashlib
import json
import os
import re
from pathlib import Path
import shutil
import socket
import subprocess
import sys
import time
import tomllib
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parents[1]
COMPAT = ROOT / "versions" / "1.20.1"
TEST_ROOT = Path(os.environ.get("ECHO_WARRIOR_TEST_ARTIFACT_ROOT", str(ROOT / "build"))) / "compatibility-1.20.1-smoke"
NO_WINDOW = subprocess.CREATE_NO_WINDOW if os.name == "nt" else 0


def config_values() -> dict[str, str]:
    return dict(line.split("=", 1) for line in
                (COMPAT / "gradle.properties").read_text(encoding="utf-8").splitlines()
                if "=" in line and not line.startswith("#"))


def seed_forge_vanilla(run_dir: Path, mc: str) -> None:
    """Reuse only the SHA-1-verified official bundle at Forge's download path."""
    if not os.environ.get("ECHO_WARRIOR_VANILLA_CACHE"):
        return
    cached = Path(os.environ["ECHO_WARRIOR_VANILLA_CACHE"]) / f"{mc}-server.jar"
    if not cached.is_file():
        return
    expected = {"1.20.1": "84194a2f286ef7c14ed7ce0090dba59902951553"}
    with cached.open("rb") as stream:
        if hashlib.file_digest(stream, "sha1").hexdigest() != expected[mc]:
            raise RuntimeError(f"Official vanilla cache hash mismatch: {cached}")
    target = run_dir / "libraries/net/minecraft/server" / mc / f"server-{mc}.jar"
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(cached, target)


def java17() -> str:
    candidates = [
        Path(os.environ["ECHO_WARRIOR_JAVA17_HOME"]) / "bin" / "java.exe"
        if os.environ.get("ECHO_WARRIOR_JAVA17_HOME") else None,
        ROOT / ".toolchains" / "jdk-17" / "bin" / "java.exe",
        Path(r"C:\Program Files\Eclipse Adoptium\jdk-17.0.18.8-hotspot\bin\java.exe"),
        Path(shutil.which("java")) if shutil.which("java") else None,
    ]
    for candidate in candidates:
        if candidate and candidate.is_file():
            version = subprocess.run([str(candidate), "-version"], capture_output=True,
                                     text=True, timeout=15, creationflags=NO_WINDOW)
            if 'version "17.' in version.stderr:
                return str(candidate)
    raise RuntimeError("JDK 17 not found; set ECHO_WARRIOR_JAVA17_HOME")


def download(url: str, name: str) -> Path:
    destination = TEST_ROOT / "downloads" / name
    destination.parent.mkdir(parents=True, exist_ok=True)
    if destination.is_file() and zipfile.is_zipfile(destination):
        return destination
    partial = destination.with_suffix(destination.suffix + ".part")
    print(f"Downloading {name}", flush=True)
    request = urllib.request.Request(url, headers={"User-Agent": "EchoWarrior-local-compat-test/1"})
    with urllib.request.urlopen(request, timeout=60) as response, partial.open("wb") as output:
        shutil.copyfileobj(response, output)
    if not zipfile.is_zipfile(partial):
        raise RuntimeError(f"Invalid downloaded archive: {url}")
    partial.replace(destination)
    return destination


def sha256(path: Path) -> str:
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def free_port() -> int:
    with socket.socket() as listener:
        listener.bind(("127.0.0.1", 0))
        return listener.getsockname()[1]


def seed_loader_cache(run_dir: Path, mc: str, loader: str, version: str) -> bool:
    import json
    cache_root = os.environ.get("ECHO_WARRIOR_LOADER_CACHE")
    if not cache_root:
        return False
    cache = Path(cache_root) / mc / loader / version
    manifest = cache / "sha256.json"
    if not manifest.is_file():
        return False
    for name, digest in json.loads(manifest.read_text()).items():
        relative = Path(name)
        if relative.is_absolute() or ".." in relative.parts or relative.parts[0] != "libraries":
            raise RuntimeError(f"Unsafe loader cache path: {name}")
        if sha256(cache / relative) != digest:
            raise RuntimeError(f"Official loader cache hash mismatch: {name}")
        target = run_dir / relative
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(cache / relative, target)
    return True


def install(loader: str, run_dir: Path, values: dict[str, str], java: str) -> list[str]:
    mc = values["minecraft_version"]
    if loader == "fabric":
        cache_root = os.environ.get("ECHO_WARRIOR_FABRIC_CACHE")
        if cache_root:
            import json
            cache = Path(cache_root) / mc / values["loader_version"]
            manifest = cache / "sha256.json"
            if manifest.is_file():
                for name, digest in json.loads(manifest.read_text()).items():
                    relative = Path(name)
                    if relative.is_absolute() or ".." in relative.parts or relative.suffix != ".jar":
                        raise RuntimeError(f"Unsafe public dependency cache path: {name}")
                    if sha256(cache / relative) != digest:
                        raise RuntimeError(f"Fabric dependency cache hash mismatch: {name}")
                    target = run_dir / relative
                    target.parent.mkdir(parents=True, exist_ok=True)
                    shutil.copy2(cache / relative, target)
        # Only official vanilla bundles may seed the installer's normal download location.
        hashes = {"1.20.1": "84194a2f286ef7c14ed7ce0090dba59902951553",
                  "1.21.1": "59353fb40c36d304f2035d51e7d6e6baa98dc05c"}
        if os.environ.get("ECHO_WARRIOR_VANILLA_CACHE"):
            cached = Path(os.environ["ECHO_WARRIOR_VANILLA_CACHE"]) / f"{mc}-server.jar"
            if cached.is_file():
                with cached.open("rb") as stream:
                    if hashlib.file_digest(stream, "sha1").hexdigest() != hashes[mc]:
                        raise RuntimeError(f"Official vanilla cache hash mismatch: {cached}")
                target = run_dir / ".fabric/server" / cached.name
                target.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(cached, target)
        installer = "1.1.1"
        launcher_name = f"fabric-server-{mc}-{values['loader_version']}-{installer}.jar"
        launcher = run_dir / launcher_name
        if not launcher.is_file():
            launcher = download(
                f"https://meta.fabricmc.net/v2/versions/loader/{mc}/{values['loader_version']}/{installer}/server/jar",
                launcher_name,
            )
        return ["-jar", str(launcher), "nogui"]
    forge_version = f"{mc}-{values['forge_version']}"
    if seed_loader_cache(run_dir, mc, loader, values["forge_version"]):
        args = run_dir / "libraries/net/minecraftforge/forge" / forge_version / (
            "win_args.txt" if os.name == "nt" else "unix_args.txt")
        if not args.is_file():
            raise RuntimeError(f"Cached Forge installation is incomplete: {args}")
        return [f"@{args}", "nogui"]
    installer = download(
        f"https://maven.minecraftforge.net/net/minecraftforge/forge/{forge_version}/forge-{forge_version}-installer.jar",
        f"forge-{forge_version}-installer.jar",
    )
    # The installer, libraries and world live only in this fresh test directory.
    seed_forge_vanilla(run_dir, mc)
    install_log = run_dir / "installer.log"
    with install_log.open("w", encoding="utf-8") as output:
        result = subprocess.run([java, "-jar", str(installer), "--installServer"], cwd=run_dir,
                                stdout=output, stderr=subprocess.STDOUT,
                                timeout=900, creationflags=NO_WINDOW)
    if result.returncode:
        raise RuntimeError(f"Forge installation failed: {install_log}")
    args_file = run_dir / "libraries" / "net" / "minecraftforge" / "forge" / forge_version / (
        "win_args.txt" if os.name == "nt" else "unix_args.txt")
    if not args_file.is_file():
        raise RuntimeError(f"Forge installer did not create {args_file}")
    return [f"@{args_file}", "nogui"]


def required_dependency_source(url: str, filename: str) -> Path:
    override = os.environ.get("ECHO_WARRIOR_TEST_REQUIRED_MODS")
    if override:
        source = Path(override) / filename
        if not source.is_file() or not zipfile.is_zipfile(source):
            raise RuntimeError(f"Explicit reported-pack dependency is missing or invalid: {source}")
        return source
    return download(url, filename)


def stage_mods(loader: str, run_dir: Path, values: dict[str, str]) -> dict[str, str]:
    mc = values["minecraft_version"]
    mod_dir = run_dir / "mods"
    mod_dir.mkdir()
    artifact = COMPAT / loader / "build" / "libs" / (
        f"{values['archives_base_name']}-{loader}-{mc}-{values['mod_version']}.jar")
    shutil.copy2(artifact, mod_dir / artifact.name)
    dependencies = [
        (f"https://dl.cloudsmith.io/public/geckolib3/geckolib/maven/software/bernie/geckolib/"
         f"geckolib-{loader}-{mc}/{values['geckolib_version']}/"
         f"geckolib-{loader}-{mc}-{values['geckolib_version']}.jar",
         f"geckolib-{loader}-{mc}-{values['geckolib_version']}.jar"),
    ]
    if loader == "fabric":
        api = values["fabric_api_version"]
        dependencies.append((f"https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/{api}/fabric-api-{api}.jar",
                             f"fabric-api-{api}.jar"))
    for url, filename in dependencies:
        shutil.copy2(required_dependency_source(url, filename), mod_dir / filename)
    if os.environ.get("ECHO_WARRIOR_TEST_EXTRA_MODS"):
        extra = Path(os.environ["ECHO_WARRIOR_TEST_EXTRA_MODS"]) / mc / loader
        for source in sorted(extra.glob("*.jar")):
            target = mod_dir / source.name
            if target.exists():
                raise RuntimeError(f"Extra test mod collides with a required artifact: {source}")
            shutil.copy2(source, target)
    return {path.name: sha256(path) for path in sorted(mod_dir.glob("*.jar"))}


def prepare_ftb_team_fixture(run_dir: Path, world: str) -> None:
    if "ftbteams" not in installed_mod_ids(run_dir):
        return
    # Test-only IDs are shared with SkillUpdateSelfTest. FTB loads its normal on-disk teams.
    root = run_dir / world / "ftbteams"
    owners = [f"00000000-0000-4000-8000-{i:012d}" for i in range(1, 6)]
    owner, member, ally, invited, party = owners
    for kind in ("player", "party"):
        (root / kind).mkdir(parents=True, exist_ok=False)
    for index, player in enumerate(owners[:4]):
        (root / "player" / f"{player}.snbt").write_text(json.dumps({
            "id": player, "player_name": f"EchoTeamTest{index}", "ranks": {player: "owner"},
        }), encoding="utf-8")
    (root / "party" / f"{party}.snbt").write_text(json.dumps({
        "id": party, "owner": owner, "ranks": {owner: "owner", member: "member", ally: "ally", invited: "invited"},
    }), encoding="utf-8")


def joint_test_flags(run_dir: Path | None = None) -> list[str]:
    required = os.environ.get("ECHO_WARRIOR_TBF_JOINT") == "1"
    required |= run_dir is not None and "trulybestfriends" in installed_mod_ids(run_dir)
    return ["-DechoWarrior.tbfRequired=true"] if required else []

def installed_mod_ids(run_dir: Path, version: str | None = None) -> set[str]:
    """Read actual installed metadata; filenames alone are not compatibility evidence."""
    result: set[str] = set()
    for path in (run_dir / "mods").glob("*.jar"):
        with zipfile.ZipFile(path) as jar:
            names = jar.namelist()
            if "fabric.mod.json" in names:
                metadata = json.loads(jar.read("fabric.mod.json"))
                mod_id = metadata.get("id")
                if isinstance(mod_id, str) and (version is None or metadata.get("version") == version):
                    result.add(mod_id)
            for name in ("META-INF/mods.toml", "META-INF/neoforge.mods.toml"):
                if name in names:
                    # Some fixed upstream packages have non-UTF8 comments; identifiers
                    # remain ASCII. Match the existing production metadata reader.
                    metadata = tomllib.loads(jar.read(name).decode("utf-8", errors="replace"))
                    result.update(entry["modId"] for entry in metadata.get("mods", [])
                                  if isinstance(entry.get("modId"), str) and (version is None or entry.get("version") == version))
    return result


def installed_pet_mods(run_dir: Path) -> set[str]:
    return installed_mod_ids(run_dir) & {"pet_home", "domesticationinnovation"}


def require_pet_joint(final: str, run_dir: Path, attempt: int = 1) -> None:
    for mod in installed_pet_mods(run_dir):
        if f"[Pet collar compatibility] {mod} storage API verified" not in final:
            raise RuntimeError(f"Installed {mod} compatibility did not enable: {run_dir}")
        if "[PetCollarJointSelfTest] PASS" not in final:
            raise RuntimeError(f"Installed {mod} actual collar interaction test missing: {run_dir}")
        mode = "written" if attempt == 1 else "reloaded"
        if f"[PetCollarDiskSelfTest] PASS mode={mode}" not in final:
            raise RuntimeError(f"Installed {mod} collar disk {mode} evidence missing: {run_dir}")


def pet_datafixer_diagnostic(line: str, pet_mods: set[str]) -> bool:
    # These registrations in Pet Home's Fabric releases have no DFU schema.
    # Keep exact names and complete-line matching; never suppress generic ERRORs.
    return ("pet_home" in pet_mods
            and re.fullmatch(r".*\[main/ERROR\]: No data fixer registered for "
                             r"(?:chain_lightning|giant_bubble|psychic_wall|highlighted_block|feather|recall_ball|net|following_jukebox)",
                             line) is not None)


def run_once(java: str, arguments: list[str], run_dir: Path, attempt: int, timeout: int) -> None:
    console_log = run_dir / f"console-{attempt}.log"
    expected = "BOOTSTRAP SELFTEST PASSED"
    fantasy = any(run_dir.glob("mods/fantasy-armor-*.jar")) and any(run_dir.glob("mods/fantasy-weapons-*.jar"))
    process = None
    lol_required = False
    for mod in (run_dir / "mods").glob("*.jar"):
        with zipfile.ZipFile(mod) as jar:
            if "META-INF/mods.toml" in jar.namelist():
                metadata = tomllib.loads(jar.read("META-INF/mods.toml").decode("utf-8", errors="replace"))
                lol_required |= any(entry.get("modId") == "lolmod" for entry in metadata.get("mods", []))
    ftb_flags = ["-DechoWarrior.ftbTeamFixture=true"] if "ftbteams" in installed_mod_ids(run_dir) else []
    flags = ftb_flags + joint_test_flags(run_dir) + (["-DechoWarrior.lolRequired=true"] if lol_required else [])
    try:
        with console_log.open("w", encoding="utf-8") as output:
            process = subprocess.Popen(
                [java, "-Xms512M", "-Xmx2G", *flags, "-Decho_warrior.compat_bootstrap_test=true", "-Decho_warrior.battlefield_generation_test=true",
                 f"-Decho_warrior.gear_disk_boot={attempt}",
                 f"-Decho_warrior.compat_storage_expected_boot={attempt}", *arguments],
                cwd=run_dir, stdin=subprocess.PIPE, stdout=output, stderr=subprocess.STDOUT,
                text=True, encoding="utf-8", creationflags=NO_WINDOW,
            )
            deadline = time.monotonic() + timeout
            while time.monotonic() < deadline:
                text = console_log.read_text(encoding="utf-8", errors="replace")
                if process.poll() is not None:
                    raise RuntimeError(f"Server exited before acceptance: {console_log}")
                if (expected in text and "Server Mixin applied" in text
                        and re.search(rf"STORAGE SELFTEST PASSED checks=\d+ boot={attempt}\b", text)
                        and re.search(rf"BINDING SELFTEST PASSED checks=\d+ boot={attempt}\b", text)
                        and "NETWORK TRANSACTION SELFTEST PASSED" in text
                        and "ECHO TUNER AUTHORITY PASSED guest=true stale=true invalid=true unchanged=true codec=true" in text
                        and "TUNER GAMEPLAY SELFTEST PASSED pvp=brief-conflict-coop limits=checked fuel=wide healing=10t death=once cooldown=86400 xp=single-credit" in text
                        and "TUNER CREDIT SELFTEST PASSED" in text
                        and "MENU SELFTEST PASSED" in text
                        and re.search(rf"RELIC EQUIPMENT SELFTEST PASSED checks=\d+ boot={attempt}\b", text)
                        and re.search(r"CREATIVE INSERT SELFTEST PASSED checks=\d+", text)
                        and re.search(r"HERO LIFECYCLE SELFTEST PASSED checks=\d+ heroes=6", text)
                        and "DEPARTURE EFFECTS SELFTEST PASSED heroes=6 modes=item-id-destroy-death packets=24-soul once=true vanilla=unchanged combo=critical" in text
                        and "MELEE REACH SELFTEST PASSED hero=aztec start=4.4 delayed=4.4 reject=4.6 vertical=checked wall=checked" in text
                        and "SKILL UPDATE SELFTEST PASSED" in text
                        and "GEAR MENU SELFTEST PASSED" in text
                        and f"GEAR DISK SELFTEST PASSED boot={attempt} " in text
                        and "SUMMONER GEAR SELFTEST PASSED" in text
                        and "SUMMONER AREA SELFTEST PASSED" in text
                        and "SUMMONER BOW SELFTEST PASSED" in text
                        and (not fantasy or "SUMMONER FANTASY SELFTEST PASSED" in text)
                        and "FOLLOW SAFETY SELFTEST PASSED heroes=6" in text
                        and "ACCESSORY GROWTH SELFTEST PASSED" in text
                        and "NATURAL HEALING FUEL SELFTEST PASSED heroes=6" in text
                        and "VIKING ACCESSORIES SELFTEST PASSED" in text
                        and re.search(rf"HERO DISK SELFTEST PASSED boot={attempt} heroes=6 arrow=1 migration=", text)
                        and "[EchoExternalCompanionSelfTest] PASS" in text
                        and re.search(r"TALENT INTEGRATION SELFTEST PASSED mining=actual-96-to-\d+ trading=actual-discount-and-stock", text)
                        and re.search(r"BOOKS SELFTEST PASSED checks=\d+ knowledge=45 tutorial=50", text)
                        and re.search(r"RECYCLER SELFTEST PASSED checks=\d+ transaction=nbt-restored loot=actual sealed=protected", text)
                        and re.search(r"EXPLORATION SELFTEST PASSED checks=\d+ recipes=36 cultures=6 brushing=actual", text)
                        and "EXPLORATION INTEGRATION SELFTEST PASSED placement=actual safety=edited-fluid-tree-slope-unloaded compass=new-instances" in text
                        and "BATTLEFIELD SNOW SELFTEST PASSED layers=1-8 placement=actual cover=preserved solid-snow=untouched" in text
                        and "BATTLEFIELD SPACING SELFTEST PASSED" in text
                        and "RED SAND SELFTEST PASSED" in text
                        and "GROWTH ATTRIBUTE SELFTEST PASSED" in text
                        and "BATTLEFIELD GENERATION SELFTEST PASSED" in text
                        and "BATTLEFIELD PERFORMANCE SELFTEST PASSED regions=10000 lookup=1 search=49 removal=event reload=local" in text
                        and 'For help, type "help"' in text):
                    assert process.stdin is not None
                    process.stdin.write("stop\n")
                    process.stdin.flush()
                    if process.wait(timeout=60) != 0:
                        raise RuntimeError(f"Server shutdown failed: {console_log}")
                    final = console_log.read_text(encoding="utf-8", errors="replace")
                    require_pet_joint(final, run_dir, attempt)
                    pet_mods = installed_pet_mods(run_dir)
                    unexpected = "\n".join(line for line in final.splitlines()
                                           if not pet_datafixer_diagnostic(line, pet_mods))
                    if lol_required and "bounds=preserved lol=true" not in final:
                        raise RuntimeError(f"Installed LOL growth compatibility acceptance missing: {console_log}")
                    if joint_test_flags(run_dir) and "[TbfJointSelfTest] PASS" not in final:
                        raise RuntimeError(f"Installed TBF joint-test acceptance missing: {console_log}")
                    if "enchantwithmob" in installed_mod_ids(run_dir, "1.20.1-11.17.1"):
                        disk_mode = "written" if attempt == 1 else "reloaded"
                        if ("[MobEnchantRecall] PASS" not in final
                                or "[MobEnchantRecall] casterExpired=true protectionAfterRecall=4" not in final
                                or "[MobEnchantRecall] protectionAfterDeath=4 damage=" not in final
                                or f"[MobEnchantRecall] disk={disk_mode}" not in final):
                            raise RuntimeError(f"Enchanted relic recall/restart evidence missing: {console_log}")
                    if "Stopping server" not in final or "All dimensions are saved" not in final:
                        raise RuntimeError(f"Normal save/shutdown markers missing: {console_log}")
                    if ("Failed: " in final or "Exception in server tick loop" in final
                            or re.search(r"\[(?:[^\]\r\n]+/)?(?:ERROR|FATAL)\]", unexpected)):
                        raise RuntimeError(f"Self-test or server exception: {console_log}")
                    print(f"PASS {run_dir.name} boot {attempt}: production Mixin + storage + world authority/restart + dependencies + shutdown", flush=True)
                    return
                time.sleep(0.5)
            raise TimeoutError(f"Server startup timed out: {console_log}")
    finally:
        # Only this invocation's direct Java child is stopped, never unrelated clients/daemons.
        if process is not None:
            if process.poll() is None:
                try:
                    assert process.stdin is not None
                    process.stdin.write("stop\n")
                    process.stdin.flush()
                    process.wait(timeout=15)
                except (BrokenPipeError, OSError, subprocess.TimeoutExpired):
                    process.kill()
                    process.wait(timeout=15)
            if process.stdin:
                process.stdin.close()


def flat_battlefield_fixture(run_dir: Path, biome: str) -> dict:
    settings = {
        "biome": biome,
        "layers": [{"block": "minecraft:bedrock", "height": 1},
                   {"block": "minecraft:dirt", "height": 2},
                   {"block": "minecraft:grass_block", "height": 1}],
        "lakes": False, "features": False, "structure_overrides": [],
    }
    if biome == "terralith:steppe":
        # Terralith supplies a dimension definition which otherwise replaces the flat preset.
        # Override just the fixture's terrain, keeping the installed biome and its real tags.
        pack = run_dir / "bootstrap-test-world/datapacks/echo-flat-test"
        dimension = pack / "data/minecraft/dimension/overworld.json"
        dimension.parent.mkdir(parents=True, exist_ok=True)
        metadata = {"pack": {"pack_format": 15, "description": "Echo Warrior flat biome test"}}
        (pack / "pack.mcmeta").write_text(json.dumps(metadata), encoding="utf-8")
        world = {"type": "minecraft:overworld", "generator": {"type": "minecraft:flat", "settings": settings}}
        dimension.write_text(json.dumps(world), encoding="utf-8")
    return settings


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--loader", choices=("both", "fabric", "forge"), default="both")
    parser.add_argument("--timeout", type=int, default=240)
    parser.add_argument("--forge-version", help="Isolated runtime loader override; does not change project build settings")
    args = parser.parse_args()
    subprocess.run([sys.executable, str(ROOT / "scripts" / "check-1.20.1-baseline.py")], check=True)
    values = config_values()
    if args.forge_version:
        if not re.fullmatch(r"\d+\.\d+\.\d+", args.forge_version) or args.loader != "forge":
            parser.error("--forge-version requires --loader forge and a numeric major.minor.patch")
        values["forge_version"] = args.forge_version
    java = java17()
    run_root = TEST_ROOT / (datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%SZ") + f"-{os.getpid()}")
    run_root.mkdir(parents=True, exist_ok=False)
    results = {}
    report = {"stage": "full-content-and-disk-restart", "java": java, "version": values["mod_version"],
              "results": results, "client_tested": False, "forge_version": values["forge_version"]}
    try:
        for loader in (("fabric", "forge") if args.loader == "both" else (args.loader,)):
            run_dir = run_root / loader
            run_dir.mkdir()
            (run_dir / "eula.txt").write_text("eula=true\n", encoding="utf-8")
            results[loader] = {"passed": False, "artifacts": stage_mods(loader, run_dir, values)}
            # Vanilla plains would pass even if every biome added by the extra mod were rejected.
            installed = installed_mod_ids(run_dir)
            biome = "minecraft:plains"
            if "terralith" in installed:
                biome = "terralith:steppe"
            elif "regions_unexplored" in installed:
                biome = "regions_unexplored:grassland"
            results[loader]["battlefield_biome"] = biome
            (run_dir / "server.properties").write_text(
                f"server-ip=127.0.0.1\nserver-port={free_port()}\nonline-mode=false\n"
                "level-name=bootstrap-test-world\nview-distance=2\nsimulation-distance=2\n"
                "spawn-protection=0\nmax-players=1\nenable-rcon=false\nenable-query=false\n"
                "level-type=minecraft:flat\ngenerate-structures=false\nsync-chunk-writes=true\n"
                f"generator-settings={json.dumps(flat_battlefield_fixture(run_dir, biome))}\n",
                encoding="utf-8",
            )
            print(f"Preparing production {loader}: {run_dir}", flush=True)
            prepare_ftb_team_fixture(run_dir, "bootstrap-test-world")
            arguments = install(loader, run_dir, values, java)
            for attempt in (1, 2):
                run_once(java, arguments, run_dir, attempt, args.timeout)
                if biome != "minecraft:plains":
                    # Verify the exact TAG_String in saved flat-generator settings on both boots.
                    level = gzip.decompress((run_dir / "bootstrap-test-world" / "level.dat").read_bytes())
                    key = b"\x08\x00\x05biome" + len(biome).to_bytes(2, "big") + biome.encode("ascii")
                    if key not in level or b"\x08\x00\x04type\x00\x0eminecraft:flat" not in level:
                        raise RuntimeError(f"Flat generation did not use {biome} on boot {attempt}")
                    print(f"PASS battlefield generation in {biome} on boot {attempt}", flush=True)
            results[loader]["passed"] = True
        return 0
    finally:
        (run_root / "report.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
        print(f"Report: {run_root / 'report.json'}", flush=True)


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (OSError, RuntimeError, AssertionError, subprocess.SubprocessError) as error:
        print(f"FAIL: {error}", file=sys.stderr)
        sys.exit(1)
