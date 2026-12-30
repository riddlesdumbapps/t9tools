P=com/t9tools/todo; javac -nowarn --release 8 -d out/cls core/$P/*.java desktop/*.java 2>&1 | grep -E -A2 "error"; java -cp out/cls com.t9tools.todo.Icon 2>/dev/null; java -cp out/cls com.t9tools.todo.Checks 2>&1 | grep -v Picked | sort | uniq -c | sort -rn | head -20; java -cp out/cls com.t9tools.todo.Shots out/shots 2>&1 | grep -v Picked | head -40
python3 - <<'E'
from PIL import Image;import glob
for z,c in((480,5),(240,7)):
    ims=[Image.open(f) for f in sorted(glob.glob(f'out/shots/{z}_*'))]; w,h=ims[0].size; r=-(-len(ims)//c)
    M=Image.new('RGB',((w+8)*c,(h+8)*r),'#888')
    for i,m in enumerate(ims):M.paste(m,((i%c)*(w+8),(i//c)*(h+8)))
    M.save(f'out/s{z}.png')
E
