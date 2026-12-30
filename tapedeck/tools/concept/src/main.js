import * as T from 'three';
import {RoundedBoxGeometry} from 'three/examples/jsm/geometries/RoundedBoxGeometry.js';
import {ALBUMS,cover,jacket,spine,label,cv,grain} from './art.js';
const W=480,H=854,MM=207/H; // mm per px at z=0
const q=new URLSearchParams(location.search);
const $=s=>document.querySelector(s);
const clamp=(x,a=0,b=1)=>Math.min(b,Math.max(a,x)),ss=(a,b,x)=>{x=clamp((x-a)/(b-a));return x*x*(3-2*x)},mix=(a,b,t)=>a+(b-a)*t;
const Y=py=>(H/2-py)*MM; // screen y to world
export const THEMES=['midnight','hifi','daylight'];
const TRK={planets:'Cardboard Moon',garden:'Greenhouse Light',bus:'Last Stop, First Light',coast:'Pier at Midnight',citrus:'Vacancy',mix:'Track 3 (loud)',rivers:'Oxbow',hearts:'Interference',pool:'Cannonball'};
const NXT={planets:'Tin Foil Suns',garden:'Fern & Echo',bus:'Window Seat',coast:'Headlights',citrus:'Ice Machine',mix:'Long way home',rivers:'Silt',hearts:'Dead Air',pool:'Lifeguard'};
let R,scene,cam,items=[],theme,envs={},lights={},extra={},ring;
const st={sel:3,cur:3,vel:0,open:0,playing:false,t:0,prog:.36,flip:0,flipTo:0,theme:'midnight',find:false,paused:false};
const tex=c=>{const t=new T.CanvasTexture(c);t.colorSpace=T.SRGBColorSpace;t.anisotropy=8;return t};
function envScene(list,bg){const s=new T.Scene();s.background=new T.Color(bg);list.forEach(([x,y,z,w,h,c,i])=>{const m=new T.Mesh(new T.PlaneGeometry(w,h),new T.MeshBasicMaterial({color:new T.Color(c).multiplyScalar(i),side:2}));m.position.set(x,y,z);m.lookAt(0,0,0);s.add(m)});const p=new T.PMREMGenerator(R);const t=p.fromScene(s,.02).texture;return t}
const V=(x,y)=>new T.Vector2(x,y);
function rr(s,x,y,w,h,r){s.moveTo(x+r,y);s.lineTo(x+w-r,y);s.quadraticCurveTo(x+w,y,x+w,y+r);s.lineTo(x+w,y+h-r);s.quadraticCurveTo(x+w,y+h,x+w-r,y+h);s.lineTo(x+r,y+h);s.quadraticCurveTo(x,y+h,x,y+h-r);s.lineTo(x,y+r);s.quadraticCurveTo(x,y,x+r,y);return s}
const HX=21.25,HY=1.5;
const G={};
function geoms(){
 const holes=()=>{const a=[];[-HX,HX].forEach(x=>{const p=new T.Path();p.absarc(x,HY,5.6,0,Math.PI*2,true);a.push(p)});a.push(rr(new T.Path(),-12.5,HY-6,25,12,2));return a};
 const body=rr(new T.Shape(),-50.2,-31.9,100.4,63.8,3);body.holes=holes();
 G.body=new T.ExtrudeGeometry(body,{depth:7,bevelEnabled:true,bevelSize:.7,bevelOffset:-.7,bevelThickness:.7,bevelSegments:4,curveSegments:20});G.body.translate(0,0,-3.5);
 const uv=(g)=>{const p=g.attributes.position,u=g.attributes.uv;for(let i=0;i<p.count;i++)u.setXY(i,(p.getX(i)+50.2)/100.4,(p.getY(i)+31.9)/63.8);return g};
 const face=rr(new T.Shape(),-49.3,-31,98.6,62,2.4);face.holes=holes();G.face=uv(new T.ShapeGeometry(face,20));
 const pl=rr(new T.Shape(),-45.4,-15.1,90.8,44,2.6);pl.holes=holes();G.paper=uv(new T.ShapeGeometry(pl,20));
 const tr=new T.Shape([V(-33,-31.6),V(33,-31.6),V(29,-18.6),V(-29,-18.6)]);
 const sl=rr(new T.Shape(),-45.4,9.2,90.8,19.7,2.2);G.strip=uv(new T.ShapeGeometry(sl,20));
 G.trap=uv(new T.ExtrudeGeometry(tr,{depth:10.4,bevelEnabled:true,bevelSize:.5,bevelOffset:-.5,bevelThickness:.5,bevelSegments:3}));G.trap.translate(0,0,-5.2);
 G.hole=new T.CircleGeometry(1.7,20);G.screw=new T.CylinderGeometry(1.5,1.5,.5,20);G.screw.rotateX(Math.PI/2);
 G.pack=new T.CylinderGeometry(1,1,4,64);G.pack.rotateX(Math.PI/2);
 const hub=new T.Shape();hub.absarc(0,0,5.4,0,Math.PI*2);const hp=new T.Path();const pts=[];for(let i=0;i<6;i++){const a=i*Math.PI/3;[[-.32,4.3],[-.13,4.3],[-.1,2.9],[.1,2.9],[.13,4.3],[.32,4.3]].forEach(([d,r])=>pts.push(V(Math.cos(a+d)*r,Math.sin(a+d)*r)))}hp.setFromPoints(pts);hub.holes=[hp];
 G.hub=new T.ExtrudeGeometry(hub,{depth:5.6,bevelEnabled:true,bevelSize:.2,bevelThickness:.2,bevelSegments:2,curveSegments:30});G.hub.translate(0,0,-2.8);
 const win=rr(new T.Shape(),-13.4,HY-6.9,26.8,13.8,2.6);G.win=new T.ShapeGeometry(win);
 const wf=rr(new T.Shape(),-13.4,HY-6.9,26.8,13.8,2.6);wf.holes=[rr(new T.Path(),-12.3,HY-5.8,24.6,11.6,1.8)];G.winf=new T.ShapeGeometry(wf);
 G.lid=new RoundedBoxGeometry(70,109,6,4,1.1);G.base=new RoundedBoxGeometry(70,109,11,4,1.1);G.card=new T.PlaneGeometry(67.6,106.8);G.sp=new T.PlaneGeometry(15.6,106.8);
 G.rack=new RoundedBoxGeometry(109,16.4,20,3,1);G.rackf=new T.PlaneGeometry(107,14.8);
}
const gloss=(o={})=>new T.MeshPhysicalMaterial({color:0,roughness:.06,metalness:0,ior:1.55,transparent:true,blending:T.CustomBlending,blendSrc:T.SrcAlphaFactor,blendDst:T.OneFactor,blendSrcAlpha:T.ZeroFactor,blendDstAlpha:T.OneFactor,depthWrite:false,...o});
function packTex(){const c=cv(512,512),g=c.getContext('2d');g.fillStyle='#2a1712';g.fillRect(0,0,512,512);for(let r=256;r>40;r-=1.5){g.strokeStyle=`rgba(${120+Math.random()*60|0},${70+Math.random()*30|0},50,${Math.random()*.35})`;g.lineWidth=1;g.beginPath();g.arc(256,256,r,0,7);g.stroke()}const k=g.createConicGradient(.6,256,256);[0,.12,.25,.5,.62,.75,1].forEach((p,i)=>k.addColorStop(p,i%2?'rgba(255,220,190,.30)':'rgba(0,0,0,.15)'));g.fillStyle=k;g.fillRect(0,0,512,512);return tex(c)}
let PT;
function makeTape(al,cov,style){const g=new T.Group(),[bg,ink,c1,c2,c3]=al.c;const blank=al.b===9;
 const clear=style==='strip';const shellCol=style==='paper'?'#e9dfc9':clear?c1:blank?'#2b3a67':bg;
 const shell=new T.MeshPhysicalMaterial({color:shellCol,roughness:.38,clearcoat:.5,clearcoatRoughness:.25,...(clear?{transparent:true,opacity:.30,depthWrite:false,roughness:.12}:{})});
 const b=new T.Mesh(G.body,shell);b.castShadow=true;g.add(b);b.renderOrder=clear?2:0;
 const mk=side=>{const s=new T.Group();const full=style==='full'&&!blank;const tx=tex(label(al,cov,style,side));const lm=new T.MeshPhysicalMaterial({map:tx,roughness:full?.5:.7,specularIntensity:full?.4:1,clearcoat:full?.12:.05,clearcoatRoughness:.2});
  const f=new T.Mesh(full?G.face:clear?G.strip:G.paper,lm);f.position.z=4.24;f.renderOrder=3;f.receiveShadow=true;s.add(f);
  const wf=new T.Mesh(G.winf,new T.MeshStandardMaterial({color:'#15151b',roughness:.4}));wf.position.z=4.3;wf.renderOrder=4;if(!clear)s.add(wf);
  const wg=new T.Mesh(G.win,gloss({roughness:.03}));wg.position.z=4.32;wg.renderOrder=5;if(!clear)s.add(wg);
  [[-46.5,28.3],[46.5,28.3],[-46.5,-28.3],[46.5,-28.3],[0,-16.8]].forEach(([x,y],i)=>{if(i==4)return;const m=new T.Mesh(G.screw,new T.MeshStandardMaterial({color:'#c9c9cf',metalness:.9,roughness:.35}));m.position.set(x,y,4.3);m.renderOrder=4;s.add(m);const sl=new T.Mesh(new T.PlaneGeometry(2.1,.45),new T.MeshBasicMaterial({color:'#333'}));sl.position.set(x,y,4.57);sl.rotation.z=i+.4;sl.renderOrder=5;s.add(sl);const s2=sl.clone();s2.rotation.z+=Math.PI/2;s.add(s2)});
  const tz=5.72;[[-23,-27.6],[23,-27.6],[-10.5,-28.6],[10.5,-28.6]].forEach(([x,y])=>{const m=new T.Mesh(G.hole,new T.MeshBasicMaterial({color:'#08080b'}));m.position.set(x,y,tz);m.renderOrder=5;s.add(m)});return s};
 const A=mk('A'),B=mk('B');B.rotation.y=Math.PI;g.add(A,B);
 const tm=style==='full'&&!blank?new T.MeshPhysicalMaterial({map:A.children[0].material.map,roughness:.35,clearcoat:.5}):shell.clone();if(style==='paper')tm.color.set('#dccfb4');
 const tr=new T.Mesh(G.trap,tm);tr.castShadow=true;tr.renderOrder=clear?2:0;g.add(tr);
 const bp=new T.Mesh(new T.PlaneGeometry(clear?1:98,clear?1:60),new T.MeshBasicMaterial({color:'#0c0a0c',side:2}));bp.position.z=-.2;bp.visible=!clear;g.add(bp);
 const packs=[],hubs=[];[-HX,HX].forEach(x=>{const p=new T.Mesh(G.pack,[new T.MeshStandardMaterial({color:'#1d100c'}),new T.MeshStandardMaterial({map:PT,roughness:.35,metalness:.25}),new T.MeshStandardMaterial({map:PT,roughness:.35})]);p.position.set(x,HY,0);p.scale.z=.7;g.add(p);packs.push(p);
  const ho=new T.Mesh(new T.CylinderGeometry(10.8,10.8,3.6,40).rotateX(Math.PI/2),new T.MeshStandardMaterial({color:'#e9e4da',roughness:.5}));ho.position.set(x,HY,0);g.add(ho);
  const h=new T.Mesh(G.hub,new T.MeshStandardMaterial({color:'#fbf8f1',roughness:.4}));h.position.set(x,HY,.4);g.add(h);hubs.push(h);
  const sp=new T.Mesh(new T.CylinderGeometry(2.1,2.4,6,24).rotateX(Math.PI/2),new T.MeshStandardMaterial({color:'#3a3a42',metalness:.7,roughness:.3}));sp.position.set(x,HY,0);g.add(sp);h.userData.sp=sp});
 g.userData={packs,hubs,A,B};return g}
