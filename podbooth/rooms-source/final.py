from PIL import Image,ImageDraw,ImageFont
k=['booth','machine-night','discover','library','show','desk'];c=['Home','Playing','Discover','My shows','A show','Sound'];w,h=720,1281
S=Image.new('RGB',(3*w+4*40,2*(h+90)+30),(20,10,6));d=ImageDraw.Draw(S);f=ImageFont.truetype('/tmp/td/s/tapedeck/assets/fonts/rubikb.ttf',38)
for i,(n,t) in enumerate(zip(k,c)):
    x=40+i%3*(w+40);y=78+i//3*(h+90);S.paste(Image.open(f'out/ui-{n}.png').convert('RGB').resize((w,h),3),(x,y));d.text((x+4,y-54),t,font=f,fill=(255,243,223))
S.save('out/podbooth-screens.png')
