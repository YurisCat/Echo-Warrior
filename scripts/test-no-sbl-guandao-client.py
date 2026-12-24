"""Check 1.21.1 Guandao engagement after actual menu summons in a fresh FOXY game."""
import argparse
import importlib
import json
import math
import os
from pathlib import Path
import re
import shutil
import subprocess
import time
import traceback
import uuid
import zipfile

matrix = importlib.import_module("test-no-sbl-hero-matrix")
pet = importlib.import_module("pet-acceptance-cases")
e = matrix.e
MC = "1.21.1"
KIND = "echo_warrior:guandao_warrior_echo"


def prepare_client(folder, loader, server_folder):
    template = matrix.BASE / f"{MC}-{loader}-client"
    desc = json.loads((template / "launch.json").read_text(encoding="utf-8-sig"))
    args = Path(desc["argument_file"])
    e.expect(e.checksum(args), desc["argument_sha256"].lower(), "client argument template")
    folder.mkdir()
    queue = folder / "acceptance-queue"
    queue.mkdir()
    shutil.copytree(server_folder / "mods", folder / "mods")
    shutil.copy2(template / "options.txt", folder / "options.txt")
    props = (server_folder / "server.properties").read_text()
    # After the first save 26.x may list management-server-port=0 before the game port.
    port = re.search(r"^server-port=(\d+)$", props, re.MULTILINE)
    if not port or not 1 <= int(port[1]) <= 65535:
        raise ValueError("Expected a valid game server-port in the prepared server.properties")
    address = "127.0.0.1:" + port[1]
    lines = args.read_text(encoding="utf-8").splitlines()
    i = lines.index('"--quickPlaySingleplayer"')
    e.expect(lines[i + 1], '"CATTEST"', "isolated launch template")
    lines[i:i+2] = ['"--quickPlayMultiplayer"', f'"{address}"']
    lines.remove('"-Decho_warrior.auto_pause_after_quick_play=true"')
    text = "\n".join(lines).replace(str(template).replace("\\", "\\\\"), str(folder).replace("\\", "\\\\"))
    if template.name in text or str(folder).replace("\\", "\\\\") not in text:
        raise ValueError("Client directory substitution failed")
    new_args = folder / "client-arguments.txt"
    new_args.write_text(text, encoding="utf-8")
    desc.update(argument_file=str(new_args), argument_sha256=e.checksum(new_args), run_directory=str(folder),
                acceptance_queue=str(queue), multiplayer_server=address, mode="multiplayer",
                artifacts={p.name: e.checksum(p) for p in (folder / "mods").glob("*.jar")})
    pet.atomic(folder / "launch.json", desc)
    return desc["username"]


def enemy_position(server):
    coords = []
    for axis in (0, 2):
        coords.append(server.score("execute store result score value ew_edge run "
                                   f"data get entity @e[tag=ew_enemy,limit=1] Pos[{axis}] 1000") / 1000)
    return coords


