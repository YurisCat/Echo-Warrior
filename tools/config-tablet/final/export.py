"""Turn the measured web UI into a drawing guide, sprite references and layered documents."""
import csv
import json
import runpy
import sys
import importlib.util
import subprocess
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile

from PIL import Image, ImageChops, ImageDraw

here=Path(__file__).resolve().parent
build=runpy.run_path(str(here/'build.py'))
dest=build['dest']
root=build['root']
ref=dest/'reference'
parts=dest/'parts'
parts.mkdir(exist_ok=True)
colors=build['colors']
coords=json.loads((dest/'layout.json').read_text(encoding='utf-8'))
gear_coords=json.loads((dest/'equipment-layout.json').read_text(encoding='utf-8'))
transfer_coords=json.loads((dest/'transfer-layout.json').read_text(encoding='utf-8'))
W,H=build['W'],build['H']
uri=build['image_uri']
blank=build['blank']
rect=lambda x,y,w,h:(x,y,x+w,y+h)


def load_script(name,path):
    spec=importlib.util.spec_from_file_location(name,path)
    module=importlib.util.module_from_spec(spec)
    sys.modules[name]=module
    spec.loader.exec_module(module)
    return module


ase=load_script('summoner_ase',root/'scripts/build-summoner-gui-v6.py')
reader=load_script('read_ase',root/'scripts/asset-tools/export_aseprite_rgba.py')
ase.MASTER_SIZE=(W,H)
rows=[65,86,107,128,161,182]


def crop(layer,region):
    result=blank()
    for xywh in region:
        result.paste(layer.crop(rect(*xywh)),xywh[:2])
    return result


def difference(after,before):
    result=blank()
    for y in range(H):
        for x in range(W):
            if after.getpixel((x,y))!=before.getpixel((x,y)):
                result.putpixel((x,y),after.getpixel((x,y)))
    return result


def block(im,xywh,fill=None,stroke=None):
    x,y,w,h=xywh
    ImageDraw.Draw(im).rectangle((x,y,x+w-1,y+h-1),fill=fill,outline=stroke)


def output_ase(theme):
    c=colors[theme]
    frame,base=build['layers'](theme)
    flat=Image.open(dest/f'{theme}-base.png').convert('RGBA')
    plain=Image.open(ref/f'{theme}-controls.png').convert('RGBA')
    full=Image.open(ref/f'{theme}-1x.png').convert('RGBA')
    controls=difference(plain,flat)
    layers=[('01 外框 · 416×232',frame,True),('02 内屏和分区 · 406×222',base,True)]
    def add(name,image,visible=True):layers.append((name,image,visible))
    def split(name,boxes):
        layer=crop(controls,boxes)
        for box in boxes:block(controls,box,(0,0,0,0))
        add(name,layer)
    split('03 顶栏工具',[coords['header']])
    split('04 搜索框 · 84×16',[coords['#find']])
    split('05 分类选中态 · 84×22',[coords['.tab']])
    split('06 作用对象 · 93×16',[coords['.scope-picker']])
    split('07 底栏按钮',[coords['footer']])
    split('08 数值框 · 86×16',[[coords['.stepper'][0],y+2,86,16] for y in rows])
    split('09 滑块把手 · 6×10',[[coords['.thumb'][0],y+5,6,10] for y in rows])
    rails=blank();fill=blank()
    for y in rows:
        block(rails,[coords['.track'][0],y+9,72,2],c['strong'])
        block(fill,[coords['.track'][0],y+9,36,2],c['accent'])
        block(controls,[coords['.range'][0],y,78,20],(0,0,0,0))
    add('10 滑轨底色 · 72×2',rails);add('11 滑轨填充 · 演示半程',fill)
    layers.append(layers.pop(8))
    add('12 行分隔和滚动条',controls)
    images=[coords['.brand img'],*[[14,57+24*i,18,18] for i in range(6)],
            *[[109,y+1,18,18] for y in rows],*[[197+18*i,33,16,16] for i in range(6)]]
    icons=crop(difference(full,plain),images)
    add('13 图标位置 · 可隐藏',icons)
    composed=ase.render_visible_layers([ase.OutputLayer(name,0,image=im) for name,im,_ in layers])
    assert not ImageChops.difference(Image.alpha_composite(plain,icons),composed).getbbox(alpha_only=False)
    placeholders=blank()
    for y in rows:
        for box in [[130,y+5,36,9],[326,y+5,56,9]]:block(placeholders,box,'#F6C78555','#F6C785B0')
    for i in range(6):block(placeholders,[36,61+i*24,36,9],'#F6C78555','#F6C785B0')
    for x in (121,181):block(placeholders,[x,12,36,9],'#F6C78555','#F6C785B0')
    add('14 字框参考 · 请勿烘入贴图',placeholders,False)
    guides=blank()
    for name in ['#screen','aside','#find','.tab','.heading','#portraits','.scope-picker','#list','.range','.stepper','#rail','footer','#importConfig','#exportConfig']:
        block(guides,coords[name],None,'#60EBC8B0')
    for y in rows:block(guides,[105,y,296,21],None,'#DFB97680')
    for x,y,w,h in images[1:13]:
        block(guides,[x,y,w,h],None,'#60EBC8B0')
        block(guides,[x+1,y+1,16,16],None,'#DFB97680')
    add('15 对齐辅助 · 导出前隐藏',guides,False)
    add('16 完整排版参考 · 文字仅示意',full,False)
    add('17 自绘层',blank())
    target=dest/f'echo-{theme}.aseprite'
    ase.write_ase(target,[ase.OutputLayer(name,0,visible=show,image=im) for name,im,show in layers])
    w,h,ls,cels=reader.parse(target)
    assert (w,h,len(ls))==(W,H,len(layers))
    result=blank();vis=reader.inherited_visibility(ls)
    for cel in cels:
        if vis[cel.layer_index]:result.alpha_composite(cel.image,(cel.x,cel.y))
    assert not ImageChops.difference(result,composed).getbbox(alpha_only=False)
    result.save(ref/f'{theme}-artwork.png')
    print('Verified',target.name,len(ls),'layers')
    with (parts/f'{theme}.gpl').open('w',encoding='utf-8') as f:
        f.write(f'GIMP Palette\nName: Echo {theme}\nColumns: 7\n#\n')
        for name,hexcode in c.items():
            f.write(' '.join(f'{v:3d}' for v in bytes.fromhex(hexcode[1:]))+' '+name+'\n')


