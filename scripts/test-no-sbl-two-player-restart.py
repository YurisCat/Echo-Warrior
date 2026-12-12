"""EW-284. Restore five bound heroes, two live clients, accessories and active relic timers."""
import argparse
import importlib
import json
import os
import re
import shutil
import subprocess
import sys
import time
import traceback
import uuid
from pathlib import Path
from types import SimpleNamespace

from acceptance_263 import Acceptance, PLAYERS, atomic, next_sequence, player_uuid
from acceptance_nbt import read_nbt

qa = importlib.import_module("test-no-sbl-player-reconnect")
HEROES = (
    ("roman_legionary", "owner", 0, "plate_armor", "EchoWarriorLegionCooldownEnd"),
    ("aztec_warrior", "guest", 1, "chainmail_armor", "EchoWarriorPursuitCooldownEnd"),
    ("egyptian_archer", "owner", 2, "spiked_armor", "EchoWarriorEgyptianArrowSwitchTime"),
    ("guandao_warrior", "guest", 0, "battle_worn_whetstone", "EchoWarriorGuandaoComboCooldownEnd"),
    ("japanese_samurai", "owner", 1, "plate_armor", "EchoWarriorSamuraiStabCooldownEnd"),
)


def ledger(case, deadlines):
    case.server(["save-all flush"])
    rows = case.saved_data("echo_bindings")["bindings"]
    if len(rows) != len(HEROES):
        raise AssertionError(f"Expected five rows, found {len(rows)}")
    result = {}
    for row in rows:
        stack = row["summoner_state"]["components"]
        slots = {s["slot"]: s["item"] for s in stack["minecraft:container"]}
        kind = slots[7]["id"].split(":")[1].removesuffix("_relic")
        _, role, mode, accessory, cooldown = next(h for h in HEROES if h[0] == kind)
        tag = slots[7]["components"]["minecraft:custom_data"]
        record = {"owner": row["controller_id"], "binding": row["summoner_id"], "entity": row["entity_id"],
                  "generation": row["generation"], "relic": tag["EchoWarriorRelicId"], "mode": tag["EchoWarriorActivityMode"],
                  "fuel": stack["minecraft:custom_data"]["EchoWarriorFuel"], "accessory": slots[0]["id"],
                  "deadline": tag[cooldown], "active": bool(row.get("active"))}
        if not (record["active"] and record["owner"] == player_uuid(PLAYERS[role]) and record["mode"] == mode
                and record["accessory"] == f"echo_warrior:{accessory}_accessory" and record["deadline"] == deadlines[kind]):
            raise AssertionError(f"Invalid mixed state for {kind}: {record}")
        result[kind] = record
    return result


def setup(case):
    case.server(["difficulty peaceful", "forceload add 1008 16 1055 63"])
    qa.server_marker(case, "execute if loaded 1032 64 40")
    case.server(["fill 1008 63 16 1055 63 63 stone", "tp @a 1032.5 64 40.5"])
    timer = int(re.search(r"time is (\d+)", case.server(["time query gametime"]))[1])
    deadlines = {}
    for slot, (kind, role, mode, accessory, field) in enumerate(HEROES):
        end = deadlines[kind] = timer + 6000 + slot * 150
        tag = (f'EchoWarriorTraitsInitialized:1b,EchoWarriorRelicId:"{uuid.uuid4()}",'
               f'EchoWarriorSkillLayoutVersion:2,EchoWarriorTraitMask:0,EchoWarriorActivityMode:0,'
               f'EchoWarriorEnabledSkills:31,{field}:{end}L')
        case.server([f'item replace entity {PLAYERS[role]} hotbar.{slot} with echo_warrior:test_echo_summoner'
                     '[minecraft:custom_data={EchoWarriorFuel:1000},minecraft:container=['
                     f'{{slot:0,item:{{id:"echo_warrior:{accessory}_accessory",count:1}}}},'
                     f'{{slot:7,item:{{id:"echo_warrior:{kind}_relic",count:1,components:'
                     '{"minecraft:custom_data":{' + tag + '}}}}]]'])
        case.menu_slot(slot, role)
        case.press(0, role)
        case.close(role)
        case.hero_set(slot + 1, role)
        if mode:
            case.menu_slot(slot, role)
            case.press(10 + mode, role)
            case.close(role)
        case.client_barrier(role)
    return deadlines


def verify_live(case, records):
    for role in PLAYERS:
        observed = sorted(e["type"] for e in case.hero_set(len(HEROES), role))
        assert observed == sorted(f"echo_warrior:{h[0]}_echo" for h in HEROES), (role, observed)
    for kind, row in records.items():
        selector = f'@e[type=echo_warrior:{kind}_echo,nbt={{SummonerUuid:"{row["binding"]}",ActivityMode:{row["mode"]}}}]'
        text = case.server(["scoreboard objectives add ew_mixed dummy",
                            f"execute store result score n ew_mixed if entity {selector}",
                            "scoreboard players get n ew_mixed"])
        if not re.search(r"\bn has 1 \[ew_mixed\]", text):
            raise AssertionError(f"Population/mode for {kind}: {text[-650:]}")


