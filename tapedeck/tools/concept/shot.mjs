import {createRequire} from 'module';const {chromium}=createRequire('/opt/node22/lib/node_modules/')('playwright');
const jobs=JSON.parse(process.argv[2]);const b=await chromium.launch({args:['--use-gl=angle','--use-angle=swiftshader','--enable-unsafe-swiftshader','--ignore-gpu-blocklist']});const p=await b.newPage({viewport:{width:480,height:854}});p.on('console',m=>console.log(m.text()));p.on('pageerror',e=>console.log('ERR',e.message));
await p.goto('file:///root/concept/page.html?still=1');await p.evaluate(()=>ready);
for(const [n,t,s] of jobs){await p.evaluate(([t,s])=>{C.setTheme(t);C.jump(Object.assign({open:0,playing:false,t:0,flip:0,flipTo:0},s))},[t,s]);await p.screenshot({path:n+'.png'})}await b.close();