function makeCase(al,cov){const g=new T.Group(),lid=new T.Group(),base=new T.Group();
 const ft=tex(jacket(al,cov)),st=tex(spine(al,cov));const paper=new T.MeshStandardMaterial({map:ft,roughness:.62});
 lid.position.set(-35,0,-8.5);const L=(m,x,y,z)=>{m.position.set(x+35,y,z+8.5);lid.add(m);return m};
 L(new T.Mesh(G.card,paper),0,0,6.9).receiveShadow=true;
 const inn=new T.Mesh(G.card,new T.MeshStandardMaterial({color:'#efe7d6',roughness:.8}));inn.rotation.y=Math.PI;L(inn,0,0,6.8);
 const spm=new T.MeshStandardMaterial({map:st,roughness:.62});
 const sg=G.sp.clone();const u=sg.attributes.uv;for(let i=0;i<u.count;i++){const a=u.getX(i),b=u.getY(i);u.setXY(i,1-b,a)}
 const s1=new T.Mesh(sg,spm);s1.rotation.y=-Math.PI/2;L(s1,-34.2,0,-.6);
 const lg=L(new T.Mesh(G.lid,gloss()),0,0,5.6);lg.renderOrder=8;lg.castShadow=true;
 const s2=new T.Mesh(sg,spm);s2.rotation.y=Math.PI/2;s2.position.set(34.2,0,-.6);base.add(s2);
 const back=new T.Mesh(G.card,new T.MeshStandardMaterial({color:'#17171d',roughness:.5,side:2}));back.position.z=-7.6;base.add(back);
 const bg=new T.Mesh(G.base,gloss({roughness:.1}));bg.position.z=-3;bg.renderOrder=7;base.add(bg);
 // edges of a clear case catch the light
 const eg=new T.LineSegments(new T.EdgesGeometry(new T.BoxGeometry(69.4,108.4,17)),new T.LineBasicMaterial({color:'#fff',transparent:true,opacity:.16}));eg.renderOrder=9;base.add(eg);
 g.add(base,lid);g.userData={lid,base,spine:st,back:back.material};return g}
