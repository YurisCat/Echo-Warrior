#!/usr/bin/env python3
"""Generate culture-bound battlefield loot tables and item metadata tags.

The default output stays under ``human-work`` for review. Pass the tracked
``common/src/main/resources/data/echo_warrior`` directory explicitly only after the
generated files have been inspected.
"""

from __future__ import annotations

import argparse
import json
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]
PROJECT_DATA = ROOT / "common/src/main/resources/data/echo_warrior"
MAINLINE_DATA = ROOT / "common/src/mainline/resources/data/echo_warrior"
DEFAULT_OUTPUT = ROOT / "human-work/generated/knowledge-loot-tables/data/echo_warrior"

CULTURES = {
    "roman": {
        "relic": "echo_warrior:roman_legionary_relic",
        "accessories": {
            "common": ["plate_armor_accessory", "hawkeye_lens_accessory"],
            "uncommon": ["feast_ham_accessory", "light_gathering_magnet_accessory"],
            "rare": ["victors_laurel_accessory"],
        },
    },
    "aztec": {
        "relic": "echo_warrior:aztec_warrior_relic",
        "accessories": {
            "common": ["fractured_crystal_blade_accessory", "training_notes_accessory"],
            "uncommon": ["spiked_armor_accessory", "sunwheel_garland_accessory"],
            "rare": ["crack_ring_hammer_charm_accessory"],
        },
    },
    "egyptian": {
        "relic": "echo_warrior:egyptian_archer_relic",
        "accessories": {
            "common": ["tomato_fish_accessory", "hollow_bird_bone_accessory"],
            "uncommon": ["moondew_bottle_accessory", "memory_ritual_knife_accessory"],
            "rare": ["blood_pact_fang_accessory"],
        },
    },
    "chinese": {
        "relic": "echo_warrior:guandao_warrior_relic",
        "accessories": {
            "common": ["battle_worn_whetstone_accessory", "heart_sprout_amber_accessory"],
            "uncommon": ["twin_oath_badge_accessory", "peacemaker_accessory"],
            "rare": ["cat_bell_fish_charm_accessory"],
        },
    },
    "japanese": {
        "relic": "echo_warrior:japanese_samurai_relic",
        "accessories": {
            "common": ["windchaser_feather_accessory", "battle_blindfold_accessory"],
            "uncommon": ["chainmail_armor_accessory", "mountain_burden_blade_accessory"],
            "rare": ["substitute_doll_accessory"],
        },
    },
    "viking": {
        "relic": "echo_warrior:viking_berserker_relic",
        "accessories": {
            "common": ["viking_cloak_pin_accessory", "viking_antler_comb_accessory"],
            "uncommon": ["viking_oath_arm_ring_accessory", "viking_tortoise_brooch_accessory"],
            "rare": ["viking_thors_hammer_accessory"],
        },
    },
}

# User-facing category weights are 3 / 3 / 2 / 2 / 1 / 0.5 / 2.
# A 2520 multiplier keeps every category, knowledge page, legacy, and
# culture-specific rarity split integral, including cultures missing a tier.
WEIGHT_UNIT = 2520
KNOWLEDGE_TOTAL_WEIGHT = 3 * WEIGHT_UNIT
LEGACY_TOTAL_WEIGHT = 2 * WEIGHT_UNIT
LEGACY_ENTRY_WEIGHT = LEGACY_TOTAL_WEIGHT // 5
RELIC_WEIGHT = WEIGHT_UNIT
ACCESSORY_TOTAL_WEIGHT = 2 * WEIGHT_UNIT
TOTAL_WEIGHT = 27 * WEIGHT_UNIT // 2

