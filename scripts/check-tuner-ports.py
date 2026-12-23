"""Check production tablet JARs and run their real preset/storage code without launching Minecraft."""
from __future__ import annotations

import argparse
import hashlib
import json
import os
from pathlib import Path
import struct
import subprocess
import tempfile
import zipfile


ROOT = Path(__file__).resolve().parents[1]
ASSETS = "assets/echo_warrior/"
PACKAGE = "com/yuriscat/echowarrior/"
COMMON = ROOT / "common/src/main/resources" / ASSETS
MODERN = ROOT / "common/src/mainline/resources" / ASSETS
LEGACY = ROOT / "common/src/legacyTuner/resources" / ASSETS
GSON = {"26.1.2": "2.13.2", "26.3": "2.14.0", "1.21.1": "2.10.1", "1.20.1": "2.10"}
CUES = "boot halt tab push tick snap up down on off undo hover save deny".split()
ITEMS = "echo_tuner echo_tuner_left echo_tuner_right debug_tool_a debug_tool_b".split()
GUI = "gui.echo_warrior.tuner."


def require(ok, message):
    if not ok:
        raise ValueError(message)


def candidates(version):
    base = ROOT if version == "26.1.2" else ROOT / "versions" / version
    props = dict(line.split("=", 1) for line in (base / "gradle.properties").read_text().splitlines()
                 if "=" in line and not line.startswith("#"))
    for loader in ("fabric", "forge" if version == "1.20.1" else "neoforge"):
        jar = base / loader / "build/libs" / f"echo-warrior-{loader}-{version}-{props['mod_version']}.jar"
        yield version, loader, jar


def audit_classes(archive, version, loader):
    legacy = version.startswith("1.")
    number = version.replace(".", "") if legacy else ""

    def check(name, *tokens):
        data = archive.read(PACKAGE + name + ".class")
        require(data.startswith(b"\xca\xfe\xba\xbe"), f"Invalid class {name}")
        for token in tokens:
            require(token.encode() in data, f"{name} missing {token}")

    for name in ("config/TunerConfig$State", "config/TunerAuthoritySelfTest", "network/TunerPackets$Edit",
                 "network/TunerPackets$Request", "network/TunerPackets$Reply", "client/tuner/TunerModel",
                 "client/tuner/TunerCanvas", "client/tuner/TunerPresetFile", "client/tuner/TunerPinyin",
                 "client/tuner/TunerAudio", "client/tuner/TunerPreviewTest"):
        check(name)
    check("config/TunerServer", "commit", "TunerPackets", "TunerConfig")
    check("config/TunerStore", ".echo_warrior-tuner.pending", "verifyOriginal", "recover")
    check("client/tuner/EchoTunerScreen", "TunerDialog", "TunerEffects", "TunerAudio", "lateRead")
    check("client/tuner/TunerPreviewTest", "checkLateSync", "checkConcurrentEdit", "ECHO TUNER FUELS PASSED")
    check("config/TunerSchema", "customFuels", "weaponWear", "armorWear", "validFuelTable")
    check("entity/EchoGearWear", "scale", "mend")
    prefix = "compat/" if legacy else ""
    check(prefix + "item/SummonerFuel" + number, "inputTooltip", "fuels", "fits")
    mixin_file = f"echo_warrior_{number}.mixins.json" if legacy else "echo_warrior.mixins.json"
    mixins = json.loads(archive.read(mixin_file))["mixins"]
    for base in (["EchoGearDurabilityMixin"] if version == "1.20.1" else
                 ["EchoGearDurabilityMixin", "EchoGearEnchantmentMixin"]):
        require(base + number in mixins, f"Missing wear hook in {mixin_file}: {base}{number}")
        check(prefix + "mixin/" + base + number, "EchoGearWear")
    check(("compat/" if legacy else "") + "entity/SkillUpdateSelfTest" + number,
          "TUNER CREDIT SELFTEST PASSED", "testReplacedSummonCredit", "ECHO WEAR SELFTEST PASSED", "testFuelTable")
    check("client/tuner/TunerFuelEditor", "customFuels")
    check("client/tuner/TunerDialog", "TunerPresetFile", "TunerPresets")
    check("ModSounds$Tuner", *(cue.upper() for cue in CUES))
    check(("compat/" if legacy else "") + "item/EchoTunerItem" + number)
    check(("compat/" if legacy else "") + "client/PetAcceptanceClient" + number, "tuner_click", "recordSnapshot")
    if legacy:
        check("client/tuner/EchoTunerScreen", "tickEditor")
        require(b"equipmentPending" not in archive.read(PACKAGE + "client/tuner/EchoTunerScreen.class"),
                "Legacy tuner still claims gear settings are inactive")
        check("compat/item/EchoGear" + number, "EchoGearConfig", "armorBonus", "damage", "speed")
        check("compat/menu/SummonerMenu" + number, "gearPercent", "gearLook", "EchoGearConfig", "refreshGear")
        check("compat/binding/EchoBindingSystem" + number, "spendGear", "gearLook")
        check("compat/client/LegacyGearPanel", "syncPreview")
        check("compat/test/GearMenuSelfTest" + number, "GEAR MENU SELFTEST PASSED")
        check("client/tuner/LegacyTunerScreen", "screenX", "screenY", "floor", "ceil", "tickEditor")
        check("client/tuner/TunerEffects", "textures/gui/tuner/glass_")
        check("compat/client/EchoCompassClientProperties" + number, "tuner_tilt")
        check("config/LegacyJson", "requireStrict")
    else:
        check("client/tuner/TunerEffects", "core/tuner_glass")
        check("client/tuner/TunerTiltProperty")
    if version == "26.3":
        check("client/tuner/TunerPresets", "SDL_DialogFileCallback", "SDL_ShowFileDialogWithProperties")
    else:
        check("client/tuner/TunerPresets", "tinyfd_openFileDialog", "tinyfd_saveFileDialog")
    hooks = b"".join(archive.read(n) for n in archive.namelist() if n.startswith(PACKAGE)
                     and f"/{loader}/" in n and n.endswith(".class"))
    if loader == "fabric":
        check("client/tuner/TunerSession", "begin", "end", "receive")
        require(b"TunerSession" in hooks, f"{version} Fabric missing connection guard")
    for marker in ("TunerServer", "TunerPackets$Request", "TunerPackets$Reply",
                   *(("installServer", "installClient") if legacy else ("tuner_tilt", "TunerEffects"))):
        require(marker.encode() in hooks, f"{loader} missing tablet hook {marker}")


