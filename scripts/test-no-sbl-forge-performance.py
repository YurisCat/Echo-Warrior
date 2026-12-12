"""Matched Forge 47.4.28 dedicated-server samples on FOXY for the two 0.4.0 reports."""
import argparse
import importlib
import json
import os
from pathlib import Path
import re
import shutil
import socket
import statistics
import subprocess
import time
import traceback

edges = importlib.import_module("test-no-sbl-combat-edges")
SOURCES = edges.LOCK.parent
MODS = edges.GAMES / "no-sbl-final-20261211T051153Z/1.20.1-forge-upgrade/mods"
MIGRATION = SOURCES / "no-sbl-forge-migration-20261211T054949Z"
VERSION = "1.20.1-47.4.28"
JAVA = Path("D:/Tools-Terminal/EchoWarrior/jdk-17/bin/java.exe")
HASH = {
    "release040": "e52cbc3dbc3fb83a4ca8777af535d9ed5c91025c08b7f658803b16976c78d80c",
    "release042": "81b49edd98d61bcf3ba146a835c732ec71508c3fb91b5d06c13579f449ac1a3b",
    "branch": "a31145e5b502a3c3326e426a00f1b6044d24eddd355e4f26ce6b57fc26b6f525",
    "gecko": "33765775385857e7be6dca712d37f1cf05b48d052b86a8453c93631009ea1106",
    "sbl": "f441f0d103d0691befbd1fd99decc55915dae73e112ee7efefd82d45aee253e6",
}


class ForgeConsole(edges.Console):
    version = VERSION
    heap_mib = 2048
    startup_timeout = 120

    def __enter__(self):
        self.started = time.time()
        args = f"@libraries/net/minecraftforge/forge/{self.version}/win_args.txt"
        with self.log.open("wb") as stream:
            self.proc = subprocess.Popen([JAVA, "-Xms512M", f"-Xmx{self.heap_mib}M", "-XX:ActiveProcessorCount=4",
                                          args, "nogui"], cwd=self.folder, stdin=subprocess.PIPE,
                                         stdout=stream, stderr=subprocess.STDOUT,
                                         creationflags=subprocess.CREATE_NO_WINDOW)
        try:
            self.wait(0, r"Done \([^)]+\)!", self.startup_timeout)
        except BaseException:
            self.close()
            raise
        return self

    def __exit__(self, exc_type, *_):
        self.close()
        if exc_type is None:
            log = self.log.read_text(encoding="utf-8", errors="replace")
            if self.proc.returncode or "All dimensions are saved" not in log:
                raise RuntimeError("Missing normal shutdown")


def prepare(folder, variant, libs, archived):
    folder.mkdir()
    # Immutable installed libraries may be shared by independent JVM launches.
    shutil.copytree(libs, folder / "libraries", copy_function=os.link)
    (folder / "mods").mkdir()
    files = {"gecko": next(MODS.glob("geckolib-*.jar"))}
    if variant != "baseline":
        files[variant] = {"release040": archived, "release042": MIGRATION / "old/echo-warrior-forge-1.20.1-0.4.2.jar",
                          "branch": MIGRATION / "candidate/echo-warrior-forge-1.20.1-0.4.2.jar"}[variant]
    if variant.startswith("release"):
        files["sbl"] = next(MODS.glob("SmartBrainLib-*.jar"))
    artifacts = {}
    for key, path in files.items():
        dest = folder / "mods" / path.name
        shutil.copy2(path, dest)
        artifacts[path.name] = edges.checksum(dest)
        edges.expect(artifacts[path.name], HASH[key], key)
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]
    (folder / "eula.txt").write_text("eula=true\n")
    (folder / "server.properties").write_text(
        f"server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nuse-native-transport=false\n"
        "level-name=world\nlevel-seed=2026121204\nview-distance=4\nsimulation-distance=4\n"
        "gamemode=creative\ndifficulty=peaceful\nspawn-animals=true\nspawn-monsters=false\n")
    return artifacts


