"""Re-cut the Minecraft textures from the same hand-painted cels as the web preview."""
from pathlib import Path
import runpy
from PIL import Image
from tuner_items import export as export_items

source = runpy.run_path(str(Path(__file__).with_name("build.py")))
parts, info = source["extract_parts"]()
shared = source["shared"]
folder = shared.textures / "gui/tuner"
folder.mkdir(parents=True, exist_ok=True)
assert info["nineSlice"] == 4
for key in ("original", "mode", "solid"):
    parts.pop(key)
assert parts["number"].size == (36, 18) and parts["base"].size == (88, 18)
dash = parts.pop("dash")
parts["dashes"] = Image.new("RGBA", (84, 4))
for x in range(0, 84, 3):
    parts["dashes"].paste(dash, (x, 0))
for name in ("X", "Import", "Export", "Undo", "Save", "Check", "Search"):
    parts["icon_"+name.lower()] = shared.stamp(shared.glyphs[name])
for name, image in parts.items():
    image.save(folder / (name.lower()+".png"), optimize=True)
export_items()
print(f"Exported {len(parts)} tuner sprites to {folder}")
