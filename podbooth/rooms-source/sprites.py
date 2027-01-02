import sys;sys.path.insert(0,'/root/pod');from lib import *
TH=sys.argv[1];SC=float(sys.argv[2]) if len(sys.argv)>2 else 1;SA=int(sys.argv[3]) if len(sys.argv)>3 else 48
day=TH=='day';reset();T='/root/pod/tex/';ON='off' not in TH
if day:
    W=wood('oak',(.42,.25,.12),(.62,.42,.23),(.75,.56,.35));face=mat('enamel',(.80,.76,.66),rough=.42,bump=((60,60,60),.05,0));trim=mat('tr',(.78,.78,.76),1,.25);panel=mat('pn',(.72,.67,.56),rough=.5,bump=((70,70,70),.06,0))
else:
    W=wood('walnut',(.06,.022,.009),(.20,.082,.032),(.36,.17,.075));face=mat('steel',(.50,.49,.47),1,.34,bump=((3,160,160),.10,.08));trim=mat('tr',(.75,.73,.70),1,.2);panel=mat('pn',(.035,.031,.028),rough=.42,bump=((80,80,80),.12,0))
alu=mat('alu',(.86,.85,.83),1,.22,bump=((120,120,120),.02,.05));black=mat('blk',(.015,.015,.015),rough=.35);rub=mat('rub',(.02,.018,.017),rough=.7)
pack=mat('pack',(.085,.035,.018),rough=.26,coat=.4);ribbon=mat('rib',(.10,.04,.02),rough=.3);chrome=mat('chr',(.9,.9,.9),1,.07);brass=mat('brs',(.83,.60,.25),1,.25);red=mat('red',(.75,.05,.02),rough=.3,coat=.6);cream=mat('crm',(.86,.78,.60),rough=.4,coat=.3);orange=mat('org',(.85,.24,.03),rough=.35,coat=.5)
def reel(cx,cy,r,rp,ang,lab):
    
    for k in range(0):
        q=rp-8-k*9+random.Random(k).random()*5
        if q>40: plate(Point(0,0).buffer(q,64).difference(Point(0,0).buffer(q-.7,64)),21.9,22.25,ribbon,.05,0,(cx,cy))
    f=Point(0,0).buffer(r,quad_segs=48)
    for i in range(3):
        a0=math.radians(ang+i*120);a1=a0+math.radians(82);n=28
        o=[(math.cos(a0+(a1-a0)*t/n)*(r-9),math.sin(a0+(a1-a0)*t/n)*(r-9)) for t in range(n+1)]
        inn=[(math.cos(a1-(a1-a0)*t/n)*37,math.sin(a1-(a1-a0)*t/n)*37) for t in range(n+1)]
        f=f.difference(Polygon(o+inn).buffer(-7).buffer(7,quad_segs=8))
        am=a0+math.radians(101);f=f.difference(Point(math.cos(am)*62,math.sin(am)*62).buffer(5.5))
    plate(f,24,27,alu,1.1,2,(cx,cy))
    cyl(cx,cy,30,27,29,lab,.8);cyl(cx,cy,15,29,38,black,2);cyl(cx,cy,10,38,42,chrome,1.5)
    for i in range(3):
        a=math.radians(ang+20+i*120);box(cx+math.cos(a)*15-4,cy+math.sin(a)*15-9,8,18,29,39,black,2,rot=-math.degrees(a))

K=sys.argv[1]
if K=='reel': reel(110,110,104,90,12,orange)
if K=='base': cyl(110,110,105,2,5,alu,1,200)
if K=='pack':
    cyl(110,110,100,5,22,pack,.6,220)
    for k in range(16):
        q=34+k*4.1+random.Random(k).random()*2;plate(Point(0,0).buffer(q,64).difference(Point(0,0).buffer(q-.6,64)),21.9,22.25,ribbon,.05,0,(110,110))
if K.startswith('cap'):
    c=[(.85,.20,.03),(.80,.60,.08),(.06,.36,.38),(.80,.74,.60)][int(K[3])]
    box(20,10,38,68,10,34,mat('cap',c,rough=.3,coat=.6),7,4);box(22,43,34,3.2,33.6,34.6,mat('wl',(.95,.93,.88),rough=.4),.3)
    area(0,-60,420,360,240,(1,.80,.56),34,(40,40,0));area(300,60,420,140,500,(.55,.68,1),8,(40,40,0))
bpy.context.scene.render.film_transparent=True
world((1,.93,.85),.24)
if not K.startswith('cap'): area(110,110,500,260,260,(1,.9,.75),9)
w,h=(78,88) if K.startswith('cap') else (220,220)
render(f'/root/pod/app/{K}.png',w=w,h=h,samples=110,scale=2,exposure=.1)
