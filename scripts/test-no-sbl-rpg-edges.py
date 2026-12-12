"""FOXY two-client spellcaster combat, ally filtering, reconnect and binding generation."""
import argparse
import importlib
import json
import math
import os
from pathlib import Path
import re
import shutil
import struct
import subprocess
import time
import traceback
import uuid
import zipfile

from acceptance_nbt import read_nbt

bmc = importlib.import_module("test-no-sbl-bmc4-fight")
qa, perf, NAMES = bmc.qa, bmc.perf, bmc.NAMES
KINDS = ("roman_legionary", "egyptian_archer")
ENEMIES = ("irons_spellbooks:cryomancer", "irons_spellbooks:archevoker")


def install(cache, instance, manifest, server=False):
    source = cache / "client"
    excluded = set(manifest["server_excludes"]) if server else set()
    for name, expected in manifest["jars"].items():
        if name in excluded:
            continue
        src, dest = source / "mods" / name, instance / "mods" / name
        # The Modrinth distribution of GeckoLib 4.8.4 has a different hash from
        # the Maven artifact staged by the vanilla harness. Keep the author's build.
        shutil.copy2(src, dest)
        if perf.edges.checksum(dest) != expected:
            raise ValueError(f"Pack JAR mismatch: {name}")
        with zipfile.ZipFile(dest) as jar:
            if any("smartbrainlib" in path.lower() for path in jar.namelist()):
                raise ValueError(f"Pack embeds SBL: {name}")
    for directory in ("config", "defaultconfigs", "modernfix", "datapacks", "kubejs"):
        if (source / directory).is_dir():
            shutil.copytree(source / directory, instance / directory)
    if not server:
        for directory in ("shaderpacks", "resourcepacks"):
            if (source / directory).exists():
                shutil.copytree(source / directory, instance / directory)
    return {jar.name: perf.edges.checksum(jar) for jar in (instance / "mods").glob("*.jar")}


def launch(root, descriptor, name, log_path):
    with log_path.open("wb") as log:
        return subprocess.Popen(["powershell.exe", "-NoProfile", "-File", str(bmc.peer.LAUNCHER),
                                 "-TargetVersion", "1.20.1", "-Loader", "Forge", "-Production",
                                 "-PreparedProductionLaunch", str(descriptor), "-MultiplayerTestManifest",
                                 str(root / "pair.json"), "-AcceptancePlayer", name],
                                stdout=log, stderr=subprocess.STDOUT, creationflags=subprocess.CREATE_NO_WINDOW)


def wait_for(probe, label, seconds=25):
    until = time.monotonic() + seconds
    while time.monotonic() < until:
        value = probe()
        if value:
            return value
        time.sleep(.25)
    raise TimeoutError(label)


def ids(snap):
    return {e["type"]: e["uuid"] for e in snap["entities"] if e["type"].endswith("_echo")}


def ledger(server):
    server.commands("save-all flush")
    rows = read_nbt(server.folder / "world/data/echo_warrior_bindings_1201.dat")["data"]["Bindings"]
    def identity(row, field):
        return str(uuid.UUID(bytes=struct.pack(">4i", *row[field]))) if field in row else None
    return {identity(row, "Summoner"): {"controller": identity(row, "Controller"), "spirit": identity(row, "Spirit"),
                                        "generation": row["Generation"], "active": bool(row["Active"])} for row in rows}


def toggle(act, name):
    act(name, "select", slot=0)
    act(name, "use")
    wait_for(lambda: "SummonerMenu" in act(name, "snapshot")["menu"], "Summoner did not open")
    act(name, "button", id=0)
    act(name, "close")


