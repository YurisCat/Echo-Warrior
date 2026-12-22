"""Check the four release lines for external or embedded SmartBrainLib dependencies."""

from io import BytesIO
import json
from pathlib import Path
import tomllib
from zipfile import ZipFile


ROOT = Path(__file__).resolve().parents[1]


def check_archive(archive, label):
    for name in archive.namelist():
        lower = name.lower()
        if "smartbrainlib" in lower:
            raise ValueError(f"{label}: bundled SBL entry {name}")
        if lower.endswith(".class"):
            data = archive.read(name).lower()
            if b"net/tslat/smartbrainlib" in data or b"net.tslat.smartbrainlib" in data:
                raise ValueError(f"{label}: SBL bytecode reference in {name}")
        elif lower.endswith(".jar"):
            with ZipFile(BytesIO(archive.read(name))) as nested:
                check_archive(nested, f"{label}!{name}")
        elif lower == "fabric.mod.json":
            meta = json.loads(archive.read(name))
            if any("smartbrainlib" in meta.get(field, {}) for field in ("depends", "breaks", "conflicts")):
                raise ValueError(f"{label}: SBL constraint in {name}")
        elif lower in ("meta-inf/mods.toml", "meta-inf/neoforge.mods.toml"):
            meta = tomllib.loads(archive.read(name).decode())
            if any(dep["modId"] == "smartbrainlib" for group in meta.get("dependencies", {}).values() for dep in group):
                raise ValueError(f"{label}: SBL constraint in {name}")


def check_legacy_brain_readers(archive, mc):
    suffix = mc.replace(".", "")
    base = "com/yuriscat/echowarrior/compat/entity/"
    migration = base + "EchoBrainMigration"
    archive.getinfo(migration + ".class")
    archive.getinfo(migration + "SelfTest.class")
    test = archive.read(f"{base}SkillUpdateSelfTest{suffix}.class")
    if (migration + "SelfTest").encode() not in test:
        raise ValueError(f"{mc}: unregistered legacy Brain self-test")
    for hero in ("RomanLegionary", "AztecWarrior", "EgyptianArcher", "GuandaoWarrior",
                 "JapaneseSamurai", "VikingBerserker"):
        name = f"{base}{hero}EchoEntity{suffix}.class"
        if migration.encode() not in archive.read(name):
            raise ValueError(f"{name}: missing legacy Brain read migration")


def main():
    for mc in ("26.1.2", "26.3", "1.21.1", "1.20.1"):
        project = ROOT if mc == "26.1.2" else ROOT / "versions" / mc
        props = dict(line.split("=", 1) for line in (project / "gradle.properties").read_text().splitlines()
                     if "=" in line and not line.startswith("#"))
        for loader in ("fabric", "forge" if mc == "1.20.1" else "neoforge"):
            jar = project / loader / "build/libs" / f"echo-warrior-{loader}-{mc}-{props['mod_version']}.jar"
            with ZipFile(jar) as archive:
                for goal in ("EchoMeleeGoal", "EchoPursuitGoal"):
                    archive.getinfo(f"com/yuriscat/echowarrior/ai/{goal}.class")
                if mc in ("1.20.1", "1.21.1"):
                    check_legacy_brain_readers(archive, mc)
                check_archive(archive, jar.name)
            print(f"PASS {jar.name}")


if __name__ == "__main__":
    main()
