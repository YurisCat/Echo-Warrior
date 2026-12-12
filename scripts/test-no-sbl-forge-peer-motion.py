"""Record server, mover and observer positions on the reported Forge 47.4.28 configuration."""
import argparse
from bisect import bisect_left
import hashlib
import importlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import time
import traceback
import uuid
import zipfile

qa = importlib.import_module("test-no-sbl-forge-exploration")
perf = qa.perf
pet = qa.pet
NAMES = ("EchoPetOwner", "EchoPetGuest")
RUNTIME = perf.edges.GAMES / "explore-20261212T100838Z/runtime"
LIBRARIES = perf.SOURCES / "perf-forge-47428-dec12/runtime/libraries"
LAUNCHER = perf.SOURCES / "no-sbl-final-20261211T051153Z/scripts/run-test-client.ps1"
MOVER = NAMES[1]
MOVER_ID = str(uuid.UUID(bytes=hashlib.md5(("OfflinePlayer:" + MOVER).encode()).digest(), version=3))
POSITION = re.compile(r"EchoPetGuest has the following entity data: \[([-\d.eE+]+)d, ([-\d.eE+]+)d, ([-\d.eE+]+)d\]")


def now_ms():
    return time.time_ns() // 1_000_000


def enqueue_samples(instance, start, count):
    queue = instance / "acceptance-queue"
    first = pet.next_sequence(queue)
    for index in range(count):
        pet.atomic(queue / f"{first + index:05d}.json", {"action": "snapshot", "at_ms": start + 100 * index})
    return [queue / f"{seq:05d}-result.json" for seq in range(first, first + count)]


def read_samples(paths, player):
    deadline = time.monotonic() + 15
    while not paths[-1].is_file():
        if time.monotonic() >= deadline:
            raise TimeoutError(f"Client sample timed out: {paths[-1]}")
        time.sleep(.1)
    samples = []
    for path in paths:
        row = json.loads(path.read_text(encoding="utf-8"))
        if not row["connected"] or not row["passed"] or row["player"] != player:
            raise AssertionError(f"Client disconnected or incorrect player: {path}")
        peer = [e for e in row["entities"] if e["type"] == "minecraft:player" and e["uuid"] == MOVER_ID]
        if len(peer) != 1:
            raise AssertionError(f"Expected exactly one visible mover: {path}")
        samples.append([row["time_ms"], peer[0]["x"], peer[0]["y"]])
    return samples


def describe(samples, axis):
    adjacent = [(b[0] - a[0], b[axis] - a[axis]) for a, b in zip(samples, samples[1:])]
    assert all(dt >= 0 for dt, _ in adjacent), "Sample clock reversed"
    ordinary = [step for dt, step in adjacent if dt <= 250]
    return {"n": len(samples), "range_blocks": round(max(s[axis] for s in samples) - min(s[axis] for s in samples), 3),
            "max_rise_within_250ms": round(max(ordinary), 3), "rises_over_2_within_250ms": sum(x > 2 for x in ordinary),
            "max_gap_ms": max(dt for dt, _ in adjacent), "gaps_over_250ms": sum(dt > 250 for dt, _ in adjacent)}


def compare_ascent(observer, reference):
    """Pair only adjacent reliable updates. Never fill a gap caused by a busy server or client."""
    stamps = [row[0] for row in reference]

    def reference_y(stamp):
        i = bisect_left(stamps, stamp)
        if i == 0 or i == len(stamps) or stamps[i] - stamps[i - 1] > 250:
            return None
        a, b = reference[i - 1], reference[i]
        return a[2] + (b[2] - a[2]) * (stamp - a[0]) / (b[0] - a[0])

    start = None
    longest = max_advance = 0
    for a, b in zip(observer, observer[1:]):
        if b[0] - a[0] > 250 or reference_y(a[0]) is None or reference_y(b[0]) is None:
            start = None
            continue
        if start is None:
            start = a
        if abs(b[2] - start[2]) > .10:
            start = b
            continue
        duration = b[0] - start[0]
        if duration >= 600:
            advance = reference_y(b[0]) - reference_y(start[0])
            max_advance = max(max_advance, advance)
            if advance > 2:
                longest = max(longest, duration)
    return {"hold_overlapping_ascent_ms": longest, "max_ascent_during_hold_blocks": round(max_advance, 3)}


