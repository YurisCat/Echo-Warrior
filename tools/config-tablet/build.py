"""Build one offline HTML preview. No changes to game files or runtime config."""
from base64 import b64encode
from io import BytesIO
from pathlib import Path
import json
import re
from illustrate import pieces

here = Path(__file__).resolve().parent
root = here.parents[1]
out = root/'out'/'config-tablet'
out.mkdir(exist_ok=True, parents=True)
textures = root/'common/src/main/resources/assets/echo_warrior/textures'


def png(data):
    return 'data:image/png;base64,'+b64encode(data).decode()


def src(name):
    return (here/name).read_text(encoding='utf-8')


def build():
    js = src('legacy-equipment.js')+'\n'+src('settings.js')+'\n'+src('tablet.js')
    icons = {}
    layers=out/'layers'
    layers.mkdir(exist_ok=True)
    for folder in [textures/'item', textures/'gui/summoner']:
        for f in folder.rglob('*.png'):
            if "'"+f.stem+"'" in js or f.name.endswith('_relic.png'):
                icons.setdefault(f.stem, png(f.read_bytes()))
    for k, im in pieces().items():
        b=BytesIO()
        im.save(b,format='PNG',optimize=True)
        (layers/(k+'.png')).write_bytes(b.getvalue())
        icons[k]=png(b.getvalue())
    sprite = src('../community-inbox/icons.svg')
    symbols = ''.join(s for s in sprite.splitlines() if '<symbol' in s and re.search(r'id="(\w+)"',s)[1] in (src('template.html')+js))
    credit=src('../community-inbox/LUCIDE-LICENSE.txt')
    css=src('tablet.css')
    for k in ['frame','scene','sky','dial']:
        css=css.replace('@'+k+'@',icons.pop(k))
    html=src('template.html').replace('<!--symbols-->',symbols).replace('/*style*/',css)
    html=html.replace('/*code*/','const art = '+json.dumps(icons,separators=(',',':'))+';\n'+js)
    html=html.replace('<!--credit-->','<!--\nLucide\n'+credit.replace('---','—')+'\n-->')
    target=out/'echo-config.html'
    target.write_text(html,encoding='utf-8')
    print(target, target.stat().st_size, 'bytes')


if __name__=='__main__':
    build()
