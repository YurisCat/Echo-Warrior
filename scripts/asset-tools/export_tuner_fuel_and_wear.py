"""Update the three additional 16px tuner tiles from the artist's Aseprite sheet."""
from pathlib import Path
from PIL import Image
from export_aseprite_rgba import parse

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / 'human-work/英灵回响配置器.aseprite'
ATLAS = ROOT / 'common/src/main/resources/assets/echo_warrior/textures/gui/tuner/fields.png'

width, height, layers, cels = parse(SRC)
assert (width, height) == (416, 232)
idx, = [layer.index for layer in layers if layer.name == '校对后图标']
sheet, = [cel for cel in cels if cel.layer_index == idx]

def tile(row, col):
    x, y = 128 + 32*(col-1) - sheet.x, 32 + 32*(row-1) - sheet.y
    im = sheet.image.crop((x, y, x+16, y+16)).convert('RGBA')
    for j in range(16):
        for i in range(16):
            if im.getpixel((i,j))[:3] == (0,0,0):
                im.putpixel((i,j), (0,0,0,0))
    return im

sword, chest, xp, pct = tile(1,1), tile(1,6), tile(2,2), tile(3,1)
bar = xp.crop((2,2,14,5))
colors = {
    xp.getpixel((2,2)): chest.getpixel((3,4)),
    xp.getpixel((3,3)): pct.getpixel((9,7)),
    xp.getpixel((8,3)): pct.getpixel((9,6)),
}
assert len(colors) == 3
for x in range(bar.width):
    for y in range(bar.height):
        pix = bar.getpixel((x,y))
        if pix in colors:
            bar.putpixel((x,y), colors[pix])
        elif not pix[3]:
            bar.putpixel((x,y), chest.getpixel((6,11)))

def worn(im):
    # The motifs are untouched, translated up one pixel to leave room for the meter.
    out = Image.new('RGBA',(16,16))
    out.alpha_composite(im,(0,-1))
    out.alpha_composite(bar,(2,12))
    assert out.getbbox() == (2,2,14,15)
    return out

weap, armor = worn(sword), worn(chest)

# The red-pencil tile starts two pixels before the trimmed cel.
fuel = sheet.image.crop((96 - sheet.x, 192 - sheet.y, 112 - sheet.x, 208 - sheet.y)).convert('RGBA')
assert fuel.getbbox() == (2, 3, 15, 14)
with Image.open(ATLAS) as original:
    assert original.size in ((128, 96), (144, 96))
    atlas = Image.new('RGBA', (144, 96))
    atlas.paste(original.convert('RGBA'), (0, 0))
atlas.paste(weap, (112, 32))
atlas.paste(armor, (128, 32))
atlas.paste(fuel, (96, 80))
atlas.save(ATLAS, optimize=True)
