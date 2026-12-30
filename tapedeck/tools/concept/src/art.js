// Original cover art for made-up albums, all drawn in code.
const S=1000;
function rng(s){return()=>{s|=0;s=s+0x6D2B79F5|0;let t=Math.imul(s^s>>>15,1|s);t=t+Math.imul(t^t>>>7,61|t)^t;return((t^t>>>14)>>>0)/4294967296}}
export function cv(w,h){const c=document.createElement('canvas');c.width=w;c.height=h;return c}
function lg(g,x0,y0,x1,y1,st){const l=g.createLinearGradient(x0,y0,x1,y1);st.forEach((s,i)=>Array.isArray(s)?l.addColorStop(s[0],s[1]):l.addColorStop(i/(st.length-1),s));return l}
function rgl(g,x,y,r,st){const l=g.createRadialGradient(x,y,0,x,y,r);st.forEach(s=>l.addColorStop(s[0],s[1]));return l}
let grainC;
export function grain(g,w,h,a=.10){ if(!grainC){grainC=cv(256,256);const q=grainC.getContext('2d'),d=q.createImageData(256,256),r=rng(7);for(let i=0;i<d.data.length;i+=4){const v=r()*255;d.data[i]=d.data[i+1]=d.data[i+2]=v;d.data[i+3]=255}q.putImageData(d,0,0)}
 g.save();g.globalCompositeOperation='overlay';g.globalAlpha=a;g.fillStyle=g.createPattern(grainC,'repeat');g.fillRect(0,0,w,h);g.restore()}
const A={};
A.coast=g=>{const r=rng(3),H=640;
 g.fillStyle=lg(g,0,0,0,H,['#1a0b3f','#5a1a7a','#d8327f','#ff7a4a','#ffc861']);g.fillRect(0,0,S,H);
 for(let i=0;i<90;i++){g.fillStyle=`rgba(255,255,255,${r()*.8})`;g.beginPath();g.arc(r()*S,r()*260,r()*2.4,0,7);g.fill()}
 g.save();g.shadowColor='#ff5fa0';g.shadowBlur=90;g.fillStyle='#ffd76a';g.beginPath();g.arc(500,470,235,0,7);g.fill();g.restore();
 g.save();g.beginPath();g.arc(500,470,235,0,7);g.clip();g.fillStyle=lg(g,0,235,0,H,['#fff3a8','#ffb14e','#ff4f86']);g.fillRect(0,0,S,H);
 g.fillStyle='#c42f80';for(let i=0;i<6;i++){g.fillRect(0,425+i*37,S,5+i*4)}g.restore();
 // headlands
 g.fillStyle='#4a1767';g.beginPath();g.moveTo(0,H);g.lineTo(0,470);g.bezierCurveTo(90,455,150,520,230,560);g.bezierCurveTo(290,590,330,625,390,H);g.fill();
 g.beginPath();g.moveTo(S,H);g.lineTo(S,500);g.bezierCurveTo(900,500,860,570,790,590);g.bezierCurveTo(740,610,700,630,660,H);g.fill();
 g.fillStyle=lg(g,0,H,0,S,['#e2468a','#6a1d80','#160a38']);g.fillRect(0,H,S,S-H);
 for(let i=0;i<120;i++){const y=H+6+Math.pow(r(),1.3)*340,k=(y-H)/360,w=(60+r()*200)*(0.5+k),x=500+(r()-.5)*(300+k*300)-w/2;g.fillStyle=`rgba(255,${190-k*80|0},${120+k*40|0},${.75-.55*k})`;g.beginPath();g.roundRect(x,y,w,3+k*5,3);g.fill()}
 // palm
 const palm=(x,y,h,lean,s)=>{g.strokeStyle='#120629';g.lineCap='round';g.lineWidth=17*s;g.beginPath();g.moveTo(x,S+20);g.quadraticCurveTo(x+lean*.2,y+h*.4,x+lean,y);g.stroke();
  for(let i=0;i<9;i++){const a=-Math.PI*(1.12-i*.155),L=(190+((i*37)%50))*s;const cx=x+lean,cy=y,ex=cx+Math.cos(a)*L,ey=cy+Math.sin(a)*L*.55+95*s,mx=cx+Math.cos(a)*L*.55,my=cy+Math.sin(a)*L*.75-10;
   g.fillStyle='#120629';g.beginPath();g.moveTo(cx,cy);g.quadraticCurveTo(mx,my-14*s,ex,ey);g.quadraticCurveTo(mx,my+34*s,cx,cy+8);g.fill();}};
 palm(120,330,640,70,1.15);palm(905,480,500,-40,.8)};
