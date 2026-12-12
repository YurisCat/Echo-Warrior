"""Run the three-mode 26.1.2 Fabric regression on FOXY's interactive desktop."""

import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import time
import traceback
from types import SimpleNamespace

from acceptance_263 import Acceptance, atomic, next_sequence, player_uuid
from acceptance_nbt import read_nbt


GAMES = Path("D:/Games-Terminal/EchoWarrior")
REPORTS = Path("D:/Artifacts-Terminal/Reports/EchoWarrior")
SOURCES = Path("D:/Workspace-Terminal/EchoWarrior")
TEMPLATE = "pet-acceptance-no-sbl-repeat-candidate-20261211T052827Z"
RUNTIME = GAMES / "pet-main-20261211T044522Z-70696/fabric"
JAR = "echo-warrior-fabric-26.1.2-0.4.2.jar"
MODS = {
    JAR: "a73e04a64c486a4007143ca6c480de0dbacd3b1b1f6f86a2271ef4e51607f6c5",
    "fabric-api-0.155.2+26.1.2.jar": "7196f2d8700cf906676db98cc13cd4b98267c4ca4ba3e8c516e62070b21a5a3a",
    "geckolib-fabric-26.1.2-5.5.2.jar": "3572efb3eb8aa199a323fca78398fdf84012babaece49da340de11d40f3aace5",
}
HEROES = ("roman_legionary", "aztec_warrior", "egyptian_archer")
PREFIX = "reconnect"
OWNER = "EchoPetOwner"


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def prepare_client(root, role, candidate, artifacts, suffix=""):
    source = GAMES / TEMPLATE / f"restart-fabric-{role}"
    target = root / f"{PREFIX}-{role}{suffix}"
    target.mkdir()
    desc = json.loads((source / "launch.json").read_text(encoding="utf-8-sig"))
    original = Path(desc["argument_file"])
    if digest(original) != desc["argument_sha256"].lower() or desc["artifacts"] != MODS:
        raise ValueError("Unexpected prepared client or artifact set")
    args = original.read_text(encoding="utf-8")
    for old, new in ((str(source).replace("\\", "\\\\"), str(target).replace("\\", "\\\\")),
                     (str(source), str(target)), (source.as_posix(), target.as_posix())):
        args = args.replace(old, new)
    if target.name not in args or desc["multiplayer_server"] != "127.0.0.1:25671":
        raise ValueError("Client must use its own game directory and the fixture's loopback server")
    queue = target / "acceptance-queue"
    queue.mkdir()
    (target / "mods").mkdir()
    for name, wanted in artifacts.items():
        copy = target / "mods" / name
        shutil.copy2(candidate if name == JAR else source / "mods" / name, copy)
        if digest(copy) != wanted:
            raise ValueError(f"Client mod changed: {name}")
    shutil.copy2(source / "options.txt", target / "options.txt")
    argfile = target / "client-arguments.txt"
    argfile.write_text(args, encoding="utf-8")
    desc.update(artifacts=artifacts, argument_file=str(argfile), argument_sha256=digest(argfile),
                run_directory=str(target), acceptance_queue=str(queue))
    out = target / "launch.json"
    atomic(out, desc)
    return out


def start_client(root, owner, guest, log, role="owner"):
    pair = owner.parent / "pair.json"
    atomic(pair, {"run_root": str(root), "minecraft": "26.1.2", "server": "127.0.0.1:25671",
                  "max_clients": 2, "launches": [{"path": str(p), "sha256": digest(p)} for p in (owner, guest)]})
    atomic(root / (PREFIX + "-clients.json"), {"owner": owner.parent.name, "guest": guest.parent.name})
    with log.open("w", encoding="utf-8") as stream:
        return subprocess.Popen(
            ["powershell.exe", "-NoProfile", "-File", str(SOURCES / TEMPLATE / "scripts/run-test-client.ps1"),
             "-TargetVersion", "Current", "-Loader", "Fabric", "-Production", "-PreparedProductionLaunch",
             str(owner if role == "owner" else guest), "-MultiplayerTestManifest", str(pair),
             "-AcceptancePlayer", OWNER if role == "owner" else "EchoPetGuest"],
            stdout=stream, stderr=subprocess.STDOUT, creationflags=subprocess.CREATE_NO_WINDOW)