def samples(server):
    time.sleep(5.2)
    result = []
    for _ in range(4):
        time.sleep(5.2)  # Forge's 100-tick moving averages get disjoint windows at 20 TPS.
        text = server.commands("forge tps")
        hit = re.search(r"Overall.*?Mean tick time:\s*([\d.]+)\s*ms", text, re.I)
        if not hit:
            raise ValueError(f"No overall Forge tick sample: {text[-900:]}")
        result.append(float(hit[1]))
    return {"windows_mspt": result, "median_mspt": statistics.median(result)}


def measure(server, result):
    server.commands("gamerule doMobSpawning false", "scoreboard objectives add ew_edge dummy")
    result["online_players"] = server.count("@a")
    result["idle"] = samples(server)
    result["new_terrain_seconds"] = []
    for x in (4096, 8192, 12288):
        test = f"execute if loaded {x} 80 {x} run say EW_READY"
        if "EW_READY" in server.commands(test):
            raise AssertionError("Expected an unloaded distant area")
        start = time.monotonic()
        server.commands(f"forceload add {x} {x} {x + 31} {x + 31}")
        while "EW_READY" not in server.commands(test):
            if time.monotonic() - start > 40:
                raise TimeoutError(test)
            time.sleep(.1)
        result["new_terrain_seconds"].append(round(time.monotonic() - start, 3))
        server.commands(f"forceload remove {x} {x} {x + 31} {x + 31}")
    server.commands("forceload add 0 0")
    until = time.monotonic() + 20
    while "EW_PEN" not in server.commands("execute if loaded 8 130 8 run say EW_PEN"):
        if time.monotonic() > until:
            raise TimeoutError("Livestock pen not loaded")
        time.sleep(.2)
    server.commands("fill 0 129 0 15 129 15 stone",
                    'summon armor_stand 8 130 8 {Tags:["ew_pen"]}')
    while server.count("@e[tag=ew_pen]") != 1:
        if time.monotonic() > until:
            raise TimeoutError("Livestock pen entity section not ready")
        time.sleep(.2)
    for i in range(6):
        server.commands(*(f"summon cow {j + 1} 130 {i + 1} "
                          '{NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Tags:["ew_load"]}' for j in range(12)))
    edges.expect(server.count("@e[tag=ew_load]"), 72, "stationary living entity workload")
    result["entities_72"] = samples(server)
    edges.expect(server.count("@e[tag=ew_load]"), 72, "stable workload")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run")
    parser.add_argument("libraries", type=Path)
    parser.add_argument("release040", type=Path)
    args = parser.parse_args()
    if os.environ.get("COMPUTERNAME") != "FOXY-NODE" or not re.fullmatch(r"perf-\d{8}T\d{6}Z", args.run):
        raise ValueError("FOXY and a fresh run ID required")
    root, report = edges.GAMES / args.run, edges.REPORTS / args.run
    root.mkdir()
    report.mkdir()
    result = {"run": args.run, "forge": VERSION, "cases": {}, "state": "running"}
    with edges.LOCK.open("x") as lock:
        try:
            lock.write(args.run)
            lock.flush()
            for variant in ("release040", "branch", "baseline", "release042"):
                case = result["cases"][variant] = {}
                try:
                    folder = root / variant
                    case["artifacts"] = prepare(folder, variant, args.libraries, args.release040)
                    with ForgeConsole(folder, report / (variant + ".log"), time.monotonic() + 240) as server:
                        measure(server, case)
                    case["passed"] = True
                except Exception:
                    case.update(passed=False, error=traceback.format_exc())
                (report / "status.json").write_text(json.dumps(result, indent=2))
            result["state"] = "passed" if all(x["passed"] for x in result["cases"].values()) else "failed"
            (report / "status.json").write_text(json.dumps(result, indent=2))
        finally:
            lock.close()
            edges.LOCK.unlink()
    return int(result["state"] != "passed")


if __name__ == "__main__":
    raise SystemExit(main())
