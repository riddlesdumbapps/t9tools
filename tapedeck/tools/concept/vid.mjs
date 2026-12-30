import {createRequire} from 'module';import {spawn} from 'child_process';const {chromium}=createRequire('/opt/node22/lib/node_modules/')('playwright');
const th=process.argv[2],FPS=30,ev={6:'ArrowRight',24:'ArrowRight',42:'ArrowRight',50:'ArrowRight',58:'ArrowRight',90:'ArrowLeft',98:'ArrowLeft',130:'Enter',240:'f',305:'Escape'};const N=350;
const b=await chromium.launch({args:['--use-gl=angle','--use-angle=swiftshader','--enable-unsafe-swiftshader']});const p=await b.newPage({viewport:{width:480,height:854}});p.on('pageerror',e=>console.log('ERR',e.message));await p.goto('file:///root/concept/page.html?still=1');await p.evaluate(()=>ready);await p.evaluate(t=>{C.setTheme(t);C.jump({cur:0})},th);
const f=spawn('ffmpeg',['-v','error','-y','-f','image2pipe','-c:v','mjpeg','-r',FPS,'-i','-','-c:v','libx264','-crf','14','-preset','veryfast','-pix_fmt','yuv420p','out/v-'+th+'.mp4']);
for(let i=0;i<N;i++){await p.evaluate(([k,d])=>{if(k)C.key(k);C.step(d)},[ev[i],1/FPS]);const j=await p.screenshot({type:'jpeg',quality:94});if(!f.stdin.write(j))await new Promise(r=>f.stdin.once('drain',r))}
f.stdin.end();await new Promise(r=>f.on('close',r));await b.close();
