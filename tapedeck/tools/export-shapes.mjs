// Writes the 3D shapes of the tape and its case to one small binary file for the app.
import fs from 'fs';import * as T from 'three';import {RoundedBoxGeometry} from 'three/examples/jsm/geometries/RoundedBoxGeometry.js';
const HX=21.25,HY=1.5,V=(x,y)=>new T.Vector2(x,y);
function rr(s,x,y,w,h,r){s.moveTo(x+r,y);s.lineTo(x+w-r,y);s.quadraticCurveTo(x+w,y,x+w,y+r);s.lineTo(x+w,y+h-r);s.quadraticCurveTo(x+w,y+h,x+w-r,y+h);s.lineTo(x+r,y+h);s.quadraticCurveTo(x,y+h,x,y+h-r);s.lineTo(x,y+r);s.quadraticCurveTo(x,y,x+r,y);return s}
const holes=()=>{const a=[];[-HX,HX].forEach(x=>{const p=new T.Path();p.absarc(x,HY,5.6,0,Math.PI*2,true);a.push(p)});a.push(rr(new T.Path(),-12.5,HY-6,25,12,2));return a};
const uv=g=>{const p=g.attributes.position,u=g.attributes.uv;for(let i=0;i<p.count;i++)u.setXY(i,(p.getX(i)+50.2)/100.4,1-(p.getY(i)+31.9)/63.8);return g};
const flipV=g=>{const u=g.attributes.uv;for(let i=0;i<u.count;i++)u.setY(i,1-u.getY(i));return g};
const out=[];const clampi=(v,a,b)=>Math.max(a,Math.min(b,Math.round(v)));
// parts: [geometry, colour, matrix]
function mesh(name,parts){const vb=[],ix=[];const map=new Map();
 for(const [g0,col='#ffffff',m] of parts){let g=g0.clone();if(m)g.applyMatrix4(m);const c=new T.Color(col).convertLinearToSRGB(),p=g.attributes.position,n=g.attributes.normal,u=g.attributes.uv;const idx=g.index?Array.from(g.index.array):[...Array(p.count).keys()];
  for(const i of idx){const b=Buffer.alloc(20);b.writeInt16LE(clampi(p.getX(i)*256,-32768,32767),0);b.writeInt16LE(clampi(p.getY(i)*256,-32768,32767),2);b.writeInt16LE(clampi(p.getZ(i)*256,-32768,32767),4);
   b.writeInt8(clampi(n.getX(i)*127,-127,127),8);b.writeInt8(clampi(n.getY(i)*127,-127,127),9);b.writeInt8(clampi(n.getZ(i)*127,-127,127),10);b.writeInt16LE(clampi(u.getX(i)*16384,-32768,32767),12);b.writeInt16LE(clampi(u.getY(i)*16384,-32768,32767),14);
   b[16]=clampi(c.r*255,0,255);b[17]=clampi(c.g*255,0,255);b[18]=clampi(c.b*255,0,255);b[19]=255;const k=b.toString('latin1');let j=map.get(k);if(j===undefined){j=vb.length;map.set(k,j);vb.push(b)}ix.push(j)}}
 const h=Buffer.alloc(24);h.write(name.padEnd(16,' '),0,'latin1');h.writeInt32LE(vb.length,16);h.writeInt32LE(ix.length,20);const ib=Buffer.alloc(ix.length*2);ix.forEach((v,i)=>ib.writeUInt16LE(v,i*2));out.push(h,...vb,ib);console.log(name,vb.length,ix.length/3)}
