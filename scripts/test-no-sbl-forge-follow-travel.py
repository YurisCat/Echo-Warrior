"""FOXY packaged 1.20.1 sprint on ordinary terrain with zero or five player-summoned followers."""
import argparse
import importlib
import json
import math
import os
from pathlib import Path
import re
import shutil
import statistics
import subprocess
import time
import traceback

peer = importlib.import_module("test-no-sbl-forge-peer-motion")
qa, perf = peer.qa, peer.perf
PLAYER = "Echo1201Forge"
KINDS = ("roman_legionary", "aztec_warrior", "egyptian_archer", "guandao_warrior", "japanese_samurai")
# A dry, walkable strip found in a separate survey copy of the same seed.
X, START, END = 28061.5, 27910.5, 28102.5


def actors(snapshot):
    if not snapshot["connected"] or snapshot["player"] != PLAYER:
        raise ValueError("The expected real player is not connected")
    entities = snapshot["entities"]
    owner = next(e for e in entities if e["uuid"] == snapshot["uuid"])
    heroes = {}
    for e in entities:
        if e["type"].startswith("echo_warrior:") and e["type"].endswith("_echo"):
            heroes[e["uuid"]] = {"type": e["type"], "distance": round(math.dist(
                [e[k] for k in ("x", "y", "z")], [owner[k] for k in ("x", "y", "z")]), 2)}
    return {"z": owner["z"], "heroes": heroes}


def summon(server, act, count):
    for slot, kind in enumerate(KINDS[:count]):
        item = ('echo_warrior:test_echo_summoner{EchoWarriorFuel:1000,EchoWarriorContents:['
                f'{{Slot:7b,id:"echo_warrior:{kind}_relic",Count:1b,tag:'
                '{EchoWarriorTraitsInitialized:1b,EchoWarriorTraitMask:0,EchoWarriorActivityMode:0}}]}')
        server.commands(f"item replace entity {PLAYER} hotbar.{slot} with {item}")
        act("select", slot=slot)
        act("use")
        deadline = time.monotonic() + 8
        while "SummonerMenu" not in act("snapshot")["menu"]:
            if time.monotonic() > deadline:
                raise TimeoutError(f"{kind} summoner did not open")
        act("button", id=0)
        while len(actors(act("snapshot"))["heroes"]) != slot + 1:
            if time.monotonic() > deadline:
                raise TimeoutError(f"Missing summoned {kind}")
        act("close")
    snap = actors(act("snapshot"))
    expected = {f"echo_warrior:{k}_echo" for k in KINDS[:count]}
    if len(snap["heroes"]) != count or {h["type"] for h in snap["heroes"].values()} != expected:
        raise AssertionError(f"Incorrect initial hero set: {snap}")
    return snap["heroes"]


def leg(server, act, queue, seq, target, heroes, report):
    pet = qa.pet
    pet.atomic(queue / f"{seq}.json", {"target_z": target})
    end = queue / f"{seq}-result.json"
    samples = []
    start = time.monotonic()
    while not end.is_file():
        if time.monotonic() - start > 75:
            raise TimeoutError("Client did not finish its horizontal run")
        snap = actors(act("snapshot"))
        text = server.commands("forge tps")
        hit = re.search(r"Overall.*?Mean tick time:\s*([\d.]+)\s*ms.*?Mean TPS:\s*([\d.]+)", text, re.I)
        if not hit:
            raise ValueError(text[-500:])
        samples.append({"seconds": round(time.monotonic() - start, 2), "mspt": float(hit[1]), "tps": float(hit[2]), **snap})
        time.sleep(1.8)
    movement = json.loads(end.read_text())
    trace = {"movement": movement, "samples": samples}
    pet.atomic(report, trace)
    if movement["failure"] or abs(target - movement["end_z"]) >= 1 or movement["frames"] < 100:
        raise AssertionError(f"Failed to run to {target}: {movement['failure']}; last samples {samples[-1:]}")
    if len(samples) < 6 or any(abs(p[1] - X) > 2.5 for p in movement["positions"]):
        raise AssertionError("Insufficient samples or player left the intended track")
    time.sleep(2)
    arrival = actors(act("snapshot"))
    expected = set(heroes)
    stable = all(set(s["heroes"]) == expected for s in samples)
    distances = [h["distance"] for s in samples for h in s["heroes"].values()]
    return {"seconds": round(movement["seconds"], 2), "blocks": round(abs(movement["end_z"] - movement["start_z"]), 2),
            "samples": len(samples), "median_mspt": statistics.median(s["mspt"] for s in samples),
            "max_window_mspt": max(s["mspt"] for s in samples), "min_window_tps": min(s["tps"] for s in samples),
            "frame_ms": {str(p): round(movement[f"frame_p{p}_ms"], 2) for p in (50, 95, 99, 100)},
            "all_original_heroes_visible_every_sample": stable, "arrival_heroes": arrival["heroes"],
            "arrival_original_ids": set(arrival["heroes"]) == expected, "max_sampled_distance": max(distances, default=None),
            "median_sampled_distance": statistics.median(distances) if distances else None}