def join(case, proc):
    until = time.monotonic() + 100
    while time.monotonic() < until:
        if proc.poll() is not None:
            raise RuntimeError(f"Client launcher exited {proc.returncode} before join")
        if (f"{OWNER} joined the game" in case.console.read_text(encoding="utf-8")
                and case.server([f"execute if entity @a[name={OWNER}] run say EW_OWNER_CONNECTED"]).find("EW_OWNER_CONNECTED") >= 0):
            state = case.client("owner", {"action": "snapshot"}, timeout=40)
            if state.get("connected") and state.get("player") == OWNER and state.get("uuid") == player_uuid(OWNER):
                return state
        time.sleep(.3)
    raise TimeoutError("Expected owner did not join")


def observe(case):
    observations = {}
    for mode, kind in enumerate(HEROES):
        selector = f"@e[type=echo_warrior:{kind}_echo"
        text = case.server([
            f"execute store result score total ew_rejoin if entity {selector}]",
            f"execute store result score near ew_rejoin if entity {selector},x=1032,y=64,z=40,distance=..30,nbt={{ActivityMode:{mode}}}]",
            "scoreboard players get total ew_rejoin", "scoreboard players get near ew_rejoin"])
        observations[kind] = {key: int(re.search(rf"{key} has (\d+) \[ew_rejoin\]", text)[1])
                              for key in ("total", "near")}
    return observations


def ledger(case):
    case.server(["save-all flush"])
    rows = case.saved_data("echo_bindings")["bindings"]
    out = {}
    for row in rows:
        relic = next(e["item"] for e in row["summoner_state"]["components"]["minecraft:container"] if e["slot"] == 7)
        tag = relic["components"]["minecraft:custom_data"]
        out[relic["id"]] = {"binding": row["summoner_id"], "controller": row["controller_id"],
                            "active": bool(row.get("active", False)), "mode": tag["EchoWarriorActivityMode"],
                            "fuel": row["summoner_state"]["components"]["minecraft:custom_data"]["EchoWarriorFuel"],
                            "trait_mask": tag["EchoWarriorTraitMask"],
                            "relic": tag["EchoWarriorRelicId"], "generation": row["generation"],
                            "entity": row.get("entity_id")}
    if len(rows) != 3 or len(out) != 3:
        raise AssertionError("Expected precisely three player-created bindings")
    return out


def setup(case):
    case.server(["difficulty peaceful", "forceload add 1008 16 1055 63", "scoreboard objectives add ew_rejoin dummy"])
    until = time.monotonic() + 15
    while "EW_ARENA_READY" not in case.server(["execute if loaded 1032 64 40 run say EW_ARENA_READY"]):
        if time.monotonic() > until:
            raise TimeoutError("Arena load")
        time.sleep(.3)
    case.server(["fill 1008 63 16 1055 63 63 stone", f"tp {OWNER} 1032.5 64 40.5",
                 'summon armor_stand 1032 64 40 {Tags:["ew_rejoin_marker"],NoGravity:1b}'])
    for mode, kind in enumerate(HEROES):
        case.server([f"item replace entity {OWNER} hotbar.{mode} with echo_warrior:test_echo_summoner"
                     '[minecraft:custom_data={EchoWarriorFuel:1000},minecraft:container='
                     f'[{{slot:7,item:{{id:"echo_warrior:{kind}_relic",count:1}}}}]]'])
        case.menu_slot(mode)
        case.press(0)
        case.hero_set(mode + 1)
        case.close()
        if mode:
            case.menu_slot(mode)
            case.press(10 + mode)
            case.close()
    case.client_barrier("owner")
    before = observe(case)
    if any(v != {"total": 1, "near": 1} for v in before.values()):
        raise AssertionError(f"Invalid menu setup: {before}")
    return before


