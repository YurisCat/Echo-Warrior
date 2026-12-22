"""Check menu and tooltip coordinates against the authored GUI export manifest."""

import ast
from pathlib import Path
import re
import struct

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = "com/yuriscat/echowarrior"
TEXTURE = "assets/echo_warrior/textures/gui/summoner/summoner_screen.png"


def coordinates(source: str) -> list[int]:
    match = re.search(r"\bMODULE_SLOT_X\s*=\s*\{([^}]+)\}", source)
    assert match, "Missing explicit accessory slot coordinates"
    return [int(value.strip()) for value in match[1].split(",")]


def audit() -> None:
    # Read the export metadata without importing the asset generator or requiring
    # Pillow/the private Aseprite sources on CI and isolated test snapshots.
    tree = ast.parse((ROOT / "scripts/build-summoner-gui-v6.py").read_text(encoding="utf-8"))
    manifest = next(node for node in tree.body
                    if isinstance(node, ast.FunctionDef) and node.name == "build_manifest")
    layout = ast.literal_eval(manifest.body[0].value)["modules"]
    assert layout["slot_size"] == [18, 18], "Re-audit the slot border/content convention"
    expected_x = [x + 1 for x, _ in layout["positions"]]
    expected_y = {y + 1 for _, y in layout["positions"]}
    assert len(expected_x) == 6 and len(expected_y) == 1
    expected_y = expected_y.pop()

    main = ROOT / "common/src"
    menu = (main / f"main/java/{PACKAGE}/menu/SummonerMenu.java").read_text(encoding="utf-8")
    screen = (main / f"client/java/{PACKAGE}/client/SummonerPreviewScreen.java").read_text(encoding="utf-8")
    assert coordinates(menu) == expected_x, "26.1.2: menu differs from GUI export"
    assert coordinates(screen) == expected_x, "26.1.2: tooltip differs from GUI export"
    assert re.search(rf"MODULE_SLOT_Y\s*=\s*{expected_y}\s*;", menu)
    assert f"y(Element.MODULES, {expected_y}), 16, 16)" in screen
    reference_texture = (main / f"main/resources/{TEXTURE}").read_bytes()
    # v7 retains the v6 panel at x+20 and has five absolute equipment slots on the left.
    panel = (main / f"main/resources/{TEXTURE}").parent / "gear/screen.png"
    assert struct.unpack(">II", panel.read_bytes()[16:24]) == (261, 201)
    positions = (main / f"main/java/{PACKAGE}/layout/SummonerLayout.java").read_text(encoding="utf-8")
    gear = (main / f"main/java/{PACKAGE}/item/EchoGear.java").read_text(encoding="utf-8")
    assert "int SHIFT = 20;" in positions and "return baseX + SHIFT + offsetX(element);" in positions
    # Layout v2 saves offsets. Loading a zero from disk must match an absent key on a fresh profile.
    assert "this.baseX = baseX + SHIFT;" in positions
    assert "int minX = SHIFT - element.baseX;" in positions
    assert "int maxX = GUI_WIDTH - element.baseX - element.width;" in positions
    for part, left, width in (("ASSIST", 198, 56), ("ACTIVITY", 198, 56), ("ALERT", 198, 56),
                              ("SUMMON_BUTTON", 198, 56), ("FUEL_BAR", 198, 56),
                              ("FUEL_SLOT", 198, 18), ("RELIC_SLOT", 236, 18)):
        bounds = re.search(rf'\b{part}\("[^"]+", (\d+), \d+, (\d+), \d+\)', positions)
        assert bounds and (int(bounds[1]) + 20, int(bounds[2])) == (left, width), f"v7 bounds: {part}"
    assert [x + 20 for x in expected_x] == [28, 57, 86, 114, 143, 172]
    assert "layoutX(Element.MODULES, MODULE_SLOT_X[index])" in menu
    assert "6, EchoGear.SLOT_Y[i]" in menu and "SLOT_Y = {20, 38, 56, 74, 94}" in gear
    assert "gear/screen.png" in screen
    print("PASS 26.1.2: v7 panel, equipment, shifted accessory slots and tooltips")

    for version, suffix in (("1.21.1", "1211"), ("1.20.1", "1201")):
        source = ROOT / f"versions/{version}/common/src"
        menu = (source / f"main/java/{PACKAGE}/compat/menu/SummonerMenu{suffix}.java").read_text(encoding="utf-8")
        screen = (source / f"client/java/{PACKAGE}/compat/client/SummonerScreen{suffix}.java").read_text(encoding="utf-8")
        assert coordinates(menu) == [x + 20 for x in expected_x], f"{version}: wrong v7 accessory offset"
        gear = (source / f"main/java/{PACKAGE}/compat/item/EchoGear{suffix}.java").read_text(encoding="utf-8")
        assert "SLOT_Y = {20, 38, 56, 74, 94}" in gear and f"6, EchoGear{suffix}.SLOT_Y[i]" in menu
        assert f"CUSTOM_SLOT_COUNT = EchoGear{suffix}.END" in menu and "gear/screen.png" in screen
        assert ", 199, 172)" in menu and ", 237, 172)" in menu and menu.count("28 + column * 18") == 2
        constructor = "Slot(this.summonerContainer" if suffix == "1211" else "AccessorySlot(contents"
        assert f"new {constructor}, index, MODULE_SLOT_X[index], {expected_y})" in menu, \
            f"{version}: slot construction bypasses the authored coordinates"
        assert "MODULE_SLOT_X" not in screen, f"{version}: tooltip duplicates slot coordinates"
        assert "Slot slot = this.menu.getSlot(index);" in screen
        assert "!slot.hasItem()" in screen
        assert "this.isHovering(slot.x, slot.y, 16, 16, mouseX, mouseY)" in screen, \
            f"{version}: empty-slot tooltip must follow the actual menu slot"
        # 1.20.1's build imports the 1.21.1 GUI texture.
        texture = ROOT / f"versions/1.21.1/common/src/main/resources/{TEXTURE}"
        assert texture.read_bytes() == reference_texture, f"{version}: GUI texture differs from mainline"
        print(f"PASS {version}: v7, five gear slots, original eight slots and shifted player inventory")


if __name__ == "__main__":
    audit()
