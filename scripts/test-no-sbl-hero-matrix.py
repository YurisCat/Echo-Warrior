"""Exercise six isolated, bound heroes on the actual eight FOXY playtest JARs."""
import argparse
import gzip
import importlib
import json
import os
from pathlib import Path
import re
import shutil
import socket
import subprocess
import time
import traceback
import uuid
import zipfile

from acceptance_nbt import read_nbt
from server_save_evidence import require_normal_save

e = importlib.import_module("test-no-sbl-combat-edges")
BASE = e.GAMES / "no-sbl-final-20261211T051153Z"
PLAYTEST = "2851d9c6949935795ae6445920d434b3f50532de792b468fb4d48a5cb9e0e110"
LINES = ("26.1.2-fabric", "1.21.1-neoforge", "1.20.1-forge", "26.3-neoforge",
         "1.20.1-fabric", "1.21.1-fabric", "26.1.2-neoforge", "26.3-fabric")


def origin(i):
    return 1028 + (i % 3) * 16, 24 + (i // 3) * 16


def ledger_path(mc):
    if mc.startswith("26."):
        return e.LEDGER
    return Path("data") / f"echo_warrior_bindings_{mc.replace('.', '')}.dat"


def legacy_binding(i, mc):
    relic = e.binding(i)["summoner_state"]["components"]["minecraft:container"][0]["item"]
    row = {"Summoner": uuid.UUID(e.identity("summoner", i)), "Spirit": uuid.UUID(e.identity("entity", i)),
           "Controller": uuid.UUID(e.identity("offline-owner", 0)), "Active": True, "Generation": 1, "Fuel": 850 + i}
    if mc == "1.20.1":
        row["Contents"] = [{"Slot": 7, "id": relic["id"], "Count": 1, "tag": relic["components"]["minecraft:custom_data"]}]
    else:
        row.update(Relic=relic, FuelInitialized=True, ActivityMode=1, AlertMode=0, EnabledSkills=0)
    return row


def prepare(folder, mc, loader, bundle, official, *, seed_bindings=True, forge_47428=False):
    runtime = BASE / f"{mc}-{loader}-upgrade"
    folder.mkdir()
    for directory in ("libraries", "versions", ".fabric/server", ".fabric/remappedJars"):
        src = runtime / directory
        if forge_47428 and directory == "libraries":
            src = e.LOCK.parent / "perf-forge-47428-dec12/runtime/libraries"
            # The player-report cache contains launch arguments for several Forge versions.
            shutil.copy2(src / "net/minecraftforge/forge/1.20.1-47.4.28/win_args.txt", folder / "forge-args.txt")
        if src.is_dir():
            shutil.copytree(src, folder / directory, copy_function=os.link)
    for filename in ("eula.txt", "server.jar", "fabric-server-launcher.properties"):
        if (runtime / filename).is_file():
            shutil.copy2(runtime / filename, folder / filename)
    if loader == "fabric":
        [launcher] = runtime.glob("fabric-server*.jar")
        shutil.copy2(launcher, folder / launcher.name)
    mods = folder / "mods"
    mods.mkdir()
    for dep in (runtime / "mods").glob("*.jar"):
        if dep.name.lower().startswith(("geckolib-", "fabric-api-")):
            shutil.copy2(dep, mods / dep.name)
    name = f"echo-warrior-{loader}-{mc}-0.4.2.jar"
    key = f"{mc}/{loader}/{name}"
    dest = mods / name
    if official:
        old = e.LOCK.parent / BASE.name / "old" / name
        release = json.loads((runtime / "upgrade-evidence.json").read_text())
        shutil.copy2(old, dest)
        e.expect(e.checksum(dest), release["old"], "official build")
        [sbl] = (runtime / "mods").glob("*mart*rain*ib*.jar")
        shutil.copy2(sbl, mods / sbl.name)
    else:
        dest.write_bytes(bundle.read(key))
        checks = {p: h for h, p in (line.split() for line in bundle.read("SHA256SUMS.txt").decode().splitlines())}
        e.expect(e.checksum(dest), checks[key], "shipped build")
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]
    (folder / "server.properties").write_text(
        f"server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\npause-when-empty-seconds=-1\nuse-native-transport=false\n"
        "level-name=world\nlevel-type=minecraft\\:flat\nlevel-seed=12042612\ngenerate-structures=false\n"
        'generator-settings={"biome":"minecraft:plains","layers":[{"block":"minecraft:bedrock","height":1},'
        '{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}]}\n'
        "view-distance=3\nsimulation-distance=3\nmax-players=1\ndifficulty=normal\n")
    artifacts = {p.name: e.checksum(p) for p in mods.glob("*.jar")}
    if not seed_bindings:
        return artifacts
    path = folder / "world" / ledger_path(mc)
    path.parent.mkdir(parents=True)
    version = read_nbt(runtime / "world" / ledger_path(mc))["DataVersion"]
    if mc.startswith("26."):
        rows = [e.binding(i) for i in range(6)]
        for i, row in enumerate(rows):
            row["summoner_state"]["components"]["minecraft:custom_data"]["EchoWarriorFuel"] = 850 + i
        data = {"schema_version": 1, "bindings": rows}
    else:
        data = {"Bindings": [legacy_binding(i, mc) for i in range(6)]}
    path.write_bytes(gzip.compress(b"\x0a\0\0" + e.encode({"DataVersion": version, "data": data})[1]))
    return artifacts