def server_marker(case, condition, seconds=25):
    until = time.monotonic() + seconds
    while "EW_TRAVEL_READY" not in case.server([f"{condition} run say EW_TRAVEL_READY"]):
        if time.monotonic() >= until:
            raise TimeoutError(condition)
        time.sleep(.3)


def travel_counts(case):
    counts = {}
    for mode, kind in enumerate(HEROES):
        selector = f"@e[type=echo_warrior:{kind}_echo"
        commands = [f"execute store result score total ew_rejoin if entity {selector}]"]
        for key, dim, pos in (("home", "overworld", "1032 64 40"), ("away", "the_nether", "40 64 40")):
            commands.append(f"execute in minecraft:{dim} positioned {pos} store result score {key} ew_rejoin "
                            f"if entity {selector},distance=..32,nbt={{ActivityMode:{mode}}}]")
        keys = ("total", "home", "away")
        text = case.server(commands + [f"scoreboard players get {key} ew_rejoin" for key in keys])
        counts[kind] = [int(re.search(rf"{key} has (\d+) \[ew_rejoin\]", text)[1]) for key in keys]
    return counts


def recovery(case, kind, slot, before):
    key = f"echo_warrior:{kind}_relic"
    stages = []
    for _ in range(2):
        case.menu_slot(slot)
        case.press(0)
        case.close()
        case.client_barrier("owner")
        row = ledger(case)[key]
        inventory = read_nbt(case.world / "players/data" / (player_uuid(OWNER) + ".dat"))["Inventory"]
        stack = next(item for item in inventory if item.get("Slot") == slot)
        physical = stack["components"]["minecraft:custom_data"]
        stages.append({"ledger": row, "count": travel_counts(case)[kind],
                       "physical_id": physical["EchoWarriorSummonerId"], "physical_fuel": physical["EchoWarriorFuel"]})
    released, summoned = stages
    cost = 85 if before["trait_mask"] & 2 else 100
    stable = all(s["physical_id"] == before["binding"] and s["physical_fuel"] == s["ledger"]["fuel"]
                 and all(s["ledger"][k] == before[k] for k in ("binding", "controller", "relic", "mode", "trait_mask"))
                 for s in stages)
    passed = (stable and not released["ledger"]["active"] and released["ledger"]["entity"] is None
              and released["count"] == [0, 0, 0] and released["ledger"]["fuel"] == before["fuel"]
              and summoned["ledger"]["active"] and summoned["ledger"]["entity"] not in (None, before["entity"])
              and summoned["count"] == [1, 1, 0] and summoned["ledger"]["fuel"] == before["fuel"] - cost)
    return {"passed": passed, "expected_summon_cost": cost, "dismiss": released, "summon": summoned}


def online_travel(case, before, status, phase):
    phase("online-cross-dimension")
    case.server(["execute in minecraft:the_nether run forceload add 16 16 63 63"])
    server_marker(case, "execute in minecraft:the_nether if loaded 40 64 40")
    case.server(["execute in minecraft:the_nether run fill 24 63 24 56 63 56 stone",
                 "execute in minecraft:the_nether run fill 24 64 24 56 72 56 air",
                 f"execute in minecraft:the_nether run tp {OWNER} 40.5 64 40.5"])
    case.wait(lambda snap: "minecraft:the_nether]" in snap.get("dimension", ""))
    time.sleep(2)
    away = status["owner_in_nether_home_still_loaded"] = travel_counts(case)
    phase("unload-with-owner-in-nether")
    case.server(["forceload remove 1008 16 1055 63"])
    server_marker(case, "execute in minecraft:overworld unless loaded 1032 64 40", seconds=35)
    case.server([f"execute in minecraft:overworld run tp {OWNER} 1032.5 64 40.5"])
    case.wait(lambda snap: "minecraft:overworld]" in snap.get("dimension", ""))
    server_marker(case, "execute in minecraft:overworld positioned 1032 64 40 if entity @e[type=armor_stand,tag=ew_rejoin_marker,distance=..5]")
    returns = []
    for _ in range(3):
        time.sleep(1)
        returns.append(travel_counts(case))
    status["owner_returned"] = returns
    status["counts_order"] = ["all_loaded_dimensions", "near_overworld_anchor_in_mode", "near_nether_arrival_in_mode"]
    after = status["bindings_after_travel"] = ledger(case)
    checks = status["checks"] = {}
    for i, kind in enumerate(HEROES):
        key = f"echo_warrior:{kind}_relic"
        checks[f"{kind}_while_away"] = away[kind] == ([1, 0, 1] if i == 0 else [1, 1, 0])
        checks[f"{kind}_return"] = all(s[kind] == [1, 1, 0] for s in returns)
        checks[f"{kind}_binding_and_fuel"] = all(before[key][k] == after[key][k] for k in
                                                ("active", "controller", "mode", "fuel", "trait_mask", "binding", "relic"))
    phase("original-summoner-recovery")
    status["menu_recovery"] = {}
    for i, kind in enumerate(HEROES[1:], 1):
        result = recovery(case, kind, i, after[f"echo_warrior:{kind}_relic"])
        status["menu_recovery"][kind] = result
        checks[f"{kind}_menu"] = result["passed"]
    status["final_counts"] = travel_counts(case)
    checks["final_no_duplicates"] = all(row == [1, 1, 0] for row in status["final_counts"].values())
    status["state"] = "passed" if all(checks.values()) else "gameplay-failed"


