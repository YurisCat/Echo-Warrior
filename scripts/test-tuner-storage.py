"""Exercise the server's JSON reader and write protocol in a disposable, offline fixture."""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile


ROOT = Path(__file__).resolve().parents[1]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java-home", type=Path, default=ROOT / ".toolchains/jdk-25")
    parser.add_argument("--gradle-cache", type=Path, default=Path.home() / ".gradle/caches/modules-2/files-2.1")
    args = parser.parse_args()
    jars = [next((args.gradle_cache / f"{group}/{name}/{version}").glob(f"*/{name}-{version}.jar"))
            for group, name, version in [("com.google.code.gson", "gson", "2.13.2"),
                                        ("org.slf4j", "slf4j-api", "2.0.17")]]
    package = ROOT / "common/src/main/java/com/yuriscat/echowarrior"
    sources = [package / f"config/{name}.java" for name in ("TunerSchema", "TunerJson", "TunerStore")]
    sources += [package / f"item/{name}.java" for name in ("EchoGearConfig", "EchoProgressionConfig")]
    sources.append(ROOT / "scripts/tests/TunerStorageTest.java")
    sources.append(ROOT / "common/src/client/java/com/yuriscat/echowarrior/client/tuner/TunerPresetFile.java")
    sources.append(ROOT / "scripts/tests/TunerPresetFileTest.java")
    output = ROOT / "build/tuner-storage"
    output.mkdir(exist_ok=True, parents=True)
    suffix = ".exe" if os.name == "nt" else ""
    with tempfile.TemporaryDirectory(dir=output) as folder:
        cp = os.pathsep.join(map(str, jars))
        subprocess.run([args.java_home / f"bin/javac{suffix}", "-encoding", "UTF-8", "-proc:none", "-cp", cp,
                        "-d", folder, *sources], check=True)
        subprocess.run([args.java_home / f"bin/java{suffix}", "-cp", folder + os.pathsep + cp,
                        "com.yuriscat.echowarrior.config.TunerStorageTest", folder], check=True)
        subprocess.run([args.java_home / f"bin/java{suffix}", "-cp", folder + os.pathsep + cp,
                        "com.yuriscat.echowarrior.client.tuner.TunerPresetFileTest", folder], check=True)


if __name__ == "__main__":
    main()
