"""Runs the app's own reader page on every photo in a folder, in Chromium, straight from files as on the phone."""
import sys,glob,base64,time,os
from playwright.sync_api import sync_playwright
d=sys.argv[1];page_file='file://'+os.path.abspath('assets/ocr/index.html')
with sync_playwright() as p:
    b=p.chromium.launch();c=b.new_context(offline=True);g=c.new_page();g.on('pageerror',lambda e:print('page error',e));g.goto(page_file);T=[]
    for f in sorted(glob.glob(d+'/*.jpg')):
        t=time.time();x=g.evaluate('([a,m])=>read(a,m)',[base64.b64encode(open(f,'rb').read()).decode(),sys.argv[2] if len(sys.argv)>2 else '6']);T.append(time.time()-t);open(f[:-4]+'.txt','w').write(x)
    print(len(T),'read, average',round(sum(T)/len(T),2),'s')
