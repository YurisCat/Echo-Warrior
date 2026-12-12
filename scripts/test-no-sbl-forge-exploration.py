"""Follow the 0.4.0 singleplayer report using matched Forge clients and a copied normal world."""
import argparse
from collections import Counter
import gzip
import hashlib
import importlib
import json
import os
from pathlib import Path
import re
import shutil
import statistics
import subprocess
import sys
import time
import traceback
import uuid

from acceptance_nbt import read_nbt

perf = importlib.import_module("test-no-sbl-forge-performance")
pet = importlib.import_module("pet-acceptance-cases")
tool_snapshot = perf.SOURCES / "pet-acceptance-no-sbl-repeat-candidate-20261211T052827Z"
sys.path.insert(0, str(tool_snapshot / "build/compatibility-1.20.1-tools"))
from minecraft_launcher_lib.command import get_minecraft_command

BASE = perf.edges.GAMES / "viking040-1201-gui-icons-c/runtime"
PROFILE = "1.20.1-forge-47.4.28"


def install(runtime):
    runtime.mkdir()
    for name in ("libraries", "versions"):
        shutil.copytree(BASE / name, runtime / name)
    (runtime / "launcher_profiles.json").write_text('{"profiles":{}}')
    installer = perf.SOURCES / "perf-forge-47428-dec12/forge-1.20.1-47.4.28-installer.jar"
    assert hashlib.sha1(installer.read_bytes()).hexdigest() == "585dd6071897becaed3b09bff4c3d9559e0cbc75"
    with (runtime / "install.log").open("wb") as output:
        subprocess.run([perf.JAVA, "-jar", installer, "--installClient", str(runtime)], cwd=runtime, check=True,
                       timeout=160, stdout=output, stderr=subprocess.STDOUT, creationflags=subprocess.CREATE_NO_WINDOW)
    assert (runtime / "versions" / PROFILE / (PROFILE + ".json")).is_file()


def prepare(instance, runtime, variant, old_jar, source, *, name="Echo1201Forge", endpoint=None, observer=None,
            profile=PROFILE, heap_mib=3072, extra_jvm_args=()):
    instance.mkdir()
    if endpoint is None:
        world = instance / "saves/CATTEST"
        shutil.copytree(source, world, ignore=shutil.ignore_patterns("session.lock"))
        level = world / "level.dat"
        data = gzip.decompress(level.read_bytes())
        key = b"\x01\x00\rallowCommands"
        if data.count(key) != 1:
            raise ValueError("Ambiguous allowCommands setting in the copied benchmark world")
        level.write_bytes(gzip.compress(re.sub(key + b"[\x00\x01]", key + b"\x01", data)))
        assert read_nbt(level)["Data"]["allowCommands"]
    mods = instance / "mods"
    mods.mkdir()
    inputs = {"gecko": next(perf.MODS.glob("geckolib-*.jar"))}
    if (variant == "baseline") != (observer is not None):
        raise ValueError("The no-Echo control needs one independent observer; Echo packages include their own")
    if variant != "baseline":
        inputs[variant] = {"release040": old_jar, "branch": perf.MIGRATION / "candidate/echo-warrior-forge-1.20.1-0.4.2.jar",
                           "release042": perf.MIGRATION / "old/echo-warrior-forge-1.20.1-0.4.2.jar"}[variant]
    if variant.startswith("release"):
        inputs["sbl"] = next(perf.MODS.glob("SmartBrainLib-*.jar"))
    artifacts = {}
    for key, src in inputs.items():
        dest = mods / src.name
        shutil.copy2(src, dest)
        artifacts[src.name] = perf.edges.checksum(dest)
        assert artifacts[src.name] == perf.HASH[key]
    if observer is not None:
        dest = mods / observer.name
        shutil.copy2(observer, dest)
        artifacts[dest.name] = perf.edges.checksum(dest)
        assert artifacts[dest.name] == perf.edges.checksum(observer)
    q = instance / "acceptance-queue"
    q.mkdir()
    (instance / "options.txt").write_text("version:3465\nonboardAccessibility:false\nlang:en_us\npauseOnLostFocus:false\n"
                                          "renderDistance:5\nsimulationDistance:5\nmaxFps:60\nsoundCategory_master:0.0\n")
    java = perf.SOURCES / "no-sbl-final-20261211T051153Z/.toolchains/jdk-17/bin/java.exe"
    identity = "00000000000000000000000000001201" if not endpoint else uuid.UUID(
        bytes=hashlib.md5(("OfflinePlayer:" + name).encode()).digest(), version=3).hex
    cmd = get_minecraft_command(profile, runtime, {
        "executablePath": str(java), "username": name, "uuid": identity, "token": "0",
        "gameDirectory": str(instance), **({"quickPlayMultiplayer": endpoint} if endpoint else {"quickPlaySingleplayer": "CATTEST"}),
        "jvmArguments": ["-Xms512M", f"-Xmx{heap_mib}M", "-XX:ActiveProcessorCount=4", "-Decho_warrior.acceptance_client=true",
                         "-Decho_warrior.acceptance_queue=" + str(q), *extra_jvm_args]})
    cmd[cmd.index("--assetsDir") + 1] = str(BASE / "assets")
    cmd[cmd.index("--userType") + 1] = "legacy"
    for flag in ("--clientId", "--xuid"):
        if flag in cmd:
            cmd[cmd.index(flag) + 1] = "0"
    args = instance / "client-arguments.txt"
    args.write_text("\n".join('"' + a.replace("\\", "\\\\").replace('"', '\\"') + '"' for a in cmd[1:]),
                    encoding="utf-8")
    pet.atomic(instance / "launch.json", {"production": True, "minecraft": "1.20.1", "profile": profile,
               "loader": "forge", "username": name, "java": str(java), "run_directory": str(instance),
               "argument_file": str(args), "argument_sha256": perf.edges.checksum(args),
               "acceptance_queue": str(q), "artifacts": artifacts, "multiplayer_server": endpoint})
    return artifacts


