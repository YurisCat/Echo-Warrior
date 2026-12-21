"""Check the captured TunerPreviewTest frames at the client's native integer GUI scale."""
import argparse
from pathlib import Path

from PIL import Image, ImageChops
from tuner_catalog import COUNTS, icon_box


def check(folder, gui):
    def frame(name):
        with Image.open(folder / f"tuner-{name}.png") as image:
            w = (image.width + gui - 1) // gui
            h = (image.height + gui - 1) // gui
            scale = min(gui, (w - 4) * gui // 416, (h - 4) * gui // 232)
            x = (w * gui - 416 * scale + 1) // 2
            y = (h * gui - 232 * scale + 1) // 2
            return image.crop((x, y, x + 416 * scale, y + 232 * scale)).convert("RGB")

    home = frame("home")
    scale = home.width // 416

    def region(image, box):
        return image.crop(tuple(v * scale for v in box))

    high, neutral, low = (frame("drag-" + n) for n in ("high", "default", "low"))
    for box in [(11, 55, 108, 77), (141, 65, 232, 87), (233, 67, 242, 85)]:
        ref = region(high, box)
        assert ImageChops.difference(ref, region(home, box)).getbbox(), ("missing marker", box)
        for other in (neutral, low):
            assert not ImageChops.difference(ref, region(other, box)).getbbox(), ("unstable drag", box)
    assert len({region(f, (244, 67, 332, 85)).tobytes() for f in (high, neutral, low)}) == 3
    assert not region(home, (205, 13, 211, 38)).getbbox(), "unexpected title backdrop"
    assert not region(home, (211, 17, 264, 34)).getbbox(), "old permission label still visible"
    textures = Path(__file__).resolve().parents[3] / "common/src/main/resources/assets/echo_warrior/textures/gui/tuner"
    with Image.open(textures / "fields.png") as atlas, Image.open(textures / "slot.png") as slot:
        checked = set()
        for page, count in enumerate(COUNTS):
            split = (4, 3, 4, 3, 4, 3)[page]
            for position, first in (("top", 0), ("bottom", count - 5)):
                screen = frame(f"icons-{page}-{position}")
                for index in range(first, first + 5):
                    y = 65 + (index - first) * 25 + (4 if first < split <= index else 0)
                    actual = region(screen, (116, y, 138, y + 22))
                    tile = atlas.crop(icon_box(page, index + 1))
                    expected = Image.new("RGBA", (22,22), "black")
                    expected.alpha_composite(slot.crop((0,0,22,22)))
                    expected.alpha_composite(tile, (3,3))
                    expected = expected.convert("RGB").resize(actual.size, Image.Resampling.NEAREST)
                    assert not ImageChops.difference(actual, expected).getbbox(), ("field icon mismatch", page, position, index)
                    checked.add((page, index))
        assert len(checked) == sum(COUNTS)
        print("Matched",len(checked),"field icons and their frames at both scroll positions")
    for i in range(6):
        with Image.open(textures / f"category_{i}.png") as icon, Image.open(textures / ("selected.png" if i == 0 else "tab.png")) as tab:
            assert icon.size == (17,16) and icon.getbbox(), "empty or resized category slice"
            assert not any(a and not (r or g or b) for _,(r,g,b,a) in icon.getcolors(272)), "opaque black category pixel"
            y = 58 + i * 24
            tab.alpha_composite(icon,(3,3))
            actual = region(home,(14,y,31,y+16))
            expected = tab.crop((3,3,20,19)).convert("RGB").resize(actual.size, Image.Resampling.NEAREST)
            assert not ImageChops.difference(actual,expected).getbbox(), ("category mismatch",i)
    for name, lit, dim in [("role_admin",(0,220,31),(0,153,22)),("role_denied",(220,0,0),(153,0,0))]:
        with Image.open(textures / (name + ".png")) as hot, Image.open(textures / (name + "_dim.png")) as idle:
            for icon, color in [(hot,lit),(idle,dim)]:
                assert icon.size == (17,14)
                assert {pixel for _,pixel in icon.getcolors()} == {(*color,255),(0,0,0,0)}, "incorrect badge color or mask"
            assert hot.getchannel("A").tobytes() == idle.getchannel("A").tobytes(), "badge shape changed on hover"
            if name == "role_admin":
                actual = region(home,(264,20,281,34))
                expected = idle.convert("RGB").resize(actual.size, Image.Resampling.NEAREST)
                assert not ImageChops.difference(actual,expected).getbbox(), "incorrect permission badge position"
    assert not region(home,(281,17,283,34)).getbbox(), "missing badge-to-search gap"
    for box in [(283,17,403,18),(283,33,403,34),(283,17,284,34),(402,17,403,34)]:
        edge = region(home,box)
        assert edge.getcolors() == [(edge.width*edge.height,(0,153,22))], "incorrect ASE search outline"
    selected = region(frame("editor"), (317, 69, 383, 83))
    red, green, blue = selected.getextrema()
    assert red[1] == 0 and green[1] == 220 and blue[1] == 31, "numeric selection palette"
    if (folder / "tuner-fx-original.png").exists():
        # Check opaque areas only. The world behind the tablet and the vanilla tutorial toast can move.
        original, glass = frame("fx-original"), frame("fx-glass")
        diff = ImageChops.difference(original, glass)
        for box in [(12, 5, 260, 10), (5, 22, 8, 195), (409, 22, 412, 195), (8, 200, 409, 225)]:
            assert not region(diff, box).getbbox(), ("glass outside display", box)
        assert region(diff, (12, 41, 405, 197)).getbbox(), "glass did not render"
        # Compare the same unlit pixels down the display, ignoring any settings edited during the test.
        strip = (218, 11, 229, 199)
        background = ImageChops.lighter(region(home, strip), region(original, strip)).convert("L")
        drift = ImageChops.difference(region(frame("glass-boot"), strip), region(glass, strip))
        drift.paste((0, 0, 0), mask=background.point(lambda value: 255 if value else 0))
        assert not drift.getbbox(), "glass brightness changed between opening and idle"
        # Compare the whole display and footer after compensating only for an integer translation.
        pressed, rest = frame("fx-press"), frame("fx-rest")
        x, y, right, bottom = (v * scale for v in (12, 41, 404, 224))
        stable = rest.crop((x, y, right, bottom)).tobytes()
        shifts = [(dx, dy) for dx in range(-2, 3) for dy in range(-2, 5)
                  if pressed.crop((x + dx, y + dy, right + dx, bottom + dy)).tobytes() == stable]
        assert len(shifts) == 1, "press resampled text or moved controls separately"
        print("Glass confined to the display. Press offset in physical pixels:", shifts[0])
    print(folder, "PASS", scale, "x")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("folders", nargs="+", type=Path)
    parser.add_argument("--gui", type=int, default=4, help="Minecraft GUI scale before tablet fitting")
    args = parser.parse_args()
    for directory in args.folders:
        check(directory, args.gui)
