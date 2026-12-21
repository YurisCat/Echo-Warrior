"""Build the offline tablet directly from the artist's layered document."""
from pathlib import Path
import hashlib
import json
import re
import struct
import sys
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path[:0] = [str(HERE), str(HERE.parent), str(ROOT / "scripts/asset-tools")]
from final import build as shared
from export_aseprite_rgba import parse, inherited_visibility, apply_opacity
from tuner_catalog import ATLAS_SIZE, drawing_pos, fields, icon_box

SOURCE = ROOT / "human-work/英灵回响配置器.aseprite"
ICON_GROUP = "小类图标/绘制完毕（第一轮）/"
OUT = ROOT / "out/config-tablet/handdrawn"
OUT.mkdir(parents=True, exist_ok=True)


def layer_metadata(data):
    # User data belongs to the preceding chunk. Do not treat cel or sprite notes as layer notes.
    assert struct.unpack_from("<H", data, 6)[0] == 1
    count = struct.unpack_from("<I", data, 140)[0] or struct.unpack_from("<H", data, 134)[0]
    offset, index, previous = 144, -1, None
    result, slices = {}, {}
    for _ in range(count):
        size, kind = struct.unpack_from("<IH", data, offset)
        if kind == 0x2004:
            index += 1
        if kind == 0x2022:
            keys, flags, _, length = struct.unpack_from("<IIIH", data, offset + 6)
            start = offset + 20
            name = data[start:start+length].decode("utf8")
            if keys:
                # A single-frame document only needs the first key. Extra slice data follows its bounds.
                frame, x, y, w, h = struct.unpack_from("<IiiII", data, start + length)
                if frame == 0:
                    if name in slices:
                        raise ValueError(f"Duplicate slice {name}")
                    slices[name] = (x, y, w, h)
        if kind == 0x2020 and previous == 0x2004:
            flags, = struct.unpack_from("<I", data, offset + 6)
            if flags & 1:
                length, = struct.unpack_from("<H", data, offset + 10)
                result[index] = data[offset+12:offset+12+length].decode("utf8")
        previous = kind
        offset += size
    return result, slices


def clear_black(icon):
    removed = 0
    for j in range(icon.height):
        for i in range(icon.width):
            r, g, b, a = icon.getpixel((i,j))
            if a and not (r or g or b):
                icon.putpixel((i,j), (0,0,0,0))
                removed += 1
    return removed


def category_icons(parts, origins, slices):
    lang = json.loads((shared.textures.parent / "lang/zh_cn.json").read_text(encoding="utf8"))
    key = "大类图标/左侧图标集结"
    if key not in parts:
        key = "大类图标/图标集结"
    ox, oy = origins[key]
    icons, removed = {}, 0
    for index in range(6):
        name = lang[f"gui.echo_warrior.tuner.page.{index}"]
        x, y, w, h = slices[name]
        assert (x, y, w, h) == (14, 58 + 24 * index, 17, 16), (name, slices[name])
        # The cel is trimmed, but the slice includes the artist's transparent margins.
        icon = parts[key].crop((x-ox, y-oy, x-ox+w, y-oy+h))
        removed += clear_black(icon)
        assert icon.getbbox(), name
        icons[f"category_{index}"] = icon
    return icons, removed


def field_icons(parts, origins, slot):
    """Crop in document space. Aseprite trims the icon cel independently of its frames."""
    def crop(layer, box):
        key = ICON_GROUP + layer
        ox, oy = origins[key]
        x, y, r, b = box
        return parts[key].crop((x-ox, y-oy, r-ox, b-oy))

    atlas = Image.new("RGBA", ATLAS_SIZE)
    bezel = slot.crop((0, 0, 22, 22))
    positions = {}
    for page, key, col, _ in fields():
        x, y = drawing_pos(page, col)
        box = (x-3, y-3, x+19, y+19)
        frame = crop("绿色图框", box)
        assert frame.tobytes() == bezel.tobytes(), ("misaligned frame", key)
        drawing = crop("校对后图标", box)
        tile = drawing.crop((3, 3, 19, 19))
        assert tile.getbbox(), ("empty icon", key)
        # Check that the game can reproduce the whole frame without dropping edge pixels.
        rendered = bezel.copy()
        rendered.alpha_composite(tile, (3, 3))
        assert rendered.tobytes() == Image.alpha_composite(frame, drawing).tobytes(), ("clipped icon", key)
        target = icon_box(page, col)
        removed = clear_black(tile)
        assert tile.getbbox(), ("only mask pixels", key)
        atlas.paste(tile, target)
        positions[key] = {"source": [x, y, 16, 16], "atlas": [*target[:2], 16, 16], "blackRemoved": removed}
    return atlas, positions