def client_action(instance, proc, action, timeout=35):
    q = instance / "acceptance-queue"
    seq = pet.next_sequence(q)
    pet.atomic(q / f"{seq:05d}.json", action)
    out = q / f"{seq:05d}-result.json"
    until = time.monotonic() + timeout
    while True:
        if out.is_file():
            try:
                r = json.loads(out.read_text(encoding="utf-8"))
                break
            except (json.JSONDecodeError, PermissionError):
                # The 1.20.1 client writes the reply in place on the render thread.
                pass
        if proc.poll() is not None or time.monotonic() >= until:
            raise RuntimeError(f"Client action {action} failed before delivery; process={proc.poll()}")
        time.sleep(.1)
    if not r["passed"]:
        raise RuntimeError(str(r))
    return r


def summarize_samples(recording):
    """Read JFR's bounded-depth text stream without materializing every thread's frame metadata."""
    command = [perf.JAVA.with_name("jfr.exe"), "print", "--stack-depth", "32", "--events",
               "jdk.ExecutionSample", str(recording)]
    total = handlers = 0
    methods = Counter()
    with subprocess.Popen(command, stdout=subprocess.PIPE, text=True, encoding="utf-8", errors="replace",
                          creationflags=subprocess.CREATE_NO_WINDOW) as process:
        server = handler = False
        method = None
        for line in process.stdout:
            if line.startswith("jdk.ExecutionSample {"):
                server = handler = False
                method = None
            elif line.startswith('  sampledThread = "Server thread"'):
                server = True
            elif server and line.startswith("    "):
                frame = line.strip().split("(", 1)[0]
                handler |= "confirmCreativeDestruction" in frame
                if method is None and "com.yuriscat.echowarrior." in frame:
                    method = frame
            elif server and line.startswith("}"):
                total += 1
                handlers += int(handler)
                if method:
                    methods[method] += 1
        if process.wait():
            raise RuntimeError(f"Failed to read {recording}")
    return {"server_thread_samples": total, "echo_stack_samples": sum(methods.values()),
            "handler_stack_samples": handlers, "first_echo_method": dict(methods)}