def sprite_parts(theme):
    c=colors[theme]
    pieces={}
    def box(w,h,base,outline=None):
        im=Image.new('RGBA',(w,h),c[base] if base else None)
        if outline:block(im,[0,0,w,h],None,c[outline])
        return im
    def draw(im,xywh,color):block(im,xywh,c[color])
    for name,pattern in build['glyphs'].items():
        pieces['icon-'+name]=build['stamp'](pattern,{'#':c['muted']})
    pieces['icon-crystal']=build['crystal']()
    for state in ['normal','hover','pressed','disabled']:
        sel=state in ('hover','pressed')
        thumb=box(6,10,'strong' if state=='disabled' else 'dark' if state=='pressed' else 'accent','glint' if sel else 'outline')
        draw(thumb,[1,1,4,1],'muted' if state=='disabled' else 'glint')
        draw(thumb,[1,8,4,1],'field' if state=='disabled' else 'dark')
        pieces['thumb-'+state]=thumb
        cap=box(14,14,'select' if sel else 'field' if state=='disabled' else 'key')
        for sign in ['Plus','Minus']:
            cell=cap.copy()
            cell.alpha_composite(build['stamp'](build['glyphs'][sign],{'#':c['accent' if sel else 'strong' if state=='disabled' else 'muted']}),(4,4))
            pieces[sign.lower()+'-'+state]=cell
        button=box(16,16,'select' if sel else 'field' if state=='disabled' else 'key','hoverLine' if sel else 'strong')
        draw(button,[1,14 if state!='pressed' else 1,14,1],'outline')
        pieces['button-'+state]=button
    for on in [False,True]:
        for hovered in [False,True]:
            switch=box(20,10,'accent' if on else 'strong','glint' if hovered else 'outline')
            draw(switch,[12 if on else 2,2,6,6],'ink' if on else 'white')
            pieces['switch-'+('on' if on else 'off')+('-hover' if hovered else '')]=switch
    pieces['track']=box(72,2,'strong');pieces['track-fill']=box(72,2,'accent')
    pieces['midpoint']=box(2,4,'muted');pieces['dot']=box(2,2,'accent')
    pieces['selection']=box(84,22,'select');draw(pieces['selection'],[0,0,2,22],'accent')
    pieces['row-hover']=box(296,21,'hover','hoverLine')
    pieces['transfer']=box(56,16,'key','strong');draw(pieces['transfer'],[1,14,54,1],'outline')
    pieces['input']=box(56,14,'field');pieces['input-focus']=box(56,14,'field','accent')
    pieces['tip-tile']=box(16,16,'field','outline');draw(pieces['tip-tile'],[1,1,14,14],'dark');draw(pieces['tip-tile'],[2,2,12,12],'field')
    pieces['save']=box(62,16,'accent');draw(pieces['save'],[0,0,62,1],'glint');draw(pieces['save'],[0,14,62,2],'dark')
    pieces['hero-active']=box(18,18,'select','accent')
    pieces['scroll-thumb']=box(2,12,'strong');pieces['scroll-track']=box(2,146,'field')
    pieces['choice']=box(89,16,'key','strong');pieces['custom']=box(78,16,'field')
    pieces['dialog-tile']=box(16,16,'panel','outline');draw(pieces['dialog-tile'],[1,1,14,14],'strong');draw(pieces['dialog-tile'],[2,2,12,12],'panel')
    pieces['mode']=box(256,21,'key','strong');draw(pieces['mode'],[1,19,254,1],'outline')
    parts_folder=parts/theme;parts_folder.mkdir(exist_ok=True)
    for name,im in pieces.items():im.save(parts_folder/(name+'.png'))
    return pieces


