# App icon in every size Android wants, drawn from the same shapes as the website icon
import os,sys
from PIL import Image,ImageDraw
def art(fg=True,mono=False):
    i=Image.new('RGBA',(1024,1024),(0,0,0,0));d=ImageDraw.Draw(i)
    w,y,r=('#ffffff','#ffc928','#d92b2f') if not mono else ('#ffffff',)*3
    d.rounded_rectangle((400,210,624,360),50,outline=y,width=44)
    if mono:
        d.rounded_rectangle((250,300,774,760),70,fill=w);d.rectangle((250,470,774,520),fill=(0,0,0,0));d.rounded_rectangle((452,440,572,560),26,fill=w)
    else:
        d.rounded_rectangle((250,300,774,760),70,fill=w);d.rectangle((250,470,774,520),fill=r);d.rounded_rectangle((452,440,572,560),26,fill=y)
    return i
def place(a,size,scale):
    n=round(size*scale);c=Image.new('RGBA',(size,size),(0,0,0,0));b=a.crop((0,-27,1024,997)).resize((n,n),Image.LANCZOS);c.alpha_composite(b,((size-n)//2,(size-n)//2));return c
def write(res):
    for q,m in{'mdpi':1,'hdpi':1.5,'xhdpi':2,'xxhdpi':3,'xxxhdpi':4}.items():
        p=f'{res}/mipmap-{q}';os.makedirs(p,exist_ok=True);s=round(48*m)*4
        for name,round_ in(('ic_launcher',0),('ic_launcher_round',1)):
            b=Image.new('RGBA',(s,s),(0,0,0,0));d=ImageDraw.Draw(b);(d.ellipse if round_ else lambda x,fill:d.rounded_rectangle(x,s*.2,fill=fill))((0,0,s-1,s-1),fill='#2447f0');b.alpha_composite(place(art(),s,1.0));b.resize((s//4,s//4),Image.LANCZOS).save(f'{p}/{name}.png',optimize=True)
        n=round(108*m);place(art(),n*4,.8).resize((n,n),Image.LANCZOS).save(f'{p}/ic_launcher_foreground.png',optimize=True);place(art(mono=True),n*4,.8).resize((n,n),Image.LANCZOS).save(f'{p}/ic_launcher_mono.png',optimize=True)
    p=f'{res}/mipmap-anydpi-v26';os.makedirs(p,exist_ok=True)
    for f in('ic_launcher','ic_launcher_round'):open(f'{p}/{f}.xml','w').write('<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n    <background android:drawable="@color/ic_launcher_background" />\n    <foreground android:drawable="@mipmap/ic_launcher_foreground" />\n    <monochrome android:drawable="@mipmap/ic_launcher_mono" />\n</adaptive-icon>\n')
if __name__=='__main__':write(sys.argv[1])
