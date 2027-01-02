import sys;sys.path.insert(0,'/root/pod');from lib import *
TH=sys.argv[1];SC=float(sys.argv[2]) if len(sys.argv)>2 else 1;SA=int(sys.argv[3]) if len(sys.argv)>3 else 48
day=TH=='day';reset();T='/root/pod/tex/'
if day:
    W=wood('oak',(.42,.25,.12),(.62,.42,.23),(.75,.56,.35));face=mat('enamel',(.80,.76,.66),rough=.42,bump=((60,60,60),.05,0));trim=mat('tr',(.78,.78,.76),1,.25);panel=mat('pn',(.72,.67,.56),rough=.5,bump=((70,70,70),.06,0))
else:
    W=wood('walnut',(.06,.022,.009),(.20,.082,.032),(.36,.17,.075));face=mat('steel',(.50,.49,.47),1,.34,bump=((3,160,160),.10,.08));trim=mat('tr',(.75,.73,.70),1,.2);panel=mat('pn',(.035,.031,.028),rough=.42,bump=((80,80,80),.12,0))
alu=mat('alu',(.86,.85,.83),1,.22,bump=((120,120,120),.02,.05));black=mat('blk',(.015,.015,.015),rough=.35);rub=mat('rub',(.02,.018,.017),rough=.7)
pack=mat('pack',(.085,.035,.018),rough=.26,coat=.4);ribbon=mat('rib',(.10,.04,.02),rough=.3);chrome=mat('chr',(.9,.9,.9),1,.07);brass=mat('brs',(.83,.60,.25),1,.25);red=mat('red',(.75,.05,.02),rough=.3,coat=.6);cream=mat('crm',(.86,.78,.60),rough=.4,coat=.3);orange=mat('org',(.85,.24,.03),rough=.35,coat=.5)
# wood case
box(-20,-20,520,900,-60,-20,W,0)
# sign: recess + box
plate(rr(140,44,200,58,9),-22,10,black,3);plate(rr(148,51,184,44,5).difference(rr(153,56,174,34,3)),8,14,trim,1.5)
pic(152,55,176,36,11,img('on',T+('offair.png' if 'off' in TH else 'onair.png'),.8))
point(240,115,40,(1,.12,.04),5 if not day else 1.5,20)
# deck plate
plate(rr(12,116,456,310,14),-20,0,face,2.5)
for x,y in((26,130),(454,130),(26,412),(454,412)):
    cyl(x,y,6,0,3,chrome,1.2);box(x-4,y-.8,8,1.6,2.2,3.3,black,0,rot=35)
def reel(cx,cy,r,rp,ang,lab):
    cyl(cx,cy,r+1,2,5,alu,1,160);cyl(cx,cy,rp,5,22,pack,.6,180)
    for k in range(5): # faint wound rings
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
R1=(125,232);R2=(355,232)
reel(*R1,104,90,12,orange);reel(*R2,104,58,55,orange)
# tape path
def tang(c,r,a): return (c[0]+r*math.cos(math.radians(a)),c[1]+r*math.sin(math.radians(a)))
def roller(x,y,r,m=chrome): cyl(x,y,r+3,0,3,black,1);cyl(x,y,r,3,26,m,1.5);cyl(x,y,r*.35,26,28,black,.5)
roller(46,366,11);roller(434,366,11);roller(112,388,7);roller(368,388,7)
L=[tang(R1,90,172),(35.5,300),(35,366)]+[tang((46,366),11,a) for a in range(180,60,-15)]+[tang((112,388),7,a) for a in range(85,80,-5)]
M=[(112,395.5),(150,383),(190,381),(290,381),(330,383),(368,395.5)]
Rr=[tang((368,388),7,95)]+[tang((434,366),11,a) for a in range(110,0,-15)]+[(445,366),(440,300),tang(R2,58,8)]
tape(L+M+Rr,16,8,ribbon,1.5)
# head block
plate(rr(146,346,188,64,10).difference(rr(150,377,180,8,2)),0,20,black,2.5);plate(rr(154,350,172,24,6),20,24,trim,2);plate(rr(154,389,172,17,5),20,24,face if day else trim,2)
for i,x in enumerate((180,222,264)): box(x,374,26,9,8,23,chrome,2.5)
cyl(308,378,5,0,30,chrome,1);cyl(310,397,11,14,31,rub,2);cyl(310,397,4,31,33,chrome,.8)
# meter bridge
plate(rr(12,436,456,92,12),-20,0,panel,2.5)
for i,x in enumerate((24,322)):
    plate(rr(x,444,134,76,8).difference(rr(x+6,450,122,64,4)),0,9,black,2.5);pic(x+4,448,126,68,1,img('vu%d'%i,T+('vul.png','vur.png')[i],1.05 if not day else .9))
# counter window
plate(rr(170,452,140,42,6).difference(rr(175,457,130,32,3)),0,7,trim if not day else black,1.5);pic(174,456,132,34,1,mat('lcd',(.012,.004,.003),rough=.15,coat=1))
for i,x in enumerate((190,215,240,265,290)): cyl(x,510,4.2,0,4,mat('led%d'%i,(.1,.02,.01),emit=(.1,1,.25) if i<3 else((1,.5,.05) if i==3 else (1,.05,.02)),es=3.5 if i<4 else .12),1)
# lower panel
plate(rr(12,538,456,254,12),-20,0,panel,2.5)
if day:
    area(60,-250,700,700,500,(1,.95,.86),330,(240,380,0));area(600,700,600,300,600,(.85,.92,1),90,(240,450,0));world((.9,.93,1),.45)
else:
    area(40,-160,420,360,240,(1,.78,.52),300,(240,330,0));area(560,330,420,140,700,(.55,.68,1),60,(240,350,0));area(240,1000,500,500,100,(1,.7,.45),75,(240,700,0));world((.35,.30,.28),.22)
render(f'/root/pod/out/machine-{TH}.png',samples=SA,scale=2,exposure=.1) if SC==1 else render(f'/root/pod/out/machine-{TH}.png',samples=SA,scale=1)