def trial(server, clients, kind, report):
    server.commands(f"effect clear {MOVER}", f"effect give {MOVER} resistance 60 4 true",
                    f"tp {MOVER} 7.5 131 8.5")
    time.sleep(.9)
    teleport = kind == "calibration"
    count = 27 if teleport else 74
    start = now_ms() + 700
    queued = {name: enqueue_samples(folder, start, count) for name, folder in clients.items()}
    authority, sent, terrain_sent = [], False, False
    while now_ms() < start + (count - 1) * 100:
        t = now_ms() - start
        if t >= 600 and not sent:
            cmd = f"tp {MOVER} 15.5 131 8.5" if teleport else f"effect give {MOVER} levitation 5 3 true"
            server.commands(cmd)
            sent = True
        if kind == "new_terrain" and t >= 1700 and not terrain_sent:
            server.commands("forceload add 24000 24000 24031 24031")
            terrain_sent = True
        if t < 0:
            time.sleep(.03)
            continue
        offset = server.log.stat().st_size
        server.send([f"data get entity {MOVER} Pos"])
        _, hit = server.wait(offset, POSITION, 12)
        authority.append([now_ms(), float(hit[1]), float(hit[2])])
        time.sleep(.065)
    traces = {name: read_samples(queued[name], name) for name in clients}
    traces["server"] = authority
    pet.atomic(report, traces)
    axis = 1 if teleport else 2
    summary = {name: describe(trace, axis) for name, trace in traces.items()}
    if teleport:
        for name in clients:
            assert abs(traces[name][-1][1] - 15.5) < .15 and summary[name]["range_blocks"] >= 7.8, summary
    elif any(s["range_blocks"] < 12 for s in summary.values()):
        raise AssertionError(f"Continuous ascent not demonstrated by every stream: {summary}")
    else:
        summary["observer_vs_server"] = compare_ascent(traces[NAMES[0]], authority)
        summary["observer_vs_mover"] = compare_ascent(traces[NAMES[0]], traces[MOVER])
    if terrain_sent:
        until = time.monotonic() + 30
        while "EW_REMOTE_READY" not in server.commands("execute if loaded 24000 80 24000 run say EW_REMOTE_READY"):
            if time.monotonic() > until:
                raise TimeoutError("Remote terrain never loaded")
            time.sleep(.2)
        server.commands("forceload remove 24000 24000 24031 24031")
    tps = server.commands("forge tps")
    summary["forge_overall_mspt"] = float(re.search(r"Overall.*?Mean tick time:\s*([\d.]+)\s*ms", tps, re.I)[1])
    return summary


def build_observer(root, source, *, mod_id="peer_motion_qa", display_name="Peer Motion QA"):
    output = root / "observer-classes"
    output.mkdir()
    libs = RUNTIME / "libraries"
    prefix = list((libs / "net/minecraft/client").rglob("*-srg.jar"))
    prefix += list((libs / "net/minecraftforge/forge/1.20.1-47.4.28").glob("*-universal.jar"))
    if len(prefix) != 2:
        raise ValueError(f"Missing target runtime libraries: {prefix}")
    paths = prefix + sorted(libs.rglob("*.jar"), reverse=True)
    args = root / "observer-javac.args"
    args.write_text('-proc:none\n-encoding\nUTF-8\n--release\n17\n-classpath\n"' + ";".join(p.as_posix() for p in paths)
                    + '"\n-d\n"' + output.as_posix() + '"\n"' + source.as_posix() + '"\n', encoding="utf-8")
    with (root / "observer-build.log").open("wb") as log:
        subprocess.run([perf.JAVA.with_name("javac.exe"), "@" + str(args)], stdout=log, stderr=subprocess.STDOUT,
                       check=True, timeout=40, creationflags=subprocess.CREATE_NO_WINDOW)
    jar = root / (mod_id.replace("_", "-") + ".jar")
    with zipfile.ZipFile(jar, "w", zipfile.ZIP_DEFLATED) as bundle:
        bundle.writestr("pack.mcmeta", json.dumps({"pack": {"pack_format": 15, "description": "Local motion observation"}}))
        bundle.writestr("META-INF/mods.toml", 'modLoader="javafml"\nloaderVersion="[47,48)"\nlicense="All Rights Reserved"\n'
                        f'[[mods]]\nmodId="{mod_id}"\nversion="1"\ndisplayName="{display_name}"\n'
                        'displayTest="IGNORE_SERVER_VERSION"\ndescription="Local test client observer"\n')
        for path in output.rglob("*.class"):
            bundle.write(path, path.relative_to(output))
    return jar


