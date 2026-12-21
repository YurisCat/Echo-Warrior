"""Export the additional v7 artwork without changing the artist's document or the v6 assets."""
import runpy
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / "common/src/main/resources/assets/echo_warrior/textures"
DEST = BASE / "gui/summoner/gear"
helpers = runpy.run_path(str(ROOT / "scripts/build-summoner-gui-v6.py"))
width, height, layers = helpers["read_ase"](ROOT / "human-work/英灵召唤器7.ase")
assert (width, height) == (336, 256)
source = {layer.name: layer.image for layer in layers}
DEST.mkdir(parents=True, exist_ok=True)


def sprite(name, image):
    assert image.getbbox(), name
    image.save(DEST / (name + ".png"))


def recolor(image, old, new):
    result = image.copy()
    for y in range(result.height):
        for x in range(result.width):
            if result.getpixel((x, y)) == (*old, 255):
                result.putpixel((x, y), (*new, 255))
    return result


# Use the v6 panel cutouts with v7 coordinates translated back to the original origin.
aligned = {}
for key in ("打底", "右侧拓展栏", "召唤GUI组件", "经验条背景", "技能框底图", "装饰花纹"):
    aligned[key] = source[key].crop((20, 0, 356, 256))
panel = helpers["build_assets"]({**source, **aligned})["static"]
assert panel.tobytes() == Image.open(DEST.parent / "summoner_screen.png").convert("RGBA").tobytes()
screen = Image.new("RGBA", (261, 201))
screen.alpha_composite(panel, (20, 0))
screen.alpha_composite(source["左侧装备栏"].crop((0, 0, 261, 201)))
sprite("screen", screen)
for name, top in zip(("head", "chest", "legs", "feet", "sword"), (20, 38, 56, 74, 94)):
    sprite(name, source["盔甲和剑示意图"].crop((6, top, 22, top + 16)))
sprite("bow", source["弓示意图"].crop((6, 94, 22, 110)))
sprite("warning", source["武器提示"].crop((16, 93, 22, 101)))
sprite("info", source["盔甲加成提示"].crop((5, 112, 23, 118)))
sprite("info_hover", source["盔甲加成提示-高亮"].crop((5, 112, 23, 118)))
for key, label, x in (("show", "显示英灵名称", 112), ("hide", "不显示英灵名称", 112),
                      ("edit", "编辑英灵名称", 123), ("cancel", "取消", 112), ("ok", "确认", 123)):
    image = source[label].crop((x, 7, x + 9, 16))
    sprite(key, image)
    sprite(key + "_down", recolor(image, (85, 85, 85), (198, 198, 198)))
for i, letter in enumerate("ABC"):
    image = source["物品槽外观切换" + letter].crop((30, 22, 39, 30))
    sprite("look_" + str(i), image)
    sprite(f"look_{i}_hover", recolor(image, (21, 25, 41), (255, 255, 255)))

masks = list((ROOT / "assets-source/textures/equipment-masks/2026-12-19").glob("*.png"))
assert len(masks) == 12
target = BASE / "entity/gear"
target.mkdir(parents=True, exist_ok=True)
for mask in masks:
    assert Image.open(mask).size == (128, 128)
    (target / mask.name.lower()).write_bytes(mask.read_bytes())
print("v7 panel, buttons, empty slots and 12 masks exported")
