"""Paired, headless 26.1.2 Fabric combat and recovery fixture for FOXY-NODE."""

import argparse
import ctypes
import gzip
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import socket
import statistics
import struct
import subprocess
import time
import traceback
import uuid

from acceptance_nbt import read_nbt
from server_save_evidence import require_normal_save


GAMES = Path("D:/Games-Terminal/EchoWarrior")
REPORTS = Path("D:/Artifacts-Terminal/Reports/EchoWarrior")
LOCK = Path("D:/Workspace-Terminal/EchoWarrior/active-test.lock")
JAVA = Path("D:/Tools-Terminal/EchoWarrior/jdk-25/bin/java.exe")
RUNTIME = GAMES / "pet-acceptance-no-sbl-repeat-control-20261211T052827Z/upgrade-fabric-server"
CANDIDATE = GAMES / "no-sbl-final-20261211T051153Z/26.1.2-fabric-upgrade/mods/echo-warrior-under-test.jar"
NEO_RUNTIME = CANDIDATE.parents[2] / "26.1.2-neoforge-upgrade"
NEO_RELEASE = LOCK.parent / "no-sbl-final-20261211T051153Z/old/echo-warrior-neoforge-26.1.2-0.4.2.jar"
HASHES = {
    "candidate": "a73e04a64c486a4007143ca6c480de0dbacd3b1b1f6f86a2271ef4e51607f6c5",
    "control": "c04f2c5ded19f32989e439be9b4a0529cd512ba4213df6d872ac2d12d5250ecd",
    "fabric-api": "7196f2d8700cf906676db98cc13cd4b98267c4ca4ba3e8c516e62070b21a5a3a",
    "geckolib": "3572efb3eb8aa199a323fca78398fdf84012babaece49da340de11d40f3aace5",
    "smartbrainlib": "067127f34fdb79b93245412865f35dc24dbcaa84fabb278f8dd464d8b5949099",
}
NEO_HASHES = {
    "candidate": "6e34af208bf7e483afea675d0eaba2be1a2319db3071d1f977111e28e41d3bbf",
    "control": "4f3f2afb8d39c78fa4d6e25fe9a4ac9c5b4675bcf48d824c7bfdbf6408222d36",
    "geckolib": "e335e5392274016c0e50d52f867b8975c6ee9d21035b45e4baf853a4d2d9dd2d",
    "smartbrainlib": "2899dac0a56d0d515e84cdf30c34ecb382218a4e5dd34a82973e1a66cf505747",
}
LEDGER = Path("dimensions/minecraft/overworld/data/echo_warrior/echo_bindings.dat")
HEROES = ("roman_legionary", "aztec_warrior", "egyptian_archer", "guandao_warrior",
          "japanese_samurai", "viking_berserker")


def identity(kind, index):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, f"echo-warrior/test-combat-edges/{kind}/{index}"))


