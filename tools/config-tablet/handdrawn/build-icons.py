"""Make an offline drawing reference from the game's actual icons and Chinese copy."""
import base64
import json
import re
import runpy
import struct
import zlib
from pathlib import Path

from PIL import Image, ImageDraw
from tuner_catalog import COUNTS, FIRST_X, FIRST_Y, SIZE, STEP, drawing_pos, fields, icon_box

HERE = Path(__file__).resolve().parent
tablet = runpy.run_path(str(HERE / "build.py"))
ROOT, OUT, shared = tablet["ROOT"], tablet["OUT"], tablet["shared"]
textures = shared.textures
tuner = textures / "gui/tuner"
lang = json.loads((textures.parent / "lang/zh_cn.json").read_text(encoding="utf8"))
readings = json.loads((textures.parent / "tuner/pinyin.json").read_text(encoding="utf8"))


def tr(key):
    return lang["gui.echo_warrior.tuner." + key].replace("%%", "%")


def image(path):
    with Image.open(path) as src:
        return src.convert("RGBA")


def sprite(name):
    return image(tuner / (name + ".png"))


def green(src):
    result = Image.new("RGBA", src.size)
    result.paste("#00dc1f", (0, 0, *src.size), src.getchannel("A"))
    return result


def guides(groups, rows):
    """Keep the tablet's divider out of the repeated square frames."""
    frames, index = Image.new("RGBA", SIZE), Image.new("RGBA", SIZE)
    slot = sprite("slot")
    assert slot.size == (24, 22)
    bezel = slot.crop((0, 0, 22, 22))
    assert not bezel.crop((3, 3, 19, 19)).getbbox()
    for row in rows:
        x, y = row["pos"]
        frames.alpha_composite(bezel, (x - 3, y - 3))

    font, _ = shared.read_font()
    def label(x, y, text, color):
        for ch in text:
            bits = bytes.fromhex(font[ord(ch)])
            mask = Image.frombytes("1", (len(bits) // 2, 16), bits)
            index.paste(color, (x, y, x + mask.width, y + 16), mask)
            x += mask.width

    pen = ImageDraw.Draw(index)
    pen.line((111, 8, 111, SIZE[1] - 9), "#00440a")
    pen.line((8, FIRST_Y - 9, SIZE[0] - 9, FIRST_Y - 9), "#00440a")
    label(29, 4, "16 × 16", "#009916")
    for column in range(max(r["col"] for r in rows)):
        label(FIRST_X + STEP * column, 4, f"{column + 1:02d}", "#009916")
    for page, group in enumerate(groups):
        y = FIRST_Y + STEP * page
        index.alpha_composite(sprite(f"category_{page}"), (12, y))
        label(37, y, group["name"], "#00dc1f")
    for row in rows:
        x, y = row["pos"]
        box = (x - 3, y - 3, x + 19, y + 19)
        assert frames.crop(box).tobytes() == bezel.tobytes()
        assert not index.crop(box).getbbox()
    return Image.new("RGBA", SIZE, "black"), frames, index


def template(rows, groups, artwork):
    """One switch hides all locked guides when exporting the painted slices."""
    def chunk(kind, body):
        return struct.pack("<IH", 6 + len(body), kind) + body

    def string(text):
        raw = text.encode("utf8")
        return struct.pack("<H", len(raw)) + raw

    def note(text):
        return chunk(0x2020, struct.pack("<I", 1) + string(text))

    blocks = []
    def layer(name, description, *, group=0, level=1, opacity=255, flags=1):
        blocks.append(chunk(0x2004, struct.pack("<6HB3x", flags, group, level, 0, 0, 0, opacity) + string(name)))
        blocks.append(note(description))

    layer("对照底图", "导出透明图标时，隐藏整个组即可。", group=1, level=0)
    layer("屏幕黑底", "模拟平板屏幕。隐藏此层可检查透明区域。")
    layer("绿色图框", "游戏原框 22 × 22，切片从框内 (3, 3) 开始，不含边框。")
    layer("分类与列号", "每行一个分类，列号与绘制指南一致。")
    layer("现用图标 · 参考", "隐藏此层即可在空框里绘制，保留其他辅助图层。", opacity=108)
    layer("在此绘制", "每个切片 16 × 16，按平板设置名命名。请在切片内绘制。", level=0, flags=3)
    for i, pixels in enumerate(artwork, 1):
        blocks.append(chunk(0x2005, struct.pack("<HhhBHh5xHH", i, 0, 0, 255, 2, 0, *SIZE)
                            + zlib.compress(pixels.tobytes())))
    for row in rows:
        blocks.append(chunk(0x2022, struct.pack("<III", 1, 0, 0) + string(row["name"])
                            + struct.pack("<IiiII", 0, *row["pos"], 16, 16)))
        blocks.append(note(f'{groups[row["group"]]["name"]} · 第 {row["col"]} 列\n{row["text"]}'))
    body = b"".join(blocks)
    frame = struct.pack("<IHHH2xI", 16+len(body), 0xF1FA, len(blocks), 100, len(blocks)) + body
    header = bytearray(128)
    struct.pack_into("<I5HIH", header, 0, 128+len(frame), 0xA5E0, 1, *SIZE, 32, 1, 100)
    struct.pack_into("<HBBhhHH", header, 32, 256, 1, 1, 0, 0, 16, 16)
    return bytes(header) + frame


def asset(kind, group, key, name, raw, text, path, *, pos=None, note="", choices=None):
    left, top, right, bottom = raw.getbbox()
    source = shared.image_uri(raw)
    return dict(kind=kind, group=group, key=key, name=name, text=text, path=path, pos=pos, note=note,
                choices=choices or [], source=source, size=raw.size, tile=source,
                canvas=raw.size, ink=[right-left, bottom-top], pinyin=readings.get("field." + key, ""))


def build():
    groups = [dict(name=tr("page." + str(i)), icon=shared.image_uri(sprite(f"category_{i}"))) for i in range(6)]
    rows, counts = [], [0] * 6
    icons = Image.new("RGBA", SIZE)
    atlas = sprite("fields")
    for page, key, column, kind in fields():
        box = icon_box(page, column)
        path = f"gui/tuner/fields.png  ({box[0]}, {box[1]})"
        tile = atlas.crop(box)
        pos = drawing_pos(page, column)
        counts[page] += 1
        icons.alpha_composite(tile, pos)
        extra, choices = "", []
        if key == "weaponSpeedInheritance":
            extra = "继承 50% 时，" + tr("speedExample").replace("%s", "25").removeprefix("例如：")
        if kind == "choice":
            for i in range(3):
                name = tr(f"option.{key}.{i}")
                info = ""
                if key == "weaponAreaEffectMode":
                    info = tr(f"aoe.{i}") + ("\n" + tr("risk") if i == 1 else "")
                elif key == "pvpStyle":
                    info = tr(f"pvp.{i}")
                choices.append([name, info])
        control = {"choice":"三选一", "flag":"开关", "percent":"百分比", "mult":"倍率"}.get(kind,"数值")
        row = asset(control, page, key, tr("field."+key), tile, tr("hint."+key), path, pos=pos,
                    choices=choices, note=extra)
        row.update(number=len(rows)+1, col=column)
        rows.append(row)
    assert tuple(counts) == COUNTS and len({r["name"] for r in rows}) == len(rows)
    artwork = (*guides(groups, rows), icons)
    work = template(rows, groups, artwork)
    ase = OUT / "right-icons-template.aseprite"
    ase.write_bytes(work)
    sheet = artwork[0].copy()
    for pixels in artwork[1:]:
        sheet.alpha_composite(pixels)
    sheet.save(OUT / "right-icons.png", optimize=True)
    sheet.resize((SIZE[0]*3, SIZE[1]*3), Image.Resampling.NEAREST).save(OUT / "right-icons-preview.png", optimize=True)
    w, h, layers, cels = tablet["parse"](ase)
    assert (w, h) == SIZE and len(layers) == 6 and layers[0].layer_type == 1
    assert [layer.child_level for layer in layers] == [0, 1, 1, 1, 1, 0]
    assert [layer.flags for layer in layers] == [1, 1, 1, 1, 1, 3]
    assert [cel.layer_index for cel in cels] == [1, 2, 3, 4]
    assert all(cel.image.tobytes() == art.tobytes() for cel, art in zip(cels, artwork))
    assert tablet["layer_metadata"](work)[1] == {r["name"]:(*r["pos"],16,16) for r in rows}

    groups.extend([dict(name="调节对象",icon=shared.image_uri(sprite("everyone"))),
                   dict(name="通用控件",icon=shared.image_uri(sprite("check")))])
    def component(group, key, title, effect, rendered=None):
        im = rendered if rendered is not None else sprite(key)
        rows.append(asset("控件", group, key, title, im, effect, f"gui/tuner/{key}.png"))

    component(6, "everyone", "统一调整", "当前修改所有英灵的共用值。点击切换到单个英灵。")
    component(6, "one", "独立调整", "当前只修改选中的英灵。点击返回统一调整。")
    enum = (ROOT / "common/src/main/java/com/yuriscat/echowarrior/item/EchoHeroType.java").read_text(encoding="utf8")
    heroes = re.findall(r'\b[A-Z_]+\(\s*"([a-z_]+)"', enum)
    assert len(heroes) == 6
    for hero in heroes:
        path = f"item/{hero}_relic.png"
        rows.append(asset("遗物", 6, hero, lang["hero.echo_warrior."+hero], image(textures/path),
                          tr("heroHint"), path))
    component(6, "hover", "选中框", "标出正在编辑的英灵，或鼠标停留的切换按钮。")
    for key, title, effect in [
        ("minus","减少","减小当前数值。按住连续调整，Shift 可微调。"),
        ("plus","增加","增大当前数值。按住连续调整，Shift 可微调。"),
        ("prev","上一项","切换到前一个选项，首尾循环。"),
        ("next","下一项","切换到后一个选项，首尾循环。")
    ]:
        control = sprite(key)
        control.alpha_composite(green(sprite(key + "_mark")))
        component(7, key, title, effect, control)
    for key, title, effect in [
        ("resetone","单项还原","全体模式还原本项。独立模式恢复跟随全体。"),
        ("box","开关外框","点击切换此项，关闭时只显示外框。"),
        ("check","开启标记","在开关外框内显示勾号，表示该项已开启。"),
        ("thumb","滑块把手","拖动调节数值。左右留白会截断滑轨。"),
        ("base","滑条底座","限定可拖动区间。游戏在底座内绘制实线、虚线和把手。"),
        ("number","数值框","点击数字输入数值，左右空白分别归加减按钮。"),
        ("slot","设置图标框","左边 22 × 22 是外框，最后两列是间隙和分隔线。图标从框内 (3, 3) 开始绘制。"),
        ("rail","滚动条把手","列表过长时按可见比例截短，拖动可上下滚动。"),
        ("icon_search","搜索","查找分类和设置。简体中文还支持全拼。"),
        ("icon_x","清空或关闭","在搜索栏清空输入，在弹窗右上角关闭当前窗口。"),
        ("icon_check","勾选当前模式","在三选一弹窗中标出当前草稿选项。"),
        ("role_admin","有管理员权限",tr("roleAdmin")),
        ("role_denied","无管理员权限",tr("roleDenied"))
    ]:
        component(7, key, title, effect, green(sprite(key)) if key.startswith("icon_") else None)
    for group, item in enumerate(groups):
        item["count"] = sum(r["group"] == group for r in rows)
    data = dict(rows=rows, groups=groups, slot=shared.image_uri(sprite("slot")), sheet=shared.image_uri(sheet),
                ase="data:application/octet-stream;base64,"+base64.b64encode(work).decode(),
                logo=shared.image_uri(green(sprite("title_zh_cn"))))
    page = (HERE/"icon-guide.html").read_text(encoding="utf8")
    content = json.dumps(data, ensure_ascii=False, separators=(",",":")).replace("<","\\u003c")
    (OUT/"icon-guide.html").write_text(page.replace("@CATALOG@",content), encoding="utf8")
    print("Right-side icons:", counts, "settings and",len(rows)-sum(counts),"other symbols")


if __name__ == "__main__":
    build()
