"""EW-283. Capture a live Egyptian archer shot, unload its chunk, then restart."""
import argparse
import importlib
import json
import os
import re
import time
import traceback
from pathlib import Path

e = importlib.import_module("test-no-sbl-combat-edges")
ARROW = "@e[type=echo_warrior:egyptian_archer_arrow]"
AREA = 1024


def check_arena(server, hp):
    e.expect(server.count("@e[tag=ew_hero]"), 1, "one returning archer")
    e.expect(server.count("@e[tag=ew_enemy]"), 1, "persistent damage target")
    e.expect(server.count(ARROW), 0, "unloaded arrows")
    e.expect(server.health(), hp, "unexpected delayed damage")


def shoot(server, result):
    server.commands("scoreboard objectives add ew_edge dummy", "time set midnight")
    e.load_area(server, AREA, load=True)
    server.commands("tick freeze", "fill 1024 63 16 1055 63 63 stone",
                    e.spawn_hero(2, mode=1, position=(1031.5, 36.5)),
                    'summon husk 1038.5 64 36.5 {Tags:["ew_enemy"],NoAI:1b,PersistenceRequired:1b,'
                    'attributes:[{id:"minecraft:max_health",base:100.0d},'
                    '{id:"minecraft:knockback_resistance",base:1d}],Health:100.0f}')
    initial = server.health()
    # Trigger retaliation through vanilla damage and observe a real attack as positive control.
    server.commands("damage @e[tag=ew_hero,limit=1] 1 minecraft:mob_attack by @e[tag=ew_enemy,limit=1]")
    for _ in range(80):
        server.sprint(4)
        if server.health() < initial:
            break
    hp = server.health()
    if hp >= initial:
        raise AssertionError("Resident archer did not damage the target")
    result["positive_control_hp"] = [initial / 100, hp / 100]
    for _ in range(200):
        server.sprint(1)
        if server.count(ARROW) == 1:
            break
    e.expect(server.count(ARROW), 1, "one live second shot")
    shot = ARROW[:-1] + ",limit=1]"
    result["flight"] = server.commands(f"data get entity {shot} UUID", f"data get entity {shot} Motion")
    motion = re.search(r"\[(-?[\d.Ee+-]+)d, (-?[\d.Ee+-]+)d, (-?[\d.Ee+-]+)d\]", result["flight"])
    if not motion or sum(float(v)**2 for v in motion.groups()) < .01:
        raise AssertionError("Second shot was not in flight")
    # Hold this shot in its actual chunk while vanilla expires the unload ticket. Suppress new shots.
    server.commands(f"data merge entity {shot} {{NoGravity:1b,Motion:[0.00001d,0d,0d]}}",
                    "fill 1025 64 21 1029 68 25 stone hollow",
                    "tp @e[tag=ew_hero,limit=1] 1027.5 65 23.5",
                    "data merge entity @e[tag=ew_hero,limit=1] {NoAI:1b}", "save-all flush")
    e.expect(server.count(ARROW), 1, "shot present at save boundary")
    result["guard_hp"] = server.health() / 100
    e.load_area(server, AREA, load=False)
    e.expect(server.count("@e[tag=ew_enemy]"), 0, "target chunk actually unloaded")
    e.load_area(server, AREA, load=True)
    server.sprint(80)
    check_arena(server, int(round(result["guard_hp"] * 100)))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run")
    parser.add_argument("package", type=Path)
    args = parser.parse_args()
    if os.environ.get("COMPUTERNAME") != "FOXY-NODE" or not re.fullmatch(r"arrow-\d{8}T\d{6}Z", args.run):
        raise ValueError("Fresh FOXY run required")
    folder, report = e.GAMES / args.run, e.REPORTS / args.run
    report.mkdir()
    result = {"run": args.run, "state": "running"}
    with e.LOCK.open("x") as lock:
        try:
            lock.write(args.run)
            lock.flush()
            jar = "echo-warrior-fabric-26.1.2-0.4.2.jar"
            inputs = {k: next((e.RUNTIME / "mods").glob(k + "-*.jar")) for k in ("geckolib", "fabric-api")}
            inputs["candidate"] = args.package / jar
            hashes = {**e.HASHES, "candidate": "92fdb68a9ef43837aa55ae2fa15e2fed1cc5ae35590d335e0834b79a8294472e"}
            result["artifacts"] = e.prepare_instance(folder, "fabric", e.RUNTIME, inputs, hashes, None,
                                                       [e.binding(2)], e.RUNTIME / "acceptance-world")
            deadline = time.monotonic() + 200
            with e.Console(folder, report / "flight.log", deadline) as server:
                shoot(server, result)
            with e.Console(folder, report / "restart.log", deadline) as server:
                e.load_area(server, AREA, load=True)
                server.sprint(120)
                check_arena(server, int(round(result["guard_hp"] * 100)))
            result.update(state="passed", surviving_archers=1, reloaded_shots=0, post_restart_shots=0)
        except Exception:
            result.update(state="failed", error=traceback.format_exc())
        finally:
            (report / "result.json").write_text(json.dumps(result, indent=2))
            lock.close()
            e.LOCK.unlink()
    return int(result["state"] != "passed")


if __name__ == "__main__":
    raise SystemExit(main())