def phase(root, report, world, candidate, hashes, original, state):
    prefix = qa.PREFIX
    case = Acceptance(SimpleNamespace(root=root, prefix=prefix, phase="restart", attempt=1, loader="fabric",
                                      legacy_minecraft="26.1.2", target_minecraft="26.1.2", legacy_version="0.4.2"))
    phase_name = root.name
    owners = {r: qa.prepare_client(root, r, candidate, hashes) for r in PLAYERS}
    worker_args = [sys.executable, str(qa.SOURCES / qa.TEMPLATE / "scripts/pet-acceptance-server.py"),
                   "--source-runtime", str(qa.RUNTIME), "--root", str(case.server_root), "--echo-jar", str(candidate),
                   "--loader", "fabric", "--minecraft", "26.1.2", "--java", "D:/Tools-Terminal/EchoWarrior/jdk-25/bin/java.exe"]
    if world:
        worker_args.extend(["--world", str(world)])
    clients = {}
    with (report / (phase_name + "-worker.log")).open("w", encoding="utf-8") as stream:
        worker = subprocess.Popen(worker_args, stdout=stream, stderr=subprocess.STDOUT, creationflags=subprocess.CREATE_NO_WINDOW)
    try:
        until = time.monotonic() + 100
        while not (case.server_root / "acceptance-server-state.json").is_file() or case.server_state()["state"] != "ready":
            if worker.poll() is not None or time.monotonic() > until:
                raise RuntimeError("Mixed-state server not ready")
            time.sleep(.3)
        assert case.server_state()["artifacts"] == hashes
        for role in PLAYERS:
            clients[role] = qa.start_client(root, owners["owner"], owners["guest"], report / f"{phase_name}-{role}.log", role)
        case.joined()
        if not original:
            state["deadlines"] = setup(case)
        records = ledger(case, state["deadlines"])
        verify_live(case, records)
        now = int(re.search(r"time is (\d+)", case.server(["time query gametime"]))[1])
        assert all(end > now for end in state["deadlines"].values()), "Timers must still be active"
        state[phase_name] = {"records": records, "world_tick": now, "visible_to_each_client": len(HEROES)}
        if original:
            for kind, row in records.items():
                for key in row:
                    if row["mode"] == 0 and key in ("entity", "generation"):
                        continue
                    assert row[key] == original[kind][key], (kind, key, row, original[kind])
        case.stop_all()
        state[phase_name]["normal_shutdown"] = case.server_state()["normal_save"]
        return case.world, records
    finally:
        for role, proc in clients.items():
            if proc.poll() is None:
                queue = owners[role].parent / "acceptance-queue"
                atomic(queue / f"{next_sequence(queue):05d}.json", {"action": "stop"})
                proc.wait(timeout=50)
        if worker.poll() is None and case.control.is_dir():
            atomic(case.control / f"{next_sequence(case.control):05d}.json", {"commands": ["stop"]})
        worker.wait(timeout=70)
        if case.console.exists():
            shutil.copy2(case.console, report / f"{phase_name}-console.log")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run")
    parser.add_argument("--candidate-jar", required=True, type=Path)
    parser.add_argument("--sha256", required=True)
    args = parser.parse_args()
    if os.environ.get("COMPUTERNAME") != "FOXY-NODE" or not re.fullmatch(r"mixed-\d{8}T\d{6}Z", args.run):
        raise ValueError("Fresh FOXY run required")
    assert args.candidate_jar.name == qa.JAR and qa.digest(args.candidate_jar) == args.sha256
    hashes = {**qa.MODS, qa.JAR: args.sha256}
    root, report = qa.GAMES / args.run, qa.REPORTS / args.run
    root.mkdir()
    report.mkdir()
    state = {"run": args.run, "artifacts": hashes, "state": "running", "phase": "first"}
    atomic(report / "result.json", state)
    try:
        first, second = root / "first", root / "second"
        first.mkdir()
        world, records = phase(first, report, None, args.candidate_jar, hashes, None, state)
        state["phase"] = "second"
        atomic(report / "result.json", state)
        saved_tick = read_nbt(world / "level.dat")["Data"]["Time"]
        time.sleep(3)
        assert saved_tick == read_nbt(world / "level.dat")["Data"]["Time"]
        state["stopped_world_tick"] = saved_tick
        second.mkdir()
        phase(second, report, world, args.candidate_jar, hashes, records, state)
        state["state"] = "passed"
    except Exception:
        state.update(state="failed", error=traceback.format_exc())
    finally:
        state["phase"] = "finished"
        atomic(report / "result.json", state)
    return int(state["state"] != "passed")


if __name__ == "__main__":
    raise SystemExit(main())
