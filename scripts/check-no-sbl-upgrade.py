"""Verify removal of SBL, a second start and optional modpack coexistence on a populated QA save."""

import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import socket
import subprocess
import time

from acceptance_nbt import read_nbt
from server_save_evidence import require_normal_save


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def bindings(world, modern):
    pattern = "*echo_bindings.dat" if modern else "echo_warrior_bindings_*.dat"
    files = list(world.rglob(pattern))
    if len(files) != 1:
        raise ValueError(f"Expected one binding ledger in the fixture: {files}")
    data = read_nbt(files[0])["data"]
    fields = (("summoner_id", "controller_id", "entity_id", "generation", "active", "summoner_state")
              if modern else ("Summoner", "Controller", "Spirit", "Generation", "Active", "Contents", "Relic", "Accessories"))
    rows = data.get("bindings" if modern else "Bindings", [])
    if not rows or not any(row.get(fields[4]) for row in rows):
        raise ValueError("Fixture requires an active binding")
    stable = [{key: row.get(key) for key in fields} for row in rows]
    return sorted(stable, key=lambda row: str(row[fields[0]]))


def boot(case, java, args, world, mc, label):
    path = case / (label + ".log")
    started = time.time()
    with path.open("w", encoding="utf-8") as log:
        proc = subprocess.Popen([str(java), "-Xms512M", "-Xmx2304M", *args], cwd=case,
                                stdin=subprocess.PIPE, stdout=log, stderr=subprocess.STDOUT,
                                text=True, encoding="utf-8", creationflags=subprocess.CREATE_NO_WINDOW)
        try:
            until = time.monotonic() + 180
            while proc.poll() is None and time.monotonic() < until:
                text = path.read_text(encoding="utf-8", errors="replace")
                if re.search(r'Done \([^)]+\)!', text):
                    proc.stdin.write("save-all flush\nstop\n")
                    proc.stdin.flush()
                    if proc.wait(timeout=90) != 0:
                        raise RuntimeError(f"Server exited abnormally: {path}")
                    final = path.read_text(encoding="utf-8", errors="replace")
                    require_normal_save(final, world, mc, started)
                    if label != "released-with-sbl" and ("Unidentified mapping from registry" in final
                                                         or "unidentified mappings in this world" in final):
                        raise RuntimeError(f"Unresolved registry migration: {path}")
                    if label != "released-with-sbl" and "No key memories in MapLike" in final:
                        raise RuntimeError(f"Legacy Brain decoded without memories: {path}")
                    return
                time.sleep(0.5)
            raise RuntimeError(f"Server did not finish startup: {path}")
        finally:
            if proc.poll() is None:
                proc.kill()
                proc.wait()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ("fixture", "old", "candidate", "case", "java"):
        parser.add_argument("--" + key, required=True, type=Path)
    for key in ("minecraft", "loader", "old-sha", "candidate-sha"):
        parser.add_argument("--" + key, required=True)
    args = parser.parse_args()
    if os.environ.get("COMPUTERNAME") != "FOXY-NODE":
        raise RuntimeError("Run the server migration on FOXY-NODE")
    if digest(args.old) != args.old_sha or digest(args.candidate) != args.candidate_sha:
        raise ValueError("Input JAR checksum mismatch")
    case = args.case.resolve()
    case.mkdir(parents=True, exist_ok=False)
    fixture = args.fixture.resolve()
    modern = args.minecraft.startswith("26.")
    source_world = fixture / ("acceptance-world" if modern else "world")
    before = bindings(source_world, modern)
    world = case / "world"
    shutil.copytree(source_world, world, ignore=shutil.ignore_patterns("session.lock"))
    for name in ("libraries", ".fabric/server", ".fabric/remappedJars", "versions"):
        if (fixture / name).is_dir():
            shutil.copytree(fixture / name, case / name)
    shutil.copytree(fixture / "mods", case / "mods",
                    ignore=shutil.ignore_patterns("echo-warrior*.jar"))
    [sbl] = [p for p in (case / "mods").glob("*.jar") if "smartbrainlib" in p.name.lower()]
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]
    (case / "server.properties").write_text(
        f"server-ip=127.0.0.1\nserver-port={port}\nlevel-name=world\nonline-mode=false\n"
        "max-players=1\nview-distance=3\nsimulation-distance=3\n", encoding="utf-8")
    (case / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    if args.loader == "fabric":
        [launcher] = list(fixture.glob("fabric-server*.jar"))
        for p in (launcher, fixture / "server.jar", fixture / "fabric-server-launcher.properties"):
            if p.exists():
                shutil.copy2(p, case / p.name)
        command = ["-jar", launcher.name, "nogui"]
    else:
        group = "net/minecraftforge/forge" if args.loader == "forge" else "net/neoforged/neoforge"
        [launch] = (case / "libraries" / group).glob("*/win_args.txt")
        command = ["@" + str(launch.relative_to(case)), "nogui"]
    mod = case / "mods/echo-warrior-under-test.jar"
    report = {"old": args.old_sha, "candidate": args.candidate_sha, "boots": []}
    try:
        for label in ("released-with-sbl", "candidate-without-sbl", "candidate-restart", "candidate-with-sbl"):
            if label == "released-with-sbl":
                shutil.copy2(args.old, mod)
            elif label == "candidate-without-sbl":
                sbl.unlink()  # Only the copied dependency in the fresh test instance.
                shutil.copy2(args.candidate, mod)
            elif label == "candidate-with-sbl":
                shutil.copy2(fixture / "mods" / sbl.name, sbl)
            boot(case, args.java.resolve(), command, world, args.minecraft, label)
            current = bindings(world, modern)
            if current != before:
                raise RuntimeError(f"{label}: controller, active state, entity identity or summoner contents changed")
            report["boots"].append({"session": label, "bindings": len(current),
                                    "mods": sorted(p.name for p in (case / "mods").glob("*.jar"))})
        report["passed"] = True
    finally:
        (case / "upgrade-evidence.json").write_text(json.dumps(report, indent=2), encoding="utf-8")


if __name__ == "__main__":
    main()
