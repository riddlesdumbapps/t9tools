import sys;sys.path.insert(0,'/root/pod');from lib import *
K=sys.argv[1];SC=int(sys.argv[2]);SA=int(sys.argv[3]);reset();T='/root/pod/tex/'
W=wood('walnut',(.06,.022,.009),(.20,.082,.032),(.36,.17,.075));WV=wood('walnutv',(.06,.022,.009),(.20,.082,.032),(.36,.17,.075),vertical=True,off=3)
WD=wood('wd',(.02,.008,.004),(.065,.026,.011),(.11,.048,.02),off=5)
panel=mat('pn',(.035,.031,.028),rough=.42,bump=((80,80,80),.12,0));black=mat('blk',(.015,.015,.015),rough=.35);trim=mat('tr',(.75,.73,.70),1,.2);chrome=mat('chr',(.9,.9,.9),1,.07);brass=mat('brs',(.72,.48,.18),1,.28)
alu=mat('alu',(.86,.85,.83),1,.22,bump=((120,120,120),.02,.05));pack=mat('pack',(.085,.035,.018),rough=.26,coat=.4);orange=mat('org',(.85,.24,.03),rough=.35,coat=.5);card=mat('card',(.55,.47,.36),rough=.7)
steel=mat('steel',(.50,.49,.47),1,.34,bump=((160,3,160),.10,.08));foam=mat('foam',(.20,.062,.026),rough=.95,bump=((40,40,40),.5,0),spec=.15)
names='harbour history tincan kitchen moss engines orbit shift reckon overtime paper change'.split()
def warm(k=1): 
    area(40,-160,420,360,240,(1,.78,.52),300*k,(240,330,0));area(560,330,420,140,700,(.55,.68,1),60*k,(240,350,0));area(240,1000,500,500,100,(1,.7,.45),75*k,(240,700,0));world((.35,.30,.28),.22*k)
def tbox(x,y,s,z,k,rot=0,d=22):
    box(x,y,s,s,z,z+d,card,1.6,2,rot);pic(x+.8,y+.8,s-1.6,s-1.6,z+d+.15,img('c'+k,T+k+'.png',rough=.45,coat=.25),rot)
def led(x,y,c=(1,.42,.04),s=7,r=4): cyl(x,y,r+1.8,0,3,chrome,.6);cyl(x,y,r,0,5,mat('l%d'%x,(.1,.02,.01),emit=c,es=s),1.5)
def foamwall(z=-120,st=60,x0=-120,y0=-120,nx=13,ny=18):
    me=bpy.data.meshes.new('f');v=[];f=[]
    for i in range(nx):
        for j in range(ny):
            a,b=x0+i*st,y0+j*st;k=len(v);v+= [(X(a),Y(b),z*S),(X(a+st),Y(b),z*S),(X(a+st),Y(b+st),z*S),(X(a),Y(b+st),z*S),(X(a+st/2),Y(b+st/2),(z+st*.62)*S)];f+=[(k,k+4,k+1),(k+1,k+4,k+2),(k+2,k+4,k+3),(k+3,k+4,k)]
    me.from_pydata(v,[],f);me.materials.append(foam);return link(bpy.data.objects.new('f',me))
if K=='library':
    box(-20,-20,520,900,-95,-90,WD,0)
    for x in(-14,466): box(x,-60,28,1000,-90,22,WV,2)
    box(-20,-60,520,110,-90,22,W,2)
    sel=1
    for r in range(3):
        sy=72+r*178
        box(10,sy+146,460,20,-90,20,W,2)
        area(240,sy-4,-6,420,10,(1,.66,.32),5.5,(240,sy+110,-50))
        for c in range(3):
            i=r*3+c;x=32+c*144;s=128
            if i==sel: tbox(x-8,sy+2,s+16,16,names[i]);
            else: tbox(x,sy+17,s,-34,names[i])
            plate(rr(x+s/2-15,sy+148.5,30,15,3),19,21.5,brass,.6)
            if i in(0,1,3,4,7): cyl(x+s/2+26,sy+156,3.2,18,23,mat('L%d'%i,(.1,.02,.01),emit=(1,.42,.04),es=9),1)
    box(-20,604,520,300,-90,10,W,2);plate(rr(12,614,456,180,12),0,24,panel,2.5)
    area(20,-200,600,300,200,(1,.8,.55),270,(240,300,0));area(600,400,500,200,600,(.5,.65,1),34,(240,350,0));area(240,1050,420,500,100,(1,.7,.45),60,(240,700,0));world((.35,.30,.28),.13)
