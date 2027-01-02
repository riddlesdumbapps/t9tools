"""Recolours the map's icons to match a look. Road signs, transit logos and markers stay as they are."""
import sys,re,os
import numpy as np
from PIL import Image
import looks
KEYS={'light':dict(food='#EC955E',culture='#9C6136',hotel='#6D544C',shop='#BE75A3',fun='#EB785D',industry='#AA96BC',tree='#A2BA4E'),
      'dark':dict(food='#DC864F',culture='#A8836B',culture2='#B5794D',hotel='#9C8178',shop='#B8709D',fun='#D6654B',industry='#937FA4',tree='#4E5C1D')}
rgb=lambda h:np.array([int(h[i:i+2],16) for i in(1,3,5)],float)
def go(name,dpi='xhdpi'):
    kind,d=looks.L[name]; S=looks.C+'/data/symbols/%s/'%dpi+kind; im=np.array(Image.open(S+'/symbols.png').convert('RGBA')).astype(float); t=open(S+'/symbols.sdf').read(); n=0
    to={k:d[k.rstrip('2')+'_label'] for k in KEYS[kind] if k.rstrip('2') in('food','culture','hotel','shop','industry')}; to['fun']=d['entertainment_label']; to['tree']=looks.mix(d['woods'],'#3C9A55' if kind=='light' else '#3E7A5A',.35)
    for m in re.finditer(r'<symbol ([^>]*)>',t):
        a=dict(re.findall(r'(\w+)="([^"]*)"',m[1])); nm=a['name']
        if 'subway' in nm or nm.startswith(('shield','search','bookmark','route','track','light_rail','lightrail','speedcam','transit','warning')): continue
        b=im[int(a['minY']):int(a['maxY']),int(a['minX']):int(a['maxX'])]; p=b[...,:3]; on=b[...,3]>200
        for k,c in KEYS[kind].items():
            o=rgb(c)
            if (on&(np.abs(p-o).max(-1)<=10)).sum()<6: continue
            sat=p.max(-1)-p.min(-1); w=np.clip(sat/(o.max()-o.min()),0,1)[...,None]; b[...,:3]=np.clip(p+(rgb(to[k])-o)*w,0,255); n+=1; break
    o='%s/w/%s/out/symbols/%s/%s'%(looks.HERE,name,dpi,kind); os.makedirs(o,exist_ok=True); Image.fromarray(im.round().astype('uint8')).save(o+'/symbols.png',optimize=True); print(name,n,os.path.getsize(o+'/symbols.png'))
for n in sys.argv[1:] or looks.L:
    for z in ('hdpi','xhdpi'): go(n,z)
