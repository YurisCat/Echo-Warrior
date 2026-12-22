"""Run the client connection guard tests on the three source sets used by four game versions."""

import argparse
import os
from pathlib import Path
import subprocess
import tempfile


ROOT = Path(__file__).resolve().parents[1]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java-home", type=Path, default=ROOT / ".toolchains/jdk-25")
    args = parser.parse_args()
    suffix = ".exe" if os.name == "nt" else ""
    javac = args.java_home / f"bin/javac{suffix}"
    java = args.java_home / f"bin/java{suffix}"
    test = ROOT / "scripts/tests/TunerSessionTest.java"
    output = ROOT / "build/tuner-sessions"
    output.mkdir(parents=True, exist_ok=True)
    for version, source in (("1.20.1, 1.21.1", "common/src/legacyTuner/java"),
                            ("26.1.2", "common/src/client/java"),
                            ("26.3", "versions/26.3/common/src/client/java")):
        guard = ROOT / source / "com/yuriscat/echowarrior/client/tuner/TunerSession.java"
        print(f"Checking {version}", flush=True)
        with tempfile.TemporaryDirectory(dir=output) as folder:
            subprocess.run([javac, "-proc:none", "-encoding", "UTF-8", "--release", "17",
                            "-d", folder, guard, test], check=True)
            subprocess.run([java, "-cp", folder, "com.yuriscat.echowarrior.client.tuner.TunerSessionTest"],
                           check=True, timeout=20)


if __name__ == "__main__":
    main()