A.rivers=g=>{const r=rng(11);g.fillStyle=lg(g,0,0,0,S,['#f7e3c0','#f6c9a0','#e79a86']);g.fillRect(0,0,S,S);
 g.fillStyle='#fff6e2';g.beginPath();g.arc(690,250,105,0,7);g.fill();
 const cols=['#d99a8e','#b0808d','#7f6b86','#4f5778','#2f4663','#183349','#0c2030'];
 cols.forEach((c,i)=>{const b=350+i*78;const p1=r()*9,p2=r()*9;g.fillStyle=lg(g,0,b-90,0,b+260,[c,cols[Math.min(i+1,6)]]);g.beginPath();g.moveTo(0,S);for(let x=0;x<=S;x+=4){const y=b-Math.abs(Math.sin(x*.0042*(1+i*.12)+p1))*150*(1-i*.08)-Math.sin(x*.017+p2)*16-Math.sin(x*.05+p1)*5;g.lineTo(x,y)}g.lineTo(S,S);g.fill();
  if(i<6){g.fillStyle=`rgba(250,220,190,${.10})`;g.fillRect(0,b+20,S,60)}});
 g.fillStyle=lg(g,0,640,0,S,['#ffe7c4','#f3b391','#6fa0ac']);g.beginPath();g.moveTo(560,650);g.bezierCurveTo(660,700,380,740,470,800);g.bezierCurveTo(560,860,820,870,860,S);g.lineTo(330,S);g.bezierCurveTo(420,900,240,850,300,790);g.bezierCurveTo(350,730,560,700,560,650);g.fill()};
A.citrus=g=>{g.fillStyle='#8fdcc6';g.fillRect(0,0,S,S);g.fillStyle='#ffd84d';g.fillRect(0,0,S,330);
 g.fillStyle='#ff6f91';g.beginPath();g.moveTo(0,1000);g.lineTo(0,560);g.lineTo(440,1000);g.fill();
 const r=rng(5);g.fillStyle='#173a5e';for(let y=0;y<9;y++)for(let x=0;x<9;x++){g.beginPath();g.arc(600+x*46+(y%2)*23,40+y*32,6,0,7);g.fill()}
 const sl=(x,y,R,rot,c1,c2,half)=>{g.save();g.translate(x,y);g.rotate(rot);g.fillStyle='rgba(23,58,94,.9)';g.beginPath();half?g.arc(16,18,R,0,Math.PI):g.arc(16,18,R,0,7);g.fill();g.fillStyle=c1;g.beginPath();half?g.arc(0,0,R,0,Math.PI):g.arc(0,0,R,0,7);g.fill();g.fillStyle='#fff4dc';g.beginPath();half?g.arc(0,0,R*.88,0,Math.PI):g.arc(0,0,R*.88,0,7);g.fill();
  const n=half?5:10,st=(half?Math.PI:Math.PI*2)/n;for(let i=0;i<n;i++){const a=i*st+st/2;g.fillStyle=c2;g.save();g.rotate(a);g.beginPath();g.moveTo(R*.09,0);g.lineTo(R*.72,-R*.2);g.quadraticCurveTo(R*.9,0,R*.72,R*.2);g.closePath();g.lineJoin='round';g.lineWidth=R*.05;g.strokeStyle=c2;g.stroke();g.fill();g.restore()}g.restore()};
 sl(400,480,285,.2,'#ff8a1f','#ffab3d',false);sl(790,740,210,-.5,'#ff4f5e','#ff8088',true);sl(120,170,120,.6,'#8ac926','#c4e86b',false);
 g.strokeStyle='#173a5e';g.lineWidth=18;g.lineJoin='miter';g.beginPath();for(let i=0;i<8;i++)g.lineTo(560+i*52,900+(i%2?-34:34));g.stroke();
 g.strokeStyle='#fff';g.lineWidth=20;g.lineCap='round';g.beginPath();for(let i=0;i<=60;i++)g.lineTo(40+i*4.4,890+Math.sin(i*.42)*26);g.stroke();
 g.fillStyle='#5b5bd6';g.beginPath();g.moveTo(850,400);g.lineTo(960,460);g.lineTo(850,530);g.fill()};