function shadowTex(){const c=cv(256,256),g=c.getContext('2d');g.filter='blur(22px)';g.fillStyle='#000';g.fillRect(56,56,144,144);return new T.CanvasTexture(c)}
export async function init(canvas,th){
 R=new T.WebGLRenderer({canvas,antialias:true,alpha:true,preserveDrawingBuffer:true});R.setPixelRatio(+(q.get('dpr')||1));R.setSize(W,H,false);R.toneMapping=T.ACESFilmicToneMapping;R.shadowMap.enabled=true;R.shadowMap.type=T.PCFShadowMap;
 await Promise.all(['Righteous','DM Serif Display','Bebas Neue','Monoton','Permanent Marker'].map(f=>document.fonts.load('40px "'+f+'"')).concat(['600 40px Caveat','600 40px "Barlow Condensed"','400 40px Rubik','600 40px Rubik'].map(f=>document.fonts.load(f))));
 geoms();PT=packTex();
 envs.midnight=envScene([[-70,20,40,18,120,'#ff3fa4',5],[75,20,30,14,120,'#35d6ff',4.5],[0,95,-10,120,16,'#ffffff',3],[0,10,120,60,30,'#8a6bff',1.2]],'#05030c');
 envs.hifi=envScene([[-50,70,60,80,60,'#ffe2b8',9],[80,10,50,20,100,'#ffb066',3],[0,-80,40,120,30,'#6b3a1c',1]],'#1a100a');
 envs.daylight=envScene([[-50,80,60,110,80,'#ffffff',7],[90,0,40,30,140,'#fff6e8',4],[0,-70,60,120,40,'#ffffff',1.6]],'#8f97a5');
 scene=new T.Scene();const fov=26;cam=new T.PerspectiveCamera(fov,W/H,10,1500);cam.position.z=207/2/Math.tan(fov*Math.PI/360);
 const key=new T.DirectionalLight('#fff',2);key.castShadow=true;key.shadow.mapSize.set(1024,1024);Object.assign(key.shadow.camera,{left:-90,right:90,top:120,bottom:-120,near:1,far:600});key.shadow.radius=6;key.shadow.bias=-.0006;key.shadow.normalBias=.6;scene.add(key,key.target);lights.key=key;lights.a=new T.PointLight('#ff3fa4',0,0,0);lights.b=new T.PointLight('#35d6ff',0,0,0);scene.add(lights.a,lights.b);
 ALBUMS.forEach((al,i)=>{const cov=cover(al);const it={al,cov,case:makeCase(al,cov),tapes:{}};scene.add(it.case);items.push(it)});
 // mirror copies for the glossy floor
 items.forEach(it=>{it.mir=new T.Group();it.mir.scale.y=-1;it.mc=it.case.clone(true);it.mir.add(it.mc);scene.add(it.mir)});
 const fc=cv(8,256),fg=fc.getContext('2d'),gr=fg.createLinearGradient(0,0,0,256);gr.addColorStop(0,'rgba(8,4,20,.60)');gr.addColorStop(.45,'rgba(8,4,20,.93)');gr.addColorStop(1,'rgba(8,4,20,1)');fg.fillStyle=gr;fg.fillRect(0,0,8,256);
 extra.fade=new T.Mesh(new T.PlaneGeometry(400,90),new T.MeshBasicMaterial({map:tex(fc),transparent:true,depthTest:false,toneMapped:false}));extra.fade.renderOrder=20;scene.add(extra.fade);extra.fade2=new T.Mesh(extra.fade.geometry,extra.fade.material.clone());extra.fade2.renderOrder=21;scene.add(extra.fade2);
 extra.wall=new T.Mesh(new T.PlaneGeometry(600,600),new T.ShadowMaterial({opacity:.3}));extra.wall.receiveShadow=true;scene.add(extra.wall);
 // rack for the hi-fi look
 extra.rack=new T.Group();scene.add(extra.rack);const wood=woodTex();const wm=new T.MeshStandardMaterial({map:wood,roughness:.55});
 const bk=new T.Mesh(new T.PlaneGeometry(140,120),new T.MeshStandardMaterial({color:'#1b0f08',roughness:.9}));bk.position.z=-9;bk.receiveShadow=true;extra.rack.add(bk);
 [-60.5,60.5].forEach(x=>{const m=new T.Mesh(new T.BoxGeometry(9,120,26),wm);m.position.set(x,0,-2);m.castShadow=m.receiveShadow=true;extra.rack.add(m)});
 extra.shelf=new T.Mesh(new T.BoxGeometry(140,5,34),wm);extra.shelf.castShadow=extra.shelf.receiveShadow=true;extra.rack.add(extra.shelf);
 items.forEach((it,i)=>{const g=new T.Group();const m=new T.Mesh(G.rack,new T.MeshStandardMaterial({color:'#222',roughness:.4}));m.castShadow=true;const f=new T.Mesh(G.rackf,new T.MeshStandardMaterial({map:it.case.userData.spine,roughness:.55}));f.position.z=10.05;f.receiveShadow=true;const gl=new T.Mesh(G.rack,gloss());gl.scale.set(1.004,1.01,1.02);gl.renderOrder=6;g.add(m,f,gl);extra.rack.add(g);it.rack=g});
 // hi-fi deck well
 extra.deck=new T.Group();scene.add(extra.deck);const dp=new T.Shape();rr(dp,-58,-104,116,208,1);dp.holes=[rr(new T.Path(),-53,Y(252)-36,106,72,4)];const dg=new T.ExtrudeGeometry(dp,{depth:9,bevelEnabled:true,bevelSize:.8,bevelThickness:.8,bevelSegments:3});dg.translate(0,0,-4);
 const at=alTex();at.wrapS=at.wrapT=T.RepeatWrapping;at.repeat.set(1/116,1/208);at.offset.set(.5,.5);
 const face=new T.Mesh(dg,new T.MeshStandardMaterial({map:at,roughness:.42,metalness:.55,color:'#cdd8ea'}));face.castShadow=face.receiveShadow=true;extra.deck.add(face);
 const wl=new T.Mesh(new T.PlaneGeometry(116,90),new T.MeshStandardMaterial({color:'#17120f',roughness:.8}));wl.position.set(0,Y(252),-8);wl.receiveShadow=true;extra.deck.add(wl);
 extra.glass=new T.Mesh(new T.PlaneGeometry(105,71),new T.MeshBasicMaterial({map:glassTex(),transparent:true,blending:T.CustomBlending,blendSrc:T.SrcAlphaFactor,blendDst:T.OneFactor,blendSrcAlpha:T.ZeroFactor,blendDstAlpha:T.OneFactor,depthWrite:false}));extra.glass.position.set(0,Y(252),8);extra.glass.renderOrder=30;extra.deck.add(extra.glass);
 const put=(id,i,f)=>{const c=$(id),g=c.getContext('2d');g.filter=f||'none';g.drawImage(items[i].cov,0,0,c.width,c.height)};put('#fc0',6);put('#fc1',6,'grayscale(1) contrast(1.2)');put('#fc2',1);[0,8,7].forEach((n,i)=>put('#fm'+i,n));
 setTheme(th||'midnight');draw()}