if K in('discover','chart'):
    foamwall(-60,48,-60,-60,13,21)
    if K=='discover':
        tbox(26,124,196,10,'kitchen',2.2);
        plate(rr(70,104,108,11,5),36,58,brass,3);cyl(124,104,4,0,46,brass,1)
        spot(124,100,70,(124,235,20),(1,.74,.42),26,130,.8,6);spot(250,-150,420,(330,220,0),(1,.45,.2),60,46,.9,20)
        plate(rr(12,360,456,434,12),-22,0,panel,2.5)
        for i in range(5): plate(rr(22,412+i*75,62,62,5).difference(rr(25,415+i*75,56,56,3)),0,3,black,1)
    else:
        plate(rr(12,92,456,702,12),-22,0,panel,2.5)
    area(40,-160,420,360,240,(1,.74,.48),230,(240,330,0));area(560,330,420,140,700,(1,.5,.25),60,(240,350,-40));area(240,1000,500,500,100,(1,.7,.45),40,(240,700,0));world((.35,.30,.28),.18)
if K=='show':
    box(-20,-20,520,900,-60,-20,W,0)
    c=(312,158)
    cyl(*c,92,-18,-14,alu,1,160);cyl(*c,74,-14,-2,pack,.6,160)
    f=Point(0,0).buffer(92,48)
    for i in range(3):
        a0=math.radians(-35+i*120);a1=a0+math.radians(82);n=28
        o=[(math.cos(a0+(a1-a0)*t/n)*84,math.sin(a0+(a1-a0)*t/n)*84) for t in range(n+1)];q=[(math.cos(a1-(a1-a0)*t/n)*34,math.sin(a1-(a1-a0)*t/n)*34) for t in range(n+1)]
        f=f.difference(Polygon(o+q).buffer(-6).buffer(6,quad_segs=8))
    plate(f,0,3,alu,1,2,c);plate(Point(0,0).buffer(27,32).difference(Point(0,0).buffer(9,24)),3,5,orange,.7,1,c)
    tbox(26,64,190,-16,'harbour',1.4,30)
    paper=mat('paper',(.95,.89,.75),rough=.8,bump=((25,25,25),.08,0))
    box(14,282,452,512,-20,-17,card,1,1,.5);box(12,278,456,516,-17,-14.5,paper,.5,1)
    plate(rr(180,266,120,26,5),-14,-4,trim,3);plate(rr(205,258,70,18,8).difference(rr(213,263,54,8,4)),-4,0,trim,1.2)
    warm(1.35)
if K=='desk':
    box(-20,-20,520,900,-60,-20,W,0);plate(rr(8,88,464,700,10),-22,0,panel,2.5)
    pos=[.60,.42,.74,.0];cap=[(.85,.20,.03),(.80,.60,.08),(.06,.36,.38),(.80,.74,.60)]
    for i in range(4):
        x=16+i*113;w=109;sel=i==0
        plate(rr(x,96,w,520,6),-4,1.5,steel if sel else mat('st%d'%i,(.16,.155,.15),1,.38,bump=((160,3,160),.1,.08)),1.2)
        plate(rr(x+10,106,w-20,44,5),1,5,black,1.5)
        sx=x+w*.5-2
        plate(rr(sx-4,176,8,372,4),1.5,2.2,mat('slot',(.004,.004,.004),rough=.9),.1)
        tick=mat('tk',(.9,.86,.75),rough=.6) if not sel else mat('tk2',(.03,.03,.03),rough=.6)
        for k in range(11): box(sx-26 if 1 else 0,190+k*34.4-.7,14 if k%5 else 19,1.5,1.2,1.9,tick,0)
        # level lights
        for k in range(16):
            on=k<[11,8,13,0][i];c=(.1,1,.25) if k<10 else((1,.5,.05) if k<13 else(1,.05,.02))
            box(x+w-22,530-k*22,10,14,1,3,mat('m%d%d'%(i,k),tuple(q*.12 for q in c),rough=.3,emit=c,es=1.8 if on else .03),.8)
        cy=190+344*(1-pos[i])
        o=box(sx-19,cy-34,38,68,10,34,mat('cap%d'%i,cap[i],rough=.3,coat=.6),7,4);box(sx-17,cy-1.6,34,3.2,33.6,34.6,mat('wl',(.95,.93,.88),rough=.4),.3);box(sx-3,cy-20,6,40,0,12,chrome,1)
        box(x+4,566,w-8,38,1.5,2.4,mat('mt%d'%i,(.82,.78,.66),rough=.75,bump=((60,14,10),.25,0)),.3,1,[-1.2,.8,-.5,1.1][i])
    plate(rr(16,628,448,152,6),-4,1.2,black,1)
    warm(1);point(70,360,120,(1,.55,.2),3,30)