def nine_slice(image):
    # Find the smallest set of edge strips that reproduces the original with a 1 px center.
    for cut in range(1, 20):
        w, h = image.size
        tiny = Image.new("RGBA", (cut*2+1, cut*2+1))
        check = Image.new("RGBA", image.size)
        for x, i, a in [(0, 0, cut), (cut, cut, w-2*cut), (w-cut, cut+1, cut)]:
            for y, j, b in [(0, 0, cut), (cut, cut, h-2*cut), (h-cut, cut+1, cut)]:
                part = image.crop((x, y, x+min(cut if a == cut else 1, a), y+min(cut if b == cut else 1, b)))
                tiny.paste(part, (i,j))
                check.paste(part.resize((a,b), Image.Resampling.NEAREST), (x,y))
        if check.tobytes() == image.tobytes():
            return tiny, cut
    raise ValueError("Window has non-repeating central pixels")


def split_button(image):
    """Isolate only the connected mark inside the hand-painted bezel."""
    solid = (0, 220, 31, 255)
    assert image.size == (15, 18) and image.getpixel((7, 8)) == solid
    frame = image.copy()
    ImageDraw.floodfill(frame, (7, 8), (0, 0, 0, 0))
    mark = Image.new("RGBA", image.size)
    for y in range(image.height):
        for x in range(image.width):
            if frame.getpixel((x,y)) != image.getpixel((x,y)):
                assert 2 < y < 15 and image.getpixel((x,y)) == solid
                mark.putpixel((x,y), (255,255,255,255))
    assert mark.getbbox() is not None
    check = frame.copy()
    check.paste(solid, (0, 0, *image.size), mark)
    assert check.tobytes() == image.tobytes()
    return frame, mark


def permission_icon(entries, parts, group):
    # Both states share a 17 × 14 cell. Black in the upper cel punches through the lower cel.
    layers = [e for e in entries if e["layer"].startswith(group + "/") and "rect" in e]
    assert len(layers) == 2, group
    icon = Image.new("RGBA", (17, 14))
    for entry in layers:
        x, y, w, h = entry["rect"]
        assert 264 <= x <= 281-w and 20 <= y <= 34-h
        icon.alpha_composite(parts[entry["layer"]], (x-264, y-20))
    mask = [(x,y) for x in range(icon.width) for y in range(icon.height)
            if icon.getpixel((x,y)) == (0,0,0,255)]
    assert mask, group
    for xy in mask:
        icon.putpixel(xy, (0,0,0,0))
    return icon


