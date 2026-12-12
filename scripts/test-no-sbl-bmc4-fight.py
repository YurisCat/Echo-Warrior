"""Two packaged Forge clients fight BMC4 monsters on a loopback-only FOXY dedicated server."""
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
NAMES = peer.NAMES
RUNTIME = perf.edges.GAMES / "pet-acceptance-final4-20261027T114538Z/runtime"
LIBRARIES = perf.edges.GAMES / "20261208T074500Z-edge-ewm-client/server/libraries"
PROFILE = "1.20.1-forge-47.4.20"
KINDS = ("roman_legionary", "egyptian_archer", "aztec_warrior", "guandao_warrior")
ENEMIES = ("minecraft:husk", "minecraft:vindicator", "cataclysm:deepling", "mowziesmobs:foliaath")


class PackServer(perf.ForgeConsole):
    version = "1.20.1-47.4.20"
    heap_mib = 5632
    startup_timeout = 540
    command_timeout = 75


def install(source, instance):
    if len(list((source / "mods").glob("*.jar"))) < 200:
        raise ValueError(f"Incomplete BMC4 pack at {source}")
    for item in source.iterdir():
        if item.name == "mods":
            for jar in item.glob("*.jar"):
                if jar.name == "geckolib-forge-1.20.1-4.8.3.jar":
                    continue
                if jar.name.lower().startswith(("geckolib", "smartbrainlib", "echo-warrior")):
                    raise ValueError(f"Unexpected dependency: {jar.name}")
                os.link(jar, instance / "mods" / jar.name)
        elif item.is_dir() and item.name not in {"logs", "saves", "crash-reports"}:
            shutil.copytree(item, instance / item.name)
        elif item.is_file() and item.suffix in {".txt", ".json"} and not (instance / item.name).exists():
            shutil.copyfile(item, instance / item.name)
    return {jar.name: perf.edges.checksum(jar) for jar in (instance / "mods").glob("*.jar")}


def hero_ids(snap):
    return {e["uuid"] for e in snap["entities"] if e["type"].startswith("echo_warrior:") and e["type"].endswith("_echo")}


def summon(server, act, name, kind, slot):
    item = ('echo_warrior:test_echo_summoner{EchoWarriorFuel:1000,EchoWarriorContents:['
            f'{{Slot:7b,id:"echo_warrior:{kind}_relic",Count:1b,tag:'
            '{EchoWarriorTraitsInitialized:1b,EchoWarriorTraitMask:0,EchoWarriorActivityMode:0}}]}')
    server.commands(f"item replace entity {name} hotbar.{slot} with {item}")
    act(name, "select", slot=slot)
    act(name, "use")
    until = time.monotonic() + 15
    while "SummonerMenu" not in act(name, "snapshot")["menu"]:
        if time.monotonic() > until:
            raise TimeoutError(kind)
    act(name, "button", id=0)
    while not any(e["type"] == f"echo_warrior:{kind}_echo" for e in act(name, "snapshot")["entities"]):
        if time.monotonic() > until:
            raise TimeoutError(f"Missing {kind}")
    act(name, "close")


def stat(server, name, objective):
    return server.score(f"scoreboard players set value ew_edge 0",
                        f"execute if score {name} {objective} matches 0.. run scoreboard players operation value ew_edge = {name} {objective}")


def duel(server, act):
    server.commands("execute if entity @e[tag=ew_fight] run kill @e[tag=ew_fight]",
                    "effect give @a instant_health 1 4 true",
                    f"tp {NAMES[0]} 8.5 221 8.5", f"tp {NAMES[1]} 10.5 221 8.5")
    time.sleep(.8)
    before = {n: stat(server, n, "ew_hits") for n in NAMES}
    ids = {n: act(n, "snapshot")["uuid"] for n in NAMES}
    for n, other in (NAMES, NAMES[::-1]):
        act(n, "attack", uuid=ids[other])
        time.sleep(.65)
    after = {n: stat(server, n, "ew_hits") - before[n] for n in NAMES}
    return {"damage_stat_tenths": after, "online": server.count("@a"),
            "visible_heroes": {n: sorted(hero_ids(act(n, "snapshot"))) for n in NAMES}}


