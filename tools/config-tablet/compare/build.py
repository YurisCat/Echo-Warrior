"""Build a standalone offline comparison, independent of the two tablet mock-ups."""
import json
import re
import sys
from io import BytesIO
from pathlib import Path

here = Path(__file__).resolve().parent
sys.path.insert(0, str(here.parent))
from build import out, png, src, textures
from illustrate import artifact, scenery


def embedded(image):
    data = BytesIO()
    image.save(data, format='PNG', optimize=True)
    return png(data.getvalue())


def build():
    dest = out / 'compare'
    dest.mkdir(exist_ok=True)
    template = src('compare/index.html')
    js = src('compare/controls.js')
    style = src('compare/style.css').replace('@scene@', embedded(scenery()))
    sprites = {name: png(next(textures.rglob(name + '.png')).read_bytes()) for name in (
        'attack_speed', 'level', 'heart_sprout_amber_accessory', 'plate_armor_accessory')}
    symbols = []
    for line in src('../community-inbox/icons.svg').splitlines():
        match = re.search(r'<symbol id="(\w+)"', line)
        if match and match[1] in {'RefreshCw', 'Check', 'Plus', 'X', 'Copy', 'ChevronRight'}:
            symbols.append(line)
    html = template.replace('@crystal@', embedded(artifact())).replace('/*css*/', style)
    html = html.replace('<!--icons-->', '\n'.join(symbols))
    html = html.replace('<!--license-->', '<!--\nLucide\n' + src('../community-inbox/LUCIDE-LICENSE.txt').replace('---', '—') + '\n-->')
    html = html.replace('/*js*/', 'const sprites=' + json.dumps(sprites, separators=(',', ':')) + ';\n' + js)
    target = dest / 'echo-controls.html'
    target.write_text(html, encoding='utf-8')
    print(target, target.stat().st_size, 'bytes')


if __name__ == '__main__':
    build()