def extract_parts():
    data = SOURCE.read_bytes()
    notes, slices = layer_metadata(data)
    w, h, layers, cels = parse(SOURCE)
    assert (w,h) == (416,232)
    visible = inherited_visibility(layers)
    art, plate = Image.new("RGBA",(w,h)), Image.new("RGBA",(w,h))
    cels = {c.layer_index:c for c in cels}
    entries, parents, parts, origins = [], [], {}, {}
    for layer in layers:
        k = layer.index
        parents = parents[:layer.child_level]
        key = "/".join(parents+[layer.name])
        if layer.layer_type == 1:
            parents.append(layer.name)
        entry = dict(index=k, layer=key, visible=visible[k], note=notes.get(k, ""))
        entries.append(entry)
        if k not in cels:
            continue
        cel = cels[k]
        im = apply_opacity(cel.image, cel.opacity)
        pos = (cel.x, cel.y)
        entry["rect"] = [*pos, *im.size]
        parts[key] = im
        origins[key] = pos
        if visible[k] and not key.startswith(ICON_GROUP):
            assert layer.blend_mode == 0
            art.alpha_composite(apply_opacity(im,layer.opacity), pos)
            if key in ("底板","黑色屏幕","顶部背景","暂时固定件"):
                plate.alpha_composite(apply_opacity(im,layer.opacity),pos)
    right = "右侧1单位/"
    slider = right+"滑条组件/"
    header = "管理员权限和搜索框/"
    categories, removed = category_icons(parts, origins, slices)
    pieces = {
        **categories,
        "plate":plate, "original":art, "search_frame":header+"搜索框",
        "role_admin":permission_icon(entries,parts,header+"有管理员权限A"),
        "role_denied":permission_icon(entries,parts,header+"无管理员权限A"),
        "stripe":"左侧/图层 5",
        "tab":"左侧/左侧的大类", "selected":"左侧/左侧的大类选中",
        "rail":"右侧滚轮把手（常态装饰）", "slot":right+"图标框",
        "number":right+"数字组件/写数字的框", "minus":right+"数字组件/减按钮",
        "plus":right+"数字组件/加按钮", "mode":right+"上下切换组件/写数字的框",
        "prev":right+"上下切换组件/上一项按钮", "next":right+"上下切换组件/下一项按钮",
        "box":right+"布尔组件/布尔按钮框", "check":right+"布尔组件/布尔按钮勾",
        "resetOne":slider+"滑条重置按键", "base":slider+"滑条底座",
        "everyone":"切换-当前改所有", "one":"切换-当前改一个",
        "divider":"右侧小类分割线", "save":"底部按钮", "reset":"恢复默认",
        "close":"关闭GUI", "undo":"撤销一步", "import":"导入", "export":"导出",
    }
    pieces = {k:parts[v] if isinstance(v,str) else v for k,v in pieces.items()}
    pieces["fields"], field_positions = field_icons(parts, origins, pieces["slot"])
    # The original cels are the hover state. Keep the same cutouts at rest, with exact screen colors.
    for key, color in (("role_admin", "#009916"), ("role_denied", "#990000")):
        icon = pieces[key]
        dim = Image.new("RGBA", icon.size)
        dim.paste(color, (0, 0, *icon.size), icon.getchannel("A"))
        pieces[key + "_dim"] = dim
    assert origins[header+"搜索框"] == (283,17) and pieces["search_frame"].size == (120,17)
    assert origins["左侧/图层 5"] == (11, 41) and pieces["stripe"].size == (97, 12)
    assert origins["左侧/左侧的大类"] == origins["左侧/左侧的大类选中"] == (11, 55)
    # Only the painted selection mark should pulse. Retain both green shades and every cutout.
    tab, selected = pieces["tab"], pieces["selected"]
    mark = Image.new("RGBA", tab.size)
    for y in range(tab.height):
        for x in range(tab.width):
            if tab.getpixel((x,y)) != selected.getpixel((x,y)):
                mark.putpixel((x,y), selected.getpixel((x,y)))
    assert mark.getbbox() == (90,3,95,20)
    assert Image.alpha_composite(tab,mark).tobytes() == selected.tobytes()
    pieces["tab_marker"] = mark.crop(mark.getbbox())
    for language, layer in {"zh_cn":"中文标题", "zh_tw":"繁体中文标题", "ja":"日语标题",
                            "en":"英文标题", "ru":"俄语标题", "es":"西班牙语"}.items():
        key = "标题/" + layer
        x, y = origins[key]
        title = Image.new("RGBA", (193, 25))
        assert 11 <= x <= 204 - parts[key].width and y == 13 and parts[key].height == 25
        title.paste(parts[key], (x-11, 0))
        pieces["title_"+language] = title
    for key in ("minus", "plus", "prev", "next"):
        pieces[key], pieces[key+"_mark"] = split_button(pieces[key])
    pieces["line"] = parts["右侧大类"].crop((0,19,286,21))
    pieces["hover"] = parts["单个还是全体-位置和绿框示意图"].crop((109,0,127,18))
    pieces["window"], cut = nine_slice(parts["独立UI-窗口"])
    track = parts[slider+"滑条"]
    thumb = parts[slider+"把手"].copy()
    assert track.size == (84,4) and thumb.size == (9,18)
    mask = [(i,j) for j in range(18) for i in range(9) if thumb.getpixel((i,j))==(8,34,23,255)]
    assert len(mask) == 16 and all(7 <= j < 11 for _,j in mask)
    # CSS clips each moving segment to its own side of the handle. No black paint on the mask.
    for xy in mask:
        thumb.putpixel(xy,(0,0,0,0))
    pieces["thumb"] = thumb
    pieces["dash"], pieces["solid"] = track.crop((81,0,84,4)), track.crop((0,0,1,4))
    assert pieces["solid"].getpixel((0,0)) == (0,220,31,255)
    assert pieces["dash"].getpixel((1,0)) == (0,153,22,255)
    info = {"source":SOURCE.name, "sha256":hashlib.sha256(data).hexdigest(), "size":[w,h],
            "layers":entries,"slices":slices,"fieldIcons":field_positions,
            "categoryBlackRemoved":removed,"nineSlice":cut,"maskPixels":len(mask)}
    print(len(layers),"layers,",len(notes),"notes,",len(cels),"cels, window border",cut)
    return pieces, info