function glassTex(){const c=cv(512,350),g=c.getContext('2d');const l=g.createLinearGradient(0,0,512,350);l.addColorStop(0,'rgba(255,240,220,.20)');l.addColorStop(.32,'rgba(255,240,220,.05)');l.addColorStop(.33,'rgba(255,240,220,0)');l.addColorStop(.55,'rgba(255,240,220,0)');l.addColorStop(.56,'rgba(255,240,220,.10)');l.addColorStop(.66,'rgba(255,240,220,.03)');l.addColorStop(.67,'rgba(0,0,0,0)');g.fillStyle=l;g.fillRect(0,0,512,350);return tex(c)}
function woodTex(){const c=cv(256,1024),g=c.getContext('2d');g.fillStyle='#7a4522';g.fillRect(0,0,256,1024);for(let i=0;i<420;i++){const x=Math.random()*256,a=Math.random()*.22;g.strokeStyle=Math.random()<.5?`rgba(40,18,6,${a})`:`rgba(210,140,80,${a*.7})`;g.lineWidth=.6+Math.random()*2.4;g.beginPath();g.moveTo(x,0);for(let y=0;y<=1024;y+=64)g.lineTo(x+Math.sin(y*.006+x*.02)*9,y);g.stroke()}return tex(c)}
function alTex(){const c=cv(480,860),g=c.getContext('2d');g.fillStyle='#c6c7ca';g.fillRect(0,0,480,860);for(let i=0;i<5200;i++){g.fillStyle=Math.random()<.5?`rgba(255,255,255,${Math.random()*.10})`:`rgba(40,42,50,${Math.random()*.06})`;g.fillRect(Math.random()*480-150,Math.random()*860,60+Math.random()*300,1)}return tex(c)}
export function setTheme(th){st.theme=th;document.body.dataset.t=th;scene.environment=envs[th];const k=lights.key;
 R.toneMapping=T.ACESFilmicToneMapping;items.forEach(it=>it.case.userData.back.color.set(th==='daylight'?'#dfe5ea':'#17171d'));
 if(th==='midnight'){k.color.set('#efe6ff');k.intensity=2.1;k.castShadow=false;k.position.set(-30,90,220);lights.a.intensity=.0;lights.a.position.set(-90,30,60);lights.b.intensity=.0;lights.b.position.set(90,20,60);scene.environmentIntensity=.75;R.toneMappingExposure=1.18}
 if(th==='hifi'){k.color.set('#ffdcae');k.intensity=2.9;k.castShadow=true;k.position.set(-90,170,230);lights.a.intensity=lights.b.intensity=0;scene.environmentIntensity=.75;R.toneMappingExposure=1.12}
 if(th==='daylight'){k.color.set('#fff6ea');k.intensity=1.75;k.castShadow=true;k.position.set(-110,170,260);lights.a.intensity=lights.b.intensity=0;scene.environmentIntensity=.42;R.toneMappingExposure=1.0;R.toneMapping=T.NeutralToneMapping}
 hud()}
