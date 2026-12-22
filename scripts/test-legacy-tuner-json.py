"""Exercise each built legacy JAR against its game's Gson, without starting Minecraft."""

import argparse
import os
from pathlib import Path
import subprocess
import tempfile


ROOT = Path(__file__).resolve().parents[1]
TARGETS = {
    "1.20.1": ("2.10", ("fabric", "forge")),
    "1.21.1": ("2.10.1", ("fabric", "neoforge")),
}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java-home", type=Path, default=ROOT / ".toolchains/jdk-25")
    parser.add_argument("--gradle-cache", type=Path, default=Path.home() / ".gradle/caches/modules-2/files-2.1")
    parser.add_argument("--minecraft", choices=TARGETS, help="Default: check all four packaged artifacts.")
    args = parser.parse_args()
    suffix = ".exe" if os.name == "nt" else ""
    java = args.java_home / f"bin/java{suffix}"
    javac = args.java_home / f"bin/javac{suffix}"
    output = ROOT / "build/tuner-storage"
    output.mkdir(exist_ok=True, parents=True)
    tests = ("config.TunerJsonEdgeTest", "client.tuner.TunerPresetFileTest")
    sources = [ROOT / "scripts/tests" / (test.split(".")[-1] + ".java") for test in tests]
    for version, (gson_version, loaders) in TARGETS.items():
        if args.minecraft and version != args.minecraft:
            continue
        project = ROOT / "versions" / version
        properties = dict(line.split("=", 1) for line in (project / "gradle.properties").read_text().splitlines()
                          if "=" in line and not line.startswith("#"))
        cache = args.gradle_cache / "com.google.code.gson/gson" / gson_version
        gson = next(cache.glob(f"*/gson-{gson_version}.jar"), None)
        if gson is None:
            parser.error(f"Missing Gson {gson_version} in {cache}. Build the {version} dual-loader project first.")
        for loader in loaders:
            name = f"{properties['archives_base_name']}-{loader}-{version}-{properties['mod_version']}.jar"
            jar = project / loader / "build/libs" / name
            if not jar.is_file():
                parser.error(f"Missing {jar}. Build the {version} dual-loader project first.")
            print(f"Checking {jar.name} with Gson {gson_version}", flush=True)
            with tempfile.TemporaryDirectory(dir=output) as folder:
                cp = os.pathsep.join([folder, str(jar), str(gson)])
                subprocess.run([javac, "-encoding", "UTF-8", "-proc:none", "-cp", cp,
                                "-d", folder, *sources], check=True)
                for test in tests:
                    subprocess.run([java, "-cp", cp, "com.yuriscat.echowarrior." + test, folder], check=True)


if __name__ == "__main__":
    main()
