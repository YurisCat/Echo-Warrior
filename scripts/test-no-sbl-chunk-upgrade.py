"""Verify the four chunk-persistence candidates against saves made by the corresponding official release."""

import argparse
import importlib.util
import json
import os
from pathlib import Path
import re
import time
import traceback

from acceptance_nbt import read_nbt


spec = importlib.util.spec_from_file_location("edges", Path(__file__).with_name("test-no-sbl-combat-edges.py"))
edges = importlib.util.module_from_spec(spec)
spec.loader.exec_module(edges)

SNAPSHOT = "no-sbl-final-20261211T051153Z"
RELEASE = edges.LOCK.parent / SNAPSHOT / "old"
HASHES = {
    ("26.1.2", "fabric"): edges.HASHES,
    ("26.1.2", "neoforge"): edges.NEO_HASHES,
    ("26.3", "fabric"): {
        "control": "364eb06eb8f11007b588e54359f4c731e14a634be37ffcd1847045e3c21a00ef",
        "fabric-api": "e8acacc7836f39237c83c2a664b039647ee36f93822797acc40cda44666002ea",
        "geckolib": "0e397991dae6e1aee9a342f80b740fe4fef6d161dc8abe694c6a555317163f82",
        "smartbrainlib": "0f2e03b2e99eba834eec7c8f1f71811d6c6327fc12a1fc474273c0eabca81ab9",
    },
    ("26.3", "neoforge"): {"geckolib": "0ec0677c0e2f24fd5925aabe999dd2af2393662a26b16b00f688cf38838b08e3"},
}
AREAS = (1024, 2048)


def mode(i):
    return 1 + (i % 2 if i < 6 else 1 - i % 2)


def rows():
    bindings = [edges.binding(i, mode(i)) for i in range(12)]
    for i, row in enumerate(bindings):
        row["summoner_state"]["components"]["minecraft:custom_data"]["EchoWarriorFuel"] = 700 + i
    return bindings


def read_rows(folder):
    return {r["summoner_id"]: r for r in read_nbt(folder / "world" / edges.LEDGER)["data"]["bindings"]}


def markers(folder):
    saved = read_rows(folder)
    return [bool(saved[edges.identity("summoner", i)].get("chunk_entity", False)) for i in range(12)]


def prepare(folder, mc, loader, package, manifest, world=None):
    runtime = edges.GAMES / SNAPSHOT / f"{mc}-{loader}-upgrade"
    name = f"echo-warrior-{loader}-{mc}-0.4.2.jar"
    hashes = dict(HASHES[mc, loader])
    deps = ["geckolib"] + (["fabric-api"] if loader == "fabric" else [])
    key = "candidate" if world else "control"
    if world:
        hashes[key] = manifest[name]
    else:
        deps.append("smartbrainlib")
    sources = {dep: next((runtime / "mods").glob(dep + "-*.jar")) for dep in deps}
    sources[key] = (package if world else RELEASE) / name
    return edges.prepare_instance(folder, loader, runtime, sources, hashes, world, rows(), runtime / "world")


def marker_ready(server, area):
    until = time.monotonic() + 15
    while server.count(f"@e[type=armor_stand,tag=ew_marker_{area}]") != 1:
        if time.monotonic() >= until:
            raise AssertionError(f"Marker at {area} failed to load")
        time.sleep(.2)
        server.sprint(60)