const STY={midnight:'full',hifi:'paper',daylight:'strip'};
function tape(it){const s=STY[st.theme];if(!it.tapes[s]){it.tapes[s]=makeTape(it.al,it.cov,s);scene.add(it.tapes[s])}return it.tapes[s]}
function cloneTape(it){const t=tape(it);if(!t.userData.mir){const m=new T.Group();m.scale.y=-1;const c=t.clone(true);m.add(c);scene.add(m);t.userData.mir=m;t.userData.mc=c}return t.userData}
function setPose(o,x,y,z,rx,ry,rz,s=1){o.position.set(x,y,z);o.rotation.set(rx,ry,rz);o.scale.setScalar(s)}
function draw(){const th=st.theme,o=st.open,cur=Math.round(st.sel);
 items.forEach(it=>{it.case.visible=false;it.mir.visible=false;Object.values(it.tapes).forEach(t=>{t.visible=false;if(t.userData.mir)t.userData.mir.visible=false});it.rack.visible=false});
 extra.rack.visible=extra.deck.visible=false;extra.fade.visible=extra.fade2.visible=th==='midnight';extra.wall.visible=false;
 // timeline of taking a tape out: lid opens, tape lifts out and turns level, case leaves, deck arrives
 const lidA=ss(.05,.34,o),lift=ss(.26,.62,o),turn=ss(.42,.84,o),away=ss(.46,.86,o),land=ss(.72,1,o);
 const jy=th==='midnight'?Y(312):th==='hifi'?Y(226):Y(322),ty=th==='hifi'?Y(252):th==='midnight'?Y(252):Y(256);
 const js=th==='hifi'?.76:1;
 items.forEach((it,i)=>{const d=i-st.sel,ad=Math.abs(d),sg=Math.sign(d),k=Math.min(ad,1),e=k*k*(3-2*k);if(ad>4.5)return;const c=it.case;let vis=true;
  if(th==='midnight'){const x=sg*(e*42+Math.max(0,ad-1)*11.5),z=-e*34-Math.max(0,ad-1)*7;setPose(c,x+sg*o*90*(ad>.5?1:0),jy,z,0,-sg*e*1.16,0)}
  else if(th==='hifi'){vis=ad<.5;setPose(c,-13,jy,8-ad*20,0,d*Math.PI*1.0-.16*(1-2*Math.min(ad,.5)),0,js)}
  else{const x=sg*(e*47+Math.max(0,ad-1)*30);setPose(c,x+sg*o*110*(ad>.5?1:0),jy-e*3.5-Math.max(0,ad-1)*4,-e*22-Math.max(0,ad-1)*14,0,-sg*e*.42,-sg*e*.075-Math.max(0,ad-1)*sg*.05,1)}
  if(i===cur&&o>0){c.position.y-=away*away*175;c.position.x-=away*14;c.rotation.z=away*.25;c.rotation.y+=lidA*.18}
  c.userData.lid.rotation.y=i===cur?-lidA*2.15:0;c.visible=vis&&!(i===cur&&o>(th==='hifi'?.6:.88))&&!(o>.7&&i!==cur);
  if(th==='midnight'&&c.visible){it.mir.visible=true;const m=it.mc,fl=jy-54.5;it.mir.position.y=2*fl-.6;m.position.copy(c.position);m.rotation.copy(c.rotation);m.children[1].rotation.y=c.userData.lid.rotation.y;if(o>.3&&i===cur)it.mir.visible=false}
  // the tape
  const near=th==='hifi'?ad<.5:(i===cur&&o>0.01);if(near){const t=tape(it);t.visible=true;const v=V3(c);
   if(th==='hifi'&&o===0||th==='hifi'&&i===cur){const pull=1-2*Math.min(ad,.5);const x0=-13+mix(4,29,pull*pull*(3-2*pull)),r0=Math.PI/2;setPose(t,mix(x0,0,turn)+Math.sin(lift*3.14)*6,mix(jy+0,ty,turn),mix(-6,1,land)+Math.sin(turn*3.14)*50,0,mix(-.12*pull+d*Math.PI,0,turn),mix(r0,0,turn),mix(js*.97,1,turn))}
   else{const y1=jy+lift*10;setPose(t,mix(0,0,lift),mix(y1,ty,turn),mix(-2.4,8,lift)+Math.sin(turn*3.14)*22,th==='midnight'?mix(0,.05,land):0,mix(c.rotation.y,0,lift),mix(Math.PI/2,th==='daylight'?-.06:0,turn),mix(.985,1.0,lift))}
   if(o>.5){const fk=st.flip%2,fp=ss(0,1,st.flip-Math.floor(st.flip));const fl=(Math.floor(st.flip)+fp)*Math.PI;t.rotation.y+=fl;t.position.z+=Math.sin(fp*Math.PI)*42;}
   const u=t.userData,p=st.prog,r1=Math.sqrt(mix(24.2**2,11.4**2,p)),r2=Math.sqrt(mix(11.4**2,24.2**2,p));u.packs[0].scale.set(r1,r1,.7);u.packs[1].scale.set(r2,r2,.7);const w=st.playing?st.t:0;u.hubs[0].rotation.z=w*34/r1+.2;u.hubs[1].rotation.z=w*34/r2+.7;u.packs[0].rotation.z=u.hubs[0].rotation.z;u.packs[1].rotation.z=u.hubs[1].rotation.z;u.hubs.forEach(h=>h.userData.sp.visible=o>.95);
   if(th==='midnight'&&o>.86){const m=cloneTape(it);m.mir.visible=true;const fl=ty-36;m.mir.position.y=2*fl;m.mc.position.copy(t.position);m.mc.rotation.copy(t.rotation);m.mc.scale.copy(t.scale)}}
 });
 extra.fade.material.color.setScalar(1);if(extra.solid)extra.solid.visible=false;if(th==='midnight'){const fl=mix(jy-54.5,ty-36,ss(.6,1,o));extra.fade.position.set(0,fl-45,60);extra.fade.scale.x=1;const s=(cam.position.z-60)/cam.position.z;extra.fade.position.y=(fl-.3)*s-45;extra.fade2.position.copy(extra.fade.position);extra.fade2.material.opacity=ss(.6,1,o)}
 if(th==='daylight'){extra.wall.visible=true;extra.wall.position.z=o>.5?mix(-26,-6,ss(.5,1,o)):-26;extra.wall.material.opacity=.26}
 if(th==='hifi'){const slide=ss(.35,.8,o);extra.rack.visible=slide<1;const top=Y(410),bot=Y(806);extra.rack.position.set(0,-slide*120,-14);const mid=(top+bot)/2;extra.rack.children[0].position.y=mid;extra.rack.children[1].position.y=extra.rack.children[2].position.y=mid-9;extra.shelf.position.set(0,top+1,2);
  items.forEach((it,i)=>{const d=i-st.sel,ad=Math.abs(d);if(ad>4)return;it.rack.visible=true;const f=Math.max(0,1-ad);const y=mid-2-d*17.6-Math.sign(d)*Math.min(ad,1)*1.4;it.rack.position.set(0,y,f*f*13);it.rack.rotation.x=0;it.rack.visible=y<top-9&&y>bot-12;});
  extra.deck.visible=o>.3;extra.deck.position.y=(1-ss(.35,.8,o))*-230;extra.deck.position.z=0;extra.glass.visible=true}
 R.render(scene,cam);hudTick()}
