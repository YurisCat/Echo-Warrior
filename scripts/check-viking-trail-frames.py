"""Check the in-world eye and rage feedback frames saved by the 26.1.2 VikingTrailCapture fixture."""

import argparse
from pathlib import Path
from statistics import median

from PIL import Image


def red(pixel):
    r, g, b = pixel
    return r > 115 and r > 1.45 * g and r > 1.3 * b


def sky(pixel):
    r, g, b = pixel
    return b > 175 and b > r + 25 and g > r + 10


def crown_position(image):
    width, height = image.size
    mid = width // 2
    # The idle pose can move the head between frames. Align on the hair above the eyes.
    crown = [(x, y) for y in range(round(height * 0.30), round(height * 0.445))
             for x in range(mid - height // 6, mid + height // 6) if max(image.getpixel((x, y))) < 150]
    if not crown:
        raise ValueError("Viking head missing from the capture")
    return round(median(x for x, y in crown)), min(y for x, y in crown)


def check(folder):
    frames = []
    for name in ("normal", "front", "turn"):
        with Image.open(folder / f"viking-{name}.png") as source:
            frames.append(source.convert("RGB"))
    normal, front, turn = frames
    if normal.size != front.size or front.size != turn.size:
        raise ValueError(f"{folder}: camera resolution changed between captures")
    width, height = front.size
    mid = width // 2
    left, right = mid - height // 3, mid + height // 3
    top, bottom = round(height * 0.40), round(height * 0.515)
    normal_x, normal_y = crown_position(normal)
    front_x, front_y = crown_position(front)
    dx, dy = normal_x - front_x, normal_y - front_y
    outside = [0, 0]
    resting_pupils = [0, 0]
    crosses = [0, 0]
    moving_cross = 0
    sky_gap = max(2, height // 60)
    for y in range(top, bottom):
        for x in range(left, right):
            reference = normal.getpixel((x + dx, y + dy))
            if red(front.getpixel((x, y))) and sky(reference):
                outside[int(x >= front_x)] += 1
            if red(front.getpixel((x, y))) and not red(reference):
                resting_pupils[int(x >= front_x)] += 1
            # The vanilla GLOW sprite is grayscale, tinted bright red at both eye anchors.
            r, g, b = front.getpixel((x, y))
            if r > 160 and g < r * 0.12 and b < r * 0.16:
                crosses[int(x >= front_x)] += 1
            r, g, b = turn.getpixel((x, y))
            if r > 160 and g < r * 0.12 and b < r * 0.16:
                if sky(turn.getpixel((x, y - sky_gap))) and sky(turn.getpixel((x, y + sky_gap))):
                    moving_cross += 1
    # A stationary Viking has two red pupils. Long bright wings on the surrounding sky are a regression.
    if min(resting_pupils) < max(2, round(height**2 * 0.00002)):
        raise ValueError(f"{folder}: missing enraged pupils")
    if min(crosses) < 2 or moving_cross < 2:
        raise ValueError(f"{folder}: missing bright eye crosses: resting {crosses}, moving over sky {moving_cross}")
    if sum(outside) > max(12, round(height**2 * 0.00015)):
        raise ValueError(f"{folder}: bright trails extend beyond the stationary head: {outside}")
    with Image.open(folder / "viking-anger.png") as source:
        anger = source.convert("RGB")
    if anger.size != normal.size:
        raise ValueError(f"{folder}: camera resolution changed in the rage feedback capture")
    overhead = 0
    for y in range(round(height * 0.12), round(height * 0.375)):
        for x in range(mid - height // 10, mid + height // 10):
            r, g, b = anger.getpixel((x, y))
            if r > 150 and g > 105 and b < g * 0.65 and sky(normal.getpixel((x, y))):
                overhead += 1
    if overhead < max(3, round(height**2 * 0.00002)):
        raise ValueError(f"{folder}: missing golden angry-villager pixels above the head")
    print(f"{folder.name}: cross pixels L/R={crosses}, moving over sky={moving_cross}, overhead gold={overhead}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folders", nargs="+", type=Path)
    for folder in parser.parse_args().folders:
        check(folder)
