P=com/t9tools/sidekick; rm -rf out/cls/* out/shots; mkdir -p out/shots; javac -nowarn --release 8 -d out/cls core/$P/*.java desktop/*.java 2>&1 | grep -E -A2 "error"; java -cp out/cls com.t9tools.sidekick.Checks 2>&1 | grep -v Picked | sort | uniq -c | sort -rn | head -30; java -cp out/cls com.t9tools.sidekick.Shots out/shots 2>&1 | grep -v Picked | sort | uniq -c | head
python3 - <<'PY'
from PIL import Image;import glob
for z,c,n in((480,6,12),(240,8,40)):
    f=sorted(glob.glob(f'out/shots/{z}_*'))
    for k in range(0,len(f),n):
        ims=[Image.open(x) for x in f[k:k+n]]; w,h=ims[0].size; M=Image.new('RGB',((w+8)*c,(h+8)*-(-len(ims)//c)),'#888')
        for i,m in enumerate(ims):M.paste(m,((i%c)*(w+8),(i//c)*(h+8)))
        M.save(f'out/s{z}_{k//n}.png')
PY