class Server(e.Console):
    def __enter__(self):
        self.started = time.time()
        version = {"1.20.1": 17, "1.21.1": 21}.get(self.minecraft, 25)
        java = Path(f"D:/Tools-Terminal/EchoWarrior/jdk-{version}/bin/java.exe")
        launchers = list(self.folder.glob("fabric-server*.jar"))
        if launchers:
            launch = ["-jar", launchers[0].name]
        elif (self.folder / "forge-args.txt").is_file():
            launch = ["@forge-args.txt"]
        else:
            [args] = (self.folder / "libraries/net").glob("*/*/*/win_args.txt")
            launch = ["@" + str(args.relative_to(self.folder))]
        with self.log.open("wb") as stream:
            self.proc = subprocess.Popen([java, "-Xms512M", "-Xmx2304M", "-XX:ActiveProcessorCount=4", *launch, "nogui"],
                                         cwd=self.folder, stdin=subprocess.PIPE, stdout=stream, stderr=subprocess.STDOUT,
                                         creationflags=subprocess.CREATE_NO_WINDOW)
        try:
            self.wait(0, r"Done \([^)]+\)!", 140)
        except BaseException:
            self.close()
            raise
        return self

    def __exit__(self, exc_type, *_):
        self.close()
        if exc_type is None:
            text = self.log.read_text(encoding="utf-8", errors="replace")
            e.expect(self.proc.returncode, 0, "server exit")
            require_normal_save(text, self.folder / "world", self.minecraft, self.started)
            if re.search(r"/FATAL\]|Exception ticking|Failed to save|Duplicate UUID|Unidentified mapping"
                         r"|No key memories in MapLike", text, re.I):
                raise AssertionError(f"Server error in {self.log}")

    def advance(self, ticks):
        if self.minecraft == "1.20.1":
            time.sleep(ticks / 20)
        else:
            self.sprint(ticks)

    def loaded(self):
        deadline = time.monotonic() + 30
        while "EW_LOADED" not in self.commands("execute if loaded 1028 64 24 if loaded 1071 64 47 run say EW_LOADED"):
            if time.monotonic() > deadline:
                raise TimeoutError("Arena loading")
            time.sleep(.3)


def hero(i, mc):
    x, z = origin(i)
    if mc.startswith("26."):
        return e.spawn_hero(i, position=(x + .5, z + .5))
    owner = e.uuid_array(e.identity("offline-owner", 0))
    sid = e.uuid_array(e.identity("summoner", i))
    if i == 0:
        fields = f"Owner:{owner},EchoWarriorSummonerId:{sid},"
        prefix = "EchoWarrior"
    else:
        if i == 5:
            sid = f'"{e.identity("summoner", i)}"'
        fields = f"EchoOwner:{owner},SummonerUuid:{sid},"
        prefix = ""
    fields += (f"{prefix}BindingGeneration:1L,{prefix}ActivityMode:1,{prefix}AlertMode:0,{prefix}EnabledSkills:0,"
               f"{prefix}ActivityAnchorX:{x}.5d,{prefix}ActivityAnchorY:64d,{prefix}ActivityAnchorZ:{z}.5d")
    return (f"summon echo_warrior:{e.HEROES[i]}_echo {x}.5 64 {z}.5 "
            f'{{UUID:{e.uuid_array(e.identity("entity", i))},Tags:["ew_hero","ew_{i}"],PersistenceRequired:1b,{fields}}}')


