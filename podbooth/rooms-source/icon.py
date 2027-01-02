from PIL import Image,ImageDraw,ImageFilter
b=Image.open('/root/pod/out/booth.png').convert('RGB')  # 960x1708
c=b.crop((286,236,762,712)).resize((1024,1024),3)
m=Image.new('L',(1024,1024),0);ImageDraw.Draw(m).rounded_rectangle((0,0,1023,1023),230,fill=255)
o=Image.new('RGBA',(1024,1024));o.paste(c,(0,0),m)
for d,s in dict(mdpi=48,hdpi=72,xhdpi=96,xxhdpi=144).items(): o.resize((s,s),3).save(f'/root/pb/res/mipmap-{d}/icon.png')
o.resize((512,512),3).save('/root/pod/out/icon.png')
