from PIL import Image,ImageDraw,ImageFilter
N=1728
def blob(im,x,y,r,c):
    l=Image.new('RGBA',(N,N),c[:3]+(0,)); ImageDraw.Draw(l).ellipse((x-r,y-r,x+r,y+r),fill=c)
    im.alpha_composite(l.filter(ImageFilter.GaussianBlur(r*0.5)))
bg=Image.new('RGBA',(N,N),(20,18,24,255))
blob(bg,400,400,620,(120,86,210,255)); blob(bg,1350,1250,650,(60,40,120,230)); blob(bg,1350,350,380,(208,188,255,150))
fg=Image.new('RGBA',(N,N),(0,0,0,0))
def layer(f):
    l=Image.new('RGBA',(N,N),(0,0,0,0)); f(ImageDraw.Draw(l)); fg.alpha_composite(l)
c=N//2
def pane(d):
    d.rounded_rectangle((c-430,c-430,c+430,c+430),190,fill=(255,255,255,40),outline=(255,255,255,170),width=14)
layer(pane)
for y in range(3):
    for x in range(3):
        px,py=c+(x-1)*220,c+(y-1)*220
        a=255 if (x,y) in ((0,0),(1,1),(2,1),(1,2)) else 70
        layer(lambda d:d.rounded_rectangle((px-80,py-80,px+80,py+80),40,fill=(255,255,255,a)))
for n,i in (('ic_bg',bg),('ic_fg',fg)): i.resize((432,432),Image.LANCZOS).save(f'res/drawable-nodpi/{n}.png')
p=bg.copy(); p.alpha_composite(fg); p.crop((288,288,1440,1440)).resize((512,512),Image.LANCZOS).save('icon_preview.png')