def fight(server, act, expected, result):
    server.commands("execute if entity @e[tag=ew_fight] run kill @e[tag=ew_fight]", *(f"tp {n} {x}.5 221 8.5" for n, x in zip(NAMES, (7, 12))),
                    "effect give @a instant_health 1 4 true")
    for name in NAMES:
        act(name, "select", slot=8)
    before = {n: stat(server, n, "ew_hits") for n in NAMES}
    spawn = []
    for i in range(16):
        kind = ENEMIES[i % len(ENEMIES)]
        x, z = (7, 12)[i // 4 % 2] + (i % 2), (10, 7, 5, 11)[i % 4]
        spawn.append(f'summon {kind} {x}.5 221 {z}.5 {{Tags:["ew_fight"],PersistenceRequired:1b}}')
    server.commands(*spawn)
    result["starting_entities"] = server.count("@e[tag=ew_fight]")
    if result["starting_entities"] != 16:
        raise ValueError(result)
    result["samples"] = samples = []
    seen_attackers = set()
    target_types_hit = set()
    observed_dead = set()
    start = time.monotonic()
    next_window = start + 5.2
    while time.monotonic() - start < 28:
        for name in NAMES:
            snap = act(name, "snapshot")
            if not snap["connected"] or snap["player"] != name:
                raise AssertionError(f"Lost {name}")
            observed_dead.update(e["uuid"] for e in snap["entities"] if e["uuid"] in expected and e["health"] <= 0)
            player = next(e for e in snap["entities"] if e["uuid"] == snap["uuid"])
            nearby = [(math.dist([player[k] for k in ("x", "y", "z")], [e[k] for k in ("x", "y", "z")]), e)
                      for e in snap["entities"] if e["type"] in ENEMIES and e["health"] > 0]
            if nearby:
                distance, target = min(nearby, key=lambda pair: pair[0])
                if distance <= 3.65:
                    try:
                        act(name, "attack", uuid=target["uuid"])
                        target_types_hit.add(target["type"])
                    except RuntimeError as error:
                        if "Target not visible to this client" not in str(error):
                            raise
        if expected:
            # Observe the server's last attacker on third-party mobs while it is still recorded.
            for kind in (ENEMIES[2], ENEMIES[3]):
                text = server.commands(f"execute as @e[type={kind},tag=ew_fight] on attacker "
                                       "if entity @s[tag=ew_hero] run say EW_HERO_HIT")
                if "EW_HERO_HIT" in text:
                    seen_attackers.add(kind)
        if time.monotonic() >= next_window:
            tps = server.commands("forge tps")
            hit = re.search(r"Overall.*?Mean tick time:\s*([\d.]+)\s*ms.*?Mean TPS:\s*([\d.]+)", tps, re.I)
            if not hit:
                raise ValueError(tps[-1200:])
            samples.append({"elapsed_s": round(time.monotonic() - start, 2), "mspt": float(hit[1]),
                            "tps": float(hit[2]), "remaining": server.count("@e[tag=ew_fight]")})
            next_window = time.monotonic() + 5.1
        time.sleep(.35)
    result.update(damage_stat_tenths={n: stat(server, n, "ew_hits") - before[n] for n in NAMES},
                  client_attack_target_types=sorted(target_types_hit), mod_mobs_hit_by_heroes=sorted(seen_attackers),
                  remaining=server.count("@e[tag=ew_fight]"), original_heroes=sorted(expected),
                  observed_dead_heroes=sorted(observed_dead),
                  heroes_visible={n: sorted(hero_ids(act(n, "snapshot"))) for n in NAMES})
    if len(samples) < 3 or min(result["damage_stat_tenths"].values()) <= 0 or server.count("@a") != 2:
        raise AssertionError("Both real players must fight throughout and yield at least three tick samples")
    if result["remaining"] >= 16 or (expected and not seen_attackers):
        raise AssertionError("No kill or no verified hero attack on a modded mob")
    if any(set(ids) != expected - observed_dead for ids in result["heroes_visible"].values()):
        raise AssertionError("Hero identity or visibility changed")
    result["median_window_mspt"] = statistics.median(s["mspt"] for s in samples)


def run(root, report, cache, result, save):
    folder = root / "server"
    base = perf.prepare(folder, "branch", LIBRARIES, None)
    result.update(branch_artifacts=base, server_mods=len(install(cache / "server", folder)))
    props = folder / "server.properties"
    config = props.read_text().replace("difficulty=peaceful", "difficulty=normal").replace("spawn-monsters=false", "spawn-monsters=true")
    props.write_text(config + "spawn-protection=0\nmax-tick-time=180000\n")
    endpoint = "127.0.0.1:" + re.search(r"server-port=(\d+)", config)[1]
    clients, procs = {}, {}
    for name in NAMES:
        instance = clients[name] = root / name
        qa.prepare(instance, RUNTIME, "branch", None, None, name=name, endpoint=endpoint, profile=PROFILE, heap_mib=5632,
                   extra_jvm_args=("-Djava.util.concurrent.ForkJoinPool.common.parallelism=1",))
        mods = install(cache / "client", instance)
        # Match a returning player who has dismissed both first-launch dialogs.
        welcome = instance / "config/bclib/client.json"
        settings = json.loads(welcome.read_text(encoding="utf-8"))
        settings["version"]["didShowWelcome [default: false]"] = True
        qa.pet.atomic(welcome, settings)
        warning = instance / "config/memorysettings.json"
        settings = json.loads(warning.read_text(encoding="utf-8"))
        settings["disableWarnings"]["disableWarnings"] = True
        qa.pet.atomic(warning, settings)
        desc = json.loads((instance / "launch.json").read_text())
        desc["artifacts"] = mods
        qa.pet.atomic(instance / "launch.json", desc)
        result["client_mods"] = len(mods)
    manifest = root / "pair.json"
    qa.pet.atomic(manifest, {"run_root": str(root), "minecraft": "1.20.1", "max_clients": 2, "server": endpoint,
                            "launches": [{"path": str(d / "launch.json"), "sha256": perf.edges.checksum(d / "launch.json")}
                                         for d in clients.values()]})
    result["phase"] = "server startup"
    save()
    with PackServer(folder, report / "server.log", time.monotonic() + 1600) as server:
        try:
            result["phase"] = "client login"
            save()
            for name, instance in clients.items():
                with (report / f"{name}-launcher.log").open("wb") as log:
                    procs[name] = subprocess.Popen(["powershell.exe", "-NoProfile", "-File", str(peer.LAUNCHER),
                        "-TargetVersion", "1.20.1", "-Loader", "Forge", "-Production", "-PreparedProductionLaunch",
                        str(instance / "launch.json"), "-MultiplayerTestManifest", str(manifest), "-AcceptancePlayer", name],
                        stdout=log, stderr=subprocess.STDOUT, creationflags=subprocess.CREATE_NO_WINDOW)
            def act(name, action, **fields):
                return qa.client_action(clients[name], procs[name], {"action": action, **fields}, timeout=500 if action == "snapshot" else 20)
            until = time.monotonic() + 550
            for name in NAMES:
                while not act(name, "snapshot")["connected"]:
                    if time.monotonic() > until:
                        raise TimeoutError(f"{name} failed to join BMC4")
                    time.sleep(1)
            result["phase"] = "arena warmup"
            save()
            server.commands("gamerule doMobSpawning false", "gamerule doDaylightCycle false", "time set midnight",
                            "forceload add 0 0 31 31", "scoreboard objectives add ew_edge dummy",
                            "scoreboard objectives add ew_hits minecraft.custom:minecraft.damage_dealt")
            until = time.monotonic() + 45
            while "EW_LOADED" not in server.commands("execute if loaded 10 220 10 run say EW_LOADED"):
                if time.monotonic() > until:
                    raise TimeoutError("Arena did not load")
                time.sleep(.5)
            server.commands("fill 1 220 1 19 226 16 stone hollow", "gamemode survival @a",
                            "effect give @a resistance 600 3 true", "effect give @a saturation 600 1 true",
                            "item replace entity @a hotbar.8 with minecraft:iron_sword")
            server.commands(*(f"tp {n} {x}.5 221 8.5" for n, x in zip(NAMES, (7, 12))))
            ready = 0
            until = time.monotonic() + 120
            while ready < 2:
                time.sleep(5.2)
                reply = server.commands("forge tps")
                hit = re.search(r"Overall.*?Mean tick time:\s*([\d.]+)\s*ms", reply, re.I)
                ready = ready + 1 if hit and float(hit[1]) < 50 else 0
                if time.monotonic() > until:
                    raise TimeoutError("Arena failed to reach two consecutive 20-TPS windows")
            for phase in ("zero", "four"):
                result["phase"] = phase
                row = result.setdefault("rounds", {})[phase] = {}
                save()
                expected = set()
                if phase == "four":
                    if server.count("@e[tag=ew_fight]"):
                        server.commands("kill @e[tag=ew_fight]")
                    for i, kind in enumerate(KINDS):
                        summon(server, act, NAMES[i // 2], kind, i % 2)
                        server.commands(f"tag @e[type=echo_warrior:{kind}_echo] add ew_hero")
                    expected = hero_ids(act(NAMES[0], "snapshot"))
                    if len(expected) != 4:
                        raise ValueError("Four distinct summoned heroes required")
                fight(server, act, expected, row)
                save()
            result["phase"] = "duel"
            save()
            result["duel"] = duel(server, act)
            if min(result["duel"]["damage_stat_tenths"].values()) <= 0 or result["duel"]["online"] != 2:
                raise AssertionError("Missing verified two-way player damage")
        finally:
            for name, proc in procs.items():
                if proc.poll() is None:
                    q = clients[name] / "acceptance-queue"
                    qa.pet.atomic(q / f"{qa.pet.next_sequence(q):05d}.json", {"action": "stop"})
            for name, proc in procs.items():
                try:
                    proc.wait(timeout=50)
                except subprocess.TimeoutExpired:
                    subprocess.run(["taskkill", "/PID", str(proc.pid), "/T", "/F"], capture_output=True)
                log = clients[name] / "logs/latest.log"
                if log.exists():
                    shutil.copyfile(log, report / f"{name}-client.log")
    text = (report / "server.log").read_text(encoding="utf-8", errors="replace")
    if any(text.count(n + " joined the game") != 1 or text.count(n + " left the game") != 1 for n in NAMES):
        raise AssertionError("Unexpected reconnect or missing departure")
    if any(p.returncode for p in procs.values()):
        raise RuntimeError("Client did not exit normally")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run_id")
    parser.add_argument("cache", type=Path)
    args = parser.parse_args()
    if os.environ.get("COMPUTERNAME") != "FOXY-NODE" or not re.fullmatch(r"packfight-\d{8}T\d{6}Z", args.run_id):
        raise ValueError("Fresh FOXY run required")
    root, report = perf.edges.GAMES / args.run_id, perf.edges.REPORTS / args.run_id
    root.mkdir()
    report.mkdir()
    result = {"state": "running", "phase": "prepare", "run": args.run_id, "pack": "BMC4 v59 / v59hf", "forge": PROFILE}
    def save():
        qa.pet.atomic(report / "result.json", result)
    with perf.edges.LOCK.open("x") as lease:
        lease.write(args.run_id)
        lease.flush()
        try:
            save()
            run(root, report, args.cache, result, save)
            result["state"] = "passed"
        except Exception:
            result.update(state="failed", error=traceback.format_exc(), failed_phase=result["phase"])
        finally:
            result["phase"] = "finished"
            save()
            lease.close()
            perf.edges.LOCK.unlink()
    return int(result["state"] != "passed")


if __name__ == "__main__":
    raise SystemExit(main())
