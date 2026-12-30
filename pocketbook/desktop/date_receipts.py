"""Harder dates: printed the way real tills and card terminals do, at the top or bottom, next to other numbers, in dotty print.
Usage: DIR SEED FONTDIR (VT323, Share Tech Mono, Cutive Mono, Inconsolata as .ttf)"""
import random,json,sys,os,numpy as np,cv2,glob
from PIL import Image,ImageDraw,ImageFont
out=sys.argv[1];os.makedirs(out,exist_ok=True);S=int(sys.argv[2]) if len(sys.argv)>2 else 4;R=random.Random(S);N=np.random.default_rng(S)
F=sorted(glob.glob(sys.argv[3]+'/*.ttf'))+['/usr/share/fonts/truetype/liberation/LiberationMono-Regular.ttf']
S=["SAVE-ON-FOODS #955","REAL CANADIAN SUPERSTORE","CANADIAN TIRE #478","SHOPPERS DRUG MART","WALMART","TIM HORTONS #2211","PETRO-CANADA","COSTCO WHOLESALE","NORTHERN LIGHTS CAFE","DOLLARAMA","THE HOME DEPOT","BOOK & COMPANY"]
I="BREAD WW 675G,BANANAS,MILK 2% 4L,CHKN BREAST,EGGS LG 12,COFFEE,SHAMPOO,BATTERIES AA,USB CABLE,NOTEBOOK,TOWELS,SOAP,PASTA,APPLES GALA,CHEESE OLD,DOG TREATS".split(',')
m=lambda v:f"{v:,.2f}";truth={}
for i in range(48):
    y,mo,d=2026,R.choice([10,11,12]),R.randint(1,24);st=S[i%12];MN="JAN FEB MAR APR MAY JUN JUL AUG SEP OCT NOV DEC".split()
    hh,mi,se=R.randint(8,21),R.randint(0,59),R.randint(0,59);M3=MN[mo-1];h12=(hh-1)%12+1;ap='AM' if hh<12 else 'PM';tm=f"{hh:02}:{mi:02}:{se:02}";ts=f"{hh:02}:{mi:02}"
    ds=[f"{y}/{mo:02}/{d:02} {tm}",f"{y%100}/{mo:02}/{d:02} {tm}",f"{mo:02}/{d:02}/{y%100}   {ts}",f"DATE/TIME: {y}/{mo:02}/{d:02} {tm}",f"{d:02}{M3.title()}{y} {tm}",f"{M3.title()}{d:02}'{y%100} {h12:02}:{mi:02}{ap}",f"{mo:02}/{d:02}/{y}  {h12}:{mi:02}:{se:02} {ap}",f"{y%100}-{mo:02}-{d:02} {ts}",f"REF {R.randint(1000,9999)} {mo:02}/{d:02}/{y%100} {tm}",f"{M3.title()} {d}, {y} {h12}:{mi:02} {ap}",f"0{R.randint(100,999)} 03 0022 {R.randint(100,999)} {mo:02}/{d:02}/{y} {ts}",f"DATE {y}-{mo:02}-{d:02}",f"{y}{mo:02}{d:02} {ts}",f"DATE: {mo:02}/{d:02}/{y%100}  TIME: {ts}"][i%14]
    it=[(R.choice(I),round(R.uniform(1,60),2)) for _ in range(R.randint(2,9))];sub=round(sum(p for _,p in it),2);g=round(sub*.05,2);p7=round(sub*.07,2) if i%2 else 0;t=round(sub+g+p7,2);W=[34,40,44][i%3]
    r=lambda a,b:a.ljust(W-len(b))+b
    L=[st.center(W),["100 MAIN ST","HILLTOWN, BC"][i%2].center(W),"250-555-0142".center(W),"",*([ds] if i%2==0 else ["CASHIER 0412  REG 03"]),"-"*W]+[r(a,m(p)) for a,p in it]+["-"*W,r("SUBTOTAL",m(sub)),r("GST 5%",m(g))]+([r("PST 7%",m(p7))] if p7 else [])
    L+=[r(["TOTAL","TOTAL","Total Due","AMOUNT DUE"][i%4],["$",""][i%2]+m(t))]+[[r("VISA",m(t)),"CARD ************4417"],[r("CASH",m(np.ceil(t/20)*20)),r("CHANGE",m(np.ceil(t/20)*20-t))],[r("INTERAC",m(t)),"APPROVED"]][i%3]+[r("TOTAL SAVINGS",m(R.uniform(1,9)))]*(i%5==0)+([] if i%2==0 else ["","TERM "+str(R.randint(10000,99999))+" SEQ 0"+str(R.randint(100,999)),ds,"AUTH "+str(R.randint(100000,999999))])+["","THANK YOU".center(W),f"ITEMS SOLD {len(it)}"]
    fo=ImageFont.truetype(F[i%len(F)],34);cw=fo.getlength("0");im=Image.new('L',(int(cw*W)+110,90+44*len(L)),238);dr=ImageDraw.Draw(im);ink=R.choice([40,70,105])
    for k,x in enumerate(L):dr.text((55,40+44*k),x,font=fo,fill=ink)
    a=np.asarray(im).astype(np.float32);h,w=a.shape
    for _ in range(i%4):c=R.randint(0,h-1);a*=1-.18*np.exp(-((np.arange(h)-c)/7)**2)[:,None]
    H,Wd=max(1920,h+260),1440;k=min(1,(Wd-160)/w,(H-160)/h);ox,oy=(Wd-w*k)/2,(H-h*k)/2;j=lambda:R.uniform(-1,1)*[0,18,34][i%3]
    q=np.float32([[ox+j(),oy+j()],[ox+w*k+j(),oy+j()],[ox+w*k+j(),oy+h*k+j()],[ox+j(),oy+h*k+j()]]);an=np.deg2rad(R.uniform(-5,5));c=np.float32([Wd/2,H/2]);q=((q-c)@np.float32([[np.cos(an),np.sin(an)],[-np.sin(an),np.cos(an)]])+c).astype(np.float32)
    M=cv2.getPerspectiveTransform(np.float32([[0,0],[w,0],[w,h],[0,h]]),q);b=np.full((H,Wd),R.choice([50,95,130]),np.float32)+cv2.GaussianBlur(N.normal(0,60,(H,Wd)).astype(np.float32),(0,0),5)
    wp=cv2.warpPerspective(a,M,(Wd,H));mk=cv2.warpPerspective(np.ones_like(a),M,(Wd,H));b=b*(1-mk)+wp
    sh=np.linspace(1,R.uniform(.45,1),Wd)[None,:]*np.linspace(1,R.uniform(.6,1),H)[:,None];b*=sh
    b=cv2.GaussianBlur(b,(0,0),[.6,1.1,1.7][i//16])+N.normal(0,R.choice([3,7,11]),b.shape)
    cv2.imwrite(f'{out}/{i:02}.jpg',b.clip(0,255).astype(np.uint8),[1,85]);truth[f'{i:02}']=dict(total=int(round(t*100)),date=f"{y}-{mo:02}-{d:02}",store=st,sub=int(round(sub*100)))
json.dump(truth,open(out+'/truth.json','w'))
