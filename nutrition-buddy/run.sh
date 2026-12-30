P=com/t9tools/nutrition; rm -rf out/cls/* out/shots; mkdir -p out/shots; javac -nowarn --release 8 -cp libs/zxing-core.jar -d out/cls core/$P/*.java desktop/*.java 2>&1 | grep -E -A2 "error"
[ -f desktop/Checks.java ] && java -cp out/cls:libs/zxing-core.jar com.t9tools.nutrition.Checks 2>&1 | grep -v Picked | sort | uniq -c | sort -rn | head -20; java -cp out/cls:libs/zxing-core.jar com.t9tools.nutrition.Shots out/shots 2>&1 | grep -v Picked | sort | uniq -c | head
python3 - <<'E'
from PIL import Image;import glob
for z,n,c in((480,10,5),(240,20,7)):
    f=[x for x in sorted(glob.glob(f'out/shots/{z}_*')) if '_k' in x]
    for k in range(0,len(f),n):
        ims=[Image.open(x) for x in f[k:k+n]]; w,h=ims[0].size; r=-(-len(ims)//c); M=Image.new('RGB',((w+8)*c,(h+8)*r),'#888')
        for i,m in enumerate(ims):M.paste(m,((i%c)*(w+8),(i//c)*(h+8)))
        M.save(f'out/s{z}_{k//n}.png')
E