def audit_art(archive, version):
    legacy = version.startswith("1.")

    def match(path, directory=COMMON, dimensions=None):
        data = archive.read(ASSETS + path)
        source = (directory / path).read_bytes()
        if path.endswith(".json"):
            same = json.loads(data) == json.loads(source)
        elif path.endswith(".fsh"):
            same = data.splitlines() == source.splitlines()
        else:
            same = data == source
        require(same, f"Stale or damaged {path}")
        if dimensions:
            require(data.startswith(b"\x89PNG\r\n\x1a\n") and struct.unpack(">II", data[16:24]) == dimensions,
                    f"Wrong dimensions for {path}")
        return data

    if legacy:
        for directory in ("textures/gui/summoner/gear", "textures/entity/gear"):
            files = list((COMMON / directory).rglob("*.png"))
            require(files, f"Missing reference gear art: {directory}")
            for file in files:
                match(file.relative_to(COMMON).as_posix())
        arrow_tag = "entity_types" if version == "1.20.1" else "entity_type"
        arrows = json.loads(archive.read(f"data/minecraft/tags/{arrow_tag}/arrows.json"))
        require("echo_warrior:egyptian_archer_arrow" in arrows["values"], "Missing archer projectile tag")
    gui = "textures/gui/tuner/"
    for png in (COMMON / gui).glob("*.png"):
        match(gui + png.name)
    for index in range(6):
        match(gui + f"category_{index}.png")
    match(gui + "fields.png", dimensions=(144, 96))
    for item in ITEMS:
        match(f"textures/item/{item}.png", dimensions=(16, 16))
        match(f"models/item/{item}.json", LEGACY if legacy and item == "echo_tuner" else COMMON)
    if legacy:
        for scale in range(1, 5):
            match(gui + f"glass_{scale}.png", LEGACY, (401 * scale, 190 * scale))
    else:
        for item in ("echo_tuner", "debug_tool_a", "debug_tool_b"):
            match(f"items/{item}.json")
        shaders = ROOT / "versions/26.3/common/src/main/resources" / ASSETS if version == "26.3" else MODERN
        match("shaders/core/tuner_glass.fsh", shaders)

    events = json.loads(archive.read(ASSETS + "sounds.json"))
    require({k for k in events if k.startswith("tuner.")} == {"tuner." + cue for cue in CUES},
            "Expected all 14 tuner sound events")
    for cue in CUES:
        sound = events["tuner." + cue]["sounds"]
        require(sound == [{"name": f"echo_warrior:tuner/{cue}", "preload": True}], f"Wrong event for {cue}")
        data = match(f"sounds/tuner/{cue}.ogg", MODERN)
        require(data.startswith(b"OggS") and b"vorbis" in data[:64], f"Invalid OGG {cue}")
    return json.loads(match("tuner/pinyin.json"))