const V3=o=>o.position;
function vu(id,v){const n=$('#'+id+' .nd');if(n)n.setAttribute('transform',`rotate(${mix(-46,40,v)} 100 118)`)}
const lvl=(t,k)=>clamp(.5+.22*Math.sin(t*7.3+k)+.16*Math.sin(t*13.1+k*2.3)+.1*Math.sin(t*3.1+k*.7));
let lastHud='';
function hud(){const al=ALBUMS[Math.round(st.sel)],k=[st.theme,al.id,st.find].join();if(k===lastHud)return;lastHud=k;const b=al.b===9;
 $('#bt').textContent=al.t;$('#ba').textContent=b?'No cover yet':al.a;$('#bn').textContent=al.n+' songs · '+al.m+' min';$('#bp').textContent=(ALBUMS.indexOf(al)+1)+' of '+ALBUMS.length;
 $('#pt').textContent=TRK[al.id];$('#pa').textContent=al.a+' · '+al.t;$('#pn').textContent=NXT[al.id];
 document.body.style.setProperty('--bg',al.c[0]);document.body.style.setProperty('--ink',al.c[1]);document.body.style.setProperty('--c1',al.c[2]);document.body.style.setProperty('--c2',al.c[3]);document.body.style.setProperty('--c3',al.c[4]);
 const DAY={planets:'#f3c9a2',garden:'#f2c4d0',bus:'#b9c7ef',coast:'#f8bfa9',citrus:'#bfe9dc',mix:'#e9dcc0',rivers:'#c9d9d8',hearts:'#f6b4c0',pool:'#a9e0ea'};document.body.style.setProperty('--day',DAY[al.id]);document.body.classList.toggle('noart',b)}
