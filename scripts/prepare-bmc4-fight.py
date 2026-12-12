"""Materialize the pinned Better MC v59 Modrinth client and CurseForge v59hf server."""
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import sys
from urllib.parse import quote
import zipfile

ARCHIVE = "f6b9fb8c74f80a52acb6e3aa4b44e16dfa9e8d7c311da2f2b5d1cf3abec06f4c709ab045b854700a338283995b91137e9ead82b94630627d095a8bb97be0d077"
SERVER_ARCHIVE = "fa00d7e14747fc7b68ea4caefb098cf0c5c018f67bbfa8c6bf07e5169255acaf"


def digest(path, algorithm):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, algorithm).hexdigest()


def destination(root, relative):
    dest = (root / relative).resolve()
    if not dest.is_relative_to(root.resolve()) or dest == root.resolve():
        raise ValueError(relative)
    return dest


def download(root, entry, server):
    dest = destination(root, entry["path"])
    dest.parent.mkdir(parents=True, exist_ok=True)
    expected = entry["hashes"]["sha512"]
    if dest.is_file() and digest(dest, "sha512") == expected:
        return
    other = destination(server, entry["path"])
    if other.is_file() and digest(other, "sha512") == expected:
        shutil.copyfile(other, dest)
        return
    url = entry["downloads"][0]
    if not url.startswith("https://cdn.modrinth.com/"):
        raise ValueError(url)
    part = dest.with_suffix(dest.suffix + ".part")
    subprocess.run(["curl.exe", "--fail", "--silent", "--show-error", "--retry", "3", "--retry-all-errors",
                    "--connect-timeout", "15", "--max-time", "240", "--output", str(part), url], check=True)
    if digest(part, "sha512") != expected:
        raise ValueError(f"Unexpected download hash for {dest.name}")
    part.replace(dest)


def extract(bundle, entry, target):
    target.parent.mkdir(parents=True, exist_ok=True)
    with bundle.open(entry) as src, target.open("wb") as out:
        shutil.copyfileobj(src, out)


def supplements(client, server):
    entries = json.loads((client / "config/missing_mods_checker.json").read_text(encoding="utf-8"))
    def install(entry):
        relative = Path(entry["destination"]) / entry["pattern"]
        dest, other = destination(client, relative), destination(server, relative)
        dest.parent.mkdir(parents=True, exist_ok=True)
        if dest.is_file():
            with zipfile.ZipFile(dest) as bundle:
                if bundle.testzip() is not None:
                    raise ValueError(dest)
            return
        if other.is_file():
            shutil.copyfile(other, dest)
            return
        if not entry["url"].startswith("https://www.curseforge.com/minecraft/"):
            raise ValueError(entry)
        file_id = int(entry["url"].split("/")[-1])
        url = f"https://mediafilez.forgecdn.net/files/{file_id // 1000}/{file_id % 1000}/{quote(dest.name)}"
        part = dest.with_suffix(dest.suffix + ".part")
        subprocess.run(["curl.exe", "--fail", "--silent", "--show-error", "--retry", "2", "--retry-all-errors",
                        "--connect-timeout", "12", "--max-time", "180", "--output", str(part), url], check=True)
        with zipfile.ZipFile(part) as bundle:
            if bundle.testzip() is not None:
                raise ValueError(relative)
        part.replace(dest)
    with ThreadPoolExecutor(max_workers=6) as pool:
        list(pool.map(install, entries))


def prepare(cache):
    archive, client, server = cache / "pack.mrpack", cache / "client", cache / "server"
    server_zip = cache / "official-server.zip"
    if digest(server_zip, "sha256") != SERVER_ARCHIVE:
        raise ValueError("Incorrect CurseForge server archive")
    server.mkdir(exist_ok=True)
    with zipfile.ZipFile(server_zip) as bundle:
        for entry in bundle.infolist():
            # v59hf has a root-level mods directory and no bundled world.
            if entry.is_dir() or entry.filename.split("/")[0] not in {"mods", "config", "datapacks", "defaultconfigs", "modernfix"}:
                continue
            extract(bundle, entry, destination(server, entry.filename))
    if len(list((server / "mods").glob("*.jar"))) < 200:
        raise ValueError("Missing server mod files")
    if digest(archive, "sha512") != ARCHIVE:
        raise ValueError("Incorrect Modrinth archive")
    client.mkdir(exist_ok=True)
    with zipfile.ZipFile(archive) as bundle:
        index = json.loads(bundle.read("modrinth.index.json"))
        assert index["dependencies"] == {"minecraft": "1.20.1", "forge": "47.4.20"}
        files = [e for e in index["files"] if e.get("env", {}).get("client") != "unsupported"]
        with ThreadPoolExecutor(max_workers=8) as pool:
            for _ in pool.map(lambda entry: download(client, entry, server), files):
                pass
        for prefix in ("overrides/", "client-overrides/"):
            for entry in bundle.infolist():
                if entry.is_dir() or not entry.filename.startswith(prefix):
                    continue
                dest = destination(client, entry.filename[len(prefix):])
                extract(bundle, entry, dest)
    supplements(client, server)
    print("Verified", len(files), "indexed entries and", len(list((client / "mods").glob("*.jar"))), "client mods")


if __name__ == "__main__":
    prepare(Path(sys.argv[1]))