def run_case(root, report, variant, old_jar, source, result, observer=None):
    folder = root / variant
    folder.mkdir()
    server_dir = folder / "server"
    hashes = perf.prepare(server_dir, variant, LIBRARIES, old_jar)
    shutil.copytree(source, server_dir / "world", ignore=shutil.ignore_patterns("session.lock"))
    assert not (server_dir / "world/region/r.46.46.mca").exists(), "Distant terrain already generated"
    props = (server_dir / "server.properties").read_text()
    endpoint = "127.0.0.1:" + re.search(r"server-port=(\d+)", props)[1]
    clients = {name: folder / name for name in NAMES}
    expected_clients = dict(hashes)
    if observer:
        expected_clients[observer.name] = perf.edges.checksum(observer)
    for name, instance in clients.items():
        installed = qa.prepare(instance, RUNTIME, variant, old_jar, None, name=name, endpoint=endpoint, observer=observer)
        if installed != expected_clients:
            raise ValueError(f"{name} mod set differs from the server")
    result["artifacts"] = hashes
    result["client_artifacts"] = expected_clients
    manifest = folder / "pair.json"
    pet.atomic(manifest, {"run_root": str(root), "minecraft": "1.20.1", "max_clients": 2, "server": endpoint,
                          "launches": [{"path": str(d / "launch.json"), "sha256": perf.edges.checksum(d / "launch.json")}
                                       for d in clients.values()]})
    procs = {}
    with perf.ForgeConsole(server_dir, report / (variant + "-server.log"), time.monotonic() + 250) as server:
        try:
            for name, instance in clients.items():
                with (report / f"{variant}-{name}-launch.log").open("wb") as log:
                    procs[name] = subprocess.Popen(["powershell.exe", "-NoProfile", "-File", str(LAUNCHER),
                        "-TargetVersion", "1.20.1", "-Loader", "Forge", "-Production", "-PreparedProductionLaunch",
                        str(instance / "launch.json"), "-MultiplayerTestManifest", str(manifest), "-AcceptancePlayer", name],
                        stdout=log, stderr=subprocess.STDOUT, creationflags=subprocess.CREATE_NO_WINDOW)
            for name, instance in clients.items():
                deadline = time.monotonic() + 100
                while not qa.client_action(instance, procs[name], {"action": "snapshot"}, timeout=100)["connected"]:
                    if time.monotonic() > deadline:
                        raise TimeoutError(f"{name} did not join")
                    time.sleep(.3)
            server.commands("forceload add 0 0 31 15", "gamemode adventure @a", "gamerule doMobSpawning false",
                            "fill 0 130 0 31 130 15 stone", "fill 0 131 0 31 155 15 air",
                            f"tp {NAMES[0]} 10.5 131 10.5", f"tp {MOVER} 7.5 131 8.5",
                            "scoreboard objectives add ew_edge dummy")
            assert server.count("@a") == 2
            time.sleep(2)
            phases = result["trials"] = {}
            for kind in ("calibration", "loaded", "new_terrain", "loaded_repeat"):
                phases[kind] = trial(server, clients, kind, report / f"{variant}-{kind}.json")
            assert server.count("@a") == 2
        finally:
            for name, proc in procs.items():
                if proc.poll() is None:
                    queue = clients[name] / "acceptance-queue"
                    pet.atomic(queue / f"{pet.next_sequence(queue):05d}.json", {"action": "stop"})
            for proc in procs.values():
                if proc.wait(timeout=55):
                    raise RuntimeError("Nonzero client exit")
    text = (report / (variant + "-server.log")).read_text(encoding="utf-8", errors="replace")
    assert all(text.count(name + " joined the game") == text.count(name + " left the game") == 1 for name in NAMES)
    result["overload_ms"] = [int(s) for s in re.findall(r"Running (\d+)ms or \d+ ticks behind", text)]
    result["passed"] = True


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run")
    parser.add_argument("release040", type=Path)
    parser.add_argument("world", type=Path)
    parser.add_argument("--reference-observer", type=Path, help="Run the no-Echo multiplayer and singleplayer controls using this Java source")
    args = parser.parse_args()
    if os.environ.get("COMPUTERNAME") != "FOXY-NODE" or not re.fullmatch(r"peer-\d{8}T\d{6}Z", args.run):
        raise ValueError("Fresh FOXY run required")
    root, report = perf.edges.GAMES / args.run, perf.edges.REPORTS / args.run
    root.mkdir()
    report.mkdir()
    result = {"run": args.run, "state": "running", "source_world": str(args.world), "cases": {}}
    with perf.edges.LOCK.open("x") as lock:
        try:
            lock.write(args.run)
            lock.flush()
            observer = build_observer(root, args.reference_observer) if args.reference_observer else None
            for variant in (("baseline",) if observer else ("release040", "branch", "release042")):
                result["phase"] = variant
                record = result["cases"][variant] = {}
                pet.atomic(report / "result.json", result)
                run_case(root, report, variant, args.release040, args.world, record, observer)
            if observer:
                result["phase"] = "singleplayer"
                pet.atomic(report / "result.json", result)
                integrated = root / "integrated"
                integrated.mkdir()
                single = result["singleplayer"] = {}
                qa.case(integrated, RUNTIME, "baseline", args.world, args.release040, report, single, observer)
                single["passed"] = True
            result["state"] = "passed"
        except Exception:
            result.update(state="failed", error=traceback.format_exc())
        finally:
            result["phase"] = "finished"
            pet.atomic(report / "result.json", result)
            lock.close()
            perf.edges.LOCK.unlink()
    return int(result["state"] != "passed")


if __name__ == "__main__":
    raise SystemExit(main())