A.bus=g=>{const r=rng(21);g.fillStyle=lg(g,0,0,0,S,['#0a1233','#152a63','#37468f']);g.fillRect(0,0,S,S);g.fillStyle=rgl(g,720,190,330,[[0,'rgba(255,240,200,.35)'],[1,'rgba(255,240,200,0)']]);g.fillRect(0,0,S,S);g.fillStyle='#fff0c4';g.beginPath();g.arc(740,180,62,0,7);g.fill();
 for(let L=0;L<3;L++){let x=-20;while(x<S){const w=80+r()*90,h=(L==0?430:L==1?330:190)+r()*170,y=760-h;g.fillStyle=['#1c2c6b','#121d4d','#0a1233'][L];g.fillRect(x,y,w,h);for(let wy=y+18;wy<740;wy+=30)for(let wx=x+12;wx<x+w-18;wx+=24)if(r()<.42-.05*L){g.fillStyle=['#ffcf6b','#ffb347','#7fd4ff','#ff8f70'][r()*4|0];g.globalAlpha=.35+.25*L+r()*.2;g.fillRect(wx,wy,12,16);g.globalAlpha=1}x+=w+4}}
 g.fillStyle='#070b20';g.fillRect(0,760,S,240);
 g.save();g.shadowColor='#ffb347';g.shadowBlur=60;g.fillStyle='#e8433f';g.beginPath();g.roundRect(150,560,640,270,36);g.fill();g.restore();g.fillStyle='#fff0c4';g.fillRect(150,735,640,16);
 g.fillStyle=lg(g,0,600,0,710,['#fff3b8','#ffc65c']);for(let i=0;i<5;i++){g.beginPath();g.roundRect(182+i*102,600,86,104,12);g.fill()}g.fillStyle='#bfe9ff';g.beginPath();g.roundRect(700,600,76,130,12);g.fill();
 g.fillStyle='#8c1f33';g.beginPath();g.arc(330,652,20,0,7);g.fill();g.beginPath();g.roundRect(302,674,56,30,14);g.fill();
 [290,650].forEach(x=>{g.fillStyle='#05070f';g.beginPath();g.arc(x,832,52,0,7);g.fill();g.fillStyle='#8b93b5';g.beginPath();g.arc(x,832,22,0,7);g.fill()});
 g.fillStyle=lg(g,790,0,1000,0,['rgba(255,240,170,.75)','rgba(255,240,170,0)']);g.beginPath();g.moveTo(785,775);g.lineTo(1000,740);g.lineTo(1000,890);g.lineTo(785,805);g.fill();
 for(let i=0;i<70;i++){g.fillStyle=`rgba(255,${150+r()*80|0},90,${r()*.35})`;g.fillRect(120+r()*760,890+r()*100,30+r()*120,3)}};
