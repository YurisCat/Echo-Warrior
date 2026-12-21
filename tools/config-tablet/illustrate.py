"""Original pixel artwork for the offline Echo settings mock-up."""
from math import sin, cos, pi
from random import Random

from PIL import Image, ImageDraw, ImageColor


def mix(a, b, t):
    t = max(0, min(t, 1))
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def rgb(value):
    return ImageColor.getrgb('#' + value)


def corners(x, y, w, h, c):
    X, Y = x + w - 1, y + h - 1
    return [(x+c, y), (X-c, y), (X, y+c), (X, Y-c),
            (X-c, Y), (x+c, Y), (x, Y-c), (x, y+c)]


def gem(p, x, y, r, teal=True):
    pal = ['101823','744233','ffce75','5d3c2d','092d40','219c9f','78ffde','e4ffff']
    if not teal:
        pal[4:] = ['591d25', 'be5632', 'ffa748', 'fff1a0']
    for i, color in enumerate(pal):
        k = r-i
        if k < 0:
            break
        p.polygon([(x-k,y), (x,y-k), (x+k,y), (x,y+k)], '#'+color)
    if r >= 6:
        p.line((x-1,y-r+5,x-r+5,y-1),'#efffff')


def frame():
    im = Image.new('RGBA',(600,360))
    p = ImageDraw.Draw(im)
    rng = Random(350)
    def bevel(box, cut, shades):
        x,y,w,h = box
        for i, shade in enumerate(shades.split()):
            p.polygon(corners(x+i,y+i,w-i*2,h-i*2,max(0,cut-i//2)), '#'+shade)
    bevel((0,0,600,360),12,'0b0b14 0e0e15 322535 9e6241 e7b872 bf8251 79472f 38262a 211b23 674236 372432')
    for x in range(14,586):
        p.point((x,4),rng.choice(['#e8b572','#ffd386','#dca060']))
        p.point((x,355),rng.choice(['#a96a46','#b67548','#955938']))
    for y in range(12,348):
        p.point((4,y),rng.choice(['#efbe7b','#d4965d','#ffda90']))
        p.point((595,y),rng.choice(['#b87749','#d4965d','#915437']))
    # A dark stained wooden rim, with thin brass inlay above the tab strip.
    for y0, y1 in [(10,70),(311,350)]:
        for y in range(y0,y1):
            shade = rng.choice([-3,-1,0,1,3])
            for x in range(10,590):
                g = int(shade + 2*sin(x/17+y/3) + 2*sin(x/23+y) + rng.uniform(-2,2))
                v = (y-y0)/(y1-y0)
                col=mix((69,48,48),(37,27,37),v)
                p.point((x,y),tuple(c+g for c in col))
        for _ in range(170):
            x,y=rng.randint(14,568),rng.randint(y0+1,y1-2)
            p.line((x,y,min(585,x+rng.randint(2,30)),y),rng.choice(['#362731','#493338','#402c32']))
    for y,color in [(9,'bf8550'),(10,'795043'),(40,'211b23'),(41,'916044'),(42,'2d2029'),(311,'1b131c'),(312,'a87745'),(313,'55332d'),(349,'855335'),(350,'1a131b')]:
        p.line((11,y,588,y),'#'+color)
    bevel((9,68,582,246),4,'201721 b37845 f6c57b 76503d 140f1a 130f1a')
    p.rectangle((14,73,585,308),(0,0,0,0))
    for x in (42,558):
        for y in [5,354]:
            p.rectangle((x-10,y-3,x+10,y+2),'#35212a')
            p.rectangle((x-9,y-2,x+9,y+1),'#ad7045')
            p.line((x-9,y-2,x+9,y-2),'#ffd080')
            for dx in [-6,6]:
                p.rectangle((x+dx-1,y-1,x+dx,y),'#593930')
                p.point((x+dx-1,y-1),'#ffe9a1')
    cap=Image.new('RGBA',(36,36))
    q=ImageDraw.Draw(cap)
    for i,color in enumerate(['18131f','f6c67d','b87745','844c34','af7447','ca9155']):
        q.polygon([(i,13),(13,i),(33-i,i),(26-i,7),(19,7+i),(7+i,19),(7,26-i),(i,33-i)],'#'+color)
    q.line((2,28,2,13,13,2,28,2),'#fff0a3')
    q.line((6,24,6,15,15,6,24,6),'#70402f')
    gem(q,11,11,8)
    for x,y in [(4,21),(21,4)]:
        q.rectangle((x-1,y-1,x+1,y+1),'#653833')
        q.point((x,y-1),'#fce1a0')
    for i,(x,y) in enumerate([(0,0),(0,324),(564,324),(564,0)]):
        im.alpha_composite(cap.rotate(i*90),(x,y))
    for x in (6,593):
        for y in (72,190,310):
            p.rectangle((x-4,y-9,x+4,y+9),'#31202b')
            p.rectangle((x-3,y-8,x+3,y+8),'#a16b42')
            p.line((x-3,y-8,x+3,y-8),'#ffe3a3')
            gem(p,x,y,6)
    for y in (4,355):
        for i in (-1,1):
            for dx in (13,19,25,31):
                p.line((300+i*dx-1,y-1,300+i*dx+1,y+1),'#502f29')
        gem(p,300,y,6)
    return im


def scenery():
    w,h=640,400
    im=Image.new('RGB',(w,h))
    p=ImageDraw.Draw(im)
    rng=Random(99)
    sky=[(0,'11172e'),(.26,'353c68'),(.5,'87586f'),(.63,'f4a36b'),(.70,'a66f78'),(1,'171b31')]
    for y in range(h):
        for (a,c),(b,d) in zip(sky,sky[1:]):
            if a<=y/h<=b:
                color=mix(rgb(c),rgb(d),round(48*(y/h-a)/(b-a))/48)
                p.line((0,y,w,y),color)
    for i in range(420):
        x,y=rng.randrange(w), rng.randrange(165)
        c=rng.choice(['#696584','#8b8197','#e8ca9e','#595978'])
        p.point((x,y),c)
        if i%28==0:
            p.line((x-1,y,x+1,y),c)
            p.line((x,y-1,x,y+1),c)
            p.point((x,y),'#fff7bc')
    for n in range(26):
        x,y=rng.randrange(w),rng.randint(80,224)
        for j in range(rng.randint(5,15)):
            a,b=x+rng.randint(-46,35),y+rng.randint(-7,7)
            deep=mix(im.getpixel((1,b)),rgb('302b53'),.28)
            p.rectangle((a,b,a+rng.randint(13,70),b+rng.choice([2,3,5])),deep)
    def ridge(base,scale,period,color):
        heights=[]
        for x in range(w):
            y=int(base+scale*(sin(x/period+.4)+.36*cos(x/10)+.22*cos(x/4.9)+.15*sin(x/2.8)))
            p.line((x,y,x,h),'#'+color)
            heights.append(y)
        return heights
    ridge(226,24,37,'4e4262')
    ridge(249,18,43,'393655')
    ridge(267,21,53,'262d49')
    def pine(x,y,t,c):
        p.rectangle((x-t//48,y-t,x+t//48,y),c)
        for z in range(1,t*4//5, max(2,t//14)):
            r=int(z*.26)+1
            for j in range(4):
                k=int((j+1)*r/4)
                b=y-t+z+j*max(1,t//44)
                p.rectangle((x-k,b,x+k,b+max(1,t//44)),c)
            p.line((x-r,b-1,x+r,b-1),c)
    for level,cc in [(306,'202a3e'),(332,'172234'),(371,'101a2a'),(398,'0c1321')]:
        heights=ridge(level,11,21,cc)
        for _ in range(110):
            x=rng.randrange(w)
            pine(x,heights[x]+5,rng.randint(9,43),'#'+cc)
    for x,y,t in [(6,343,220),(34,341,110),(56,349,75),(610,346,154),(634,340,234),(589,358,84)]:
        pine(x,y,t,'#0e1929')
    for _ in range(100):
        x,y=rng.randrange(w),rng.randrange(304,h)
        p.point((x,y),rng.choice(['#36504b','#716041','#666b50','#264040']))
    return im


def starfield():
    from math import floor
    rng=Random(529)
    w,h=572,360
    im=Image.new('RGB',(w,h))
    layers=[]
    for n in (6,12,24,48):
        layers.append([[rng.random() for _ in range(n)] for _ in range(n)])
    def noise(grid,x,y):
        n=len(grid)
        a,b=x*n,y*n
        i,j=floor(a),floor(b)
        a-=i
        b-=j
        l,r=grid[j%n],grid[(j+1)%n]
        return (l[i%n]*(1-a)+l[(i+1)%n]*a)*(1-b)+(r[i%n]*(1-a)+r[(i+1)%n]*a)*b
    for y in range(h):
        for x in range(w):
            v=sum(noise(g,x/w,y/h)/(1+i*.65) for i,g in enumerate(layers))-.92
            v+=rng.random()*.10
            c=mix((12,21,39),(35,67,86),v*.81)
            c=mix(c,(54,47,87),max(0,noise(layers[0],x/w+.28,y/h+.35)-.35)*.84)
            im.putpixel((x,y),c)
    p=ImageDraw.Draw(im)
    for _ in range(36):
        x,y=rng.randrange(w),rng.randrange(h)
        for j in range(rng.randint(1,4)):
            a,b=x+rng.randint(-28,28),y+rng.randint(-25,25)
            p.line((x,y,a,b),'#293a54')
            p.point((x,y),'#8492a3')
            x,y=a,b
    for i in range(1280):
        x,y=rng.randrange(w),rng.randrange(h)
        c=rng.choice(['#596985','#3d546e','#3c4b68','#335267','#8491ab','#435977'])
        p.point((x,y),c)
        if i%40==0:
            r=rng.choice([1,2])
            p.line((x-r,y,x+r,y),'#678ca4')
            p.line((x,y-r,x,y+r),'#6994ac')
            p.point((x,y),'#fff6d0')
    return im


def dial():
    im=Image.new('RGBA',(151,151))
    p=ImageDraw.Draw(im)
    n=75
    def pt(a,r):
        return (round(n+sin(a)*r),round(n-cos(a)*r))
    def circle(r,c):
        p.ellipse((n-r,n-r,n+r,n+r),outline=c)
    for r,c in [(70,'#b1915b50'),(62,'#a6885f65'),(54,'#efb669a6'),(52,'#715643'),(47,'#7ab3b07f'),(39,'#619c9e66'),(30,'#8cd7c251')]:
        circle(r,c)
    for i in range(120):
        a=i*pi/60
        p.line([pt(a,58 if i%5==0 else 60),pt(a,62)],'#dfb67b95' if i%5 else '#ffd783')
        if i%10==0:
            p.line([pt(a,46),pt(a+2*pi/3,46)],'#acd1c137')
        if i%15==0:
            p.polygon([pt(a,71),pt(a+.085,55),pt(a,49),pt(a-.085,55)],'#694638','#f6c16c')
            p.polygon([pt(a,68),pt(a+.065,55),pt(a,52)],'#e8b66d')
            gem(p,*pt(a,56),5)
        elif i%10==5:
            gem(p,*pt(a,53),3)
    for i in range(4):
        a=i*pi/2
        p.polygon([pt(a,75),pt(a+.064,63),pt(a-.064,63)],'#edc176')
        for j in (1,-1):
            p.line([pt(a+.14*j,66),pt(a+.43*j,67),pt(a+.48*j,63)],'#b98e58')
    return im


def artifact():
    # The tuning prism is also the inventory icon when the tablet is closed.
    im=Image.new('RGBA',(37,41))
    p=ImageDraw.Draw(im)
    p.polygon([(18,0),(28,11),(26,23),(18,35),(10,23),(8,11)],'#0c2b3a','#1a1323')
    p.polygon([(18,1),(27,11),(25,23),(18,33),(11,23),(9,11)],'#16b2a4','#85fbdf')
    p.polygon([(18,2),(14,13),(9,11)],'#ffffdf')
    p.polygon([(18,2),(22,13),(14,13)],'#8ffff2')
    p.polygon([(18,2),(27,11),(22,13)],'#49daba')
    p.polygon([(22,13),(27,11),(24,22),(18,32)],'#056980')
    p.polygon([(10,12),(14,13),(18,32),(12,22)],'#4ce6dc')
    p.polygon([(14,13),(22,13),(18,30)],'#19c2bb')
    p.line((18,9,18,22),'#eaffdb')
    p.line((14,15,22,15),'#d9fff4')
    p.rectangle((17,14,19,16),'#ffffff')
    for j in (1,-1):
        def pol(pts,c,outline=None):
            p.polygon([(18+j*x,y) for x,y in pts],c,outline)
        pol([(18,13),(17,22),(11,28),(9,32),(4,35),(0,40),(0,32),(4,27),(10,23),(11,17),(14,19)],'#9c5729','#221429')
        pol([(17,16),(16,21),(11,26),(7,28),(12,22),(12,19),(14,21)],'#ffe299')
        pol([(15,23),(10,27),(6,28),(2,33),(0,32),(5,26),(10,24)],'#c98b42')
        pol([(13,28),(9,33),(3,35),(1,38),(2,32),(6,30),(11,30)],'#513037','#1a1628')
        pol([(12,29),(9,32),(3,33),(6,31)],'#e59544')
        pol([(9,13),(7,22),(3,27),(6,20)],'#ffdb7b')
    gem(p,18,31,6)
    p.point((17,30),'#fff6c9')
    p.line((18,37,18,39),'#e4aa54')
    return im


def pieces():
    return dict(frame=frame(), scene=scenery(), sky=starfield(), dial=dial(), prism=artifact())
