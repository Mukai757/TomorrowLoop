"""Original title lettering, celestial panorama, railway models and art for the timetable."""
from pathlib import Path
import sys,os,shutil
HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[2]
sys.path.insert(0,str(ROOT/'mod/tools/observatory'))
from iconlib import *
from sky import Pen,sky,unit,rgba
import numpy as np
from PIL import ImageFont
TITLE=HERE/'overrides/kubejs/assets/minecraft/textures/gui/title'
DOCS=ROOT/'pack/docs'
ART=HERE/'src/main/resources/assets/utline'
GUI=ART/'textures/gui'
def createfont(size):
    return ImageFont.truetype(os.environ.get('UT_TITLE_FONT','C:/Windows/Fonts/simkai.ttf'),size)
def star(p,x,y,r,pal=(s,g)):
    m,h=pal
    for i in range(8):
        def pt(k,f):return (x+r*f*sin(pi*k/4),y-r*f*cos(pi*k/4))
        size=1 if i%2==0 else .72
        p.fill(m[4] if i%2==0 else h[3],pt(i,size),pt(i-.5,.25),(x,y))
        p.fill(m[2] if i%2==0 else h[5],pt(i,size),pt(i+.5,.25),(x,y))
    p.rh(x,y,r*.13,r*.24,m[6])
def seal(p,cx,cy,r):
    p.circ(cx,cy,r*.83,n[1]);p.circ(cx,cy,r*.77,n[0])
    for radius,c,z in [(.90,g[2],.9),(.82,g[4],2.1),(.71,s[3],1.1),(.67,b[2],.6)]:
        p.circ(cx,cy,r*radius,c,z*r/70)
    for j in range(48):
        angle=tau*j/48
        def point(f):return(cx+r*f*cos(angle),cy+r*f*sin(angle))
        p.stroke(g[5] if j%4==0 else s[3],r*.013,point(.80),point(.67 if j%4==0 else .735))
    for angle,pal in [(-.36,g),(.56,s)]:
        p.stroke(pal[4],r*.024,*[(cx+r*1.23*cos(t)*cos(angle)-r*.31*sin(t)*sin(angle),
             cy+r*.31*sin(t)*cos(angle)+r*1.23*cos(t)*sin(angle)) for t in np.linspace(0,tau,129)])
    star(p,cx,cy,r*.68,(a,s))
    p.rh(cx,cy,r*.246,r*1.02,g[5]);p.rh(cx,cy,r*.22,r*.92,a[2])
    p.fill(a[4],(cx,cy-r*.92),(cx-r*.22,cy),(cx,cy+r*.80))
    p.fill(s[5],(cx,cy-r*.92),(cx,cy),(cx+r*.22,cy))
    p.fill(b[2],(cx,cy+r*.92),(cx,cy),(cx+r*.22,cy))
    p.star(cx,cy,r*.51,W,4,.16)
    for xx,yy in [(.63,-.62),(-.72,.44)]:p.star(cx+xx*r,cy+yy*r,r*.16,g[5])