def run(run_id, travel=False, candidate=None, sha256=None):
    candidate = candidate or GAMES / TEMPLATE / "restart-fabric-owner/mods" / JAR
    artifacts = dict(MODS)
    artifacts[JAR] = sha256 or MODS[JAR]
    if candidate.name != JAR or digest(candidate) != artifacts[JAR]:
        raise ValueError("Unexpected candidate name or SHA-256")
    root, report = GAMES / run_id, REPORTS / run_id
    root.mkdir()
    report.mkdir()
    started = time.monotonic()
    status = {"state": "running", "run": run_id, "artifacts": artifacts}

    def phase(name):
        status["phase"] = name
        status["seconds"] = round(time.monotonic() - started, 1)
        atomic(report / "result.json", status)

    worker = client = None
    owner = None
    case = Acceptance(SimpleNamespace(root=root, prefix=PREFIX, phase="three-modes", attempt=1,
                                      loader="fabric", legacy_minecraft="26.1.2", legacy_version="0.4.2",
                                      target_minecraft="26.1.2"))
    try:
        phase("prepare")
        owner = prepare_client(root, "owner", candidate, artifacts)
        guest = prepare_client(root, "guest", candidate, artifacts)  # Only owner starts.
        with (report / "server-worker.log").open("w", encoding="utf-8") as stream:
            worker = subprocess.Popen([sys.executable, str(SOURCES / TEMPLATE / "scripts/pet-acceptance-server.py"),
                                       "--source-runtime", str(RUNTIME), "--root", str(case.server_root),
                                       "--echo-jar", str(candidate), "--loader", "fabric", "--minecraft", "26.1.2",
                                       "--java", "D:/Tools-Terminal/EchoWarrior/jdk-25/bin/java.exe"],
                                      stdout=stream, stderr=subprocess.STDOUT, creationflags=subprocess.CREATE_NO_WINDOW)
        until = time.monotonic() + 100
        while not (case.server_root / "acceptance-server-state.json").is_file() or case.server_state()["state"] != "ready":
            if worker.poll() is not None or time.monotonic() > until:
                raise RuntimeError("Server not ready")
            time.sleep(.3)
        if case.server_state()["artifacts"] != artifacts:
            raise ValueError("Wrong server artifact set")
        phase("first-login")
        client = start_client(root, owner, guest, report / "first-launch.log")
        join(case, client)
        phase("summoner-menus")
        status["before_travel" if travel else "before_logout"] = setup(case)
        before = status["bindings_before"] = ledger(case)
        if travel:
            online_travel(case, before, status, phase)
            return status["state"] == "passed"
        phase("logout")
        case.client("owner", {"action": "stop"})
        if client.wait(timeout=50) != 0:
            raise RuntimeError("First client did not exit cleanly")
        if "EW_OWNER_OFFLINE" not in case.server([f"execute unless entity @a[name={OWNER}] run say EW_OWNER_OFFLINE"]):
            raise AssertionError("Owner still online")
        status["offline_still_loaded"] = observe(case)
        phase("unload-with-owner-offline")
        case.server(["forceload remove 1008 16 1055 63"])
        until = time.monotonic() + 35
        while "EW_AREA_UNLOADED" not in case.server(["execute unless loaded 1032 64 40 run say EW_AREA_UNLOADED"]):
            if time.monotonic() > until:
                raise TimeoutError("Player's arena was never unloaded")
            time.sleep(.4)
        phase("second-login")
        owner = prepare_client(root, "owner", candidate, artifacts, "-second")
        client = start_client(root, owner, guest, report / "second-launch.log")
        second = join(case, client)
        status["returning_player"] = second["uuid"]
        until = time.monotonic() + 18
        while "EW_RELOADED" not in case.server(["execute if entity @e[type=armor_stand,tag=ew_rejoin_marker] run say EW_RELOADED"]):
            if time.monotonic() > until:
                raise TimeoutError("World did not restore the vanilla reference")
            time.sleep(.3)
        observations = []
        for _ in range(3):
            time.sleep(1)
            observations.append(observe(case))
        status["after_rejoin"] = observations
        status["client_visible_heroes"] = [e["type"] for e in case.heroes(case.snapshot())]
        after = status["bindings_after"] = ledger(case)
        for mode, kind in enumerate(HEROES):
            key = f"echo_warrior:{kind}_relic"
            fields = ("binding", "relic", "mode", "controller", "active", "fuel", "trait_mask")
            for field in (fields + ("entity", "generation") if mode else fields):
                if before[key][field] != after[key][field]:
                    raise AssertionError(f"{key}: changed {field}")
            if after[key]["mode"] != mode or after[key]["controller"] != player_uuid(OWNER) or not after[key]["active"]:
                raise AssertionError(f"{key}: invalid binding after reconnect")
        status["checks"] = {kind: all(sample[kind] == {"near": 1, "total": 1} for sample in observations)
                            for kind in HEROES}
        status["state"] = "passed" if all(status["checks"].values()) else "gameplay-failed"
    except Exception:
        status.update(state="fixture-error", error=traceback.format_exc())
    finally:
        try:
            if client and client.poll() is None:
                q = owner.parent / "acceptance-queue"
                atomic(q / f"{next_sequence(q):05d}.json", {"action": "stop"})
                if client.wait(timeout=45) != 0:
                    raise RuntimeError("Client cleanup failed")
        finally:
            if worker and worker.poll() is None:
                control = case.control
                if control.is_dir():
                    atomic(control / f"{next_sequence(control):05d}.json", {"commands": ["stop"]})
                worker.wait(timeout=60)
            if (case.server_root / "acceptance-server-state.json").exists():
                status["normal_server_save"] = case.server_state().get("normal_save", False)
            if case.console.is_file():
                shutil.copy2(case.console, report / "server-console.log")
            phase("finished")
            if status["state"] in ("passed", "gameplay-failed") and not status.get("normal_server_save"):
                raise RuntimeError("Missing normal server shutdown evidence")
    return status["state"] == "passed" and status.get("normal_server_save")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run_id")
    parser.add_argument("--candidate-jar", type=Path)
    parser.add_argument("--sha256", help="expected SHA-256 of the candidate JAR")
    parser.add_argument("--online-travel", action="store_true", help="test dimension travel and original summoner recovery in one login")
    args = parser.parse_args()
    if bool(args.candidate_jar) != bool(args.sha256):
        parser.error("--candidate-jar and --sha256 must be supplied together")
    if os.environ.get("COMPUTERNAME") != "FOXY-NODE" or not re.fullmatch(r"rejoin-\d{8}T\d{6}Z", args.run_id):
        raise SystemExit("Requires FOXY-NODE and a fresh rejoin-YYYYMMDDTHHMMSSZ ID")
    sys.exit(0 if run(args.run_id, args.online_travel, args.candidate_jar, args.sha256) else 1)