def mob(i, round_name, distance):
    x, z = origin(i)
    return (f"summon husk {x + distance}.5 64 {z}.5 "
            f'{{Tags:["probe","enemy_{i}","{round_name}"],IsBaby:0b,PersistenceRequired:1b,NoAI:1b}}')


def verify_population(server):
    for i, kind in enumerate(e.HEROES):
        e.expect(server.count(f"@e[type=echo_warrior:{kind}_echo]"), 1, f"{kind} total")
        uid = e.uuid_array(e.identity("entity", i))
        e.expect(server.count(f"@e[type=echo_warrior:{kind}_echo,tag=ew_{i},nbt={{UUID:{uid}}}]"), 1, kind)


def target_hp(server, tag):
    return server.score(f"execute store result score value ew_edge run data get entity @e[tag={tag},limit=1] Health 100")


def probe(server, label, distance, record, *, hidden=False):
    server.commands(*(mob(i, label, distance) for i in range(6)))
    e.expect(server.count("@e[tag=probe]"), 6, "six targets")
    initial = [target_hp(server, f"enemy_{i}") for i in range(6)]
    e.expect(initial, [2000] * 6, "fresh target health")
    if hidden:
        server.advance(70)
        for i, kind in enumerate(e.HEROES):
            e.expect(target_hp(server, f"enemy_{i}"), 2000, f"{kind} through solid wall")
        record["hidden_undamaged"] = list(e.HEROES)
        server.commands(*(wall(i, "air") for i in range(6)))
    hits = record[label] = {}
    for ticks in range(10, 161, 10):
        server.advance(10)
        commands = []
        for i, kind in enumerate(e.HEROES):
            if kind in hits:
                continue
            target = f"@e[tag=enemy_{i},tag={label}]"
            commands.append(f"execute as {target} on attacker if entity @s[tag=ew_{i}] run say EW_CONTACT_{i}")
        text = server.commands(*commands)
        for i, kind in enumerate(e.HEROES):
            if kind not in hits and f"EW_CONTACT_{i}" in text:
                hp = target_hp(server, f"enemy_{i}")
                if hp < initial[i]:
                    hits[kind] = {"hp": hp / 100, "sample": ticks // 10}
        if len(hits) == 6:
            break
    record[label + "_missing"] = sorted(set(e.HEROES) - hits.keys())
    if record[label + "_missing"]:
        for i, kind in enumerate(e.HEROES):
            if kind in hits:
                continue
            detail = server.commands(f"data get entity @e[tag=ew_{i},limit=1] Pos",
                                     f"data get entity @e[tag=enemy_{i},limit=1] Pos",
                                     f"data get entity @e[tag=enemy_{i},limit=1] Health")
            record.setdefault("misses", {}).setdefault(label, {})[kind] = detail
            server.commands(f"execute at @e[tag=ew_{i},limit=1] run tp @e[tag=enemy_{i}] ~1 ~ ~")
        server.advance(60)
        record[label + "_closer_hits"] = [kind for i, kind in enumerate(e.HEROES) if kind not in hits and
            "EW_CLOSE" in server.commands(f"execute as @e[tag=enemy_{i}] on attacker if entity @s[tag=ew_{i}] run say EW_CLOSE")]
    server.commands("execute if entity @e[tag=probe] run kill @e[tag=probe]")
    server.advance(95)
    e.expect(server.count("@e[tag=probe]"), 0, "old target removal")
    verify_population(server)


def wall(i, block):
    x, z = origin(i)
    return f"fill {x + 1} 64 {z - 6} {x + 1} 69 {z + 6} {block}"


def verify_ledger(folder, mc):
    data = read_nbt(folder / "world" / ledger_path(mc))["data"]
    modern = mc.startswith("26.")
    rows = data["bindings" if modern else "Bindings"]
    e.expect(len(rows), 6, "disk population")
    for i, kind in enumerate(e.HEROES):
        sid = e.identity("summoner", i)
        if modern:
            row = next(r for r in rows if r["summoner_id"] == sid)
            state = row["summoner_state"]["components"]
            relic = state["minecraft:container"][0]["item"]
            fuel = state["minecraft:custom_data"]["EchoWarriorFuel"]
            fields = (row["entity_id"], row["controller_id"], row["generation"], row["active"])
        else:
            def as_uuid(value):
                return str(uuid.UUID(bytes=b"".join(v.to_bytes(4, "big", signed=True) for v in value)))
            row = next(r for r in rows if as_uuid(r["Summoner"]) == sid)
            fields = (as_uuid(row["Spirit"]), as_uuid(row["Controller"]), row["Generation"], row["Active"])
            relic = row["Relic"] if mc == "1.21.1" else next(c for c in row["Contents"] if c["Slot"] == 7)
            fuel = row["Fuel"]
        e.expect(fields, (e.identity("entity", i), e.identity("offline-owner", 0), 1, True), kind)
        e.expect(relic["id"], f"echo_warrior:{kind}_relic", "relic")
        e.expect(fuel, 850 + i, "fuel")


def interrupt_attacks(folder, report, mc, record, save):
    """Challenge the first impact of two delayed goals and the legionary's second strike."""
    if mc == "1.20.1":
        raise ValueError("Tick-controlled test needs 1.21.1 or newer")
    record["phase"] = "interrupt"
    # The 1.21.1 Aztec still needs contact when movement is pinned.
    distances = {0: 1, 1: 1 if mc == "1.21.1" else 2, 3: 2}
    indices = tuple(distances)
    save()
    with Server(folder, report / f"{folder.name}.log", time.monotonic() + 300, mc) as server:
        server.commands("scoreboard objectives add ew_edge dummy", "time set midnight", "forceload add 1024 16 1071 47")
        server.loaded()
        server.sprint(60)
        server.commands("tick freeze")
        for i in indices:
            x, z = origin(i)
            server.commands(f"fill {x-4} 63 {z-7} {x+11} 70 {z+7} stone hollow", hero(i, mc))
        server.sprint(60)
        server.commands("effect give @e[tag=ew_hero] slowness infinite 9 true")
        for trial in ("positive", "wall", "switch"):
            observed = record[trial] = {}
            for i in indices:
                x, z = origin(i)
                server.commands(f"tp @e[tag=ew_{i}] {x}.5 64 {z}.5 -90 0", mob(i, "original", distances[i]))
            server.sprint(10)
            for i in indices:
                target = server.commands(f"execute as @e[tag=ew_{i}] on target if entity @s[tag=enemy_{i}] run say EW_LOCKED")
                e.expect("EW_LOCKED" in target, True, f"{trial} {e.HEROES[i]} acquired target")
            # At this point the delayed swings have a committed target. The
            # legionary's first impact must occur before testing his follow-up.
            for _ in range(6):
                first = target_hp(server, "enemy_0")
                if first < 2000:
                    break
                server.sprint(1)
            if not 0 < first < 2000:
                raise AssertionError("No first Roman strike")
            for i in indices:
                hp = target_hp(server, f"enemy_{i}")
                e.expect(hp, first if i == 0 else 2000, "intervention before delayed impact")
                observed[e.HEROES[i]] = {"before": hp / 100}
            if trial == "wall":
                for i in indices:
                    x, z = origin(i)
                    if distances[i] == 1:
                        server.commands(f"tp @e[tag=enemy_{i}] {x+2}.5 64 {z}.5")
                server.commands(*(wall(i, "stone") for i in indices))
            elif trial == "switch":
                for i in indices:
                    x, z = origin(i)
                    server.commands(f"tp @e[tag=enemy_{i}] {x+10}.5 64 {z}.5",
                                    f'summon husk {x+distances[i]}.5 64 {z}.5 {{Tags:["probe","new_{i}"],NoAI:1b,PersistenceRequired:1b}}')
            server.sprint(13)
            for i in indices:
                obs = observed[e.HEROES[i]]
                obs["old_hp"] = target_hp(server, f"enemy_{i}") / 100
                if trial == "positive":
                    obs["passed"] = obs["old_hp"] < obs["before"]
                else:
                    obs["passed"] = obs["old_hp"] == obs["before"]
                if trial == "switch":
                    obs["new_hp"] = target_hp(server, f"new_{i}") / 100
                    obs["passed"] &= obs["new_hp"] == 20
            save()
            if trial == "wall":
                server.commands(*(wall(i, "air") for i in indices))
                for i in indices:
                    if distances[i] == 1:
                        x, z = origin(i)
                        server.commands(f"tp @e[tag=enemy_{i}] {x+1}.5 64 {z}.5")
            if trial != "positive":
                server.sprint(110)
                for i in indices:
                    obs = observed[e.HEROES[i]]
                    tag = f"new_{i}" if trial == "switch" else f"enemy_{i}"
                    obs["recovered"] = (server.count(f"@e[tag={tag}]") == 0
                                        or target_hp(server, tag) < 100 * obs["before"])
                    obs["passed"] &= obs["recovered"]
            server.commands("execute if entity @e[tag=probe] run kill @e[tag=probe]")
            server.sprint(120)
            e.expect(server.count("@e[tag=probe]"), 0, "arena reset")
        record["passed"] = all(obs["passed"] for key in ("positive", "wall", "switch") for obs in record[key].values())
    record["phase"] = "verified"


def exercise(folder, report, mc, record, save, official):
    deadline = time.monotonic() + 420
    for restart in ((False,) if official else (False, True)):
        name = folder.name + ("-restart" if restart else "")
        record["phase"] = name
        save()
        with Server(folder, report / f"{name}.log", deadline, mc) as server:
            if not restart:
                server.commands("scoreboard objectives add ew_edge dummy", "time set midnight", "forceload add 1024 16 1071 47")
            server.loaded()
            server.advance(60)
            if mc != "1.20.1":
                server.commands("tick freeze")
            if not restart:
                for i in range(6):
                    x, z = origin(i)
                    server.commands(f"fill {x-4} 63 {z-7} {x+11} 70 {z+7} stone hollow", wall(i, "stone"), hero(i, mc))
                server.advance(50)
            verify_population(server)
            if restart:
                probe(server, "restart", 6, record)
            else:
                probe(server, "opened", 2, record, hidden=True)
                probe(server, "replacement", 6, record)
            server.commands("save-all flush")
            save()
        verify_ledger(folder, mc)
    record["phase"] = "verified"
    record["passed"] = not any(v for k, v in record.items() if k.endswith("_missing"))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run")
    parser.add_argument("package", type=Path)
    parser.add_argument("--package-sha256", default=PLAYTEST, help="Expected SHA-256 of an updated playtest ZIP")
    parser.add_argument("lines", choices=LINES, nargs="+")
    parser.add_argument("--official", action="store_true")
    parser.add_argument("--interrupt", action="store_true")
    parser.add_argument("--forge-47428", action="store_true", help="Use the 1.20.1 Forge player report runtime")
    args = parser.parse_args()
    if args.forge_47428 and args.lines != ["1.20.1-forge"]:
        parser.error("--forge-47428 requires 1.20.1-forge alone")
    if os.environ.get("COMPUTERNAME") != "FOXY-NODE" or not re.fullmatch(r"heroes-\d{8}T\d{6}Z", args.run):
        raise ValueError("Fresh FOXY run required")
    root, report = e.GAMES / args.run, e.REPORTS / args.run
    root.mkdir()
    report.mkdir()
    e.expect(e.checksum(args.package), args.package_sha256.lower(), "playtest archive")
    state = {"run": args.run, "zip": args.package_sha256.lower(), "official": args.official, "interrupt": args.interrupt,
             "forge_47428": args.forge_47428, "state": "running", "cases": {}}
    def save():
        temp = report / "result.tmp"
        temp.write_text(json.dumps(state, indent=2), encoding="utf-8")
        temp.replace(report / "result.json")

    with zipfile.ZipFile(args.package) as bundle, e.LOCK.open("x") as lock:
        try:
            lock.write(args.run)
            lock.flush()
            for line in args.lines:
                record = state["cases"][line] = {"phase": "prepare", "passed": False}
                save()
                try:
                    mc, loader = line.split("-")
                    record["artifacts"] = prepare(root / line, mc, loader, bundle, args.official,
                                                  forge_47428=args.forge_47428)
                    if args.interrupt:
                        interrupt_attacks(root / line, report, mc, record, save)
                    else:
                        exercise(root / line, report, mc, record, save, args.official)
                except Exception:
                    record["passed"] = False
                    record["error"] = traceback.format_exc()
                save()
            state["state"] = "passed" if all(r["passed"] for r in state["cases"].values()) else "failed"
        finally:
            save()
            lock.close()
            e.LOCK.unlink()
    return int(state["state"] != "passed")


if __name__ == "__main__":
    raise SystemExit(main())