def make_old_save(folder, mc, report, deadline):
    artifacts = prepare(folder, mc, "fabric", None, None)
    with edges.Console(folder, report / f"{mc}-official.log", deadline, mc) as server:
        server.commands("scoreboard objectives add ew_edge dummy", "difficulty peaceful")
        for n, area in enumerate(AREAS):
            edges.load_area(server, area, load=True)
            server.commands(f"fill {area - 16} 63 16 {area + 31} 63 63 stone",
                            f'summon armor_stand {area + 7} 64 39 {{Tags:["ew_marker_{area}"],NoGravity:1b}}')
            for j in range(6):
                i = 6 * n + j
                server.commands(edges.spawn_hero(i, mode=mode(i), position=(area + 3.5 + 3 * (j % 3), 36.5 + 3 * (j // 3))))
        server.sprint(120)
        edges.expect(server.count("@e[tag=ew_hero]"), 12, "official release live population")
        server.commands("save-all flush")
        edges.load_area(server, AREAS[1], load=False)
        edges.expect(server.count("@e[tag=ew_hero]"), 6, "only the ticketed site remains loaded")
    edges.verify_saved(folder, rows())
    old = read_rows(folder)
    for row in old.values():
        assert "chunk_entity" not in row and row["snapshot"]["dimension"] == "minecraft:overworld"
        assert row["snapshot"]["health"] > 0
    return artifacts


def verify_entities(server, original, indices, *, native):
    counts = {}
    for i in indices:
        row = original[edges.identity("summoner", i)]
        snap = row["snapshot"]
        kind = edges.HEROES[i % 6]
        selector = f'@e[type=echo_warrior:{kind}_echo,nbt={{SummonerUuid:"{row["summoner_id"]}"'
        edges.expect(server.count(selector + "}]"), 1, f"{i}: number of entities for binding")
        extra = (f',ActivityMode:{mode(i)},BindingGeneration:1L,UUID:{edges.uuid_array(row["entity_id"])}'
                 f',EchoOwner:{edges.uuid_array(row["controller_id"])}')
        for axis in "xyz":
            extra += f',ActivityAnchor{axis.upper()}:{snap[axis]!r}d'
        native_tag = ",tag=ew_native" if native else ""
        edges.expect(server.count(selector + extra + "}" + native_tag + "]"), 1, f"{i}: UUID, mode, owner and anchor")
        counts[str(i)] = 1
    return counts


def fuel(row):
    return row["summoner_state"]["components"]["minecraft:custom_data"]["EchoWarriorFuel"]


def verify_disk(folder, original):
    edges.verify_saved(folder, rows())
    saved = read_rows(folder)
    for sid, old in original.items():
        row = saved[sid]
        assert row["chunk_entity"] and row["snapshot"]["health"] == old["snapshot"]["health"], sid
        edges.expect(fuel(row), fuel(old), "fuel after automatic restoration")
    return saved


def candidate_case(folder, mc, loader, package, manifest, legacy, report, deadline, result):
    result["artifacts"] = prepare(folder, mc, loader, package, manifest, legacy / "world")
    original = read_rows(legacy)
    with edges.Console(folder, report / f"{folder.name}.log", deadline, mc) as server:
        marker_ready(server, AREAS[0])
        server.sprint(240)
        result["first_site"] = verify_entities(server, original, range(6), native=False)
        edges.expect(server.count("@e[type=armor_stand,tag=ew_marker_2048]"), 0, "dormant site")
        server.commands("save-all flush")
        edges.expect(markers(folder), [True] * 6 + [False] * 6, "migration limited to loaded site")
        edges.load_area(server, AREAS[1], load=True)
        marker_ready(server, AREAS[1])
        server.sprint(240)
        result["both_sites"] = verify_entities(server, original, range(12), native=False)
        for hero in edges.HEROES:
            server.commands(f"tag @e[type=echo_warrior:{hero}_echo] add ew_native")
        # This vanilla tag is absent from the binding snapshot. A second reconstruction cannot pass.
        server.commands("save-all flush")
        edges.load_area(server, AREAS[1], load=False)
        edges.expect(server.count("@e[tag=ew_native]"), 6, "real unload")
        edges.load_area(server, AREAS[1], load=True)
        marker_ready(server, AREAS[1])
        result["chunk_reload"] = verify_entities(server, original, range(12), native=True)
    verify_disk(folder, original)
    with edges.Console(folder, report / f"{folder.name}-restart.log", deadline, mc) as server:
        for x in AREAS:
            marker_ready(server, x)
        server.sprint(160)
        result["restart"] = verify_entities(server, original, range(12), native=True)
        server.commands("save-all flush")
        accepted = verify_disk(folder, original)
        result["verified_bindings_and_fuel"] = len(accepted)
        # The packaged progression suite creates live combatants in the origin chunks.
        # The away-from-spawn, peaceful migration world has no player to load them.
        server.commands("difficulty normal", "forceload add 0 0 47 47")
        for x, z in ((8, 8), (22, 8), (17, 16), (40, 40)):
            tag = f"qa_skill_ready_{x}_{z}"
            until = time.monotonic() + 15
            while "EW_SKILL_CHUNK" not in server.commands(f"execute if loaded {x} 96 {z} run say EW_SKILL_CHUNK"):
                if time.monotonic() > until:
                    raise TimeoutError(f"Progression fixture chunk not ready: {x}, {z}")
                time.sleep(.2)
            server.commands(f'summon minecraft:marker {x} 96 {z} {{Tags:["{tag}"]}}')
            while server.count(f"@e[type=marker,tag={tag}]") != 1:
                if time.monotonic() > until:
                    raise TimeoutError(f"Progression fixture section not ready: {x}, {z}")
                time.sleep(.2)
            server.commands(f"kill @e[type=marker,tag={tag}]")
        offset = server.log.stat().st_size
        server.send(["echo_warrior progression_selftest"])
        output, match = server.wait(offset, r"\[EchoProgressionSelfTest\] (PASS|FAIL)", 60)
        result["packaged_follow_and_save_guard"] = "FOLLOW SAFETY SELFTEST PASSED heroes=6" in output
        if match[1] != "PASS" or not result["packaged_follow_and_save_guard"]:
            raise AssertionError(f"Packaged progression and follow guard failed: {server.log}")
    # The independent accessory suite registers its own summoners. Audit our original
    # twelve again after shutdown; the exact global count was checked before running it.
    final = read_rows(folder)
    result["additional_progression_fixtures"] = len(set(final) - set(accepted))
    edges.expect({sid for sid, row in final.items() if row.get("active")}, set(accepted),
                 "active bindings after the progression suite")
    for sid, prior in accepted.items():
        for field in ("entity_id", "generation", "controller_id", "active", "chunk_entity"):
            edges.expect(final[sid][field], prior[field], f"post-self-test {field}")
        edges.expect(fuel(final[sid]), fuel(prior), "original binding fuel after final save")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("run")
    parser.add_argument("package", type=Path, help="verified four-JAR bundle extracted on FOXY")
    parser.add_argument("--legacy-run", help="reuse the two normally stopped official seed worlds from a previous run")
    args = parser.parse_args()
    if os.environ.get("COMPUTERNAME") != "FOXY-NODE" or not re.fullmatch(r"edge-\d{8}T\d{6}Z", args.run):
        raise ValueError("Requires FOXY-NODE and a new run ID")
    if args.legacy_run and not re.fullmatch(r"edge-\d{8}T\d{6}Z", args.legacy_run):
        raise ValueError("Invalid legacy run ID")
    manifest = {name: h for h, name in (line.split() for line in (args.package / "SHA256SUMS.txt").read_text().splitlines())}
    root, report = edges.GAMES / args.run, edges.REPORTS / args.run
    root.mkdir()
    report.mkdir()
    started = time.monotonic()
    deadline = started + 600
    state = {"state": "running", "run": args.run, "legacy": {}, "cases": {}}

    def save():
        state["seconds"] = round(time.monotonic() - started, 1)
        tmp = report / "status.tmp"
        tmp.write_text(json.dumps(state, indent=2), encoding="utf-8")
        tmp.replace(report / "status.json")

    with edges.LOCK.open("x") as lease:
        try:
            lease.write(json.dumps({"pid": os.getpid(), "run": args.run}))
            lease.flush()
            for mc in ("26.1.2", "26.3"):
                old = root / f"{mc}-official"
                state["current"] = old.name
                save()
                if args.legacy_run:
                    old = edges.GAMES / args.legacy_run / old.name
                    source_report = edges.REPORTS / args.legacy_run
                    prior = json.loads((source_report / "status.json").read_text(encoding="utf-8"))
                    artifacts = prior["legacy"][mc]
                    edges.expect(artifacts, {p.name: edges.checksum(p) for p in (old / "mods").glob("*.jar")}, "seed mods")
                    edges.expect(artifacts[f"echo-warrior-fabric-{mc}-0.4.2.jar"], HASHES[mc, "fabric"]["control"], "release hash")
                    edges.require_normal_save((source_report / f"{mc}-official.log").read_text(encoding="utf-8"),
                                              old / "world", mc, 0)
                    edges.verify_saved(old, rows())
                    edges.expect(markers(old), [False] * 12, "unmigrated official world")
                    state["legacy"][mc] = artifacts
                    state["legacy_run"] = args.legacy_run
                else:
                    state["legacy"][mc] = make_old_save(old, mc, report, deadline)
                for loader in ("fabric", "neoforge"):
                    folder = root / f"{mc}-{loader}"
                    state["current"] = folder.name
                    result = state["cases"][folder.name] = {}
                    save()
                    try:
                        candidate_case(folder, mc, loader, args.package, manifest, old, report, deadline, result)
                        result["passed"] = True
                    except Exception:
                        result.update(passed=False, error=traceback.format_exc())
                    save()
            state["state"] = "passed" if all(v["passed"] for v in state["cases"].values()) else "failed"
        except Exception:
            state.update(state="fixture-error", error=traceback.format_exc())
        finally:
            save()
            lease.close()
            edges.LOCK.unlink()
    if state["state"] != "passed":
        raise SystemExit("Check individual case evidence in status.json")


if __name__ == "__main__":
    main()
