"""Assemble the compact mock-up from the same settings and sprites as the star map."""
import json
import re
import sys
from io import BytesIO
from pathlib import Path

here = Path(__file__).resolve().parent
sys.path.insert(0, str(here.parent))
from build import png, textures, src, out
from illustrate import artifact, scenery


def render():
    folder = out / 'simple'
    folder.mkdir(parents=True, exist_ok=True)
    template = src('simple/template.html')
    locale = json.loads((textures.parent / 'lang/zh_cn.json').read_text(encoding='utf-8'))
    heroes = {key.removeprefix('entity.echo_warrior.').removesuffix('_echo'): value.removesuffix('英灵')
              for key, value in locale.items() if key.startswith('entity.echo_warrior.') and key.endswith('_echo')}
    script = src('legacy-equipment.js') + '\n' + src('settings.js') + '\nconst heroNames = ' + json.dumps(heroes, ensure_ascii=False) + ';\n' + src('simple/list.js')
    css = src('simple/style.css')
    images = {}
    for base in (textures/'item', textures/'gui/summoner'):
        for file in base.rglob('*.png'):
            if re.search(r"""['"]%s['"]""" % re.escape(file.stem), script) or file.name.endswith('_relic.png'):
                images.setdefault(file.stem, png(file.read_bytes()))
    for name, item in [('prism', artifact()), ('scene', scenery())]:
        buf = BytesIO()
        item.save(buf, format='PNG', optimize=True)
        images[name] = png(buf.getvalue())
    css = css.replace('@scene@', images.pop('scene'))
    symbols = []
    for line in src('../community-inbox/icons.svg').splitlines():
        match = re.search(r'<symbol id="(\w+)"', line)
        if match and match[1] in template + script:
            symbols.append(line)
    html = template.replace('<!--symbols-->', '\n'.join(symbols))
    html = html.replace('<!--credit-->', '<!--\n' + src('../community-inbox/LUCIDE-LICENSE.txt').replace('---', '—') + '\n-->')
    html = html.replace('/*style*/', css)
    html = html.replace('/*code*/', 'const art = ' + json.dumps(images, separators=(',', ':')) + ';\n' + script)
    target = folder / 'echo-admin.html'
    target.write_text(html, encoding='utf-8')
    print(target, target.stat().st_size, 'bytes')


if __name__ == '__main__':
    render()
