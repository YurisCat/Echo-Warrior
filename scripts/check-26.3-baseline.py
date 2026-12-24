"""Audit the two 26.3 production JARs against shared content and exact dependencies."""
from __future__ import annotations

import argparse
import importlib.util
import json
from pathlib import Path
import struct
import tomllib
import zipfile

ROOT = Path(__file__).resolve().parents[1]
LINE = ROOT / "versions/26.3"
spec = importlib.util.spec_from_file_location("release_audit", ROOT / "scripts/prepare-curseforge-release.py")
release = importlib.util.module_from_spec(spec)
spec.loader.exec_module(release)


def properties():
    return release.read_gradle_properties(LINE / "gradle.properties")


def vanilla_263_loot(value):
    if isinstance(value, list):
        return [vanilla_263_loot(item) for item in value]
    if not isinstance(value, dict):
        return value
    output = {}
    for key, item in value.items():
        if key in ("functions", "conditions"):
            parts = vanilla_263_loot(item)
            if parts:
                field = "modifier" if key == "functions" else "condition"
                combined = {"type": "minecraft:all_of", "terms": parts} if key == "conditions" else parts
                output[field] = parts[0] if len(parts) == 1 else combined
        else:
            name = "type" if key in ("function", "condition") and isinstance(item, str) else key
            output[name] = vanilla_263_loot(item)
    return output


def equivalent(name, packaged, source):
    if name.endswith(".json"):
        expected = json.loads(source)
        if "/loot_table/" in name:
            expected = vanilla_263_loot(expected)
        return json.loads(packaged) == expected
    if name.endswith((".cfg", ".classtweaker", ".vsh", ".fsh")):
        return packaged.decode("utf-8").splitlines() == source.decode("utf-8").splitlines()
    return packaged == source