function hudTick(){hud();const o=st.open,play=o>.5;const b=$('#browse'),p=$('#play');b.style.opacity=1-ss(0,.25,o);p.style.opacity=ss(.8,1,o);document.body.classList.toggle('playing',o>.8);
 const al=ALBUMS[Math.round(st.sel)];const tot=241,sec=Math.floor(tot*st.prog*1.0+st.t);const f=s=>Math.floor(s/60)+':'+String(s%60).padStart(2,'0');$('#tc').textContent=f(sec);$('#tl').textContent='-'+f(Math.max(0,tot-sec));$('#pbf').style.width=(100*sec/tot)+'%';
 $('#side').textContent='Side '+(Math.round(st.flip)%2?'B':'A');$('#sk1').textContent=play?'Tapes':'Menu';$('#sk2').textContent=play?(st.playing?'Pause':'Play'):'Play';$('#sk3').textContent=play?'Flip':al.b===9?'Find art':'Songs';
 const run=st.playing?1:0;vu('vl',lvl(st.t,0)*run);vu('vr',lvl(st.t+.05,1.4)*run);$('#cnt').innerHTML=String(137+Math.floor(st.t*1.6)).padStart(3,'0').split('').map(c=>'<b>'+c+'</b>').join('');
 $('#find1').hidden=st.find!==1;$('#find2').hidden=st.find!==2;if(st.find===1){$('#sk1').textContent='Back';$('#sk2').textContent='Find';$('#sk3').textContent=''}if(st.find===2){$('#sk1').textContent='Skip';$('#sk2').textContent='Use this';$('#sk3').textContent='Search'}
 const e=$('#eq');if(st.theme==='midnight'&&play){const g=e.getContext('2d');g.clearRect(0,0,e.width,e.height);const n=22,bw=e.width/n;for(let i=0;i<n;i++){const v=run*clamp((.95-.45*i/n)*(.35+.75*lvl(st.t*(.8+i*.03),i*1.7)));const m=12,on=Math.round(v*m);for(let j=0;j<m;j++){g.fillStyle=j<on?(j>9?'#ff4f86':j>6?'#c86bff':'#35d6ff'):'rgba(255,255,255,.07)';g.fillRect(i*bw+2,e.height-(j+1)*(e.height/m)+2,bw-4,e.height/m-3)}}}}