def case(root, runtime, variant, source, old_jar, report, result, observer=None):
    instance = root / variant
    result["artifacts"] = prepare(instance, runtime, variant, old_jar, source, observer=observer)
    with (report / (variant + "-launch.log")).open("wb") as output:
        proc = subprocess.Popen(["powershell.exe", "-NoProfile", "-File", str(perf.SOURCES /
                                "no-sbl-final-20261211T051153Z/scripts/run-test-client.ps1"), "-TargetVersion", "1.20.1",
                                 "-Loader", "Forge", "-Production", "-PreparedProductionLaunch", str(instance / "launch.json")],
                                stdout=output, stderr=subprocess.STDOUT, creationflags=subprocess.CREATE_NO_WINDOW)
    log = instance / "logs/latest.log"
    def command(text):
        client_action(instance, proc, {"action": "command", "command": text})
    def barrier():
        token = "EW_EXPLORE_" + str(time.monotonic_ns())
        command("say " + token)
        until = time.monotonic() + 25
        while token not in log.read_text(encoding="utf-8", errors="replace"):
            if time.monotonic() > until:
                raise TimeoutError(token)
            time.sleep(.1)
    try:
        until = time.monotonic() + 110
        while not client_action(instance, proc, {"action": "snapshot"}, timeout=110)["connected"]:
            if time.monotonic() > until:
                raise TimeoutError("Integrated client failed to enter the world")
            time.sleep(.3)
        command("gamemode creative")
        command("gamerule sendCommandFeedback true")
        barrier()
        command("jfr start")
        barrier()
        assert not any((instance / f"saves/CATTEST/region/r.{x // 512}.{x // 512}.mca").exists()
                       for x in (24000, 26000, 28000, 30000)), "Exploration route must be new terrain"
        for label, positions in (("stationary", [None] * 4), ("new_terrain", [24000, 26000, 28000, 30000])):
            values, delays = [], []
            for x in positions:
                if x is not None:
                    start = time.monotonic()
                    command(f"tp @s {x} 180 {x}")
                    barrier()
                    until = time.monotonic() + 35
                    while True:
                        snap = client_action(instance, proc, {"action": "snapshot"})
                        if any(e["type"] == "minecraft:player" and abs(e["x"] - x) < 5 and abs(e["z"] - x) < 5
                               for e in snap["entities"]):
                            break
                        if time.monotonic() > until:
                            raise TimeoutError(f"Player never reached {x}")
                    delays.append(round(time.monotonic() - start, 3))
                time.sleep(5.2)
                before = log.stat().st_size
                command("forge tps")
                barrier()
                with log.open("rb") as stream:
                    stream.seek(before)
                    text = stream.read().decode("utf-8", errors="replace")
                match = re.search(r"Overall.*?Mean tick time:\s*([\d.]+)\s*ms", text, re.I)
                if not match:
                    raise ValueError("No Forge overall tick time in client feedback: " + text[-1400:])
                values.append(float(match[1]))
            result[label] = {"mspt": values, "median_mspt": statistics.median(values), "teleport_receipt_seconds": delays}
        command("jfr stop")
        barrier()
        result["player"] = "Echo1201Forge"
    finally:
        if proc.poll() is None:
            client_action(instance, proc, {"action": "stop"}, timeout=50)
        proc.wait(timeout=60)
        if log.exists():
            shutil.copy2(log, report / (variant + "-client.log"))
    assert proc.returncode == 0 and "All dimensions are saved" in log.read_text(encoding="utf-8", errors="replace")
    recordings = list(instance.rglob("*.jfr"))
    assert len(recordings) == 1, recordings
    result["jfr"] = str(recordings[0])
    result.update(summarize_samples(recordings[0]))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run")
    parser.add_argument("old_jar", type=Path)
    parser.add_argument("world", type=Path)
    args = parser.parse_args()
    if os.environ.get("COMPUTERNAME") != "FOXY-NODE" or not re.fullmatch(r"explore-\d{8}T\d{6}Z", args.run):
        raise ValueError("Fresh FOXY run required")
    root, report = perf.edges.GAMES / args.run, perf.edges.REPORTS / args.run
    root.mkdir()
    report.mkdir()
    status = {"run": args.run, "state": "running", "phase": "install", "cases": {}, "world_source": str(args.world)}
    with perf.edges.LOCK.open("x") as lock:
        try:
            lock.write(args.run)
            lock.flush()
            pet.atomic(report / "result.json", status)
            runtime = root / "runtime"
            install(runtime)
            for variant in ("release040", "branch"):
                status["phase"] = variant
                pet.atomic(report / "result.json", status)
                result = status["cases"][variant] = {}
                case(root, runtime, variant, args.world, args.old_jar, report, result)
                result["passed"] = True
            status["state"] = "passed"
        except Exception:
            status.update(state="failed", error=traceback.format_exc())
        finally:
            status["phase"] = "finished"
            pet.atomic(report / "result.json", status)
            lock.close()
            perf.edges.LOCK.unlink()
    return int(status["state"] != "passed")


if __name__ == "__main__":
    raise SystemExit(main())