A.garden=g=>{g.fillStyle='#fbf1e4';g.fillRect(0,0,S,S);const r=rng(9);g.globalCompositeOperation='multiply';
 const fl=(x,y,R,n,cs,rot)=>{for(let k=0;k<cs.length;k++)for(let i=0;i<n;i++){g.save();g.translate(x,y);g.rotate(rot+k*.3+i*Math.PI*2/n);const L=R*(1-k*.22);g.fillStyle=cs[k];g.globalAlpha=.62;g.beginPath();g.moveTo(0,0);g.bezierCurveTo(L*.45,-L*.42,L*.95,-L*.3,L,0);g.bezierCurveTo(L*.95,L*.3,L*.45,L*.42,0,0);g.fill();g.restore()}};
 g.strokeStyle='#2f7f6f';g.globalAlpha=.8;g.lineWidth=11;g.lineCap='round';[[430,420,500,1000],[760,640,600,1000],[230,760,440,1000]].forEach(p=>{g.beginPath();g.moveTo(p[0],p[1]);g.quadraticCurveTo(p[0]+30,(p[1]+S)/2,p[2],p[3]);g.stroke()});
 fl(430,400,350,8,['#ff9ab0','#ff5d7d','#8f3fae'],.2);fl(765,650,220,7,['#7cc6fe','#3f7de0'],.1);fl(215,770,190,6,['#ffd166','#ff8c42'],.4);fl(820,200,130,6,['#9be0c5','#31a889'],.2);
 g.globalAlpha=1;g.globalCompositeOperation='source-over';[[430,400,34],[765,650,22],[215,770,19],[820,200,14]].forEach(p=>{g.fillStyle='#ffe08a';g.beginPath();g.arc(p[0],p[1],p[2],0,7);g.fill()})};
A.hearts=g=>{g.fillStyle='#150712';g.fillRect(0,0,S,S);const h=(s)=>{g.beginPath();for(let i=0;i<=140;i++){const t=i/140*Math.PI*2,x=16*Math.pow(Math.sin(t),3),y=-(13*Math.cos(t)-5*Math.cos(2*t)-2*Math.cos(3*t)-Math.cos(4*t));let X=500+x*s,Y=480+y*s;const b=Math.floor(Y/52);X+=((b*7919)%5==0?46:(b*7919)%7==0?-34:0);g.lineTo(X,Y)}g.closePath()};
 for(let i=15;i>0;i--){const k=i/15;g.lineWidth=11;g.strokeStyle=`hsl(${330+k*45},${92}%,${64-k*14}%)`;h(i*2.05);g.stroke()}
 g.fillStyle='rgba(21,7,18,.55)';for(let y=0;y<S;y+=8)g.fillRect(0,y,S,2)};
A.planets=g=>{const r=rng(31);g.fillStyle='#f4e4c9';g.fillRect(0,0,S,S);g.fillStyle='#1d2a44';g.beginPath();g.roundRect(60,60,880,880,440);g.fill();g.save();g.beginPath();g.roundRect(60,60,880,880,440);g.clip();
 for(let i=0;i<110;i++){g.fillStyle='#f4e4c9';g.globalAlpha=r();g.beginPath();g.arc(r()*S,r()*S,1+r()*3,0,7);g.fill()}g.globalAlpha=1;
 ['#e4572e','#f3a712','#f4e4c9','#4aa3a2'].forEach((c,i)=>{g.strokeStyle=c;g.lineWidth=26;g.beginPath();g.arc(80,1000,560-i*30,0,7);g.stroke()});
 const pl=(x,y,R,cs)=>{g.save();g.beginPath();g.arc(x,y,R,0,7);g.clip();g.translate(x,y);g.rotate(-.35);cs.forEach((c,i)=>{g.fillStyle=c;g.fillRect(-R*1.2,-R*1.1+i*2.2*R/cs.length,R*2.4,2.2*R/cs.length+2)});g.restore();g.save();g.beginPath();g.arc(x,y,R,0,7);g.clip();g.fillStyle='rgba(12,16,40,.42)';g.beginPath();g.arc(x+R*.45,y+R*.3,R*1.12,0,7);g.rect(x+R*2,y-R*2,-R*4,R*4);g.fill('evenodd');g.restore()};
 const ring=(half)=>{g.save();g.translate(585,400);g.rotate(-.35);g.lineWidth=30;g.strokeStyle='#f3a712';g.beginPath();g.ellipse(0,0,320,74,0,half?0:Math.PI,half?Math.PI:Math.PI*2);g.stroke();g.lineWidth=9;g.strokeStyle='#f4e4c9';g.beginPath();g.ellipse(0,0,268,56,0,half?0:Math.PI,half?Math.PI:Math.PI*2);g.stroke();g.restore()};
 ring(false);pl(585,400,190,['#e4572e','#ef7b45','#f3a712','#e4572e','#c8402a','#ef7b45']);ring(true);pl(770,720,84,['#4aa3a2','#77c2b4','#4aa3a2']);pl(280,250,54,['#f4e4c9','#d8c4a0','#f4e4c9']);g.restore()};
