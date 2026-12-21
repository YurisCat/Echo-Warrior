"""Build the offline Chinese copy sheet from the in-game tuner, not the web mockup."""
import json
import re
import sys
from pathlib import Path

from PIL import Image
from tuner_catalog import fields, icon_box

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE.parent))
from final import build as shared

OUT = ROOT / "out/config-tablet/handdrawn"
OUT.mkdir(parents=True, exist_ok=True)
LANG = json.loads((shared.textures.parent / "lang/zh_cn.json").read_text(encoding="utf8"))
APPROVED = json.loads((HERE / "approved-20261221.zh_cn.json").read_text(encoding="utf8"))
PREFIX = "gui.echo_warrior.tuner."
src = ROOT / "common/src/client/java/com/yuriscat/echowarrior/client/tuner"
screen = (src / "EchoTunerScreen.java").read_text(encoding="utf8")
groups = [LANG[PREFIX + "page." + str(i)] for i in range(6)] + ["切换与还原", "底栏操作", "物品栏", "顶栏权限"]
rows = []
review = {
    "hint.accessoryEffect": "装备饰品页的倍率。饰品原本加 2 点护甲，调到 200% 后加 4 点。原本扣 6 点也会变成扣 12 点。",
    "hint.pvpStyle": "召唤阵亡页的三选一设置，默认短暂反击。切换右边的预览即可核对三种模式。",
    "pvp.0": "合作时英灵不攻击玩家或其他英灵。",
    "pvp.1": "默认模式。只反击玩家，允许致死。双方共用首次受伤起算的 5 秒，不能刷新。",
    "pvp.2": "对抗时可反击玩家和英灵。最后一次主动攻击后 10 秒解除仇恨。",
    "heroHint": "独立调整时，悬停英灵属性页右上角的头像。首行自动显示英灵名，点击头像只切换编辑对象。",
    "bonusHint": "装备饰品页右上角的入口。对比已暂存与正在编辑的三项装备继承倍率，不显示角色最终面板。",
    "resetOne": "共用属性或其他设置旁的回转箭头。只还原这一行，不影响单个英灵已独立设置的值。",
    "inherit": "独立属性旁的回转箭头。只移除该英灵这一项的独立值，以后继续跟随全体数值。",
    "roleAdmin": "悬停搜索框左侧的绿色权限图标时显示。",
    "roleDenied": "悬停搜索框左侧的红色权限图标时显示。",
}


def add(group, name, key, image="", note=""):
    path = key if key.startswith("item.") else PREFIX + key
    rows.append(dict(group=group, name=name, key=path, source=LANG[path], image=image, approved=APPROVED.get(path) == LANG[path],
                     note=review.get(key,note), review=key in review))


with Image.open(shared.textures / "gui/tuner/fields.png") as image:
    atlas = image.convert("RGBA")
for group, field, column, kind in fields():
    title = LANG[PREFIX + "field." + field]
    icon = shared.image_uri(atlas.crop(icon_box(group, column)))
    add(group, title, "hint." + field, icon)
    if field == "weaponSpeedInheritance":
        add(group, "武器攻速 · 动态举例", "speedExample", icon, "接在武器攻速说明后。保留 {数值}，游戏会代入实际百分比。")
    if field == "weaponAreaEffectMode":
        for i in range(3):
            add(group, "ABC"[i] + " · " + LANG[PREFIX + "option.weaponAreaEffectMode." + str(i)],
                "aoe." + str(i), icon, "接在群攻通用说明后，也用于模式选择窗口。")
        add(group, "疯狂派对 · 风险提醒", "risk", icon, "仅在疯狂派对模式下另起一行。")
    if field == "pvpStyle":
        for i in range(3):
            add(group, "PVP · " + LANG[PREFIX + "option.pvpStyle." + str(i)], "pvp." + str(i), icon)

for title, key, note in [
    ("全体 → 单个英灵", "toIndividual", ""), ("单个英灵 → 全体", "toShared", ""),
    ("英灵头像", "heroHint", "六个头像共用。首行的英灵名由游戏自动添加。"),
    (LANG[PREFIX + "bonuses"], "bonusHint", "装备对照窗口也使用这段说明。"),
    (LANG[PREFIX + "resetOne"], "resetOne", ""), (LANG[PREFIX + "inherit"], "inherit", ""),
]:
    add(6, title, key, note=note)

actions = screen.split("private enum Action {", 1)[1].split(";", 1)[0]
for key in re.findall(r'\w+\(\d+,\d+,"([^"]+)"', actions):
    add(7, LANG[PREFIX + key], key, note="与按钮或弹窗标题共用，建议保持简短。" if key in ("save", "reset", "import", "export") else "")
with Image.open(shared.textures / "item/echo_tuner.png") as image:
    add(8, "配置器 · 使用说明", "item.echo_warrior.echo_tuner.hint", shared.image_uri(image.convert("RGBA")))
for key, title, art in [("roleAdmin","有管理员权限","role_admin"),("roleDenied","无管理员权限","role_denied")]:
    with Image.open(shared.textures / "gui/tuner" / (art + ".png")) as image:
        add(9, title, key, shared.image_uri(image.convert("RGBA")))
keys = {r["key"] for r in rows}
assert len(keys) == len(rows)
assert sum(r["review"] for r in rows) == len(review)
assert {k for k in LANG if k.startswith(PREFIX + "hint.")} == {k for k in keys if k.startswith(PREFIX + "hint.")}
assert len([r for r in rows if r["group"] == 7]) == 7
heroes = [v for k, v in LANG.items() if re.fullmatch(r"hero\.echo_warrior\.[a-z_]+", k)]
pvp = [LANG[PREFIX + "option.pvpStyle." + str(i)] for i in range(3)]
categories = []
for i in range(6):
    with Image.open(shared.textures / "gui/tuner" / f"category_{i}.png") as image:
        categories.append(shared.image_uri(image))
data = json.dumps(dict(groups=groups, rows=rows, heroes=heroes, pvp=pvp, categories=categories), ensure_ascii=False, separators=(",", ":"))
doc = (HERE / "copy-editor.html").read_text(encoding="utf8")
font, credit = shared.make_font("".join(LANG.values()), OUT)
border = shared.image_uri(Image.open(shared.textures / "gui/tuner/window.png"))
doc = doc.replace("@FONT@", font).replace("@BORDER@", border).replace("@CREDIT@", credit.replace("--", "—"))
doc = doc.replace("@DATA@", data.replace("<", "\\u003c"))
(OUT / "tooltip-editor.html").write_text(doc, encoding="utf8")
lines = ["# 英灵回响配置器 · 中文悬浮文案", "", "直接修改各标题下的正文。保留 {数值}，百分号正常输入即可。"]
for i, group in enumerate(groups):
    lines += ["", "## " + group]
    for r in rows:
        if r["group"] == i:
            lines += ["", f"### {r['name']}  `{r['key']}`", "", r["source"].replace("%%", "%").replace("%s", "{数值}")]
(OUT / "tooltip-copy.zh-CN.md").write_text("\n".join(lines) + "\n", encoding="utf8")
print(len(rows), "entries", [sum(r["group"] == i for r in rows) for i in range(len(groups))], heroes)