def icon_catalog():
    script=(here.parent/'settings.js').read_text(encoding='utf-8')+'''
      console.log(JSON.stringify([...groups.map(g=>[g.name,g.icon]),...fields.map(f=>[f.name,f.icon]),...relics.map(id=>[id,id+'_relic'])]));
    '''
    pairs=json.loads(subprocess.check_output(['node','-e',script]).decode('utf-8'))
    assets=build['textures']
    locale=json.loads((assets.parent/'lang/zh_cn.json').read_text(encoding='utf-8'))
    files={}
    for d in [assets/'item',assets/'gui/summoner']:
        for f in d.rglob('*.png'):files.setdefault(f.stem,f)
    labels={}
    for name,key in pairs:
        if key==name+'_relic':name=locale['entity.echo_warrior.'+name+'_echo'].removesuffix('英灵')
        labels.setdefault(key,[]).append(name)
    result=[]
    with (dest/'icons.csv').open('w',encoding='utf-8-sig',newline='') as f:
        w=csv.writer(f);w.writerow(['用途','原图宽','原图高','图标槽','项目贴图'])
        for key,uses in labels.items():
            im=Image.open(files[key]).convert('RGBA')
            title=' · '.join(uses)
            slot='18x18 / 头像 16x16' if key.endswith('_relic') and len(uses)>1 else '16x16' if key.endswith('_relic') else '18x18'
            w.writerow([title,im.width,im.height,slot,str(files[key].relative_to(root))])
            result.append([title,im.width,uri(im)])
    print('Icon references',len(result))
    return result


def export():
    for theme in colors:output_ase(theme)
    components={t:sprite_parts(t) for t in colors}
    guide=(here/'guide.html').read_text(encoding='utf-8')
    refs=[f for f in sorted(ref.glob('*.png')) if f.stem!='growth']
    images={f.stem:uri(Image.open(f)) for f in refs if f.stem not in ('mint-3x','blue-3x')}
    images.update({t+'-base':uri(Image.open(dest/(t+'-base.png'))) for t in colors})
    sprite_data={t:{k:[v.width,v.height,uri(v)] for k,v in pieces.items()} for t,pieces in components.items()}
    for var,data in [('imgs',images),('palette',colors),('sprites',sprite_data),('xy',coords),('gear',gear_coords+transfer_coords),('icons',icon_catalog())]:
        guide=guide.replace('/*'+var+'*/',json.dumps(data,ensure_ascii=False,separators=(',',':')))
    (dest/'drawing-guide.html').write_text(guide,encoding='utf-8')
    with (dest/'coordinates.csv').open('w',encoding='utf-8-sig',newline='') as f:
        w=csv.writer(f);w.writerow(['部件','X','Y','宽','高','网页选择器'])
        labels='整机 内屏 顶栏 分类区 搜索框 分类按钮 分类图标 分类文字 详情区 分类标题栏 六人头像组 头像按钮 作用范围 列表裁切框 分组标题 首行属性 行图标 行名称 单项还原 滑条热区 轨道 把手 数值框 减号 数字区 加号 滚动热区 底栏 撤销 恢复默认 保存更改 物品图标 身份切换 配色切换 关闭 导入配置 导出配置 导入图标 导出图标 操作说明 保存状态'.split()
        for label,(selector,pos) in zip(labels,coords.items(),strict=True):w.writerow([label,*pos,selector])
    with (dest/'equipment-coordinates.csv').open('w',encoding='utf-8-sig',newline='') as f:
        w=csv.writer(f);w.writerow(['画面','部件','X','Y','宽','高']);w.writerows(gear_coords)
    with (dest/'transfer-coordinates.csv').open('w',encoding='utf-8-sig',newline='') as f:
        w=csv.writer(f);w.writerow(['画面','部件','X','Y','宽','高']);w.writerows(transfer_coords)
    package=dest/'echo-tablet-kit.zip'
    with ZipFile(package,'w',compression=ZIP_DEFLATED) as z:
        for n in ['echo-tablet.html','drawing-guide.html','echo-mint.aseprite','echo-blue.aseprite','coordinates.csv','equipment-coordinates.csv','equipment-layout.json','transfer-coordinates.csv','transfer-layout.json','icons.csv','layout.json','mint-base.png','blue-base.png','preview.png','walnut.png','FONT-LICENSE.txt']:
            z.write(dest/n,n)
        z.write(here/'README.md','README.md')
        for f in refs:z.write(f,f.relative_to(dest))
        for theme,pieces in components.items():
            for f in [parts/f'{theme}.gpl',*(parts/theme/(name+'.png') for name in pieces)]:z.write(f,f.relative_to(dest))
    with ZipFile(package) as z:
        assert z.testzip() is None
        print('Verified',len(z.namelist()),'files,',len(components['mint']),'parts per theme')


if __name__=='__main__':export()
