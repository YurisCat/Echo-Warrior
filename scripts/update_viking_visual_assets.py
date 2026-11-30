"""Export Viking geometry, animations, two skins and ten skill icons."""

import base64
import json
from math import ceil
from io import BytesIO
from pathlib import Path

from PIL import Image

import update_aztec_visual_assets as exporter

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "assets-source"
TEXTURES = ROOT / "common/src/main/resources/assets/echo_warrior/textures"
SKILLS = ("coastal_raider", "hook_axe", "blood_rush", "ullrs_ship", "berserkers_rage")


def export_skins(model):
    png = base64.b64decode(model["textures"][0]["source"].split(",", 1)[1], validate=True)
    with Image.open(BytesIO(png)) as image:
        enraged = image.convert("RGBA")

    # Both authored pupils share their front UV. Keep their two-tone highlight.
    palette = {(108, 134, 165): (178, 18, 34), (185, 211, 221): (255, 78, 70)}
    pupils = {elem["name"]: elem for elem in model["elements"] if elem["name"] in {"Eyes_Left", "Eyes_Right"}}
    pixels = set()
    for name in ("Eyes_Left", "Eyes_Right"):
        u, v, u2, v2 = pupils[name]["faces"]["north"]["uv"]
        pixels.update((x, y) for y in range(min(v, v2), max(v, v2)) for x in range(min(u, u2), max(u, u2)))
    for x, y in pixels:
        red, green, blue, alpha = enraged.getpixel((x, y))
        enraged.putpixel((x, y), (*palette[(red, green, blue)], alpha))

    output = TEXTURES / "entity"
    output.mkdir(parents=True, exist_ok=True)
    (output / "viking_berserker_echo.png").write_bytes(png)
    enraged.save(output / "viking_berserker_echo_enraged.png")


def export_icons():
    output = TEXTURES / "gui/summoner/skills/viking_berserker"
    sheet = SOURCE / "textures/gui/summoner/skills/viking_berserker_skills.png"
    with Image.open(sheet) as image:
        if image.size != (96, 35):
            raise ValueError(f"Expected the 96×35 Viking skill sheet, got {image.size}")
        output.mkdir(parents=True, exist_ok=True)
        for top, suffix in ((0, ""), (19, "_enraged")):
            for column, skill in enumerate(SKILLS):
                left = column * 20
                image.crop((left, top, left + 16, top + 16)).save(output / f"{skill}{suffix}.png")


def bake_arm_curve(frames):
    """The right-hand strike uses cubic handles at one third of each time interval."""
    result = []
    frames = sorted(frames, key=lambda frame: frame["time"])
    for left, right in zip(frames, frames[1:]):
        if any(frame["channel"] != "rotation" or frame["interpolation"] != "bezier" for frame in (left, right)):
            raise ValueError("Unexpected mixed interpolation in the right forearm rotation")
        duration = right["time"] - left["time"]
        steps = ceil(duration * 120)
        for step in range(steps):
            t = step / steps
            point = {}
            for axis, name in enumerate("xyz"):
                if (abs(left["bezier_right_time"][axis] - duration / 3) > 0.00002
                        or abs(right["bezier_left_time"][axis] + duration / 3) > 0.00002):
                    raise ValueError("The updated strike requires nonlinear time-handle sampling")
                a = float(left["data_points"][0][name])
                d = float(right["data_points"][0][name])
                b = a + left["bezier_right_value"][axis]
                c = d + right["bezier_left_value"][axis]
                point[name] = (1-t)**3*a + 3*(1-t)**2*t*b + 3*(1-t)*t*t*c + t**3*d
            result.append({"time": left["time"] + duration*t, "channel": "rotation", "data_points": [point]})
    result.append({**frames[-1], "interpolation": "linear"})
    return result


def export_accessories():
    names = ("viking_oath_arm_ring", "viking_thors_hammer", "viking_cloak_pin",
             None, "viking_tortoise_brooch", "viking_antler_comb")
    with Image.open(SOURCE / "textures/item/viking_accessories.png") as sheet:
        if sheet.size != (48, 32):
            raise ValueError(f"Expected the 48×32 Viking accessory sheet, got {sheet.size}")
        for cell, name in enumerate(names):
            if name is None:
                continue
            x, y = cell % 3 * 16, cell // 3 * 16
            icon = sheet.crop((x, y, x + 16, y + 16))
            for directory in (TEXTURES / "item", ROOT / "encyclopedia/public/assets/echo-warrior/item"):
                icon.save(directory / f"{name}_accessory.png")


def export_model(model):
    geometry = exporter.export_geometry(model)
    mesh = geometry["minecraft:geometry"][0]
    mesh["description"]["identifier"] = "geometry.viking_berserker"
    for name in ("Eyes_Left", "Eyes_Right"):
        pupil = next(e for e in model["elements"] if e["name"] == name)
        x, y = ((pupil["from"][i] + pupil["to"][i]) / 2 for i in (0, 1))
        mesh["bones"].append({"name": name + "_Glow", "parent": name, "pivot": [-x, y, pupil["from"][2] - 0.1]})
    for weapon, hand, x in (("weapon", "Right", -5), ("weapon2", "Left", 5)):
        mesh["bones"].append({"name": "AxeEdge_" + hand, "parent": weapon, "pivot": [x, 7.5, -10.5]})
        mesh["bones"].append({"name": "AxeCheek_" + hand, "parent": weapon, "pivot": [x, 11, -8.5]})
    for animation in model["animations"]:
        animation["name"] = "animation.viking_berserker." + animation["name"]
        for track in animation["animators"].values():
            frames = track.get("keyframes", [])
            if any(frame["interpolation"] == "bezier" for frame in frames):
                track["keyframes"] = bake_arm_curve(frames)
    gecko = TEXTURES.parent / "geckolib"
    exporter.write_json(gecko / "models/entity/viking_berserker_echo.geo.json", geometry)
    exporter.write_json(gecko / "animations/entity/viking_berserker_echo.animation.json", exporter.export_animations(model))


if __name__ == "__main__":
    model = json.loads((SOURCE / "blockbench/viking_berserker_echo.bbmodel").read_text(encoding="utf-8-sig"))
    export_skins(model)
    export_icons()
    export_accessories()
    export_model(model)
