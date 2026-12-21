"""Build the offline pixel mock-up and its 1:1 drawing materials."""
import base64
import json
import re
import sys
import zipfile
from io import BytesIO
from pathlib import Path

from fontTools.fontBuilder import FontBuilder
from fontTools.pens.ttGlyphPen import TTGlyphPen
from PIL import Image, ImageDraw

here = Path(__file__).resolve().parent
sys.path.insert(0, str(here.parent))
from build import png, textures, src, root, out
from illustrate import scenery

dest = out / 'final'
dest.mkdir(exist_ok=True)
W, H = 416, 232
palettes = {
    'mint': '080F14 34454A 63787C 8A9C9F 1B262A 121D21 1A2529 10191D 2A3A3F 37484D 506268 A9BEBF F0F5E9 54E8B0 A2FFDD 25956F 0A3028 1B4238 203831 467662 F6C785',
    'blue': '100F19 754E36 A4724E DCA875 202B41 142035 1D2B41 101A2B 2C3D58 374960 536783 B7C7D8 FFF3E4 F4BD78 FFE2AC AC7742 372312 4D3A30 353A43 957050 80E5CC',
}
names = 'outline metal rim screw shade side panel field key line strong muted white accent glint dark ink select hover hoverLine gold'.split()
colors = {theme:dict(zip(names, ['#'+v for v in values.split()],strict=True)) for theme, values in palettes.items()}
glyphs = {
    'Plus': ['...#...']*3+['#######']+['...#...']*3,
    'Minus': ['.......']*3+['#######']+['.......']*3,
    'X': ['#.....#','.#...#.','..#.#..','...#...','..#.#..','.#...#.','#.....#'],
    'ChevronRight': ['#...','.#..','..#.','...#','..#.','.#..','#...'],
    'ChevronDown': ['#.....#','.#...#.','..#.#..','...#...'],
    'Home': ['....#....','...#.#...','..#...#..','.#.....#.','#.......#','.#..#..#.','.#.#.#.#.','.#.#.#.#.','.###.###.'],
    'Server': ['#########','#.......#','#.#..##.#','#########','.........','#########','#.#..##.#','#.......#','#########'],
    'Undo': ['...#.....','..#......','.#.......','########.','.#......#','..#.....#','...#....#','.......#.','....###..'],
    'RefreshCw': ['..####..#','.#....#.#','#......##','#....####','#........','#.......#','.#.....#.','..#...#..','...###...'],
    'Search': ['..###....','.#...#...','#.....#..','#.....#..','#.....#..','.#...#...','..###.#..','.......#.','........#'],
    'Save': ['########.','#.#...#.#','#.#..##.#','#.#####.#','#.......#','#.#####.#','#.#...#.#','#.#...#.#','#########'],
    'Import': ['....#....','....#....','....#....','.#..#..#.','..#.#.#..','...###...','#...#...#','#.......#','#########'],
    'Export': ['....#....','...###...','..#.#.#..','.#..#..#.','....#....','....#....','#...#...#','#.......#','#########'],
    'Help': ['..#####..','.#.....#.','#..###..#','#....#..#','#...#...#','#.......#','#...#...#','.#.....#.','..#####..'],
    'Check': ['........#','.......#.','......#..','#....#...','.#..#....','..##.....'],
}
digits = ['0E11131519110E','040C040404040E','0E11010204081F','1E01010E01011E','02060A121F0202',
          '1F10101E01011E','0608101E11110E','1F010204080808','0E11110E11110E','0E11110F01020C']


def image_uri(im):
    buf=BytesIO()
    im.save(buf, format='PNG', optimize=True)
    return png(buf.getvalue())


def read_font():
    cache=Path.home()/'.gradle/caches/fabric-loom/assets'
    index=json.loads((cache/'indexes/26.1.2-30.json').read_text(encoding='utf-8'))
    key=index['objects']['minecraft/font/unifont.zip']['hash']
    with zipfile.ZipFile(cache/'objects'/key[:2]/key) as z:
        data=z.read(next(n for n in z.namelist() if n.endswith('.hex'))).decode('utf-8')
        license_text=z.read('LICENSE.txt').decode('utf-8')
    return {int(k,16):v for k,v in (l.split(':') for l in data.splitlines() if ':' in l)},license_text