def audit_languages(archive, fields):
    folder = COMMON / "lang"
    sources = {p.name for p in folder.glob("*.json")}
    packaged = {Path(n).name for n in archive.namelist() if n.startswith(ASSETS + "lang/") and n.endswith(".json")}
    require(sources == packaged and {"en_us.json", "zh_cn.json"} <= sources, "Missing or unexpected locale")
    keys = {k for k in json.loads((folder / "en_us.json").read_bytes())
            if k.startswith((GUI, "message.echo_warrior.tuner.", "gui.echo_warrior.gear.", "gui.echo_warrior.summoner.fuel_input."))}
    keys.update("item.echo_warrior." + key for key in ("echo_tuner", "echo_tuner.hint", "debug_tool_a", "debug_tool_b"))
    for field in fields:
        require({GUI + "field." + field, GUI + "hint." + field} <= keys, f"Missing field text for {field}")
    for locale in sources:
        expected = json.loads((folder / locale).read_bytes())
        actual = json.loads(archive.read(ASSETS + "lang/" + locale))
        for key in sorted(keys):
            require(isinstance(actual.get(key), str) and actual[key].strip() and actual[key] == expected.get(key),
                    f"Missing or stale {locale} translation for {key}")
    return len(sources), len(keys)


def dependency(cache, group, name, version):
    jar = next((cache / group / name / version).glob(f"*/{name}-{version}.jar"), None)
    if not jar:
        raise FileNotFoundError(f"Missing Gradle dependency {group}:{name}:{version} in {cache}")
    return jar


def probe(java, cache, classes, version, jar):
    # A separate JVM per JAR prevents static config, classes and dependencies leaking across versions.
    gson = dependency(cache, "com.google.code.gson", "gson", GSON[version])
    slf4j = dependency(cache, "org.slf4j", "slf4j-api", "2.0.17")
    cp = os.pathsep.join(map(str, (classes, jar, gson, slf4j)))
    with tempfile.TemporaryDirectory(dir=classes) as tmp:
        result = subprocess.run([java, "-cp", cp, "TunerPortTest", tmp], capture_output=True, text=True, timeout=30)
        require(result.returncode == 0, result.stderr or result.stdout)
        root = Path(tmp)
        configs = {path.name: json.loads(path.read_bytes()) for path in (root / "config").iterdir()}
        require(set(configs) == {f"echo_warrior-{name}.json" for name in
                                 ("bindings", "progression", "equipment", "viking", "tuner")}, "Config file layout")
        defaults = json.loads((root / "defaults.json").read_bytes())
        preset = json.loads((root / "preset.json").read_bytes())
        for obj in (defaults, preset):
            require(obj["format"] == "echo-warrior.tuner" and obj["version"] == 2
                    and len(obj["settings"]) == 90, "Preset format")
        return defaults, preset, configs, (root / "fields.txt").read_bytes()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--version", choices=("all", *GSON), default="all")
    parser.add_argument("--java-home", type=Path, default=ROOT / ".toolchains/jdk-25")
    parser.add_argument("--gradle-cache", type=Path, default=Path.home() / ".gradle/caches/modules-2/files-2.1")
    args = parser.parse_args()
    versions = GSON if args.version == "all" else (args.version,)
    jars = [item for version in versions for item in candidates(version)]
    for _, _, jar in jars:
        if not jar.is_file():
            raise FileNotFoundError(f"Build the production JAR first: {jar}")
    suffix = ".exe" if os.name == "nt" else ""
    output = ROOT / "build/tuner-ports"
    output.mkdir(exist_ok=True, parents=True)
    reference = None
    with tempfile.TemporaryDirectory(dir=output) as classes:
        subprocess.run([args.java_home / "bin" / ("javac" + suffix), "-encoding", "UTF-8", "-proc:none",
                        "-cp", jars[0][2], "-d", classes, ROOT / "scripts/tests/TunerPortTest.java"], check=True)
        for version, loader, jar in jars:
            try:
                with zipfile.ZipFile(jar) as archive:
                    audit_classes(archive, version, loader)
                    pinyin = audit_art(archive, version)
                    contract = probe(args.java_home / "bin" / ("java" + suffix), args.gradle_cache, classes, version, jar)
                    if reference is None:
                        reference = contract
                    require(contract == reference, f"Preset, limits or defaults differ from {jars[0][2].name}")
                    fields = {key for key in contract[0]["settings"] if "." not in key}
                    require(len(fields) == 42 and all(pinyin.get("field." + key) for key in fields)
                            and pinyin.get("field.attack") == "gongjili", "Incomplete pinyin search")
                    locales, keys = audit_languages(archive, fields)
            except (OSError, KeyError, ValueError, zipfile.BadZipFile) as error:
                raise SystemExit(f"FAIL {jar.name}: {error}") from error
            print(f"PASS {jar.name} locales={locales} keys={keys} sha256={hashlib.sha256(jar.read_bytes()).hexdigest()}")
    print(f"PASS {len(jars)} production JARs, 89 scalars + fuel table, 5 files, 14 sounds, tablet artwork and glass effects.")


if __name__ == "__main__":
    main()