def challenge(server, act, player, record, slot, skills, hp, moving_pairs=0):
    custom = ("EchoWarriorTraitsInitialized:1b,EchoWarriorTraitMask:0,EchoWarriorActivityMode:0,"
              f'EchoWarriorAlertMode:0,EchoWarriorSkillLayoutVersion:2,EchoWarriorRelicId:"{uuid.uuid4()}"')
    if skills is not None:
        custom += f",EchoWarriorEnabledSkills:{skills}"
    command = (f"item replace entity {player} hotbar.{slot} with echo_warrior:test_echo_summoner"
               '[minecraft:custom_data={EchoWarriorFuel:1000},minecraft:container=['
               '{slot:7,item:{id:"echo_warrior:guandao_warrior_relic",count:1,components:'
               f'{{"minecraft:custom_data":{{{custom}}}}}}}}}]]')
    server.commands(command)

    def toggle():
        act("select", slot=slot)
        act("use")
        until = time.monotonic() + 12
        while "SummonerMenu" not in act("snapshot")["menu"]:
            if time.monotonic() > until:
                raise TimeoutError("Missing summoner menu")
        act("button", id=0)
        act("close")

    toggle()
    time.sleep(.7)
    hero = f"@e[type={KIND},limit=1]"
    e.expect(server.count(f"@e[type={KIND}]"), 1, "summoned through client")
    server.commands("tick freeze")
    mask = server.score(f"execute store result score value ew_edge run data get entity {hero} EnabledSkills")
    e.expect(mask, 15 if skills is None else skills, "applied skills")
    record["skills"] = mask
    record["moving"] = bool(moving_pairs)
    record["trials"] = []
    distances = (2, 6) * moving_pairs if moving_pairs else (2, 6, 1)
    for distance in distances:
        start_x = 1030.5 + distance
        # A nearby idle husk can take its first hit before the AI ever moves.
        # Keep the hero above the solid roof until the husk starts pursuing the player.
        hero_y = 71 if moving_pairs else 64
        server.commands(f"tp {player} 1030.5 64 22.5 0 0",
                        f"tp {hero} 1030.5 {hero_y} 26.5 -90 0",
                        f'summon husk {start_x} 64 26.5 {{Tags:["ew_enemy"],Health:{hp}f,'
                        f'NoAI:{int(not moving_pairs)}b,IsBaby:0b,PersistenceRequired:1b}}')
        e.expect(server.health(), hp * 100, "target health")
        observations = []
        if moving_pairs:
            for warmup in range(5, 101, 5):
                server.sprint(5)
                start = enemy_position(server)
                if math.dist(start, [start_x, 26.5]) > 0.05:
                    break
            else:
                raise AssertionError("Husk did not begin moving before engagement")
            e.expect(server.health(), hp * 100, "unhurt before engagement")
            server.commands(f"execute at @e[tag=ew_enemy,limit=1] run tp {hero} ~-{distance} ~ ~ -90 0")
            observations.append({"tick": 0, "warmup_ticks": warmup, "position": start})
        displacement = 0
        for ticks in range(10, 161, 10):
            server.sprint(10)
            reply = server.commands(f"execute as @e[tag=ew_enemy] on attacker if entity @s[type={KIND}] run say EW_GUANDAO_HIT")
            health = server.health() / 100
            if moving_pairs and health == hp and displacement <= 0.05:
                displacement = round(math.dist(enemy_position(server), start), 3)
                observations.append({"tick": ticks, "hp": health, "movement": displacement})
            if "EW_GUANDAO_HIT" in reply and health < hp:
                observations.append({"tick": ticks, "hp": health, "confirmed_hit": True})
                break
            if ticks in (40, 80, 160):
                snap = act("snapshot")
                h = next(a for a in snap["entities"] if a["type"] == KIND)
                target = next(a for a in snap["entities"] if a["type"] == "minecraft:husk")
                gap = math.dist([h[k] for k in "xyz"], [target[k] for k in "xyz"])
                observations.append({"tick": ticks, "hp": health, "gap": round(gap, 3)})
        trial = {"distance": distance, "initial_hp": hp, "observations": observations,
                 "hit": observations[-1].get("confirmed_hit", False)}
        if moving_pairs:
            trial["movement_confirmed"] = displacement > 0.05
        record["trials"].append(trial)
        server.commands("execute if entity @e[tag=ew_enemy] run kill @e[tag=ew_enemy]")
        server.sprint(280)
    server.commands("tick unfreeze")
    toggle()
    time.sleep(.7)
    e.expect(server.count(f"@e[type={KIND}]"), 0, "dismissed through client")
    record["passed"] = all(t["hit"] and t.get("movement_confirmed", True) for t in record["trials"])


