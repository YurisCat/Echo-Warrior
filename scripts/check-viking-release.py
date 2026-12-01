"""Check Viking survival rewards, knowledge pages, recipes and feedback assets in the shipped JARs."""
import argparse
from collections import Counter
from fractions import Fraction
import json
from pathlib import Path
import re
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
RELIC = "echo_warrior:viking_berserker_relic"
ACCESSORIES = {
    "viking_cloak_pin": 3, "viking_antler_comb": 3,
    "viking_oath_arm_ring": 1.5, "viking_tortoise_brooch": 1.5,
    "viking_thors_hammer": 1,
}


def check_jar(path):
    with ZipFile(path) as jar:
        names = set(jar.namelist())
        def load(name):
            return json.loads(jar.read(name))

        legacy = "-1.20.1-" in path.name
        tag_dir = "tags/items" if legacy else "tags/item"
        path_prefix = f"data/echo_warrior/{tag_dir}"
        assert RELIC in load(f"{path_prefix}/battlefield_relics.json")["values"]
        assert "#echo_warrior:battlefield_relics" in load(f"{path_prefix}/recycler/relic.json")["values"]
        loot = "data/echo_warrior/loot_tables/" if legacy else "data/echo_warrior/loot_table/"
        recipes = "data/echo_warrior/recipes/" if legacy else "data/echo_warrior/recipe/"
        def single_roll(name):
            pools = load(loot + "archaeology/battlefield_" + name + ".json")["pools"]
            assert len(pools) == 1 and pools[0]["rolls"] == 1, name
            return pools[0]["entries"]

        guaranteed = single_roll("guaranteed_viking")
        assert [entry["name"] for entry in guaranteed] == [RELIC], "guaranteed relic"
        common = single_roll("common_viking")
        weights = Counter()
        pages = {}
        for entry in common:
            weight = entry.get("weight", 1)
            weights[entry["name"]] += weight
            if entry["name"] == "echo_warrior:knowledge_fragment":
                if legacy:
                    function, = entry["functions"]
                    assert function["function"] == "minecraft:set_nbt"
                    page = json.loads(function["tag"])["EchoWarriorKnowledgeId"]
                else:
                    if "-26.3-" in path.name:
                        function = entry["modifier"]
                        assert function["type"] == "minecraft:set_components"
                    else:
                        function, = entry["functions"]
                        assert function["function"] == "minecraft:set_components"
                    page = function["components"]["minecraft:custom_data"]["EchoWarriorKnowledgeId"]
                assert page not in pages
                pages[page] = weight
        total = weights.total()
        assert Fraction(weights[RELIC], total) == Fraction(2, 27), "extra relic odds"
        catalog = load("data/echo_warrior/knowledge/viking.json")["entries"]
        assert len(pages) == 5 and set(pages) == {entry["id"] for entry in catalog}, "five Viking pages"
        assert all(Fraction(w, total) == Fraction(2, 45) for w in pages.values()), "knowledge odds"
        for accessory, share in ACCESSORIES.items():
            item = "echo_warrior:" + accessory + "_accessory"
            assert Fraction(weights[item], total) == Fraction(4, 27) * Fraction(share) / 10, item
            result = load(recipes + accessory + "_accessory.json")["result"]
            assert result.get("id", result.get("item")) == item, item
        sounds = load("assets/echo_warrior/sounds.json")["viking_hammer_arc"]["sounds"]
        for sound in sounds:
            domain, key = sound["name"].split(":")
            assert jar.read(f"assets/{domain}/sounds/{key}.ogg").startswith(b"OggS"), key
        sprites = load("assets/echo_warrior/particles/viking_hammer_arc.json")["textures"]
        assert len(set(sprites)) == 12 and len(sounds) == 4
        for sprite in sprites:
            _, key = sprite.split(":")
            assert "assets/echo_warrior/textures/particle/" + key + ".png" in names, key
        for tag in ("bypasses_cooldown", "no_knockback"):
            members = load(f"data/minecraft/tags/damage_type/{tag}.json")["values"]
            ids = [member["id"] if isinstance(member, dict) else member for member in members]
            assert "echo_warrior:viking_chain_lightning" in ids, (path.name, tag)
        textures = "assets/echo_warrior/textures/"
        for effect, skill in (("hook_stun", "hook_axe"), ("hook_armor_break", "hook_axe_enraged")):
            icon = jar.read(f"{textures}mob_effect/{effect}.png")
            assert icon.startswith(b"\x89PNG\r\n\x1a\n")
            assert icon == jar.read(f"{textures}gui/summoner/skills/viking_berserker/{skill}.png")
    print("PASS Viking archaeology and assets:", path.name)


def release_jars():
    for mc in ("26.1.2", "26.3", "1.21.1", "1.20.1"):
        project = ROOT if mc == "26.1.2" else ROOT / "versions" / mc
        version = re.search(r"^mod_version=(.+)$", (project / "gradle.properties").read_text(), re.M)[1].strip()
        for loader in ("fabric", "forge" if mc == "1.20.1" else "neoforge"):
            yield project / loader / "build/libs" / f"echo-warrior-{loader}-{mc}-{version}.jar"


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jars", type=Path, nargs="*")
    args = parser.parse_args()
    for jar_path in args.jars or release_jars():
        check_jar(jar_path)