def run_case(root, report, name, world, driver, state):
    variant, count = name.split("-")
    count = int(count)
    folder = root / name
    folder.mkdir()
    server_dir, instance = folder / "server", folder / "client"
    artifacts = perf.prepare(server_dir, variant, peer.LIBRARIES, None)
    shutil.copytree(world, server_dir / "world", ignore=shutil.ignore_patterns("session.lock"))
    if (server_dir / "world/region/r.54.54.mca").exists():
        raise ValueError("Travel route already generated in the source world")
    endpoint = "127.0.0.1:" + re.search(r"server-port=(\d+)", (server_dir / "server.properties").read_text())[1]
    installed = qa.prepare(instance, peer.RUNTIME, variant, None, None, name=PLAYER, endpoint=endpoint)
    if installed != artifacts:
        raise ValueError("Client/server artifact sets differ")
    shutil.copy2(driver, instance / "mods" / driver.name)
    descriptor = instance / "launch.json"
    desc = json.loads(descriptor.read_text(encoding="utf-8"))
    desc["artifacts"][driver.name] = perf.edges.checksum(instance / "mods" / driver.name)
    qa.pet.atomic(descriptor, desc)
    queue = instance / "travel-queue"
    queue.mkdir()
    state["artifacts"] = artifacts
    with perf.ForgeConsole(server_dir, report / f"{name}-server.log", time.monotonic() + 310) as server:
        with (report / f"{name}-client.log").open("wb") as output:
            proc = subprocess.Popen(["powershell.exe", "-NoProfile", "-File", str(peer.LAUNCHER), "-TargetVersion", "1.20.1",
                                     "-Loader", "Forge", "-Production", "-PreparedProductionLaunch", str(descriptor)],
                                    stdout=output, stderr=subprocess.STDOUT, creationflags=subprocess.CREATE_NO_WINDOW)
        def act(action, **params):
            return qa.client_action(instance, proc, {"action": action, **params}, timeout=95 if action == "snapshot" else 12)
        try:
            deadline = time.monotonic() + 100
            while not act("snapshot")["connected"]:
                if time.monotonic() > deadline:
                    raise TimeoutError("Travel player failed to connect")
                time.sleep(.3)
            server.commands("gamerule doMobSpawning false", "weather clear 10000", "gamerule doWeatherCycle false",
                            "time set noon", "gamerule doDaylightCycle false", f"gamemode survival {PLAYER}",
                            f"effect give {PLAYER} saturation 300 0 true", f"effect give {PLAYER} resistance 300 4 true",
                            f"tp {PLAYER} {X} 75 {START} 0 0")
            time.sleep(3)
            state["heroes"] = summon(server, act, count)
            time.sleep(6)
            if "EW_END_COLD" not in server.commands(f"execute unless loaded {int(X)} 65 {int(END)} run say EW_END_COLD"):
                raise AssertionError("Destination already loaded before outbound run")
            state["fresh"] = leg(server, act, queue, 1, END, state["heroes"], report / f"{name}-fresh.json")
            state["return"] = leg(server, act, queue, 2, START, state["heroes"], report / f"{name}-return.json")
            for k in ("fresh", "return"):
                if not state[k]["arrival_original_ids"] or not state[k]["all_original_heroes_visible_every_sample"]:
                    raise AssertionError(f"Hero identity or visibility changed during {k}")
        finally:
            if proc.poll() is None:
                act("stop")
            if proc.wait(timeout=55):
                raise RuntimeError("Travel client did not exit normally")
    text = (report / f"{name}-server.log").read_text(encoding="utf-8")
    state["overload_warnings"] = [s for s in text.splitlines() if "Can't keep up!" in s]
    if text.count(PLAYER + " joined the game") != 1 or text.count(PLAYER + " left the game") != 1:
        raise AssertionError("Unexpected client reconnect or missing departure")
    state["passed"] = True


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run")
    parser.add_argument("world", type=Path)
    parser.add_argument("driver", type=Path)
    parser.add_argument("--cases", nargs="+", choices=["branch-0", "branch-1", "branch-5", "release042-0", "release042-5"],
                        default=["branch-5", "release042-0", "release042-5", "branch-0"])
    args = parser.parse_args()
    if os.environ.get("COMPUTERNAME") != "FOXY-NODE" or not re.fullmatch(r"travel-\d{8}T\d{6}Z", args.run):
        raise ValueError("A fresh FOXY travel run is required")
    root, report = perf.edges.GAMES / args.run, perf.edges.REPORTS / args.run
    root.mkdir()
    report.mkdir()
    result = {"run": args.run, "world": str(args.world), "state": "running", "cases": {}}
    with perf.edges.LOCK.open("x") as lease:
        try:
            lease.write(args.run)
            lease.flush()
            driver = peer.build_observer(root, args.driver, mod_id="follow_travel_qa", display_name="follow_travel_qa")
            result["driver_sha256"] = perf.edges.checksum(driver)
            for name in args.cases:
                result["phase"] = name
                state = result["cases"][name] = {}
                qa.pet.atomic(report / "result.json", result)
                run_case(root, report, name, args.world, driver, state)
            result["state"] = "passed"
        except Exception:
            result.update(state="failed", error=traceback.format_exc())
        finally:
            result["phase"] = "finished"
            qa.pet.atomic(report / "result.json", result)
            lease.close()
            perf.edges.LOCK.unlink()
    return int(result["state"] != "passed")


if __name__ == "__main__":
    raise SystemExit(main())