A.pool=g=>{const r=rng(17);g.fillStyle=lg(g,0,0,S,S,['#25c4d6','#0c9cc4','#0878ab']);g.fillRect(0,0,S,S);
 g.save();g.lineWidth=5;for(let k=0;k<2;k++){g.strokeStyle=k?'rgba(255,255,255,.55)':'rgba(255,255,255,.22)';g.lineWidth=k?4:12;for(let y=-1;y<13;y++)for(let x=-1;x<11;x++){const o=(a,b)=>[a*100+Math.sin(a*12.9+b*78)*38,b*90+Math.cos(a*39+b*11)*34];const p=o(x,y),q=o(x+1,y),s=o(x,y+1);g.beginPath();g.moveTo(...p);g.quadraticCurveTo((p[0]+q[0])/2,(p[1]+q[1])/2+26,...q);g.stroke();g.beginPath();g.moveTo(...p);g.quadraticCurveTo((p[0]+s[0])/2+24,(p[1]+s[1])/2,...s);g.stroke()}}g.restore();
 g.fillStyle='#fbe6cf';g.fillRect(0,0,S,190);g.fillStyle='#e9704f';for(let i=0;i<10;i++)g.fillRect(i*100,150,50,40);g.fillStyle='rgba(6,60,100,.35)';g.fillRect(0,190,S,26);
 g.fillStyle='rgba(6,60,100,.35)';g.beginPath();g.roundRect(470,60,130,520,14);g.fill();g.fillStyle='#fffaf0';g.beginPath();g.roundRect(430,20,130,520,14);g.fill();g.fillStyle='#e9704f';g.fillRect(430,440,130,22);g.fillRect(430,476,130,22);
 // swim ring
 g.fillStyle='rgba(6,60,100,.35)';g.beginPath();g.arc(745,790,150,0,7);g.arc(745,790,66,0,7,true);g.fill();for(let i=0;i<8;i++){g.fillStyle=i%2?'#fffaf0':'#ff5a5f';g.beginPath();g.arc(720,755,150,i*Math.PI/4,(i+1)*Math.PI/4);g.arc(720,755,66,(i+1)*Math.PI/4,i*Math.PI/4,true);g.fill()}
 g.strokeStyle='rgba(255,255,255,.7)';g.lineWidth=8;g.beginPath();g.arc(720,755,124,3.5,4.6);g.stroke()};