def sprites(icons):
    pieces, info = extract_parts()
    atlas = pieces.pop("fields")
    for page, field, col, _ in fields():
        icons["field_" + field] = shared.image_uri(atlas.crop(icon_box(page, col)))
    for i in range(6):
        key = f"category_{i}"
        icons[key] = shared.image_uri(pieces.pop(key))
    cut = info["nineSlice"]
    (OUT/"layers.json").write_text(json.dumps(info,ensure_ascii=False,indent=2),encoding="utf8")
    return ":root{"+"".join(f"--art-{k}:url({shared.image_uri(v)});" for k,v in pieces.items())+f"--slice:{cut};"+"}"


def build():
    src = shared.src
    template = src("handdrawn/template.html")
    lang = json.loads((shared.textures.parent / "lang/zh_cn.json").read_text(encoding="utf8"))
    prefix = "gui.echo_warrior.tuner."
    hints = {k[len(prefix):]: v.replace("%%", "%") for k,v in lang.items() if k.startswith(prefix)}
    pinyin = json.loads((shared.textures.parent / "tuner/pinyin.json").read_text(encoding="utf8"))
    names = {key for key in hints if key.startswith(("page.", "field.", "option."))}
    assert names == pinyin.keys(), names.symmetric_difference(pinyin)
    assert all(re.fullmatch("[a-z]+", v) for v in pinyin.values())
    js = "\n".join(["const tunerText="+json.dumps(hints,ensure_ascii=False).replace("<","\\u003c")+";",
                    "const tunerPinyin="+json.dumps(pinyin)+";", src("settings.js"),
                    "const heroNames="+json.dumps(shared.hero_names(),ensure_ascii=False)+";",
                    src("handdrawn/layout.js"),src("final/numeric.js"),src("final/tablet.js"),src("final/transfer.js")])
    # The inventory item and the six portraits still use item textures.
    icons = shared.item_icons("")
    css = sprites(icons)
    for name,pattern in shared.glyphs.items():
        im = shared.stamp(pattern)
        css += f".i-{name}{{width:{im.width}px;height:{im.height}px;mask-image:url({shared.image_uri(im)})}}"
    font, notice = shared.make_font(template+js+"…×√", OUT)
    css += src("final/style.css").replace("@font@",font).replace("@scene@",shared.image_uri(shared.scenery()))
    css += src("handdrawn/style.css")
    html = template.replace("<!--credit-->","<!--\n"+notice.replace("--","—")+"\n-->").replace("/*style*/",css)
    html = html.replace("/*code*/","const art="+json.dumps(icons,separators=(",",":"))+";\n"+js)
    (OUT/"echo-tablet.html").write_text(html,encoding="utf8")
    print(OUT/"echo-tablet.html")


if __name__ == "__main__":
    build()