def edges(server, act, relog, result, phase):
    phase("arena")
    server.commands("gamerule doMobSpawning false", "gamerule doDaylightCycle false", "time set noon",
                    "scoreboard objectives add ew_edge dummy", "scoreboard objectives add ew_hits minecraft.custom:minecraft.damage_dealt",
                    "forceload add 0 0 31 31", "team add ew_party", "team modify ew_party friendlyFire false",
                    "team join ew_party @a")
    wait_for(lambda: "EW_READY" in server.commands("execute if loaded 8 220 8 run say EW_READY"), "arena chunks", 75)
    server.commands("fill 1 220 1 23 230 19 stone hollow", "gamemode survival @a", "gamerule mobGriefing false",
                    "effect give @a resistance 1200 3 true", "effect give @a saturation 1200 1 true",
                    "item replace entity @a hotbar.8 with minecraft:iron_sword",
                    *(f"tp {n} {x}.5 221 8.5" for n, x in zip(NAMES, (8, 10))))
    for name, kind in zip(NAMES, KINDS):
        bmc.summon(server, act, name, kind, 0)
        server.commands(f"tag @e[type=echo_warrior:{kind}_echo] add ew_hero")
    players = {name: act(name, "snapshot")["uuid"] for name in NAMES}
    initial = ledger(server)
    orig = {v["spirit"] for v in initial.values()}
    if len(initial) != 2 or {v["controller"] for v in initial.values() if v["active"]} != set(players.values()):
        raise AssertionError(f"Unexpected original bindings: {initial}")
    for n, k in zip(NAMES, KINDS):
        spirit = ids(act(n, "snapshot"))["echo_warrior:" + k + "_echo"]
        if not any(v["spirit"] == spirit and v["controller"] == players[n] for v in initial.values()):
            raise AssertionError(f"Wrong owner for {k}")
    result.update(players=players, initial_bindings=initial)
    phase("allies")
    before = {n: bmc.stat(server, n, "ew_hits") for n in NAMES}
    for n, other in (NAMES, NAMES[::-1]):
        act(n, "select", slot=8)
        act(n, "attack", uuid=players[other])
        time.sleep(.8)
    wrong = 0
    for _ in range(12):
        for target in ("@a", "@e[tag=ew_hero]"):
            wrong += int("EW_WRONG" in server.commands(f"execute as {target} on attacker if entity @s[tag=ew_hero] run say EW_WRONG"))
        time.sleep(.2)
    delta = {n: bmc.stat(server, n, "ew_hits") - before[n] for n in NAMES}
    result["allies"] = {"attempts": 2, "damage_stat_tenths": delta, "hero_friendly_hits_observed": wrong}
    if any(delta.values()) or wrong:
        raise AssertionError("Allied damage or hero retaliation observed")
    phase("casters")
    # Protect hero identities during this test; unprotected casualties were measured in BMC4.
    server.commands("effect give @e[tag=ew_hero] resistance 200 3 true",
                    *(f'summon {k} {x}.5 221 10.5 {{Tags:["ew_caster"],PersistenceRequired:1b}}' for k, x in zip(ENEMIES, (8, 10))))
    hit_types, attempted = set(), set()
    samples = []
    start = time.monotonic()
    next_sample = start
    while time.monotonic() - start < 25:
        for n in NAMES:
            snap = act(n, "snapshot")
            player = next(e for e in snap["entities"] if e["uuid"] == players[n])
            targets = [(math.dist(tuple(player[a] for a in "xyz"), tuple(e[a] for a in "xyz")), e)
                       for e in snap["entities"] if e["type"] in ENEMIES and e["health"] > 0]
            if targets:
                distance, target = min(targets, key=lambda t: t[0])
                if distance <= 3.6:
                    try:
                        act(n, "attack", uuid=target["uuid"])
                        attempted.add(n)
                    except RuntimeError as error:
                        if "Target not visible to this client" not in str(error):
                            raise
        commands = [f"execute as @e[type={k},tag=ew_caster] on attacker if entity @s[tag=ew_hero] run say EW_CASTER_{i}"
                    for i, k in enumerate(ENEMIES)]
        text = server.commands(*commands)
        hit_types.update(k for i, k in enumerate(ENEMIES) if f"EW_CASTER_{i}" in text)
        if time.monotonic() >= next_sample:
            reply = server.commands("forge tps")
            match = re.search(r"Overall.*?Mean tick time:\s*([\d.]+).*?Mean TPS:\s*([\d.]+)", reply, re.I)
            samples.append({"s": round(time.monotonic()-start, 2), "mspt": float(match[1]), "tps": float(match[2]),
                            "remaining": server.count("@e[tag=ew_caster]")})
            next_sample = time.monotonic() + 5.2
        time.sleep(.25)
    result["casters"] = {"hero_hits": sorted(hit_types), "player_attacks": sorted(attempted), "samples": samples,
                         "player_damage_tenths": {n: bmc.stat(server, n, "ew_hits") - before[n] for n in NAMES}}
    if not hit_types or not attempted or not any(result["casters"]["player_damage_tenths"].values()):
        raise AssertionError("Missing server-confirmed combat")
    server.commands("execute if entity @e[tag=ew_caster] run kill @e[tag=ew_caster]")
    if ledger(server) != initial or any(set(ids(act(n, "snapshot")).values()) != orig for n in NAMES):
        raise AssertionError("Unexpected post-combat identity change")
    phase("reconnect")
    guest = NAMES[1]
    relog(guest, initial)
    restored = ledger(server)
    if restored != initial or any(set(ids(act(n, "snapshot")).values()) != orig for n in NAMES):
        raise AssertionError(f"Bindings after reconnect: {restored}")
    result["rejoined_bindings"] = restored
    phase("recall and resummon")
    key = next(k for k, v in initial.items() if v["controller"] == players[guest])
    other = next(k for k in initial if k != key)
    toggle(act, guest)
    wait_for(lambda: server.count("@e[tag=ew_hero]") == 1, "Old hero did not disappear")
    recalled = ledger(server)
    result["recalled_bindings"] = recalled
    if recalled[key]["active"] or recalled[other] != initial[other]:
        raise AssertionError("Recall affected the wrong binding")
    toggle(act, guest)
    wait_for(lambda: len(ids(act(guest, "snapshot"))) == 2, "Missing resummoned hero")
    final = ledger(server)
    result["final_bindings"] = final
    if (set(final) != set(initial) or final[other] != initial[other] or not final[key]["active"]
            or final[key]["controller"] != players[guest] or final[key]["generation"] <= initial[key]["generation"]
            or final[key]["spirit"] in orig):
        raise AssertionError(f"Incorrect lifecycle after resummon: {final}")
    expected = {v["spirit"] for v in final.values()}
    if any(set(ids(act(n, "snapshot")).values()) != expected for n in NAMES) or any(
            server.count(f"@e[type=echo_warrior:{k}_echo]") != 1 for k in KINDS):
        raise AssertionError("Duplicate or stale hero")