export const ALBUMS=[
 {id:'planets',t:'Paper Planets',a:'Orbit Club',f:'Righteous',c:['#1d2a44','#f4e4c9','#e4572e','#f3a712','#4aa3a2'],b:1,n:11,m:43},
 {id:'garden',t:'Glass Garden',a:'Mira Fontaine',f:'DM Serif Display',c:['#fbf1e4','#8f3fae','#ff5d7d','#3f7de0','#ff8c42'],b:3,n:9,m:38},
 {id:'bus',t:'Night Bus Home',a:'Kilo Street',f:'Bebas Neue',c:['#0d1740','#fff0c4','#e8433f','#ffb347','#7fd4ff'],b:2,n:12,m:47},
 {id:'coast',t:'Neon Coastline',a:'Violet Arcade',f:'Monoton',c:['#1a0b3f','#ffd76a','#ff4f86','#ff7a4a','#7a2a9a'],b:0,n:10,m:42},
 {id:'citrus',t:'Citrus Motel',a:'The Tan Lines',f:'Righteous',c:['#ffd84d','#173a5e','#ff6f91','#ff8a1f','#8fdcc6'],b:1,n:10,m:36},
 {id:'mix',t:'Road Mix ’86',a:'Unknown artist',f:'Permanent Marker',c:['#f3ead6','#2b3a67','#e4572e','#f3a712','#2a9d8f'],b:9,n:14,m:52},
 {id:'rivers',t:'Slow Rivers',a:'Juniper Vale',f:'DM Serif Display',c:['#183349','#f7e3c0','#e79a86','#6fa0ac','#b0808d'],b:3,n:8,m:41},
 {id:'hearts',t:'Static Hearts',a:'Radio Cassidy',f:'Bebas Neue',c:['#150712','#ffd9e4','#ff2f6e','#ff7a45','#b3124f'],b:0,n:11,m:39},
 {id:'pool',t:'Deep End Summer',a:'Delta & the Divers',f:'Righteous',c:['#0878ab','#fffaf0','#ff5a5f','#fbe6cf','#25c4d6'],b:2,n:10,m:40},
];
export function cover(al){const c=cv(S,S),g=c.getContext('2d');if(A[al.id]){A[al.id](g);grain(g,S,S,.16)}return c}
function fit(g,txt,font,max,size){let s=size;do{g.font=s+'px "'+font+'"';s-=2}while(g.measureText(txt).width>max&&s>10);return s+2}
function stripes(g,x,y,w,h,cs){cs.forEach((c,i)=>{g.fillStyle=c;g.fillRect(x,y+i*h/cs.length,w,h/cs.length+.5)})}
function blankPaper(g,w,h){g.fillStyle='#f3ead6';g.fillRect(0,0,w,h)}
// front of the paper insert, 700x1090
export function jacket(al,cov){const w=700,h=1090,c=cv(w,h),g=c.getContext('2d'),[bg,ink,c1,c2,c3]=al.c;
 if(al.b===9){blankPaper(g,w,h);stripes(g,0,0,w,150,[c1,c2,c3]);g.fillStyle='#f3ead6';g.beginPath();g.roundRect(36,34,132,132,18);g.fill();g.fillStyle=ink;g.font='120px "Bebas Neue"';g.textAlign='center';g.fillText('A',102,144);
  g.textAlign='left';g.fillStyle='rgba(43,58,103,.75)';g.font='600 27px "Barlow Condensed"';
  g.strokeStyle='rgba(43,58,103,.28)';g.lineWidth=2.5;for(let y=300;y<960;y+=66){g.beginPath();g.moveTo(44,y);g.lineTo(w-44,y);g.stroke()}
  g.save();g.translate(50,288);g.rotate(-.025);g.fillStyle='#27356b';g.font='92px "Permanent Marker"';g.fillText('Road Mix',0,0);g.fillText('’86',0,118);g.fillStyle=c1;g.lineWidth=9;g.strokeStyle=c1;g.lineCap='round';g.beginPath();g.moveTo(4,142);g.quadraticCurveTo(90,128,190,146);g.stroke();g.restore();
  g.fillStyle='#3a4678';g.font='600 50px Caveat';['windows down','that one from the radio','track 3 (loud)','long way home','last gas for 80 km','sing along!'].forEach((s,i)=>g.fillText((i+1)+'.  '+s,60,554+i*66));
  g.fillStyle='rgba(43,58,103,.75)';g.font='600 28px "Barlow Condensed"';g.fillText('DATE',44,1040);g.fillText('NOISE REDUCTION   IN   OUT',370,1040);stripes(g,0,1062,w,28,[c1,c2,c3]);grain(g,w,h,.14);return c}
 g.fillStyle=bg;g.fillRect(0,0,w,h);g.drawImage(cov,0,0,w,w);
 const y0=700;g.textBaseline='alphabetic';
 if(al.b===0){ // slanted stripes run up into the art
  g.save();g.beginPath();g.rect(0,y0,w,h-y0);g.clip();[c1,c2,ink].forEach((c,i)=>{g.fillStyle=c;g.beginPath();const o=430+i*62;g.moveTo(o,h);g.lineTo(o+390,y0);g.lineTo(o+432,y0);g.lineTo(o+42,h);g.fill()});g.restore();
  g.fillStyle=c1;g.fillRect(0,y0,w,7);
 }else if(al.b===1){stripes(g,0,y0,w,72,[c1,c2,al.id=='citrus'?ink:c3]);}
 else if(al.b===2){g.fillStyle=c1;g.fillRect(0,y0,w,18);for(let i=0;i<7;i++){g.fillStyle=i%2?c2:c1;g.globalAlpha=1-i*.1;g.fillRect(0,h-22-i*20,w,11-i*1.2)}g.globalAlpha=1}
 else{g.strokeStyle=c1;g.lineWidth=4;g.strokeRect(30,y0+30,w-60,h-y0-60);[c1,c2,c3].forEach((c,i)=>{g.fillStyle=c;g.beginPath();g.arc(560+i*30,1005,22,0,7);g.globalAlpha=.85;g.fill()});g.globalAlpha=1}
 g.fillStyle=ink;const L=al.b===3?62:40,ty=al.b===1?905:al.b===3?850:842;
 const two=al.t.split(' ');let l1=al.t,l2='';if(al.f==='Monoton'||al.t.length>12){l1=two.slice(0,-1).join(' ');l2=two.at(-1)}
 const mw=al.b===0?600:w-2*L;let s=Math.min(fit(g,l1,al.f,mw,112),l2?fit(g,l2,al.f,mw,112):999);if(l2)s=Math.min(s,92);g.font=s+'px "'+al.f+'"';
 let y=ty-(l2?14:0);if(al.f==='Monoton'){g.shadowColor=c1;g.shadowBlur=26}g.fillText(l1,L,y);if(l2){y+=s*.98;g.fillText(l2,L,y)}g.shadowBlur=0;
 g.font='600 44px "Barlow Condensed"';g.globalAlpha=.92;g.fillText(al.a,L+2,y+62);g.globalAlpha=1;
 g.font='600 25px "Barlow Condensed"';g.globalAlpha=.75;if(al.b!==2)g.fillText('STEREO  ·  '+al.m+' MIN',L+2,al.b===3?1015:1052);g.globalAlpha=1;
 g.fillStyle=lg(g,0,0,30,0,['rgba(0,0,0,.35)','rgba(0,0,0,0)']);g.fillRect(0,0,30,h);grain(g,w,h,.08);return c}