def make_font(text, output=dest):
    # GNU Unifont glyph bitmap at 2 samples / GUI unit. Decimal digits are drawn here.
    raw,license_text=read_font()
    fb=FontBuilder(1024,isTTF=True)
    glyph_map={}
    metrics={'.notdef':(1152,0)}
    paths={'.notdef':TTGlyphPen(None).glyph()}
    for cp in sorted({ord(c) for c in text if ord(c)>31}|set(range(32,127))):
        if cp not in raw:
            continue
        name='u%04X'%cp
        glyph_map[cp]=name
        bits=raw[cp]
        width=len(bits)//4
        rows=[int(bits[n:n+width//4],16) for n in range(0,len(bits),width//4)]
        step=1
        advance=width+2
        if 48<=cp<=57:
            rows=list(bytes.fromhex(digits[cp-48]));width=5;step=2;advance=12
        elif chr(cp) in '.×+-':
            rows={'.':[0]*6+[1],'×':[0,17,10,4,10,17,0],'+':[0,4,4,31,4,4,0],'-':[0,0,0,31,0,0,0]}[chr(cp)]
            width=1 if chr(cp)=='.' else 5
            step=2;advance=2*(width+1)
        elif chr(cp)==' ':
            advance=6
        pen=TTGlyphPen(None)
        for y,row in enumerate(rows):
            for run in re.finditer('1+',bin(row)[2:].zfill(width)):
                l,r=run.start()*step*64,run.end()*step*64
                top=(14-y*step)*64
                bottom=top-step*64
                pen.moveTo((l,bottom));pen.lineTo((l,top));pen.lineTo((r,top));pen.lineTo((r,bottom));pen.closePath()
        g=pen.glyph()
        paths[name]=g
        metrics[name]=(advance*64,min((x for x,y in g.coordinates),default=0) if g.numberOfContours else 0)
    fb.setupGlyphOrder(list(paths));fb.setupCharacterMap(glyph_map);fb.setupGlyf(paths)
    fb.setupHorizontalMetrics(metrics);fb.setupHorizontalHeader(ascent=896,descent=-128,lineGap=0)
    fb.setupNameTable({'familyName':'Echo Grid Preview','styleName':'Regular','uniqueFontIdentifier':'EchoGridPreview1',
        'fullName':'Echo Grid Preview','psName':'EchoGridPreview','version':'Version 1.0',
        'copyright':'GNU Unifont 17.0.01 contributors. Preview subset with custom numeric glyphs.',
        'licenseDescription':'SIL Open Font License 1.1','licenseInfoURL':'https://openfontlicense.org/'})
    fb.setupOS2(sTypoAscender=896,sTypoDescender=-128,sTypoLineGap=0,usWinAscent=896,usWinDescent=128)
    fb.setupPost();fb.setupMaxp();fb.font.flavor='woff2'
    buf=BytesIO();fb.save(buf)
    notice='Echo Grid Preview — GNU Unifont 17.0.01 subset with custom digits.\nGNU Unifont contributors, including Roman Czyborra, Paul Hardy, Qianqian Fang, Andrew Miller and others.\nhttps://unifoundry.com/unifont/\n'+license_text
    (output/'FONT-LICENSE.txt').write_text(notice,encoding='utf-8')
    return 'data:font/woff2;base64,'+base64.b64encode(buf.getvalue()).decode(),notice


def stamp(pattern,palette=None):
    im=Image.new('RGBA',(len(pattern[0]),len(pattern)))
    for y,row in enumerate(pattern):
        assert len(row)==im.width
        for x,c in enumerate(row):
            if c!='.':im.putpixel((x,y),Image.new('RGBA',(1,1),(palette or {'#':'white'})[c]).getpixel((0,0)))
    return im


def crystal():
    return stamp([
        '.......oo.......','......owwo......','.....owmwmo.....','....owmaaaao....',
        '...owmabbbaao...','...omabbcbbao...','...oambbcbbao...','...oambbcbbao...',
        '.go.oabccbao.og.','.ogo.oaccao.ogo.','..ogooacca oogo..'.replace(' ',''),
        '...oggoa aoggo...'.replace(' ',''),'....ogg oogg o....'.replace(' ',''),
        '......oggo......','.......oo.......','................'],
        dict(o='#10202a',w='#f0ffff',m='#93fff1',a='#3edab6',b='#219c93',c='#145072',g='#ffc379'))


def blank():return Image.new('RGBA',(W,H))


def layers(theme):
    c=colors[theme]
    frame=blank();p=ImageDraw.Draw(frame)
    for i,col in enumerate(['outline','rim','metal','shade','outline']):
        cut=max(1,5-i);x=i;y=i;r=W-1-i;b=H-1-i
        p.polygon([(x+cut,y),(r-cut,y),(r,y+cut),(r,b-cut),(r-cut,b),(x+cut,b),(x,b-cut),(x,y+cut)],fill=c[col])
        if i in (1,2):
            p.line([(x+cut,b),(r-cut,b),(r,b-cut),(r,y+cut)],fill=c['shade'])
    for x in (6,W-9):
        for y in (2,228):p.rectangle((x,y,x+2,y+1),c['screw']);p.point((x+2,y+1),c['shade'])
    for x in (2,W-4):
        for y in (13,216):p.rectangle((x,y,x+1,y+2),c['screw']);p.point((x+1,y+2),c['shade'])
    for x in (189,201,213):p.rectangle((x,2,x+9,2),c['shade'])
    for x in (193,205,217):p.rectangle((x,229,x+5,229),c['shade'])
    p.rectangle((5,5,W-6,226),fill=(0,0,0,0))
    base=blank();p=ImageDraw.Draw(base)
    p.rectangle((5,5,W-6,226),c['panel'])
    p.rectangle((5,5,W-6,28),c['shade']);p.rectangle((5,203,W-6,226),c['shade'])
    p.rectangle((5,29,98,202),c['side'])
    for line in [(5,28,W-6,28),(5,203,W-6,203),(98,29,98,202),(105,52,W-16,52)]:p.line(line,c['line'])
    return [frame,base]


def hero_names():
    locale=json.loads((textures.parent/'lang/zh_cn.json').read_text(encoding='utf-8'))
    return {k.removeprefix('entity.echo_warrior.').removesuffix('_echo'):v.removesuffix('英灵') for k,v in locale.items() if k.startswith('entity.echo_warrior.') and k.endswith('_echo')}


def item_icons(script):
    icons={'prism':image_uri(crystal())}
    for base in [textures/'item',textures/'gui/summoner']:
        for f in base.rglob('*.png'):
            if ("'"+f.stem+"'") in script or f.name.endswith('_relic.png'):
                im=Image.open(f).convert('RGBA')
                if max(im.size)>16:im.thumbnail((16,16),Image.Resampling.NEAREST)
                if im.size!=(16,16):
                    slot=Image.new('RGBA',(16,16))
                    slot.alpha_composite(im,((16-im.width)//2,(16-im.height)//2))
                    im=slot
                icons.setdefault(f.stem,image_uri(im))
    return icons


def build():
    template=src('final/template.html')
    script=src('settings.js')+'\nconst heroNames='+json.dumps(hero_names(),ensure_ascii=False)+';\n'+src('final/numeric.js')+'\n'+src('final/tablet.js')+'\n'+src('final/transfer.js')
    icons=item_icons(script)
    css=''
    for theme,cs in colors.items():
        frame,base=layers(theme)
        plate=Image.alpha_composite(frame,base)
        plate.save(dest/f'{theme}-base.png')
        css+=f':root[data-skin={theme}]{{'+''.join('--'+k+':'+v+';' for k,v in cs.items())+'--plate:url('+image_uri(plate)+');}\n'
    for name,pattern in glyphs.items():
        im=stamp(pattern)
        css+=f'.i-{name}{{width:{im.width}px;height:{im.height}px;mask-image:url({image_uri(im)})}}\n'
    font,notice=make_font(template+script+'输入等级调节适配绘制指南网格×％…')
    css+=src('final/style.css').replace('@font@',font).replace('@scene@',image_uri(scenery()))
    html=template.replace('<!--credit-->','<!--\n'+notice.replace('--','—')+'\n-->').replace('/*style*/',css)
    html=html.replace('/*code*/','const art='+json.dumps(icons,separators=(',',':'))+';\n'+script)
    (dest/'echo-tablet.html').write_text(html,encoding='utf-8')
    print('Built',dest/'echo-tablet.html',len(html),'characters')


if __name__=='__main__':build()