NEUTRAL_ENTRIES = [
    ("minecraft:iron_ingot", 3 * WEIGHT_UNIT),
    ("echo_warrior:courage_legacy", LEGACY_ENTRY_WEIGHT),
    ("echo_warrior:fortitude_legacy", LEGACY_ENTRY_WEIGHT),
    ("echo_warrior:purity_legacy", LEGACY_ENTRY_WEIGHT),
    ("echo_warrior:wisdom_legacy", LEGACY_ENTRY_WEIGHT),
    ("echo_warrior:craft_legacy", LEGACY_ENTRY_WEIGHT),
    ("minecraft:gold_ingot", 2 * WEIGHT_UNIT),
    ("minecraft:netherite_scrap", WEIGHT_UNIT // 2),
]


def write_json(path: Path, value: object) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def weighted_accessories(groups: dict[str, list[str]]) -> list[tuple[str, int]]:
    available = [(name, mass) for name, mass in (("common", 60), ("uncommon", 30), ("rare", 10)) if groups[name]]
    available_mass = sum(mass for _, mass in available)
    remaining = ACCESSORY_TOTAL_WEIGHT
    result: list[tuple[str, int]] = []
    for tier_index, (tier, mass) in enumerate(available):
        tier_total = remaining if tier_index == len(available) - 1 else round(ACCESSORY_TOTAL_WEIGHT * mass / available_mass)
        remaining -= tier_total
        items = groups[tier]
        item_remaining = tier_total
        for item_index, item in enumerate(items):
            weight = item_remaining if item_index == len(items) - 1 else round(tier_total / len(items))
            item_remaining -= weight
            result.append((f"echo_warrior:{item}", weight))
    return result


def item_entry(name: str, weight: int) -> dict[str, object]:
    return {"type": "minecraft:item", "name": name, "weight": weight}


def knowledge_entry(entry_id: str, weight: int) -> dict[str, object]:
    return {
        "type": "minecraft:item",
        "name": "echo_warrior:knowledge_fragment",
        "weight": weight,
        "functions": [{
            "function": "minecraft:set_components",
            "components": {"minecraft:custom_data": {"EchoWarriorKnowledgeId": entry_id}},
        }],
    }


def load_knowledge_by_culture() -> dict[str, list[str]]:
    grouped = {culture: [] for culture in CULTURES}
    for path in (PROJECT_DATA / "knowledge/entries.json", MAINLINE_DATA / "knowledge/viking.json"):
        catalog = json.loads(path.read_text(encoding="utf-8"))
        for entry in sorted(catalog["entries"], key=lambda entry: entry["order"]):
            grouped[entry["culture"]].append(entry["id"])
    for culture, ids in grouped.items():
        expected = 5 if culture == "viking" else 8
        if len(ids) != expected or len(set(ids)) != expected:
            raise ValueError(f"{culture} must contain {expected} distinct knowledge entries")
    return grouped


def generate_chest_knowledge_tables(
    knowledge_by_culture: dict[str, list[str]], output_data: Path
) -> None:
    """Generate the two-stage neutral roll: culture first, then a page of that culture."""
    base_dir = output_data / "loot_table/gameplay/knowledge_fragment"
    mainline_dir = MAINLINE_DATA / "loot_table/gameplay/knowledge_fragment" if output_data == PROJECT_DATA else base_dir
    root_entries = []
    for culture, entry_ids in knowledge_by_culture.items():
        culture_entries = [knowledge_entry(entry_id, 1) for entry_id in entry_ids]
        culture_dir = mainline_dir if culture == "viking" else base_dir
        write_json(culture_dir / f"{culture}.json", {
            "type": "minecraft:chest",
            "pools": [{"rolls": 1, "entries": culture_entries}],
            "random_sequence": f"echo_warrior:gameplay/knowledge_fragment/{culture}",
        })
        root_entries.append({
            "type": "minecraft:loot_table",
            "value": f"echo_warrior:gameplay/knowledge_fragment/{culture}",
            "weight": 1,
        })
    write_json(mainline_dir / "random.json", {
        "type": "minecraft:chest",
        "pools": [{"rolls": 1, "entries": root_entries}],
        "random_sequence": "echo_warrior:gameplay/knowledge_fragment/random",
    })


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Generate battlefield loot tables and related item tags."
    )
    parser.add_argument(
        "--output",
        type=Path,
        default=DEFAULT_OUTPUT,
        help=(
            "Target data/echo_warrior directory. Defaults to an ignored review "
            "directory under human-work; pass the tracked project data directory "
            "explicitly to update runtime files."
        ),
    )
    args = parser.parse_args()
    output_data = args.output.resolve()

    loot_dir = output_data / "loot_table/archaeology"
    knowledge_by_culture = load_knowledge_by_culture()
    all_by_rarity = {"common": [], "uncommon": [], "rare": []}
    for culture, config in CULTURES.items():
        entries = [item_entry(name, weight) for name, weight in NEUTRAL_ENTRIES]
        pages = knowledge_by_culture[culture]
        page_weight, remainder = divmod(KNOWLEDGE_TOTAL_WEIGHT, len(pages))
        if remainder:
            raise ValueError(f"{culture} knowledge weight cannot be split evenly among {len(pages)} pages")
        entries.extend(knowledge_entry(entry_id, page_weight) for entry_id in pages)
        entries.append(item_entry(config["relic"], RELIC_WEIGHT))
        accessory_weights = weighted_accessories(config["accessories"])
        entries.extend(item_entry(name, weight) for name, weight in accessory_weights)
        total = sum(entry["weight"] for entry in entries)
        if total != TOTAL_WEIGHT:
            raise ValueError(f"{culture} battlefield weights total {total}, expected {TOTAL_WEIGHT}")
        write_json(loot_dir / f"battlefield_common_{culture}.json", {
            "type": "minecraft:archaeology",
            "pools": [{"rolls": 1, "entries": entries}],
            "random_sequence": f"echo_warrior:archaeology/battlefield_common_{culture}",
        })
        write_json(loot_dir / f"battlefield_guaranteed_{culture}.json", {
            "type": "minecraft:archaeology",
            "pools": [{"rolls": 1, "entries": [item_entry(config["relic"], 1)]}],
            "random_sequence": f"echo_warrior:archaeology/battlefield_guaranteed_{culture}",
        })

        culture_values = []
        for rarity, items in config["accessories"].items():
            tagged = [f"echo_warrior:{item}" for item in items]
            culture_values.extend(tagged)
            if culture != "viking":  # Viking items already enter these tags through the Viking rarity tags.
                all_by_rarity[rarity].extend(tagged)
        culture_data = MAINLINE_DATA if culture == "viking" and output_data == PROJECT_DATA else output_data
        write_json(
            culture_data / f"tags/item/accessories/culture/{culture}.json",
            {"replace": False, "values": culture_values},
        )

    for rarity, values in all_by_rarity.items():
        write_json(
            output_data / f"tags/item/accessories/rarity/{rarity}.json",
            {"replace": False, "values": [*values, {"id": f"#echo_warrior:accessories/viking/{rarity}", "required": False}]},
        )
    write_json(output_data / "tags/item/recyclable_knowledge.json", {
        "replace": False,
        "values": ["echo_warrior:knowledge_fragment", "echo_warrior:knowledge_fragment_collection"],
    })
    generate_chest_knowledge_tables(knowledge_by_culture, output_data)
    print(f"Generated knowledge loot data under {output_data}")


if __name__ == "__main__":
    main()