// spine 1090x170, reads left to right
export function spine(al,cov){const w=1090,h=170,c=cv(w,h),g=c.getContext('2d'),[bg,ink,c1,c2,c3]=al.c;g.fillStyle=bg;g.fillRect(0,0,w,h);
 let x=190;if(al.b===9){stripes(g,0,0,130,h,[c1,c2,c3]);x=160;g.strokeStyle='rgba(43,58,103,.3)';g.lineWidth=3;g.beginPath();g.moveTo(x,132);g.lineTo(w-40,132);g.stroke()}else{g.drawImage(cov,150,330,560,560,0,0,h,h);}
 [c1,c2,c3].forEach((q,i)=>{g.fillStyle=q;g.fillRect(w-96+i*28,0,28,h)});
 const f=al.f==='Monoton'?'Righteous':al.f;const s=fit(g,al.t,f,al.b===9?560:500,82);g.fillStyle=ink;g.textBaseline='middle';g.fillText(al.t,x,h/2+4);const tw=g.measureText(al.t).width;
 g.font='600 46px "Barlow Condensed"';g.globalAlpha=.85;if(al.b!==9&&x+tw+26+g.measureText(al.a).width<w-110)g.fillText(al.a,x+tw+26,h/2+6);g.globalAlpha=1;grain(g,w,h,.1);return c}