def lettering():
    # Every stroke of the typeset logotype is illustrated at 4x, then rasterised once.
    p=Pen(1024,176,4)
    for side in (-1,1):
        def pt(x,y):return (512+side*x,88+y)
        for y,w in [(0,1.8),(7,.9)]:
            p.stroke(g[3],w,pt(66,y),pt(477,y))
        p.fill(s[4],pt(396,0),pt(421,-11),pt(488,0),pt(421,11))
        p.fill(g[5],pt(397,0),pt(424,-7),pt(486,0))
        for x in (414,450,472,496):p.rh(*pt(x,0),6,9,g[4]);p.rh(*pt(x,0),3,5,n[2])
        p.bezier(g[5],1.2,pt(68,46),pt(186,101),pt(311,32),pt(458,85))
        p.bezier(s[3],1.2,pt(84,-30),pt(178,-89),pt(366,-39),pt(407,-83))
        for x,y,rad in [(96,-45,9),(90,57,11),(256,61,7),(355,-50,10),(466,77,8),(46,-69,7),(22,70,6)]:
            p.star(*pt(x,y),rad,g[4])
    mask=Image.new('L',p.img.size)
    md=ImageDraw.Draw(mask)
    for j,char in enumerate('时空深渊'):
        face=createfont(4*(148 if j in [0,3] else 145))
        xx,yy=[174,332,692,848][j],(82 if j in [0,3] else 91)
        bb=md.textbbox((0,0),char,font=face)
        x,y=round(xx*4-(bb[2]+bb[0])/2),round(yy*4-(bb[3]+bb[1])/2)
        p.d.text((x+7,y+13),char,font=face,fill=n[0],stroke_width=21,stroke_fill=n[0])
        p.d.text((x,y),char,font=face,fill=s[5],stroke_width=16,stroke_fill=g[3])
        p.d.text((x,y),char,font=face,fill=s[5],stroke_width=12,stroke_fill=n[0])
        md.text((x,y),char,font=face,fill=255,stroke_width=5,stroke_fill=255)
    paint=Image.new('RGBA',p.img.size);brush=ImageDraw.Draw(paint)
    levels=[(0,(255,240,194)),(.23,(255,255,250)),(.48,(240,248,255)),(.54,(168,203,241)),(.71,(210,238,255)),(1,(132,154,234))]
    for yy in range(p.img.height):
        f=yy/p.img.height
        color=tuple(round(np.interp(f,[x[0] for x in levels],[x[1][i] for x in levels])) for i in range(3))
        brush.line((0,yy,p.img.width,yy),fill=color)
    p.img.paste(paint,mask=mask)
    seal(p,512,88,83)
    for x,y in [(127,45),(369,80),(720,51),(893,62),(425,87),(586,117)]:
        p.star(x,y,12,a[5]);p.star(x,y,6,W)
    logo=p.done(4)
    logo.save(TITLE/'minecraft.png')
    p.star(460,39,16,g[4])
    p.done(4).save(TITLE/'minceraft.png')
    bnr=Pen(512,56,4)
    for side in (-1,1):
        bnr.stroke(g[4],1.4,(256+side*133,29),(256+side*245,29))
        for dx in (147,181,217):
            bnr.rh(256+side*dx,29,8,6,g[3]);bnr.rh(256+side*dx,29,4,3,n[1])
        bnr.star(256+side*244,29,11,s[4])
    face=createfont(4*46)
    for j,ch in enumerate('明日环线'):
        bb=bnr.d.textbbox((0,0),ch,font=face)
        xx=round((256+60*(j-1.5))*4-(bb[2]+bb[0])/2);yy=round(28*4-(bb[3]+bb[1])/2)
        bnr.d.text((xx,yy),ch,font=face,fill=g[5],stroke_width=11,stroke_fill=n[0])
        bnr.d.text((xx,yy),ch,font=face,fill=g[5],stroke_width=3,stroke_fill=g[4])
    banner=bnr.done(4);banner.save(TITLE/'edition.png')
    lockup=Image.new('RGBA',(1024,244))
    lockup.alpha_composite(logo)
    lockup.alpha_composite(banner,(256,185))
    lockup.save(DOCS/'utline-mark.png')
    lockup.save(GUI/'mark.png')
    # Standalone mod and launcher variants of the crystal device.
    for kind,target in [(0,RES.parent/'icon.png'),(1,DOCS/'utline.png')]:
        p=Pen(128,128,4,n[0])
        p.circ(64,64,71,b[1]);p.circ(64,64,62,n[1])
        for i in range(4):
            x=9+i%2*110;y=9+i//2*110
            p.star(x,y,8,g[4])
        seal(p,64,62,51)
        if kind:
            p.stroke(g[5],1.2,(19,105),(109,105))
            for x in range(27,104,15):p.rh(x,105,4,5,g[4])
        p.done(4).save(target)
    shutil.copyfile(DOCS/'observatory.png',GUI/'observatory.png')
    shutil.copyfile(DOCS/'observatory.png',DOCS/'utline-cover.png')
    for f in ('mark','observatory'):
        save_json(GUI/(f+'.png.mcmeta'),{'texture':{'clamp':True,'blur':True}})
def panorama():
    # A seamless vault for the loading fade, and for launchers without the railway GUI.
    y,x=np.mgrid[:1024,:1024].astype('f')
    x=(x+.5)/512-1.;y=(y+.5)/512-1.
    u=np.ones_like(x)
    raw=np.asarray(sky(3328,1536,612126)).astype('f')
    field=raw[:,:3072].copy()
    t=np.linspace(0,1,256,dtype='f')[None,:,None];t=t*t*(3-2*t)
    field[:,:256]=raw[:,3072:]*(1-t)+field[:,:256]*t
    for j,(i,k,l0) in enumerate([(x,y,u),(u,y,-x),(-x,y,-u),(-u,y,x),(x,-u,y),(x,u,-y)]):
        dx=(np.floor(1536+3072/tau*np.arctan2(i,l0)).astype(int)%3072)
        dy=np.clip(np.floor(768+3072/tau*np.arctan2(k,np.hypot(i,l0))).astype(int),0,1535)
        intensity=unit((1.-dy/888)*5)[...,None]*.66
        col=np.array([8,15,36],dtype='f')*(1-intensity)+field[dy,dx]*intensity
        rgba(col).save(TITLE/'background'/('panorama_'+str(j)+'.png'))
    rgba(field[290:878,896:2176]).save(DOCS/'utline-panorama.png')
if __name__=='__main__':
    lettering()
    if '--all' in sys.argv:panorama()
