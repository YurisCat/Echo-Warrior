"""Extract the five item sprites from the artist's 16 px and 48 px sheets."""
from pathlib import Path
from shutil import copyfile

from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
SOURCE = ROOT / "human-work/贴图整理/物品"
ITEMS = ROOT / "common/src/main/resources/assets/echo_warrior/textures/item"


def opposite_tilt(right):
    # Mirror the silhouette, then project the display and keys back onto the
    # opposite slope. Keep the red key on the left and the shade on the right.
    left = right.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
    face, green, dim = (right.getpixel(p) for p in [(6, 5), (5, 5), (4, 5)])
    for y in range(5, 10):
        for x in range(3, 13):
            if left.getpixel((x, y)) in (green, dim):
                left.putpixel((x, y), face)
    for x, y in [(4, 7), (6, 6), (8, 6), (9, 6), (10, 6), (10, 5), (5, 9), (7, 8)]:
        left.putpixel((x, y), green)
    for x, y in [(3, 7), (11, 5), (4, 9)]:
        left.putpixel((x, y), dim)
    # Copy the artist's exact palette, including the asymmetric bottom rim.
    border, shadow, rim, key, blue, red, light, shade = (
        right.getpixel(p) for p in [(2, 1), (14, 9), (3, 3), (13, 11), (3, 9), (2, 9), (4, 10), (2, 10)]
    )
    for y in (9, 10):
        left.putpixel((1, y), border)
        left.putpixel((14, y), shadow)
    left.putpixel((13, 9), key)
    left.putpixel((5, 10), blue)
    left.putpixel((10, 10), light)
    for x, pixel in enumerate((border, red, blue, rim, shade, light, light, light, light, shade, shadow, shadow, shadow, shadow), 1):
        left.putpixel((x, 11), pixel)
    for x, pixel in enumerate((border, shade, shade, light, blue, blue, border, border, border, border), 1):
        left.putpixel((x, 12), pixel)
    left.putpixel((1, 13), shadow)
    for x in (2, 3, 4):
        left.putpixel((x, 13), blue)
    return left


def export():
    flat = SOURCE / "英灵回响调试器.png"
    sheet = SOURCE / "英灵回响调试器-调试工具A-调试工具B.png"
    with Image.open(flat) as front, Image.open(sheet) as strip:
        assert front.size == (16, 16) and strip.size == (48, 16)
        right, a, b = [strip.crop((x, 0, x + 16, 16)).convert("RGBA") for x in (0, 16, 32)]
    ITEMS.mkdir(parents=True, exist_ok=True)
    copyfile(flat, ITEMS / "echo_tuner.png")
    for name, image in (("echo_tuner_right", right), ("echo_tuner_left", opposite_tilt(right)),
                        ("debug_tool_a", a), ("debug_tool_b", b)):
        image.save(ITEMS / (name + ".png"), optimize=True)


if __name__ == "__main__":
    export()