// face of the tape, 1004x638. style: full (printed shell) | paper (classic label) | strip (clear shell)
export function label(al,cov,style,side){const w=1004,h=638,c=cv(w,h),g=c.getContext('2d'),[bg,ink,c1,c2,c3]=al.c,blank=al.b===9;const f=al.f==='Monoton'?'Righteous':al.f;
 const badge=(x,y,s,fc,tc)=>{g.fillStyle=fc;g.beginPath();g.roundRect(x,y,s,s,s*.2);g.fill();g.fillStyle=tc;g.font=s*.86+'px "Bebas Neue"';g.textAlign='center';g.textBaseline='middle';g.fillText(side,x+s/2,y+s*.56);g.textAlign='left';g.textBaseline='alphabetic'};
 if(style==='full'&&!blank){g.fillStyle=bg;g.fillRect(0,0,w,h);const oy={coast:270,planets:150,pool:300,hearts:160,garden:150,citrus:190,bus:330,rivers:260}[al.id]||180;g.drawImage(cov,0,oy,1000,635,0,0,w,h);
  g.fillStyle=lg(g,0,0,0,170,['rgba(0,0,0,.62)','rgba(0,0,0,0)']);g.fillRect(0,0,w,170);badge(34,30,74,ink,bg);const s=fit(g,al.t,f,560,62);g.fillStyle='#fff';g.shadowColor='rgba(0,0,0,.6)';g.shadowBlur=10;g.fillText(al.t,128,88);g.shadowBlur=0;g.textAlign='right';g.font='600 36px "Barlow Condensed"';g.fillText(al.a,w-40,84);g.textAlign='left';
 }else if(style==='strip'){const x=48,y=30,W=908,H=197;g.fillStyle='#fffaf0';g.fillRect(0,0,w,h);if(blank){stripes(g,x,y+H-46,W,46,[c1,c2,c3]);badge(x+22,y+30,92,c1,'#fff');g.fillStyle='#27356b';g.font='92px "Permanent Marker"';g.fillText(al.t,x+146,y+118)}else{const oy={coast:420,planets:330,pool:640,hearts:380,garden:300,citrus:400,bus:560,rivers:420}[al.id];g.drawImage(cov,0,oy,1000,W?1000*H/W:0,x,y,W,H);g.fillStyle=lg(g,x,0,x+W*.8,0,[[0,bg],[.55,bg+'d0'],[1,bg+'00']]);g.fillRect(x,y,W,H);badge(x+22,y+26,86,c1,'#fff');g.fillStyle=ink;fit(g,al.t,f,560,84);g.fillText(al.t,x+132,y+98);g.font='600 44px "Barlow Condensed"';g.fillText(al.a,x+134,y+158)}
 }else{ // paper label
  const x=48,y=30,W=w-96,H=440;g.save();g.beginPath();g.roundRect(x,y,W,H,26);g.clip();g.fillStyle='#f6eedc';g.fillRect(x,y,W,H);
  if(!blank){g.drawImage(cov,0,{coast:330,planets:250,pool:400,hearts:240,garden:250,citrus:290,bus:420,rivers:360}[al.id]||300,1000,330*1000/W*.92,x,y+128,W,300);}else{stripes(g,x,y+300,W,H-300,[c1,c2,c3])}
  if(!blank){stripes(g,x,y+116,W,24,[c1,c2,c3]);}
  g.fillStyle='#f6eedc';g.fillRect(x,y+H-34,W,34);g.restore();
  badge(x+20,y+18,80,c1,'#fff');g.fillStyle='#25283a';
  if(blank){g.font='74px "Permanent Marker"';g.fillStyle='#27356b';g.fillText(al.t,x+126,y+88)}else{fit(g,al.t,f,480,66);g.fillText(al.t,x+124,y+84);g.font='600 38px "Barlow Condensed"';g.textAlign='right';g.fillText(al.a,x+W-24,y+80);g.textAlign='left'}
  g.strokeStyle='rgba(37,40,58,.3)';g.lineWidth=2;g.beginPath();g.moveTo(x+124,y+100);g.lineTo(x+W-24,y+100);g.stroke();
  g.fillStyle='#25283a';g.font='600 23px "Barlow Condensed"';g.fillText('STEREO    '+al.m+' MIN    NORMAL POSITION',x+22,y+H-10);
 }
 grain(g,w,h,.1);return c}