export function step(dt){if(st.playing&&!st.paused)st.t+=dt;const n=Math.max(1,Math.ceil(dt/.004)),h=dt/n;for(let i=0;i<n;i++){const a=(st.cur-st.sel)*130-st.vel*21;st.vel+=a*h;st.sel+=st.vel*h}if(Math.abs(st.cur-st.sel)<.0008&&Math.abs(st.vel)<.01){st.sel=st.cur;st.vel=0}
 st.sel=clamp(st.sel,-.2,ALBUMS.length-.8);
 if(st.openTo!==undefined){const s=dt/1.75;st.open=st.openTo?Math.min(1,st.open+s):Math.max(0,st.open-s*1.5);if(st.open===1&&!st.started){st.playing=true;st.started=true}}
 if(st.flip!==st.flipTo)st.flip=Math.min(st.flipTo,st.flip+dt/.8);draw()}
export function key(k){const br=!st.openTo;if(k==='Escape'||k==='Backspace'){st.openTo=0;st.playing=st.started=false;return}
 if(br){if(st.open>0)return;if(k==='ArrowRight'||k==='ArrowDown')st.cur=Math.min(ALBUMS.length-1,st.cur+1);if(k==='ArrowLeft'||k==='ArrowUp')st.cur=Math.max(0,st.cur-1);if(k==='Enter'||k===' '){st.sel=st.cur;st.vel=0;st.t=0;st.flip=st.flipTo=0;st.openTo=1}}
 else{if((k==='#'||k==='f'||k==='F')&&st.open===1&&st.flip===st.flipTo)st.flipTo++;if((k==='Enter'||k===' ')&&st.open===1)st.playing=!st.playing}
 if('123'.includes(k)&&k)setTheme(THEMES[+k-1])}
window.C={init,step,key,setTheme,st,jump(o){Object.assign(st,o);if('cur'in o)st.sel=o.cur;draw()},draw,ALBUMS,items};
