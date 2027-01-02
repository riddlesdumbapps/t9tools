import sys;from PIL import Image
k=sys.argv[2:];S=Image.new('RGB',(490*3,864*((len(k)+2)//3)))
for i,n in enumerate(k): S.paste(Image.open(f'out/ui-{n}.png').convert('RGB').resize((480,854),3),(i%3*490,i//3*864))
S.save(sys.argv[1])