def run(root, report, package, loader, official, result, save, moving_pairs):
    # The client bridge depends on FOXY's installed Minecraft launcher library.
    qa = importlib.import_module("test-no-sbl-forge-exploration")
    client, folder = root / "client", root / "server"
    with zipfile.ZipFile(package) as bundle:
        result["artifacts"] = matrix.prepare(folder, MC, loader, bundle, official, seed_bindings=False)
    player = prepare_client(client, loader, folder)
    save("server startup")
    with matrix.Server(folder, report / "server.log", time.monotonic() + 480, MC) as server:
        save("client login")
        launcher = e.LOCK.parent / matrix.BASE.name / "scripts/run-test-client.ps1"
        with (report / "launcher.log").open("wb") as log:
            proc = subprocess.Popen(["powershell.exe", "-NoProfile", "-File", str(launcher), "-TargetVersion", MC,
                                     "-Loader", loader, "-Production", "-PreparedProductionLaunch", str(client / "launch.json")],
                                    stdout=log, stderr=subprocess.STDOUT, creationflags=subprocess.CREATE_NO_WINDOW)
        def act(action, **kwargs):
            return qa.client_action(client, proc, {"action": action, **kwargs}, timeout=130 if action == "snapshot" else 15)
        try:
            until = time.monotonic() + 145
            while not act("snapshot")["connected"]:
                if time.monotonic() > until:
                    raise TimeoutError("Login failed")
                time.sleep(.3)
            server.commands("gamerule doMobSpawning false", "scoreboard objectives add ew_edge dummy",
                            "forceload add 1024 16 1071 47", "time set midnight")
            server.loaded()
            server.commands("fill 1024 63 16 1043 70 35 stone hollow", f"gamemode survival {player}",
                            f"tp {player} 1030.5 64 22.5 0 0", f"effect give {player} saturation 300 1 true")
            time.sleep(2)
            cases = (("basic", 0, 20, 0), ("default_low", None, 12, 0),
                     ("default_full", None, 20, 0), ("moving_low", None, 12, moving_pairs))
            for slot, (label, skills, hp, pairs) in enumerate(cases):
                row = result["cases"][label] = {}
                save(label)
                challenge(server, act, player, row, slot, skills, hp, pairs)
            e.expect(server.count("@a"), 1, "owner online")
        finally:
            if proc.poll() is None:
                queue = client / "acceptance-queue"
                pet.atomic(queue / f"{pet.next_sequence(queue):05d}.json", {"action": "stop"})
            try:
                proc.wait(timeout=60)
            except subprocess.TimeoutExpired:
                subprocess.run(["taskkill", "/PID", str(proc.pid), "/T", "/F"], capture_output=True)
            if (client / "logs/latest.log").exists():
                shutil.copy2(client / "logs/latest.log", report / "client.log")
        e.expect(proc.returncode, 0, "client exit")
    return all(row["passed"] for row in result["cases"].values())


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("run")
    parser.add_argument("package", type=Path)
    parser.add_argument("--package-sha256", default=matrix.PLAYTEST, help="Expected SHA-256 of an updated playtest ZIP")
    parser.add_argument("--loader", choices=["neoforge", "fabric"], default="neoforge")
    parser.add_argument("--official", action="store_true")
    parser.add_argument("--moving-pairs", type=int, default=1, choices=range(1, 11),
                        help="Repeat both mobile-target distances with a fresh husk each time")
    args = parser.parse_args()
    if os.environ.get("COMPUTERNAME") != "FOXY-NODE" or not re.fullmatch(r"blade-\d{8}T\d{6}Z", args.run):
        raise ValueError("Fresh FOXY run required")
    e.expect(e.checksum(args.package), args.package_sha256.lower(), "playtest archive")
    root, report = e.GAMES / args.run, e.REPORTS / args.run
    root.mkdir()
    report.mkdir()
    result = {"run": args.run, "zip": args.package_sha256.lower(), "state": "running",
              "loader": args.loader, "official": args.official, "cases": {}}
    def save(phase):
        result["phase"] = phase
        pet.atomic(report / "result.json", result)
    with e.LOCK.open("x") as lease:
        try:
            lease.write(args.run)
            lease.flush()
            save("prepare")
            passed = run(root, report, args.package, args.loader, args.official, result, save, args.moving_pairs)
            result["state"] = "passed" if passed else "failed"
        except Exception:
            result.update(state="failed", error=traceback.format_exc(), failed_phase=result["phase"])
        finally:
            save("finished")
            lease.close()
            e.LOCK.unlink()
    return int(result["state"] != "passed")


if __name__ == "__main__":
    raise SystemExit(main())