const M=(x=0,y=0,z=0,rx=0,ry=0,rz=0)=>new T.Matrix4().compose(new T.Vector3(x,y,z),new T.Quaternion().setFromEuler(new T.Euler(rx,ry,rz)),new T.Vector3(1,1,1));
const back=m=>M(0,0,0,0,Math.PI,0).multiply(m||new T.Matrix4());
const both=(g,c,m)=>[[g,c,m||M()],[g,c,back(m)]];
const body=rr(new T.Shape(),-50.2,-31.9,100.4,63.8,3);body.holes=holes();
const B=new T.ExtrudeGeometry(body,{depth:7,bevelEnabled:true,bevelSize:.7,bevelOffset:-.7,bevelThickness:.7,bevelSegments:3,curveSegments:14});B.translate(0,0,-3.5);mesh('body',[[B]]);
const face=rr(new T.Shape(),-49.3,-31,98.6,62,2.4);face.holes=holes();const F=uv(new T.ShapeGeometry(face,14));mesh('face',[[F,'#ffffff',M(0,0,4.24)]]);
const pl=rr(new T.Shape(),-45.4,-15.1,90.8,44,2.6);pl.holes=holes();const P=uv(new T.ShapeGeometry(pl,14));mesh('paper',[[P,'#ffffff',M(0,0,4.24)]]);
const tr=new T.Shape([V(-33,-31.6),V(33,-31.6),V(29,-18.6),V(-29,-18.6)]);const Tr=uv(new T.ExtrudeGeometry(tr,{depth:10.4,bevelEnabled:true,bevelSize:.5,bevelOffset:-.5,bevelThickness:.5,bevelSegments:2}));Tr.translate(0,0,-5.2);{const n=Tr.attributes.normal,u=Tr.attributes.uv;for(let i=0;i<u.count;i++)if(n.getZ(i)<-.1)u.setX(i,1-u.getX(i))}mesh('trap',[[Tr]]);
const fit=[];const wf=rr(new T.Shape(),-13.4,HY-6.9,26.8,13.8,2.6);wf.holes=[rr(new T.Path(),-12.3,HY-5.8,24.6,11.6,1.8)];fit.push(...both(new T.ShapeGeometry(wf,8),'#1a1a22',M(0,0,4.32)));
const screw=new T.CylinderGeometry(1.5,1.5,.5,18).rotateX(Math.PI/2);[[-46.5,28.3],[46.5,28.3],[-46.5,-28.3],[46.5,-28.3]].forEach(([x,y],i)=>{fit.push(...both(screw,'#b9bac4',M(x,y,4.3)));[0,Math.PI/2].forEach(a=>fit.push(...both(new T.PlaneGeometry(2.1,.45),'#33343c',M(x,y,4.6,0,0,i+.4+a))))});
[[-23,-27.6],[23,-27.6],[-10.5,-28.6],[10.5,-28.6]].forEach(([x,y])=>fit.push(...both(new T.CircleGeometry(1.7,18),'#08080b',M(x,y,5.75))));
fit.push(...both(screw,'#b9bac4',M(0,-24,5.75)));[0,Math.PI/2].forEach(a=>fit.push(...both(new T.PlaneGeometry(2.1,.45),'#33343c',M(0,-24,6.05,0,0,.9+a))));mesh('fittings',fit);
mesh('liner',[[new T.PlaneGeometry(98,60),'#0c0a0c',M(0,0,-.2)],[new T.PlaneGeometry(98,60),'#0c0a0c',back(M(0,0,-.2))]]);
// what a see-through shell shows: rollers, the felt pad, and a unit length of tape
const guts=[],rod=(r,h)=>new T.CylinderGeometry(r,r,h,20).rotateX(Math.PI/2);[-43.5,43.5].forEach(x=>guts.push([rod(3,3.4),'#d9d5cc',M(x,-27,0)],[rod(1,5),'#8d8f98',M(x,-27,0)]));guts.push([new T.BoxGeometry(15,.5,3),'#b98a4c',M(0,-26.6,0)],[new T.BoxGeometry(4.6,2.4,3),'#8f857a',M(0,-28.2,0)]);[[-28,-25],[28,-25],[-13,-24.5],[13,-24.5]].forEach(([x,y])=>guts.push([rod(1.3,6),'#a9abb4',M(x,y,0)]));mesh('guts',guts);
mesh('strip',[[new T.BoxGeometry(1,1,2.8),'#4a2a20']]);
mesh('pack',[[flipV(new T.CylinderGeometry(1,1,2.8,48).rotateX(Math.PI/2))]]);
mesh('core',[[new T.CylinderGeometry(10.8,10.8,3.6,36).rotateX(Math.PI/2),'#e9e4da']]);
const hub=new T.Shape();hub.absarc(0,0,5.4,0,Math.PI*2);const pts=[];for(let i=0;i<6;i++){const a=i*Math.PI/3;[[-.32,4.3],[-.13,4.3],[-.1,2.7],[.1,2.7],[.13,4.3],[.32,4.3]].forEach(([d,r])=>pts.push(V(Math.cos(a+d)*r,Math.sin(a+d)*r)))}const hp=new T.Path();hp.setFromPoints(pts);hub.holes=[hp];
const Hb=new T.ExtrudeGeometry(hub,{depth:5.6,bevelEnabled:true,bevelSize:.2,bevelThickness:.2,bevelSegments:1,curveSegments:22});Hb.translate(0,0,-2.8);const dark=new T.CircleGeometry(4.6,24);
mesh('hub',[[Hb,'#fbf8f1'],[dark,'#26242c',M(0,0,1.95)],[dark,'#26242c',back(M(0,0,1.95))]]);
mesh('spindle',[[new T.CylinderGeometry(2.1,2.4,6.2,20).rotateX(Math.PI/2),'#5a5a66']]);
const win=rr(new T.Shape(),-13.4,HY-6.9,26.8,13.8,2.6);mesh('glass',[[new T.ShapeGeometry(win,8),'#ffffff',M(0,0,4.4)],[new T.ShapeGeometry(win,8),'#ffffff',back(M(0,0,4.4))]]);
const card=flipV(new T.PlaneGeometry(67.6,106.8));const lp=(x,y,z,ry=0)=>M(x+35,y,z+8.5,0,ry,0);
const sg=new T.PlaneGeometry(15.6,106.8);{const u=sg.attributes.uv;for(let i=0;i<u.count;i++){const a=u.getX(i),b=u.getY(i);u.setXY(i,1-b,1-a)}}
mesh('front',[[card,'#ffffff',lp(0,0,6.9)]]);mesh('inner',[[card,'#efe7d6',lp(0,0,6.8,Math.PI)]]);mesh('spineL',[[sg,'#ffffff',lp(-34.2,0,-.6,-Math.PI/2)]]);mesh('spineR',[[sg,'#ffffff',M(34.2,0,-.6,0,Math.PI/2,0)]]);
mesh('back',[[card,'#17171d',M(0,0,-7.6)],[card,'#17171d',M(0,0,-7.7,0,Math.PI,0)]]);
mesh('lidGloss',[[new RoundedBoxGeometry(70,109,6,3,1.1),'#ffffff',lp(0,0,5.6)]]);mesh('baseGloss',[[new RoundedBoxGeometry(70,109,11,3,1.1),'#ffffff',M(0,0,-3)]]);
// pieces for the Hi-Fi and Daylight looks: a flat square, a box and a disc of size 1, and the deck's metal front with its well
mesh('square',[[flipV(new T.PlaneGeometry(1,1))]]);mesh('block',[[flipV(new T.BoxGeometry(1,1,1))]]);mesh('disc',[[new T.CircleGeometry(1,32)]]);
const pf=rr(new T.Shape(),-62,-108,124,216,1);pf.holes=[rr(new T.Path(),-55.8,42.4-35.8,111.6,71.6,4)];const Pf=new T.ExtrudeGeometry(pf,{depth:9,bevelEnabled:true,bevelSize:.7,bevelThickness:.7,bevelSegments:3,curveSegments:8});Pf.translate(0,0,-4);{const p=Pf.attributes.position,u=Pf.attributes.uv;for(let i=0;i<p.count;i++)u.setXY(i,p.getX(i)/126+.5,.5-p.getY(i)/218)}mesh('plate',[[Pf]]);
fs.writeFileSync(process.argv[2],Buffer.concat(out));
