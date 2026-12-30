P=com/t9tools/pocketbook; rm -rf out/cls out/shots; mkdir -p out/cls out/shots; javac -nowarn --release 8 -d out/cls core/$P/*.java desktop/*.java 2>&1 | grep -A2 "error"
java -cp out/cls com.t9tools.pocketbook.Checks 2>&1 | grep -v Picked | sort | uniq -c | sort -rn | head -20; java $1 -cp out/cls com.t9tools.pocketbook.Shots out/shots 2>&1 | grep -v Picked | sort | uniq -c | head
python3 - <<'P'
from PIL import Image;import glob
for z,n,c in((480,9,9),(240,26,9)):
    f=sorted(glob.glob(f'out/shots/{z}_*'))
    for k in range(0,len(f),n):
        ims=[Image.open(x) for x in f[k:k+n]]; w,h=ims[0].size; s=.7 if z==480 else 1; w,h=int(w*s),int(h*s); r=-(-len(ims)//5) if z==480 else -(-len(ims)//7); c=5 if z==480 else 7; M=Image.new('RGB',((w+8)*c,(h+8)*r),'#888')
        for i,m in enumerate(ims):M.paste(m.resize((w,h),1),((i%c)*(w+8),(i//c)*(h+8)))
        M.save(f'out/s{z}_{k//n}.png')
P