def run(root, report, cache, result, phase, control_source, compression):
    manifest = json.loads((cache / "pack.json").read_text())
    result["pack"] = manifest.get("pack", "Magic And Beyond 1.0.2")
    server_dir = root / "server"
    variant = "baseline" if control_source else "branch"
    observer = bmc.peer.build_observer(root, control_source) if control_source else None
    staged = perf.prepare(server_dir, variant, bmc.LIBRARIES, None)
    installed = install(cache, server_dir, manifest, server=True)
    result["candidate"] = {name: installed[name] for name in staged}
    result["server_jars"] = len(installed)
    props = server_dir / "server.properties"
    cfg = props.read_text().replace("difficulty=peaceful", "difficulty=normal").replace("spawn-monsters=false", "spawn-monsters=true")
    props.write_text(cfg + f"spawn-protection=0\nmax-tick-time=180000\nnetwork-compression-threshold={compression}\n")
    endpoint = "127.0.0.1:" + re.search(r"server-port=(\d+)", cfg)[1]
    clients, procs = {}, {}
    for n in NAMES:
        folder = clients[n] = root / n
        diagnostics = []
        if n == NAMES[0]:
            config = report / "login-errors.jfc"
            config.write_text('<configuration version="2.0" label="Login exceptions"><event name="jdk.JavaExceptionThrow">'
                              '<setting name="enabled">true</setting><setting name="stackTrace">true</setting></event></configuration>')
            diagnostics = [f"-XX:StartFlightRecording=settings={config},filename={report / 'login.jfr'},maxsize=20m,dumponexit=true",
                           "-XX:-OmitStackTraceInFastThrow"]
        qa.prepare(folder, bmc.RUNTIME, variant, None, None, name=n, endpoint=endpoint, profile=bmc.PROFILE, heap_mib=4096,
                   observer=observer, extra_jvm_args=diagnostics)
        desc = json.loads((folder / "launch.json").read_text())
        desc["artifacts"] = install(cache, folder, manifest)
        result["client_jars"] = len(desc["artifacts"])
        qa.pet.atomic(folder / "launch.json", desc)
    qa.pet.atomic(root / "pair.json", {"run_root": str(root), "minecraft": "1.20.1", "max_clients": 2, "server": endpoint,
                  "launches": [{"path": str(d / "launch.json"), "sha256": perf.edges.checksum(d / "launch.json")} for d in clients.values()]})
    phase("server startup")
    with bmc.PackServer(server_dir, report / "server.log", time.monotonic() + 1800) as server:
        def act(n, action, **fields):
            return qa.client_action(clients[n], procs[n], {"action": action, **fields}, timeout=360 if action == "snapshot" else 30)

        def enter(n, attempt):
            procs[n] = launch(root, clients[n] / "launch.json", n, report / f"{n}-{attempt}-launcher.log")

        def joined(n):
            snap = act(n, "snapshot")
            if snap.get("screen", "").endswith("DisconnectedScreen"):
                raise RuntimeError(f"Login rejected for {n}. See client log and login.jfr")
            return snap["connected"] and snap.get("player") == n and not snap.get("screen")

        def relog(n, initial):
            act(n, "disconnect")
            wait_for(lambda: server.count("@a") == 1, "Disconnect never reached server")
            if ledger(server) != initial or not act(NAMES[0], "snapshot")["connected"]:
                raise AssertionError("Binding or remaining peer lost on logout")
            act(n, "stop")
            if procs[n].wait(timeout=60):
                raise RuntimeError("Nonzero guest exit")
            folder = clients[n]
            shutil.copy2(folder / "logs/latest.log", report / f"{n}-before-rejoin.log")
            # Keep the already tested version. Essential otherwise blocks the
            # second launch on two first-run optional update dialogs.
            for relative in ("essential/essential-loader.properties",
                             "essential/loader/stage1/modlauncher9/stage2.forge_1.17.1.properties"):
                settings = folder / relative
                if settings.is_file():
                    data = settings.read_bytes()
                    settings.write_bytes(re.sub(rb"(?m)^autoUpdate=with-prompt(?=\r?$)", b"autoUpdate=false", data))
            (folder / "acceptance-queue").rename(folder / "queue-before-rejoin")
            (folder / "acceptance-queue").mkdir()
            enter(n, "rejoin")
            wait_for(lambda: joined(n) and server.count("@a") == 2, "Guest failed to rejoin", 600)
        try:
            phase("client login")
            for n in NAMES:
                enter(n, "first")
                wait_for(lambda: joined(n), f"Login {n}", 385)
            if control_source:
                time.sleep(8)
                if not all(joined(n) for n in NAMES):
                    raise AssertionError("Control failed to stay online")
            else:
                edges(server, act, relog, result, phase)
        finally:
            for n, proc in procs.items():
                if proc.poll() is None:
                    q = clients[n] / "acceptance-queue"
                    qa.pet.atomic(q / f"{qa.pet.next_sequence(q):05d}.json", {"action": "stop"})
            for n, proc in procs.items():
                try:
                    proc.wait(timeout=65)
                except subprocess.TimeoutExpired:
                    subprocess.run(["taskkill", "/PID", str(proc.pid), "/T", "/F"], capture_output=True)
                log = clients[n] / "logs/latest.log"
                if log.exists():
                    shutil.copy2(log, report / f"{n}-client.log")
    text = (report / "server.log").read_text(encoding="utf-8", errors="replace")
    for n, visits in zip(NAMES, (1, 1 if control_source else 2)):
        joins = len(re.findall(r"\[minecraft/MinecraftServer\]: " + n + r" joined the game\s*$", text, re.M))
        leaves = len(re.findall(r"\[minecraft/MinecraftServer\]: " + n + r" left the game\s*$", text, re.M))
        if procs[n].returncode or joins != visits or leaves != visits:
            raise AssertionError(f"Unexpected lifecycle for {n}")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("run")
    parser.add_argument("cache", type=Path)
    parser.add_argument("--control-source", type=Path)
    parser.add_argument("--compression", type=int, default=256)
    args = parser.parse_args()
    if os.environ.get("COMPUTERNAME") != "FOXY-NODE" or not re.fullmatch(r"rpgedge-\d{8}T\d{6}Z", args.run):
        raise ValueError("Fresh FOXY run required")
    root, report = perf.edges.GAMES / args.run, perf.edges.REPORTS / args.run
    root.mkdir()
    report.mkdir()
    result = {"run": args.run, "state": "running", "pack": "Magic And Beyond 1.0.2", "forge": bmc.PROFILE,
              "without_echo_control": bool(args.control_source), "compression_threshold": args.compression}
    def phase(name):
        result["phase"] = name
        qa.pet.atomic(report / "result.json", result)
    with perf.edges.LOCK.open("x") as lease:
        try:
            lease.write(args.run)
            lease.flush()
            phase("prepare")
            run(root, report, args.cache, result, phase, args.control_source, args.compression)
            result["state"] = "passed"
        except Exception:
            result.update(state="failed", error=traceback.format_exc(), failed_phase=result["phase"])
        finally:
            phase("finished")
            lease.close()
            perf.edges.LOCK.unlink()
    return int(result["state"] != "passed")


if __name__ == "__main__":
    raise SystemExit(main())