if K=='booth':
    foamwall(-150,66,-200,-200,14,20)
    # sign on wall
    plate(rr(38,52,210,66,9),-110,-62,black,4);plate(rr(46,59,194,52,5).difference(rr(52,65,182,40,3)),-64,-58,trim,1.5);pic(51,64,184,42,-61,img('on',T+'onair.png',.85));point(143,130,-20,(1,.08,.02),40,25)
    dark=mat('dk',(.05,.048,.046),.9,.33);gold=mat('gold',(.80,.52,.20),1,.22);silver=mat('sv',(.78,.77,.74),1,.28)
    import bmesh
    def lathe(cx,cy,prof,m,n=128,wire=0,smooth=True):
        bm=bmesh.new();rings=[]
        for (r,y) in prof: rings.append([bm.verts.new((X(r*math.cos(2*math.pi*k/n)),Y(y),r*S*math.sin(2*math.pi*k/n))) for k in range(n)])
        for a,b in zip(rings,rings[1:]):
            for k in range(n): bm.faces.new((a[k],a[(k+1)%n],b[(k+1)%n],b[k]))
        me=bpy.data.meshes.new('l');bm.to_mesh(me);bm.free();me.materials.append(m);o=link(bpy.data.objects.new('l',me));o.location=(X(cx),Y(cy),20*S)
        if wire: d=o.modifiers.new('w','WIREFRAME');d.thickness=wire*S;d.use_even_offset=False
        else: me.shade_smooth()
        return o
    g=bpy.data.objects.new('mic',None);link(g);cx,cy=262,0
    # grille head: capsule
    def capsule(r,y0,y1,n=14,steps=18):
        p=[(r*math.sin(t*math.pi/2/n),y0+r*.72*(1-math.cos(t*math.pi/2/n))) for t in range(1,n+1)];h=y0+r*.72
        return p+[(r,h+(y1-h)*t/steps) for t in range(1,steps+1)]
    parts=[lathe(cx,cy,capsule(69,140,300,16,26),silver,84,1.7),lathe(cx,cy,capsule(65,145,300,12,4),mat('in',(.03,.027,.025),.3,.6),64)]
    parts.append(lathe(cx,cy,[(48,175),(48,285)],gold,64))
    parts.append(lathe(cx,cy,[(66,214),(73,215),(73,225),(66,226)],silver))
    parts.append(lathe(cx,cy,[(60,296),(75,297),(76,300),(76,314),(74,317),(69,318)],silver))
    parts.append(lathe(cx,cy,[(69,317),(70,320),(70,452),(66,462),(50,474),(34,480),(0,481)],dark))
    parts.append(lathe(cx,cy,[(70,440),(71.5,441),(71.5,446),(70,447)],gold))
    # badge and switch
    bd=cyl(cx,344,13,89,93,gold,1);parts.append(bd);parts.append(cyl(cx,344,9,93,94,mat('rd',(.6,.03,.02),rough=.25,coat=1),.5))
    # shock mount rings + elastics
    def torus(y,R,r,m):
        bpy.ops.mesh.primitive_torus_add(major_radius=R*S,minor_radius=r*S,major_segments=128,minor_segments=20,location=(X(cx),Y(y),20*S),rotation=(math.pi/2,0,0));o=bpy.context.object;o.data.materials.append(m);o.data.shade_smooth();return o
    for y in(338,436): parts.append(torus(y,112,5,black))
    parts.append(torus(387,76,4.5,black))
    el=mat('el',(.5,.03,.02),rough=.6)
    for k in range(12):
        a=2*math.pi*k/12;b=a+math.pi/12
        for y in(338,436):
            for q in (a,a+math.pi/6):
                cu=bpy.data.curves.new('e','CURVE');cu.dimensions='3D';s=cu.splines.new('POLY');s.points.add(1)
                s.points[0].co=(X(cx+111*math.cos(a)),Y(y),(20+111*math.sin(a))*S,1);s.points[1].co=(X(cx+78*math.cos(b if q==a else a-math.pi/12)),Y(387),(20+78*math.sin(b if q==a else a-math.pi/12))*S,1);cu.bevel_depth=1.7*S;cu.materials.append(el);link(bpy.data.objects.new('e',cu))
    for a in(0,math.pi*.5,math.pi,math.pi*1.5):
        parts.append(box(cx+112*math.cos(a)-5,334,10,106,20+112*math.sin(a)-5,20+112*math.sin(a)+5,black,2))
    # boom arm
    def rod(p,q,r,m):
        cu=bpy.data.curves.new('r','CURVE');cu.dimensions='3D';s=cu.splines.new('POLY');s.points.add(1)
        for z,t in zip(s.points,(p,q)): z.co=(X(t[0]),Y(t[1]),t[2]*S,1)
        cu.bevel_depth=r*S;cu.bevel_resolution=8;cu.use_fill_caps=True;cu.materials.append(m);return link(bpy.data.objects.new('r',cu))
    rod((cx+112,388,20),(410,388,10),6,trim);rod((414,388,4),(540,60,-30),8,trim);rod((426,372,22),(540,75,0),3.5,chrome)
    o=cyl(414,388,17,-4,26,black,3);cyl(414,388,7,26,32,chrome,1)
    # headphones on a brass hook
    hx,hy=84,214
    cyl(hx,hy-52,6,-120,-20,brass,1.5)
    bpy.ops.mesh.primitive_torus_add(major_radius=54*S,minor_radius=6*S,major_segments=128,minor_segments=16,location=(X(hx),Y(hy),-40*S));o=bpy.context.object;o.data.materials.append(mat('lea',(.09,.035,.018),rough=.5,coat=.2));o.data.shade_smooth();o.scale=(1,1.0,1.6)
    bm=bmesh.new();bm.from_mesh(o.data);bmesh.ops.delete(bm,geom=[v for v in bm.verts if v.co.y<-.08],context='VERTS');bm.to_mesh(o.data);bm.free()
    for sx in(-1,1):
        for (r,w,off,m) in((30,20,0,black),(26,8,13,mat('lea2',(.12,.045,.022),rough=.55)),(22,6,-12,alu)):
            c=cyl(hx+sx*(56-off*1.0),hy+34,r,-w/2,w/2,m,3);c.rotation_euler=(0,math.pi/2,math.radians(sx*6));c.location.z=-40*S
        box(hx+sx*56-3,hy-10,6,34,-44,-36,trim,1)
    plate(rr(12,496,456,298,12),150,172,panel,2.5) if 0 else None
    area(-60,60,440,300,460,(1,.72,.42),420,(262,320,0));area(640,420,160,80,620,(1,.52,.2),300,(262,330,0));area(-220,640,60,200,400,(1,.28,.10),90,(262,360,0));area(240,-60,-20,460,40,(1,.66,.34),60,(240,300,-150))
    spot(330,-60,220,(300,330,-150),(1,.68,.36),420,70,1,30);world((.35,.25,.18),.16)
    plate(rr(12,520,456,272,14),170,172,panel,.8) if 0 else None
render(f'/root/pod/out/{K}.png',samples=SA,scale=SC,exposure=.1,persp=1500 if K in('booth','library') else 0)