def audit_jar(jar, loader, values):
    release.validate_loader_jar(jar, release.LOADERS[loader]["descriptor"], loader,
                               values["mod_version"], "26.3",
                               ROOT / "common/src/main/resources/assets/echo_warrior/lang")
    expected = {}
    for directory in (ROOT / "common/src/main/resources", ROOT / "common/src/mainline/resources",
                      LINE / "common/src/main/resources"):
        expected.update({p.relative_to(directory).as_posix(): p for p in directory.rglob("*") if p.is_file()})
    with zipfile.ZipFile(jar) as archive:
        names = set(archive.namelist())
        for directory in ("ai/java", "mobEnchant/java", "mobEnchant/modern", "mobEnchant/neoforge/java"):
            shared = ROOT / "common/src" / directory
            required = directory != "mobEnchant/neoforge/java" or loader == "neoforge"
            for source in shared.rglob("*.java"):
                compiled = source.relative_to(shared).with_suffix(".class").as_posix()
                if (compiled in names) != required:
                    raise ValueError(f"{loader}: wrong inclusion of shared class {compiled}")
        for name, source in expected.items():
            # NeoForge consumes this rule while constructing its transformed game;
            # keeping the source rule in both JARs is harmless and auditable.
            if name not in names:
                raise ValueError(f"{loader}: missing shared resource {name}")
            if not equivalent(name, archive.read(name), source.read_bytes()):
                raise ValueError(f"{loader}: stale/different resource {name}")
        for hero in ("RomanLegionary", "AztecWarrior", "EgyptianArcher", "GuandaoWarrior", "JapaneseSamurai", "VikingBerserker"):
            name = f"com/yuriscat/echowarrior/entity/{hero}EchoEntity.class"
            if name not in names:
                raise ValueError(f"{loader}: missing hero class {hero}")
        for name in names:
            if name.endswith(".class"):
                data = archive.read(name)
                if struct.unpack(">H", data[6:8])[0] != 69:
                    raise ValueError(f"{loader}: unexpected Java bytecode {name}")
                if b"org/lwjgl/glfw" in data or b"org/lwjgl/util/tinyfd" in data:
                    raise ValueError(f"{loader}: obsolete GLFW or TinyFD reference {name}")
        for part in ("client/tuner/EchoTunerScreen", "client/tuner/TunerPreviewTest", "client/tuner/TunerPresets",
                     "client/tuner/TunerTiltProperty", "client/tuner/TunerEffects", "config/TunerSchema",
                     "config/TunerStore", "config/TunerServer", "network/TunerPackets", "item/EchoTunerItem",
                     "mixin/LivingEntityExperienceMixin", "mixin/BrushableLootMixin", "entity/EquippedEchoMob"):
            if f"com/yuriscat/echowarrior/{part}.class" not in names:
                raise ValueError(f"{loader}: missing tuner implementation {part}")
        picker = archive.read("com/yuriscat/echowarrior/client/tuner/TunerPresets.class")
        if b"SDL_ShowFileDialogWithProperties" not in picker or b"SDL_DialogFileCallback" not in picker:
            raise ValueError(f"{loader}: missing SDL file picker")
        preview = archive.read("com/yuriscat/echowarrior/client/tuner/TunerPreviewTest.class")
        if not all(hook in preview for hook in (b"commonTick", b"aiStep", b"hasActiveInterpolation")):
            raise ValueError(f"{loader}: remote hand test must advance both pitch and head rotation")
        tablet = json.loads(archive.read("assets/echo_warrior/items/echo_tuner.json"))["model"]
        if tablet.get("property") != "echo_warrior:tuner_tilt":
            raise ValueError(f"{loader}: static tuner model replaced the animated one")
        glass = archive.read("assets/echo_warrior/shaders/core/tuner_glass.fsh").decode()
        if not all(declaration in glass for declaration in (
                "layout(location = 0) in vec2 texCoord0", "layout(location = 1) in vec4 vertexColor",
                "layout(location = 0) out vec4 fragColor")):
            raise ValueError(f"{loader}: tuner glass does not match the 26.3 vertex shader")
        for extension in ("vsh", "fsh"):
            shader = archive.read(f"assets/echo_warrior/shaders/core/samurai_afterimage.{extension}").decode()
            if "#moj_import" in shader or "layout(location =" not in shader:
                raise ValueError(f"{loader}: old shader syntax")
        tooltip = archive.read("com/yuriscat/echowarrior/mixin/GuiGraphicsExtractorMixin.class")
        if (b"setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;IILnet/minecraft/resources/Identifier;Z)V"
                not in tooltip or
                b"(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;Z)V"
                not in tooltip):
            raise ValueError(f"{loader}: old tooltip/Shadow signature")
        if loader == "fabric":
            data = json.loads(archive.read("fabric.mod.json"))
            mixins = data["mixins"]
            required = {"minecraft": "~26.3", "java": ">=25",
                        "fabricloader": ">=" + values["loader_version"],
                        "fabric-api": ">=" + values["fabric_api_version"],
                        "geckolib": ">=" + values["geckolib_version"]}
            if data["depends"] != required:
                raise ValueError("Fabric dependency pins differ")
        else:
            data = tomllib.loads(archive.read("META-INF/neoforge.mods.toml").decode())
            mixins = [m["config"] for m in data["mixins"]]
            dependencies = {d["modId"]: d for d in data["dependencies"]["echo_warrior"]}
            required = {"minecraft": values["minecraft_version_range"],
                        "neoforge": f"[{values['neoforge_version']},)",
                        "geckolib": f"[{values['geckolib_version']},)"}
            if ({k: v["versionRange"] for k, v in dependencies.items()} != required
                    or any(d["type"] != "required" or d["side"] != "BOTH" for d in dependencies.values())):
                raise ValueError("NeoForge dependency pins differ")
        if "echo_warrior_tuner.mixins.json" not in mixins:
            raise ValueError(f"{loader}: tuner gameplay injections not loaded")
        books = "echo_warrior_mob_enchant.mixins.json"
        if (books in mixins) != (loader == "neoforge") or (books in names) != (loader == "neoforge"):
            raise ValueError(f"{loader}: Enchant With Mob mixin configuration on wrong loader")
    return {"loader": loader, "resources": len(expected), "jar": str(jar)}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--loader", choices=("fabric", "neoforge", "both"), default="both")
    args = parser.parse_args()
    values = properties()
    for module in ("common", "fabric", "neoforge"):
        source_root = ROOT / module / "src"
        shared_or_legacy = {"ai", "legacyAi", "legacyTuner", "legacyGearClient", "mobEnchant"} if module == "common" else set()
        upstream = {p.relative_to(source_root).as_posix() for p in source_root.rglob("*.java")
                    if p.relative_to(source_root).parts[0] not in shared_or_legacy}
        target = {p.relative_to(LINE / module / "src").as_posix()
                  for p in (LINE / module / "src").rglob("*.java")}
        missing = upstream - target
        if missing:
            raise ValueError(f"{module}: unaccounted mainline source omissions: {sorted(missing)}")
    loaders = ("fabric", "neoforge") if args.loader == "both" else (args.loader,)
    for loader in loaders:
        jar = LINE / loader / "build/libs" / f"echo-warrior-{loader}-26.3-{values['mod_version']}.jar"
        print(json.dumps(audit_jar(jar, loader, values), ensure_ascii=False))
    print("PASS 26.3 production artifacts; gameplay and client acceptance remain separate.")


if __name__ == "__main__":
    main()