def anchor(index):
    return 32.5 + 3 * (index % 5), 32.5 + 3 * (index // 5)


def binding(index, mode=1):
    hero = HEROES[index % len(HEROES)]
    relic = {"id": f"echo_warrior:{hero}_relic", "count": 1, "components": {"minecraft:custom_data": {
        "EchoWarriorRelicId": identity("relic", index), "EchoWarriorTraitsInitialized": True,
        "EchoWarriorSkillLayoutVersion": 2, "EchoWarriorEnabledSkills": 0,
        "EchoWarriorActivityMode": mode, "EchoWarriorAlertMode": 0}}}
    stack = {"id": "echo_warrior:test_echo_summoner", "count": 1, "components": {
        "minecraft:custom_data": {"EchoWarriorSummonerId": identity("summoner", index)},
        "minecraft:container": [{"slot": 7, "item": relic}]}}
    return {"summoner_id": identity("summoner", index), "generation": 1, "active": True,
            "controller_id": identity("offline-owner", 0), "entity_id": identity("entity", index),
            "summoner_state": stack}


def nbt_string(value):
    raw = value.encode("ascii")
    return struct.pack(">H", len(raw)) + raw


def encode(value):
    """Encode the tag types used in synthetic SavedData, including legacy UUIDs."""
    if isinstance(value, uuid.UUID):
        return 11, struct.pack(">i", 4) + value.bytes
    if isinstance(value, bool):
        return 1, bytes([value])
    if isinstance(value, int):
        return 3, struct.pack(">i", value)
    if isinstance(value, str):
        return 8, nbt_string(value)
    if isinstance(value, list):
        children = [encode(child) for child in value]
        if not children or any(kind != 10 for kind, _ in children):
            raise ValueError("Fixture lists contain populated compounds")
        return 9, b"\x0a" + struct.pack(">i", len(children)) + b"".join(raw for _, raw in children)
    parts = []
    for key, child in value.items():
        kind, raw = encode(child)
        parts.append(bytes([kind]) + nbt_string(key) + raw)
    return 10, b"".join(parts) + b"\0"


def checksum(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def prepare(folder, variant, saved_world=None, *, loader="fabric", rows=None):
    if loader == "fabric":
        runtime, hashes = RUNTIME, HASHES
        sources = {name: next((runtime / "mods").glob(name + "-*.jar")) for name in ("fabric-api", "geckolib")}
        sources[variant] = CANDIDATE if variant == "candidate" else next((runtime / "mods").glob("echo-warrior-*.jar"))
    elif loader == "neoforge":
        runtime, hashes = NEO_RUNTIME, NEO_HASHES
        sources = {"geckolib": next((runtime / "mods").glob("geckolib-*.jar")),
                   variant: runtime / "mods/echo-warrior-under-test.jar" if variant == "candidate" else NEO_RELEASE}
    else:
        raise ValueError(loader)
    if variant == "control":
        sources["smartbrainlib"] = next((runtime / "mods").glob("smartbrainlib-*.jar"))
    return prepare_instance(folder, loader, runtime, sources, hashes, saved_world, rows, RUNTIME / "acceptance-world")


def prepare_instance(folder, loader, runtime, sources, hashes, saved_world, rows, version_world):
    folder.mkdir()
    if loader == "fabric":
        shutil.copytree(runtime / "versions", folder / "versions")
        for name in ("fabric-server-launch.jar", "fabric-server-launcher.properties", "server.jar"):
            shutil.copy2(runtime / name, folder / name)
    shutil.copytree(runtime / "libraries", folder / "libraries")
    shutil.copy2(runtime / "eula.txt", folder / "eula.txt")
    mods = folder / "mods"
    mods.mkdir()
    artifacts = {}
    for key, src in sources.items():
        dest = mods / src.name
        shutil.copy2(src, dest)
        artifacts[dest.name] = checksum(dest)
        if artifacts[dest.name] != hashes[key]:
            raise ValueError(f"Unexpected {key} artifact {artifacts[dest.name]}")
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]
    (folder / "server.properties").write_text(
        f"server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\npause-when-empty-seconds=-1\nuse-native-transport=false\n"
        "level-name=world\nlevel-type=minecraft\\:flat\nlevel-seed=12042612\ngenerate-structures=false\n"
        'generator-settings={"biome":"minecraft:plains","layers":[{"block":"minecraft:bedrock","height":1},'
        '{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}]}\n'
        "view-distance=3\nsimulation-distance=3\nmax-players=1\ndifficulty=normal\n", encoding="ascii")
    if saved_world is not None:
        shutil.copytree(saved_world, folder / "world", ignore=shutil.ignore_patterns("session.lock"))
        return artifacts
    dest = folder / "world" / LEDGER
    dest.parent.mkdir(parents=True)
    version = read_nbt(version_world / LEDGER)["DataVersion"]
    if rows is None:
        rows = [binding(i) for i in range(20)]
    data = {"DataVersion": version, "data": {"schema_version": 1, "bindings": rows}}
    dest.write_bytes(gzip.compress(b"\x0a\0\0" + encode(data)[1], mtime=0))
    if read_nbt(dest) != data:
        raise ValueError("Generated fixture failed NBT round trip")
    return artifacts


class Console:
    command_timeout = 12

    def __init__(self, folder, log, deadline, minecraft="26.1.2"):
        self.folder, self.log, self.deadline = folder, log, deadline
        self.minecraft = minecraft
        self.seq = 0
        self.tick_log_lines = 0

    def __enter__(self):
        self.started = time.time()
        if (self.folder / "fabric-server-launch.jar").is_file():
            launch = ["-jar", "fabric-server-launch.jar"]
        else:
            [args] = (self.folder / "libraries/net/neoforged/neoforge").glob("*/win_args.txt")
            launch = ["@" + str(args.relative_to(self.folder))]
        with self.log.open("wb") as stream:
            self.proc = subprocess.Popen([JAVA, "-Xms512M", "-Xmx2048M", "-XX:ActiveProcessorCount=4",
                                          *launch, "nogui"], cwd=self.folder,
                                         stdin=subprocess.PIPE, stdout=stream, stderr=subprocess.STDOUT,
                                         creationflags=subprocess.CREATE_NO_WINDOW)
        try:
            self.wait(0, r"Done \([^)]+\)!", 100)
        except BaseException:
            self.close()
            raise
        return self

    def wait(self, offset, pattern, seconds):
        limit = min(self.deadline, time.monotonic() + seconds)
        with self.log.open("rb") as stream:
            stream.seek(offset)
            text = ""
            while time.monotonic() < limit:
                text += stream.read().decode("utf-8", errors="replace")
                found = re.search(pattern, text)
                if found:
                    return text, found
                if self.proc.poll() is not None:
                    break
                time.sleep(.04)
        raise RuntimeError(f"Server did not reach {pattern!r}: {text[-1500:]}")

    def send(self, commands):
        self.proc.stdin.write(("\n".join(commands) + "\n").encode())
        self.proc.stdin.flush()

    def commands(self, *commands):
        self.seq += 1
        mark = f"EW_EDGE_BATCH_{self.seq}_END"
        offset = self.log.stat().st_size
        self.send([*commands, "say " + mark])
        text, _ = self.wait(offset, mark, self.command_timeout)
        if re.search(r"Unknown or incomplete|Incorrect argument|<--\[HERE\]|Failed to execute|No entity was found", text):
            raise RuntimeError(f"Rejected fixture command: {text[-1600:]}")
        return text

    def sprint(self, ticks):
        offset = self.log.stat().st_size
        self.send([f"tick sprint {ticks}t"])
        text, match = self.wait(offset, r"Sprint completed with [\d,.]+ ticks per second, or ([\d.]+) ms per tick", 45)
        self.tick_log_lines += sum(1 for line in text.splitlines() if line.strip()
                                   and "sprint" not in line.lower())
        return float(match[1])

    def resources(self):
        # PROCESS_MEMORY_COUNTERS begins with two DWORDs and eight SIZE_T counters.
        class Counters(ctypes.Structure):
            _fields_ = [("size", ctypes.c_uint32), ("faults", ctypes.c_uint32),
                        ("peak_rss", ctypes.c_size_t), ("rss", ctypes.c_size_t),
                        ("other", ctypes.c_size_t * 6)]

        counters = Counters()
        counters.size = ctypes.sizeof(counters)
        ok = ctypes.windll.psapi.GetProcessMemoryInfo(ctypes.c_void_p(int(self.proc._handle)),
                                                      ctypes.byref(counters), counters.size)
        if not ok:
            raise ctypes.WinError()
        return {"rss_mib": round(counters.rss / 2**20, 1), "peak_rss_mib": round(counters.peak_rss / 2**20, 1),
                "tick_log_lines": self.tick_log_lines}

    def score(self, *commands):
        text = self.commands(*commands, "scoreboard players get value ew_edge")
        match = re.search(r"value has (-?\d+) \[ew_edge\]", text)
        if not match:
            raise RuntimeError(f"Missing numeric observation: {text}")
        return int(match[1])

    def count(self, selector):
        return self.score(f"execute store result score value ew_edge if entity {selector}")

    def health(self):
        return self.score("scoreboard players set value ew_edge 0",
                          "execute as @e[tag=ew_enemy] store result score @s ew_edge run data get entity @s Health 100",
                          "execute as @e[tag=ew_enemy] run scoreboard players operation value ew_edge += @s ew_edge")

    def close(self):
        if self.proc.poll() is None:
            try:
                self.send(["stop"])
                self.proc.wait(timeout=30)
            except (OSError, subprocess.TimeoutExpired):
                self.proc.kill()
                self.proc.wait(timeout=10)
        self.proc.stdin.close()

    def __exit__(self, exc_type, *_):
        self.close()
        if exc_type is None:
            text = self.log.read_text(encoding="utf-8", errors="replace")
            if self.proc.returncode or re.search(r"/(?:ERROR|FATAL)\]|Can't keep up!", text):
                raise RuntimeError(f"Server exit/log gate failed: {self.log}")
            require_normal_save(text, self.folder / "world", self.minecraft, self.started)


def expect(observed, expected, label):
    if observed != expected:
        raise AssertionError(f"{label}: expected {expected}, observed {observed}")


def uuid_array(identifier):
    return "[I;" + ",".join(map(str, struct.unpack(">4i", uuid.UUID(identifier).bytes))) + "]"


def spawn_hero(index, *, wrong_id=False, generation=1, mode=1, position=None):
    x, z = anchor(index) if position is None else position
    uid = uuid_array(identity("stale" if wrong_id else "entity", index))
    tags = ["ew_stale"] if wrong_id or generation != 1 else ["ew_hero", f"ew_{index}"]
    data = (f'UUID:{uid},Tags:{json.dumps(tags)},SummonerUuid:"{identity("summoner", index)}",'
            f'EchoOwner:{uuid_array(identity("offline-owner", 0))},PersistenceRequired:1b,'
            f'BindingGeneration:{generation}L,ActivityMode:{mode},AlertMode:0,EnabledSkills:0,'
            f'ActivityAnchorX:{x}d,ActivityAnchorY:64d,ActivityAnchorZ:{z}d')
    return f'summon echo_warrior:{HEROES[index % len(HEROES)]}_echo {x} 64 {z} {{{data}}}'


def enemy(index, *, stationary=False):
    x, z = anchor(index)
    # Live husks retaliate. Keeping them from wandering out makes counts and damage comparable.
    return (f'summon husk {x + 2} 64 {z} {{Tags:["ew_enemy"],PersistenceRequired:1b,'
            f'NoAI:{int(stationary)}b,IsBaby:0b,Health:1024f,attributes:['
            '{id:"minecraft:max_health",base:1024d},{id:"minecraft:knockback_resistance",base:1d},'
            '{id:"minecraft:attack_damage",base:1d},{id:"minecraft:movement_speed",base:0d}]}')


def battle(server, count, windows):
    server.commands(*(enemy(i) for i in range(count)),
                    "effect give @e[tag=ew_enemy] resistance infinite 2 true",
                    "effect give @e[tag=ew_hero] regeneration infinite 3 true")
    samples = []
    for i in range(windows + 1):
        server.commands("execute as @e[tag=ew_enemy] run data modify entity @s Health set value 1024f")
        expect(server.count("@e[tag=ew_enemy]"), count, "live enemies before sample")
        expect(server.health(), 102400 * count, "reset health")
        ms = server.sprint(400)
        expect(server.count("@e[tag=ew_hero]"), count, "surviving heroes")
        expect(server.count("@e[tag=ew_enemy]"), count, "surviving opponents")
        damage = (102400 * count - server.health()) / 100
        attacked = server.score("scoreboard players set value ew_edge 0",
                                "execute as @e[tag=ew_enemy] on attacker if entity @s[tag=ew_hero] "
                                "run scoreboard players add value ew_edge 1")
        if damage <= 0 or not attacked:
            raise AssertionError(f"No verified echo combat in window {i} at population {count}: {damage}, {attacked}")
        samples.append({"mspt": ms, "enemy_health_lost": damage, "enemies_recently_hit_by_echo": attacked})
    server.commands("kill @e[tag=ew_enemy]")
    server.sprint(60)
    expect(server.count("@e[tag=ew_enemy]"), 0, "removed opponents")
    return {"warmup": samples[0], "samples": samples[1:],
            "median_mspt": statistics.median(row["mspt"] for row in samples[1:])}


def exercise(server, result, save):
    server.commands("forceload add 16 16 63 63", "scoreboard objectives add ew_edge dummy")
    server.sprint(100)
    server.commands("tick freeze", "time set midnight", "fill 16 63 16 63 63 63 stone",
                    spawn_hero(0, generation=0))
    server.sprint(30)
    expect(server.count("@e[tag=ew_stale]"), 0, "old generation, matching UUID")
    server.commands(spawn_hero(0), spawn_hero(0, wrong_id=True))
    server.sprint(30)
    expect(server.count("@e[tag=ew_hero]"), 1, "current generation")
    expect(server.count("@e[tag=ew_stale]"), 0, "wrong UUID, matching generation")
    owner = uuid_array(identity("offline-owner", 0))
    owner_text = server.commands("data get entity @e[tag=ew_0,limit=1] EchoOwner")
    if owner not in owner_text.replace(" ", "") and identity("offline-owner", 0) not in owner_text:
        raise AssertionError("Fixture entity did not retain its offline controller")
    server.commands("fill 33 64 30 33 68 34 stone", enemy(0, stationary=True))
    hp = server.health()
    server.sprint(120)
    expect(server.health(), hp, "hidden target health")
    server.commands("fill 33 64 30 33 68 34 air")
    server.sprint(160)
    visible_hp = server.health()
    if visible_hp >= hp:
        raise AssertionError("No damage after opening line of sight")
    server.commands("kill @e[tag=ew_enemy]", "fill 29 64 31 29 66 33 stone", "tp @e[tag=ew_0] 25.5 64 32.5")
    server.sprint(220)
    returned = server.commands("execute positioned 32.5 64 32.5 if entity @e[tag=ew_0,distance=..2] run say EW_AT_ANCHOR")
    if "EW_AT_ANCHOR" not in returned:
        raise AssertionError("Displaced guard failed to return to its two-block waiting radius")
    server.commands("fill 29 64 31 29 66 33 air")
    result["edges"] = {"stale_discarded": True, "hidden_hp": hp / 100, "visible_hp": visible_hp / 100,
                       "returned_after_removal": True}
    save()
    previous = 1
    for count, windows in ((5, 5), (10, 5), (20, 30)):
        server.commands(*(spawn_hero(i) for i in range(previous, count)))
        server.sprint(2000 if count == 5 else 400)
        expect(server.count("@e[tag=ew_hero]"), count, "bound population")
        result[f"idle_{count}"] = [server.sprint(400) for _ in range(5)]
        result[f"resources_idle_{count}"] = server.resources()
        result[f"combat_{count}"] = battle(server, count, windows)
        result[f"resources_after_combat_{count}"] = server.resources()
        previous = count
        save()
    result["recovery_20"] = [server.sprint(400) for _ in range(15)]
    result["resources_after_recovery"] = server.resources()
    expect(server.count("@e[tag=ew_hero]"), 20, "heroes after recovery")
    expect(server.count("@e[tag=ew_enemy]"), 0, "opponents after recovery")
    save()


def verify_saved(folder, expected=None):
    rows = read_nbt(folder / "world" / LEDGER)["data"]["bindings"]
    if expected is None:
        expected = [binding(i) for i in range(20)]
    wanted = {row["summoner_id"]: row for row in expected}
    expect(len(rows), len(wanted), "saved binding count")
    expect({r["summoner_id"] for r in rows}, set(wanted), "saved summoner IDs")
    for row in rows:
        before = wanted[row["summoner_id"]]
        for key in ("controller_id", "entity_id", "generation", "active"):
            expect(row[key], before[key], key)
        relic = row["summoner_state"]["components"]["minecraft:container"][0]["item"]
        original = before["summoner_state"]["components"]["minecraft:container"][0]["item"]
        expect(relic["id"], original["id"], "saved relic type")
        expect(relic["components"]["minecraft:custom_data"]["EchoWarriorRelicId"],
               original["components"]["minecraft:custom_data"]["EchoWarriorRelicId"], "saved relic identity")
        expect(relic["components"]["minecraft:custom_data"]["EchoWarriorActivityMode"],
               original["components"]["minecraft:custom_data"]["EchoWarriorActivityMode"], "saved activity mode")


def check_restart(folder, log, deadline):
    verify_saved(folder)
    with Console(folder, log, deadline) as server:
        server.sprint(120)
        server.commands("forceload query 32 32")
        query = ["scoreboard players set value ew_edge 0"]
        query.extend(f"execute as @e[type=echo_warrior:{kind}_echo] run scoreboard players add value ew_edge 1"
                     for kind in HEROES)
        observations = []
        for _ in range(4):
            # A sprint can finish before async chunk/entity IO. Also allow real time to elapse.
            if "EW_CHUNK_READY" not in server.commands("execute if loaded 32 64 32 run say EW_CHUNK_READY"):
                raise AssertionError("Arena chunk unavailable")
            observations.append(server.score(*query))
            if observations[-1] == 20:
                break
            time.sleep(1)
            server.sprint(100)
        expect(server.count("@e[tag=ew_enemy]"), 0, "reloaded opponents")
    verify_saved(folder)
    return {"passed": observations[-1] == 20, "expected_waiting_heroes": 20, "observed": observations,
            "saved_bindings_and_relics": 20}


def load_area(server, x, *, load):
    action = "add" if load else "remove"
    server.commands(f"forceload {action} {x - 16} 16 {x + 31} 63")
    condition = "if" if load else "unless"
    until = time.monotonic() + 20
    while time.monotonic() < until:
        server.sprint(120)
        output = server.commands(f"execute {condition} loaded {x} 64 32 run say EW_AREA_READY")
        if "EW_AREA_READY" in output:
            return
        time.sleep(.25)
    raise AssertionError(f"Arena at {x} did not reach loaded={load}")


def mode_counts(server, x, group):
    expect(server.count(f"@e[type=armor_stand,tag=ew_marker_{x}]"), 1, "vanilla persistent reference")
    counts = {}
    for i, mode in group:
        key = f'{HEROES[i % len(HEROES)]}/{"wait" if mode == 1 else "wander"}'
        selector = f'@e[type=echo_warrior:{HEROES[i % len(HEROES)]}_echo,nbt={{SummonerUuid:"{identity("summoner", i)}"'
        total = server.count(selector + "}]")
        nearby = server.count(selector + f",ActivityMode:{mode}}},x={x + 7},y=64,z=39,distance=..24]")
        counts[key] = {"total": total, "near_anchor_in_mode": nearby}
    return counts


def persistence_case(folder, report, variant, loader, deadline, result):
    # Two species in each mode at both sites; the second site stays loaded until shutdown.
    areas = {1024: [(0, 1), (2, 1), (6, 2), (8, 2)],
             2048: [(12, 1), (14, 1), (18, 2), (20, 2)]}
    rows = [binding(i, mode) for group in areas.values() for i, mode in group]
    result["artifacts"] = prepare(folder, variant, loader=loader, rows=rows)
    result["before"] = {}
    with Console(folder, report / f"{folder.name}.log", deadline) as server:
        server.commands("scoreboard objectives add ew_edge dummy")
        for x, group in areas.items():
            load_area(server, x, load=True)
            server.commands(f"fill {x - 16} 63 16 {x + 31} 63 63 stone",
                            f'summon armor_stand {x + 7} 64 39 {{Tags:["ew_marker_{x}"],NoGravity:1b}}')
            for j, (i, mode) in enumerate(group):
                server.commands(spawn_hero(i, mode=mode, position=(x + 5.5 + (j % 2) * 3, 38.5 + j // 2 * 3)))
            server.sprint(100)
            counts = mode_counts(server, x, group)
            if any(r != {"total": 1, "near_anchor_in_mode": 1} for r in counts.values()):
                raise AssertionError(f"Invalid precondition: {counts}")
            result["before"][str(x)] = counts
        server.commands("save-all flush")
        load_area(server, 1024, load=False)
        expect(server.count("@e[type=armor_stand,tag=ew_marker_1024]"), 0, "marker unloaded")
        load_area(server, 1024, load=True)
        server.sprint(200)
        result["chunk_reload"] = mode_counts(server, 1024, areas[1024])
        expect(mode_counts(server, 2048, areas[2048]), result["before"]["2048"], "untouched restart cohort")
    verify_saved(folder, rows)
    with Console(folder, report / f"{folder.name}-restart.log", deadline) as server:
        server.sprint(200)
        until = time.monotonic() + 10
        while server.count("@e[type=armor_stand,tag=ew_marker_2048]") != 1 and time.monotonic() < until:
            time.sleep(.2)
        time.sleep(2)
        server.sprint(200)
        result["restart"] = mode_counts(server, 2048, areas[2048])
    verify_saved(folder, rows)
    result["verified_disk_bindings"] = len(rows)
    return (result["chunk_reload"] == result["before"]["1024"]
            and result["restart"] == result["before"]["2048"])


def persistence_matrix(root, report, state, deadline, save):
    for loader, variant in (("fabric", "candidate"), ("neoforge", "candidate"), ("neoforge", "control")):
        key = f"{loader}-{variant}"
        state["current"] = key
        result = state["variants"][key] = {}
        save()
        try:
            result["passed"] = persistence_case(root / key, report, variant, loader, deadline, result)
        except Exception:
            result.update(passed=False, fixture_error=traceback.format_exc())
        save()
        if time.monotonic() >= deadline:
            raise TimeoutError("Persistence matrix budget exceeded")
    state["state"] = "passed" if all(item["passed"] for item in state["variants"].values()) else "failed"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run_id", help="unique edge-YYYYMMDDTHHMMSSZ name")
    parser.add_argument("--persistence", action="store_true",
                        help="compare offline wait/wander after actual chunk unload and process restart")
    args = parser.parse_args()
    if os.environ.get("COMPUTERNAME") != "FOXY-NODE" or not re.fullmatch(r"edge-\d{8}T\d{6}Z", args.run_id):
        raise ValueError("This fixture requires FOXY-NODE and a fresh run ID")
    root, report = GAMES / args.run_id, REPORTS / args.run_id
    root.mkdir()
    report.mkdir()
    started = time.monotonic()
    state = {"state": "running", "run": args.run_id, "host": "FOXY-NODE", "variants": {}}

    def save():
        state["elapsed_seconds"] = round(time.monotonic() - started, 2)
        tmp = report / "status.tmp"
        tmp.write_text(json.dumps(state, indent=2), encoding="utf-8")
        tmp.replace(report / "status.json")

    with LOCK.open("x") as lease:
        try:
            lease.write(json.dumps({"pid": os.getpid(), "run": args.run_id}))
            lease.flush()
            if args.persistence:
                persistence_matrix(root, report, state, started + 300, save)
                if state["state"] != "passed":
                    raise SystemExit("Persistence assertions failed. Inspect each cohort in status.json.")
                return
            deadline = started + 600
            for variant in ("candidate", "control"):
                folder = root / variant
                result = state["variants"][variant] = {}
                state["current"] = variant
                save()
                result["artifacts"] = prepare(folder, variant)
                with Console(folder, report / f"{variant}.log", deadline) as server:
                    exercise(server, result, save)
                if variant == "control":
                    state["variants"]["upgrade"] = {
                        "artifacts": prepare(root / "upgrade", "candidate", folder / "world")}
                result["restart"] = check_restart(folder, report / f"{variant}-restart.log", deadline)
                save()
            state["current"] = "upgrade"
            state["variants"]["upgrade"]["restart"] = check_restart(root / "upgrade", report / "upgrade.log", deadline)
            state["state"] = "passed" if all(item["restart"]["passed"] for item in state["variants"].values()) else "failed"
        except Exception:
            state.update(state="failed", error=traceback.format_exc())
            raise
        finally:
            save()
            lease.close()
            LOCK.unlink()
    if state["state"] == "failed":
        raise SystemExit("A waiting entity restoration check failed. See status.json for independent case results.")


if __name__ == "__main__":
    main()
