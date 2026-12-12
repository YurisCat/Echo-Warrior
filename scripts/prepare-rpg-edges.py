"""Prepare the pinned Forge 1.20.1 RPG packs for the no-SBL integration run."""
from concurrent.futures import ThreadPoolExecutor
import importlib
import json
from pathlib import Path
import shutil
import sys
import time
from urllib.parse import quote
from urllib.request import urlopen
import zipfile

files = importlib.import_module("prepare-bmc4-fight")
PACKS = {
    "b04366729a41eed0a2f54f53409fcc6ad44bfeab04fb5906d315394568544ea8f1c11b69a7dbcc904cfea5a3aea0418e6412cb0db4beb133ee76d4f4348c69a1": "Magic And Beyond 1.0.2",
    "a1f9aaea1ee01145e091eae5222bbf4868dfe857f159ac24f611d5944e19b2c8f21587a419731d37fc3a49226704700623c61e97d7f3033af2a5a052af5184b1": "vanilla plus RPG+ 1.0.2-fix-HWU",
}


def fetch(client, entry):
    dest = files.destination(client, entry["path"])
    wanted = entry["hashes"]["sha512"]
    if dest.is_file() and files.digest(dest, "sha512") == wanted:
        return
    url = entry["downloads"][0]
    if not url.startswith("https://cdn.modrinth.com/"):
        raise ValueError(url)
    dest.parent.mkdir(parents=True, exist_ok=True)
    part = dest.with_suffix(".incoming")
    for attempt in range(3):
        try:
            with urlopen(url, timeout=45) as response, part.open("wb") as out:
                shutil.copyfileobj(response, out)
            if files.digest(part, "sha512") != wanted:
                raise ValueError(f"File mismatch: {dest}")
            part.replace(dest)
            return
        except OSError:
            if attempt == 2:
                raise
            time.sleep(1 + attempt)


def prepare(cache):
    archive, client = cache / "pack.mrpack", cache / "client"
    pack = PACKS[files.digest(archive, "sha512")]
    client.mkdir(exist_ok=True)
    with zipfile.ZipFile(archive) as bundle:
        index = json.loads(bundle.read("modrinth.index.json"))
        assert index["dependencies"] == {"minecraft": "1.20.1", "forge": "47.4.20"}
        with ThreadPoolExecutor(max_workers=8) as pool:
            list(pool.map(lambda entry: fetch(client, entry), index["files"]))
        for item in bundle.infolist():
            relative = item.filename.removeprefix("overrides/")
            if (item.filename.startswith("overrides/") and not item.is_dir() and
                    relative.split("/")[0] in {"mods", "config", "defaultconfigs", "modernfix", "shaderpacks", "resourcepacks", "datapacks", "kubejs"}):
                files.extract(bundle, item, files.destination(client, relative))
    ids = {e["path"]: e["downloads"][0].split("/data/")[1].split("/")[0] for e in index["files"]}
    url = "https://api.modrinth.com/v2/projects?ids=" + quote(json.dumps(sorted(set(ids.values()))))
    with urlopen(url, timeout=30) as response:
        projects = {p["id"]: p for p in json.load(response)}
    # The author's index marks even rendering mods as required on the server. Use
    # individual projects' server-side declarations for dedicated-server installs.
    excludes = {Path(path).name for path, pid in ids.items()
                if projects[pid]["server_side"] == "unsupported" and path.endswith(".jar")}
    excludes.add("EpicFight-FirstPerson-Forge-EFM-20.14.11-1.0.jar")
    excludes.add("ruok-forge_1.20.1_Pre-Release_6-1.7.4.jar")
    # This version opens a mandatory Forge channel even though the project
    # lists its server side as unsupported. Both sides need the original JAR.
    excludes.discard("particular-1.20.1-Forge-1.5.5.jar")
    jars = {p.name: files.digest(p, "sha256") for p in sorted((client / "mods").glob("*.jar"))}
    (cache / "pack.json").write_text(json.dumps({"pack": pack, "jars": jars, "server_excludes": sorted(excludes & jars.keys())},
                                               indent=2), encoding="utf-8")
    print(f"{len(jars)} client jars; {len(excludes)} client-only jars")


if __name__ == "__main__":
    prepare(Path(sys.argv[1]))
