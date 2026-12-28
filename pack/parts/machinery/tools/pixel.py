"""Original 32px cut jewels and architectural tiles for the Seven Observatories.

Generate artwork only with Python 3.11+ and Pillow. Every pixel is drawn from
blank sheets. The lunar stone tools are shared with the standalone mod.
"""
from __future__ import annotations
import math
import sys
from pathlib import Path

from model import ROOT, STAGES, BLOCKS, TEXTURE, dump

LUNAR=ROOT.parents[2]/'mod/tools/lunarblocks'
sys.path.insert(0,str(LUNAR))
from ink import (Sheet, Image, BLUE, AMETHYST, EMBER, GLD, MARBLE, STONE, K,
                 INK, DEEP, REEF, DUSK, FROST, VEIL, CLOUD, SILVER, MOON, MILK,
                 BRONZE, HONEY, GOLD, GOLDHI, PALE, SEA, ICE, WATER, ELECTRIC,
                 VINE, MIST, LILAC, MAUVE, ROSE, FLARE, TAU,
                 mix, slab, rim, arcpts, point, circular, octagon)
sys.path.pop(0)
SIZE=32
MINT=[DEEP,'#124357','#167570','#20cda7','#8dfbd5','#ccffe9',FLARE]
RAIN=[DEEP,'#163967','#246f9a','#32d3ea','#89f3ff','#d5fdff',FLARE]
ROUGE=[DEEP,'#492257','#80347f','#c4419d','#f57bc4','#ffcdde','#fff3fc']
SUN=[INK,'#695240','#bb7c46','#f4b552','#ffdb8b','#fff2bd',MILK]
COPPER=[INK,'#563448','#9d4c39','#e6804d','#ffb86e','#ffe1a4',MILK]
TWILIGHT=[VINE,MIST,LILAC,MAUVE,'#e4dcff',SILVER,MOON]
GEMS=dict(rain=RAIN,tide=COPPER,loom=MINT,archive=AMETHYST,binary=SUN,horizon=ROUGE,meridian=BLUE)
SYMBOLS=('rain','tide','loom','archive','binary','horizon','meridian')


def loop(q,x,y,rx,ry,slope,p=GLD,w=1,a=0,b=1):
    """Elliptical orbital band. Split into back and front if a lens intervenes."""
    n=round(56*(b-a))
    points=[(x+rx*math.cos(t)+slope*ry*math.sin(t),
             y+ry*math.sin(t)-slope*rx*math.cos(t))for i in range(n+1)
            for t in ((a+(b-a)*i/n)*TAU,)]
    q.l(points,p[0],w+2)
    q.l(points,p[2],w)
    for u,v,c in [(0,.31,3),(.3,.52,-2),(.52,.67,3),(.67,.8,2),(.8,.98,-2)]:
        left,right=max(0,round((u-a)*56)),min(n,round((v-a)*56))
        if left<right:q.l(points[left:right+1],p[c],w)


def edged(q):
    """One-pixel outline preserves interior holes and clear inventory silhouettes."""
    img=q.img
    out=Image.new('RGBA',(SIZE,SIZE))
    for x,y in ((0,-1),(0,1),(-1,0),(1,0)):
        out.paste(K,(x,y,x+SIZE,y+SIZE),img)
    out.alpha_composite(img)
    return out


def gem(q,x,y,p):
    q.diamond(x,y,3,4,p[2],K)
    q.diamond(x,y,2,3,p[4])
    q.l([(x-1,y-1),(x,y-2)],p[6])


def ingot(q,p,cosmic=False):
    # Long bevels produce a sloped cast surface, visible lugs and a stamped seal.
    q.poly([(2,17),(8,10),(23,4),(29,7),(29,14),(23,20),(8,27),(2,24)],p[1],K)
    q.poly([(8,21),(24,14),(24,19),(8,26)],p[2])
    q.poly([(2,17),(8,21),(8,26),(2,23)],p[2])
    q.poly([(3,17),(8,11),(23,4),(29,7),(23,14),(8,21)],p[3],p[4])
    q.poly([(4,17),(9,11),(23,5),(27,7),(22,12),(8,19)],p[4])
    q.poly([(6,16),(9,11),(23,5),(25,6)],p[5])
    q.l([(2,18),(8,21),(23,14)],p[5])
    q.l([(9,25),(9,22),(22,16)],p[3])
    q.l([(24,14),(28,9)],p[3])
    if cosmic:
        q.poly([(3,17),(9,12),(23,6),(27,8),(22,13),(8,19)],VINE)
        q.poly([(3,17),(11,12),(26,7),(21,12),(10,17)],INK)
        q.l([(6,17),(10,15),(19,12),(23,10)],ROUGE[4])
        q.l([(11,19),(12,22),(15,22),(23,18)],LILAC)
        q.star(15,13,5,5,ROUGE)
        for x,y in ((9,13),(21,10),(11,23),(26,6),(24,5),(15,17)):
            q.dot(x,y,MOON)
        q.star(23,7,3,4,AMETHYST,4)
    else:
        for x,y in ((7,13),(21,6)):
            q.l([(x,y),(x+4,y+3),(x+4,y+9)],p[1])
            q.l([(x+1,y),(x+5,y+3),(x+5,y+8)],p[5])
            q.l([(x+2,y),(x+6,y+3),(x+6,y+8)],p[2])
        q.diamond(16,11,4,2,p[2],p[1])
        q.l([(13,11),(15,11),(17,10),(18,10)],p[6])
        q.star(10,11,2,4,SUN,4)


def still_item(key,glow):
    q=Sheet(SIZE)
    if key=='dew_salt':
        # A geode of translucent crystals in a six-pointed salt rosette.
        for x,y,w,h,p in [(18,11,6,9,RAIN),(9,15,5,8,BLUE),
                          (23,19,5,6,BLUE),(14,19,7,8,RAIN),
                          (6,22,4,4,RAIN),(20,24,5,5,AMETHYST)]:
            q.jewel(x,y,w,h,p)
        for x,y in ((11,14),(26,9),(5,6),(7,23),(21,21)):
            q.star(x,y,2,3,RAIN,4)
        q.dot(24,26,SILVER)
        q.dot(10,27,ICE)
    elif key=='hourglass':
        # Two plates of ice glass with an hourglass-shaped negative etching.
        q.poly([(3,14),(17,3),(29,12),(29,17),(15,29),(3,19)],WATER,DEEP)
        q.poly([(4,14),(17,4),(28,12),(15,24)],RAIN[2],RAIN[4])
        q.l([(5,18),(15,26),(27,16)],RAIN[3])
        q.l([(3,15),(15,24),(28,13)],MILK)
        q.l([(6,14),(17,6),(25,12),(15,21),(6,14)],ICE)
        q.poly([(9,13),(15,15),(18,17),(14,19)],RAIN[4])
        q.poly([(13,11),(16,9),(22,13),(15,14)],RAIN[4])
        q.poly([(10,12),(18,9),(16,14),(20,15),(13,18),(15,14)],WATER)
        q.l([(10,12),(18,9)],PALE)
        q.l([(13,18),(20,15)],PALE)
        q.l([(13,12),(16,11),(15,13),(15,14)],SUN[4])
        q.l([(15,16),(17,15)],SUN[5])
        q.star(8,9,3,4,RAIN,4)
        q.star(23,19,2,3,RAIN,4)
    elif key=='tide_brass':
        ingot(q,COPPER)
    elif key=='anchor_ring':
        q.ring(16,16,12,K,w=6)
        q.ring(16,16,11,COPPER[2],w=4)
        q.ring(16,16,11,COPPER[4])
        q.ring(16,16,9,COPPER[3])
        q.arc(16,16,10,.7,1.12,PALE)
        q.arc(16,16,9,.72,.94,COPPER[5])
        q.l([(16,8),(16,21)],GOLD,2)
        q.l([(10,16),(12,19),(16,21),(20,19),(22,16)],GOLD,2)
        q.l([(12,12),(20,12)],PALE)
        q.l([(10,16),(11,16),(11,18),(16,21),(21,18),(21,16)],PALE)
        for x,y in ((5,16),(27,16),(16,27),(16,5)):gem(q,x,y,BLUE if x==16 else SUN)
    elif key=='phase_shuttle':
        q.poly([(2,27),(5,17),(10,12),(21,5),(29,2),(26,11),(15,23),(8,27)],DUSK,SILVER)
        q.poly([(2,27),(5,18),(11,12),(24,5),(29,2),(23,9),(11,18)],MOON)
        q.poly([(3,27),(11,19),(19,15),(27,6),(24,12),(14,23)],FROST)
        q.poly([(6,23),(10,14),(25,6),(19,15),(11,23)],MINT[1],K)
        q.poly([(8,22),(13,15),(23,8),(19,14),(13,20)],MINT[3])
        q.l([(7,24),(10,18),(19,12),(24,7)],MINT[5])
        q.l([(6,15),(14,23)],BRONZE,2)
        q.l([(6,15),(14,23)],GOLDHI)
        q.l([(18,7),(23,12)],GOLDHI)
        q.l([(13,17),(16,19),(20,24),(25,24),(29,20)],MINT[4])
        q.star(24,24,2,3,MINT,4)
    elif key=='phase_fiber':
        for y in [24,7]:
            q.chamfer(6,y-2,24,y+2,2,DUSK,K)
            q.l([(8,y),(22,y)],CLOUD)
            q.l([(7,y-1),(23,y-1)],MOON)
            q.chamfer(11,y-4,19,y+4,1,INK)
            q.rect(12,y-3,18,y+3,HONEY)
            q.rect(13,y-3,15,y+3,GOLDHI)
        q.chamfer(8,7,22,24,2,MINT[2],K)
        for y in range(9,24,3):
            q.l([(9,y),(10,y-1),(20,y-1),(21,y)],MINT[4])
            q.l([(9,y+1),(20,y+1)],MINT[3])
            q.l([(12,y-1),(16,y-1)],MINT[5])
        q.l([(9,8),(19,21),(24,22),(28,17),(27,12),(24,9)],MINT[1],2)
        q.l([(10,8),(20,21),(24,21),(27,17),(26,12)],MINT[5])
        q.star(25,10,3,4,MINT,4)
        q.l([(6,21),(4,19),(3,14),(5,11)],MINT[3])

    elif key=='punched_tape':
        # A folded strip of address paper with two staggered channels.
        q.poly([(2,24),(10,14),(13,7),(24,4),(27,6),(27,15),(24,19),(18,18),(16,24),(6,28)],VINE,K)
        q.poly([(17,7),(26,5),(26,15),(23,18),(16,16)],MIST)
        q.poly([(20,11),(24,10),(24,15),(22,16),(20,15)],AMETHYST[1])
        q.poly([(2,24),(7,17),(10,8),(13,5),(25,4),(21,7),(15,22),(10,26)],LILAC)
        q.poly([(2,23),(7,15),(10,7),(12,5),(25,4),(21,7),(14,21),(10,24)],MOON)
        q.l([(2,23),(11,22),(14,20),(21,7)],MAUVE)
        q.l([(6,21),(11,7),(14,5),(22,4)],PALE)
        q.l([(11,20),(15,12),(20,6)],FROST)
        for x,y in ((12,7),(16,7),(15,10),(10,11),(13,14),(8,16),(7,19),(11,18)):
            q.rect(x,y,x+1,y+1,INK)
        q.l([(18,10),(23,9),(27,10)],GOLDHI)
        q.star(21,20,2,3,AMETHYST,4)
    elif key=='memory_matrix':
        for y in (14,10):
            q.poly([(3,y),(14,y-7),(28,y),(28,y+7),(17,y+14),(3,y+8)],VINE,K)
            q.poly([(4,y+1),(15,y+7),(15,y+12),(4,y+7)],MIST)
            q.poly([(17,y+7),(27,y+1),(27,y+6),(17,y+12)],INK)
            q.l([(4,y+6),(16,y+12),(27,y+6)],LILAC)
            for i in (0,1,2):
                x=i*4
                q.l([(5+x,y+3+x*.5),(5+x,y+5+x*.5)],ELECTRIC)
                q.dot(19+x,y+10-x*.5,GOLDHI)
        q.poly([(3,10),(14,3),(28,10),(16,18)],FROST,INK)
        q.poly([(5,10),(14,4),(26,10),(16,16)],VINE,SILVER)
        q.diamond(15,10,7,4,DEEP,LILAC)
        q.l([(7,8),(11,10),(15,7),(20,10),(23,8)],GOLDHI)
        q.jewel(15,10,4,4,AMETHYST)
        q.star(20,11,3,3,AMETHYST,4)
    elif key=='splitter':
        q.poly([(2,23),(14,3),(28,20),(19,27)],VINE,K)
        q.poly([(2,23),(14,3),(18,25)],RAIN[3],RAIN[5])
        q.poly([(5,20),(14,5),(10,21)],RAIN[4])
        q.poly([(14,3),(27,19),(19,26)],LILAC,MAUVE)
        q.poly([(14,3),(22,16),(20,22)],MIST)
        q.l([(5,22),(18,25),(26,20)],MOON)
        q.l([(2,14),(12,15),(14,14)],MOON,2)
        q.l([(12,15),(28,7)],SUN[5])
        q.l([(12,15),(29,11)],SUN[4])
        q.l([(12,15),(28,15)],ROSE)
        q.star(13,15,4,5,SUN)
    elif key=='parallax_lens':
        loop(q,15,16,14,5,-.6,GLD,1,.5,1)
        q.ring(15,16,11,K,INK,w=2)
        q.ring(15,16,10,GOLD,w=2)
        q.arc(15,16,10,.64,1.07,PALE)
        q.ring(15,16,8,MIST,VINE)
        q.arc(15,16,7,.7,1.14,AMETHYST[4],2)
        q.arc(15,16,7,.23,.55,RAIN[3],2)
        q.glow(13,14,7,GOLD,.5)
        q.star(12,14,6,6,SUN)
        q.star(19,19,5,6,AMETHYST)
        loop(q,15,16,14,5,-.6,GLD,1,0,.5)
        q.star(24,6,2,3,AMETHYST,4)
        q.star(6,25,2,3,SUN,4)
    elif key=='event_ingot':
        ingot(q,ROUGE,True)
    elif key=='horizon_core':
        q.ring(16,15,12,VINE,DEEP)
        for r,tone in ((11,ROUGE[2]),(10,ROUGE[3]),(9,ROUGE[4]),(8,ROUGE[5])):
            q.arc(16,15,r,.69,1.32,tone)
            q.arc(16,15,r,.27,.79,AMETHYST[r-6])
        q.circle(16,15,6,K)
        loop(q,16,15,14,3,.28,ROUGE,1,.01,.47)
        q.l([(2,19),(9,17),(15,16),(20,15),(29,11)],PALE)
        q.l([(3,20),(15,18),(22,16)],ROUGE[4])
        q.star(23,10,3,4,ROUGE,4)
        q.star(8,21,2,3,AMETHYST,4)
        q.dot(11,3,MAUVE)
        q.dot(20,27,GOLDHI)
    elif key=='solstice':
        loop(q,15,18,12,5,0,GLD,1,.5,1)
        q.l([(5,13),(9,19),(15,23),(21,19),(25,13)],BRONZE,3)
        q.l([(5,13),(9,19),(15,23),(21,19),(25,13)],PALE)
        q.poly([(15,2),(20,11),(18,22),(15,29),(12,22),(10,11)],INK,GOLD)
        q.poly([(15,4),(18,11),(15,26)],GOLDHI)
        q.poly([(15,4),(12,11),(15,26)],BLUE[4])
        q.l([(15,5),(15,21)],MOON)
        q.l([(7,16),(9,20),(15,24),(21,20),(23,16)],GOLDHI)
        loop(q,15,18,12,5,0,GLD,1,0,.5)
        q.star(15,11,7,7,SUN)
        for x in (4,26):
            q.star(x,10,2,3,BLUE,4)
    elif key=='meridian_heart':
        q.ring(15,15,12,BRONZE,INK,w=2)
        q.ring(15,15,11,GOLDHI)
        q.ring(15,15,9,DUSK,DEEP)
        q.rays(15,15,10,8,12,GOLD)
        for slope,p in ((.62,GLD),(-.62,AMETHYST)):
            loop(q,15,15,14,5,slope,p,1,.5,1)
        q.jewel(15,15,7,13,BLUE)
        for slope,p in ((.62,GLD),(-.62,AMETHYST)):
            loop(q,15,15,14,5,slope,p,1,0,.5)
        q.glow(15,15,10,ICE,.15+.42*glow)
        q.star(15,15,7,10,SUN)
        for a in (0,.5):
            x,y=point(15,15,12,a+.15)
            q.star(x,y,2+glow,2+glow,BLUE,4)
        q.star(15,14,3,3,BLUE,4)
    else:raise KeyError(key)
    return edged(q)


def corner(q,gold=False):
    for x in (0,31):
        for y in (0,31):
            h=1 if not x else -1
            v=1 if not y else -1
            q.poly([(x,y),(x+h*7,y),(x,y+v*7)],FROST if not gold else HONEY)
            q.l([(x+h*5,y+v),(x+h,y+v),(x+h,y+v*5)],MOON if not gold else GOLDHI)
            q.dot(x+h*2,y+v*2,GOLDHI if not gold else MILK)
            q.l([(x+h*7,y+v),(x+h,y+v*7)],INK)


def footing(q,light=True):
    p=(MOON,CLOUD,VEIL,DUSK) if light else (FROST,DUSK,REEF,DEEP)
    for k in (0,1):
        q.l([(k,31-k),(k,k),(31-k,k)],p[k])
        q.l([(k,31-k),(31-k,31-k),(31-k,k)],p[-1-k])


def trim(q,d,c,z=None):
    ring=octagon(d,d,31-d,31-d,z if z else max(1,7-d))
    q.l(ring+ring[:1],c)


def architecture(key):
    if key=='casing':
        # Large flat lapis panels make the porcelain and warm wires legible at a distance.
        q=slab(style='noct')
        footing(q,False)
        for d,tone in [(1,'#6385b2'),(2,'#354d71'),(3,INK),(4,'#334b72')]:trim(q,d,tone)
        for y in (13,18):
            q.l([(7,y),(12,y-1),(19,y+1),(24,y)],'#26395e')
        for x in (0,31):
            for y in (0,31):
                dx=1 if x==0 else -1
                dy=1 if y==0 else -1
                q.l([(x+dx,y+5*dy),(x+dx*5,y+dy)],GOLD)
                q.dot(x+dx*2,y+dy*2,GOLDHI)
    elif key=='porcelain':
        q=slab(style='luna')
        footing(q)
        trim(q,2,'#c0d2ec')
        trim(q,3,MILK)
        for x,y,h,v in ((0,0,1,1),(31,0,-1,1),(0,31,1,-1),(31,31,-1,-1)):
            q.l([(x+7*h,y+2*v),(x+2*h,y+7*v)],VEIL)
            q.l([(x+7*h,y+3*v),(x+3*h,y+7*v)],GOLDHI)
            q.dot(x+2*h,y+2*v,GOLD)
        q.diamond(16,16,3,4,None,'#c4d1e9')
        q.diamond(16,15,3,4,None,'#f4f9ff')
    elif key=='conductor':
        # Porcelain braids with a narrow copper core and silver-grey fluting.
        q=slab(style='luna')
        for edge in (0,31):
            side=1 if edge==0 else -1
            for i,tone in enumerate((VEIL,MOON,SILVER,CLOUD,VEIL,CLOUD,MOON)):
                q.l([(edge+side*i,0),(edge+side*i,31)],tone)
        for i,tone in enumerate((HONEY,GOLD,PALE,'#ffd384','#ce884c','#895434','#e3ad63','#ffde8e',PALE,HONEY)):
            q.rect(11+i,0,11+i,31,tone)
        for y in (0,30):
            q.rect(0,y,31,y+1,'#9b917e')
            q.rect(0,y,31,y,PALE)
        q.diamond(15.5,15.5,4.5,7.5,HONEY,BRONZE)
        q.diamond(15.5,15.5,3.5,6.5,GOLDHI,GOLD)
        q.diamond(15.5,15.5,1.5,4.5,MILK)
    elif key=='eclipse':
        q=slab(style='midnight')
        footing(q,False)
        trim(q,2,'#344876')
        trim(q,3,'#273459')
        q.circle(15,15,8,'#52649b')
        q.circle(17,14,8,'#13213f')
        q.star(18,13,2,3,TWILIGHT,4)
        for x,y in ((4,8),(27,8),(4,23),(27,23)):
            q.dot(x,y,HONEY)
    elif key=='gilt':
        q=slab(style='luna')
        for edge in (0,31):
            side=1 if edge==0 else -1
            for i,tone in enumerate((HONEY,GOLD,PALE,GOLDHI,GOLD,HONEY,MOON,CLOUD,SILVER,MOON)):
                q.rect(edge+i*side,0,edge+i*side,31,tone)
        for y in (0,31):
            q.l([(0,y),(31,y)],GOLD)
        q.diamond(15.5,15.5,5.5,11.5,PALE,HONEY)
        q.diamond(15.5,15.5,3.5,8.5,SEA,GOLD)
        q.diamond(15.5,15.5,1.5,6.5,ELECTRIC,ICE)
    else:raise KeyError(key)
    return q

def regulator(key,g):
    p={'regulator':SUN,'accelerator':ROUGE,'reclaimer':MINT}[key]
    q=slab(style='noct')
    corner(q)
    trim(q,1,MARBLE[3])
    rim(q,15.5,15.5,15,GLD,INK)
    q.ring(15.5,15.5,11,p[2],DEEP)
    q.rays(15.5,15.5,10,9,16,p[4])
    q.glow(15,15,12,p[3],.18+.3*g)
    if key=='regulator':
        q.l([(16,8),(16,16),(22,20)],GOLD,2)
        q.l([(15,9),(15,16),(21,20)],PALE)
        q.star(16,16,3,3,p,4)
        q.diamond(16,6,1,2,PALE)
    elif key=='accelerator':
        for x in (10,16):
            arr=[(x,9),(x+7,15),(x,22),(x,18),(x+3,15),(x,12)]
            q.poly(arr,p[4],p[3])
            q.l([(x,10),(x+6,15),(x,21)],mix(p[5],FLARE,g))
        q.star(21,15,2+g,2+g,SUN,4)
    else:
        for a in (0,.5):
            q.arc(15.5,15.5,6,a-.18,a+.17,p[3],3)
            q.arc(15.5,15.5,6,a-.18,a+.17,mix(p[5],FLARE,g))
        q.poly([(19,15),(24,12),(21,8)],p[5])
        q.poly([(12,16),(7,19),(10,23)],p[5])
        q.star(16,16,2+g,3+g,p,4)
    return q


def memorial(g):
    q=slab(style='luna')
    footing(q)
    trim(q,2,GOLD)
    trim(q,3,VEIL)
    q.diamond(15.5,15.5,15.5,15.5,INK,GOLDHI)
    q.ring(15.5,15.5,12,BRONZE,VINE)
    q.ring(15.5,15.5,11,GOLDHI,INK)
    q.rays(15.5,15.5,10,8,16,GOLD)
    loop(q,15.5,15.5,13,5,.41,GLD,1,.5,1)
    q.glow(16,15,11,ICE,.18+.24*g)
    q.jewel(15,15,5,13,BLUE)
    loop(q,15.5,15.5,13,5,.41,GLD,1,0,.5)
    q.star(15,15,7,7,SUN)
    q.star(15,15,2+g,3+g,BLUE,4)
    for a in (.17,.67):
        x,y=point(15.5,15.5,11,a)
        q.star(x,y,2+g,2+g,AMETHYST,4)
    return q


def lamp(key,g):
    """A bespoke light signature per station, set in a uniform silver bezel."""
    code=key[:-5]
    p=GEMS[code]
    q=slab(style='noct',seed=67)
    footing(q,False)
    for n,t in enumerate([CLOUD,VEIL,REEF,GOLD,p[2]]):
        trim(q,n+1,t,z=7-n)
    q.chamfer(6,6,25,25,4,p[1],p[3])
    q.chamfer(7,7,24,24,3,INK)
    q.glow(15,15,13,p[3],.16+.44*g)
    white=mix(p[5],FLARE,g)
    lit=mix(p[3],p[4],g)
    if code=='rain':
        q.poly([(15,7),(21,16),(21,20),(18,23),(13,23),(10,20),(10,16)],lit,p[4])
        q.poly([(15,10),(20,17),(18,21),(15,22)],p[2])
        q.l([(12,18),(13,16),(15,13)],white,2)
        q.star(17,20,2,2,p,4)
    elif code=='tide':
        q.poly([(7,18),(10,17),(14,12),(16,10),(20,9),(23,11),(19,13),(18,16),
                (20,19),(24,19),(22,21),(17,23),(12,21)],lit,p[4])
        q.l([(8,19),(12,16),(15,12),(18,10),(21,10)],white)
        q.l([(11,20),(15,19),(17,20),(20,21)],p[2])
        q.star(21,15,2,2,SUN,4)
    elif code=='loom':
        for x in (10,15,20):
            q.l([(x,11),(x,20)],lit,2)
            q.diamond(x,10,1,2,p[5])
            q.diamond(x,21,1,2,p[5])
        q.l([(8,15),(13,17),(19,13),(23,15)],GOLDHI,2)
        q.l([(8,14),(13,16),(19,12),(23,14)],white)
    elif code=='archive':
        q.chamfer(9,9,22,22,2,p[3],white)
        q.rect(10,12,21,19,p[1])
        for y in (10,21):
            for x in (11,14,17,20):
                q.dot(x,y,INK)
        q.diamond(15,15,4,3,p[3],p[4])
        q.diamond(15,15,1,2,white)
    elif code=='binary':
        q.ring(15.5,15.5,7,p[2])
        q.star(12,12,6,6,p)
        q.star(19,19,6,6,AMETHYST)
        q.l([(9,21),(22,10)],MAUVE)
        q.dot(15,16,white)
    elif code=='horizon':
        q.circle(15.5,15.5,7,p[2])
        q.circle(15.5,15.5,6,lit)
        q.circle(15.5,15.5,5,DEEP)
        q.l([(7,18),(13,17),(17,16),(24,13)],p[3],3)
        q.l([(7,18),(12,17),(17,16),(24,13)],white)
        q.star(21,13,2,2,p,4)
    else:
        q.ring(15,15,7,GOLD)
        q.star(15,15,9,10,BLUE)
        q.star(15,15,5+g,5+g,SUN,4,.125)
        q.dot(15,15,white)
    # The two punctuation marks echo the position of the station on the dial.
    for n in (0,.5):
        x,y=point(15.5,15.5,11,n+SYMBOLS.index(code)/14)
        q.diamond(x,y,1,1,white)
    for x in (2,29):
        for y in (2,29):q.diamond(x,y,1,1,p[4])
    return q


def tile(key,g):
    if key.endswith('_lamp'):q=lamp(key,g)
    elif key in ('accelerator','reclaimer','regulator'):q=regulator(key,g)
    elif key=='observatory':q=memorial(g)
    else:q=architecture(key)
    return q.img


def textures():
    out={}
    for s in STAGES:
        for key in (s.material,s.product):
            out['item',key]=[still_item(key,g) for g in ([0,.45,1] if key=='meridian_heart' else [0])]
    for key in BLOCKS:
        animated=key.endswith('_lamp') or key in ('observatory','reclaimer','accelerator')
        out['block',key]=[tile(key,g) for g in ([0,.45,1] if animated else [0])]
    return out


def atlas_strip(folder,frames):
    sheet=Image.new('RGBA',(SIZE,SIZE*len(frames)))
    assert len({f.tobytes()for f in frames})==len(frames),'duplicate frames'
    for idx,frame in enumerate(frames):
        assert frame.size==(SIZE,SIZE)
        assert set(frame.getchannel('A').tobytes())==({255} if folder=='block' else {0,255})
        sheet.paste(frame,(0,SIZE*idx))
    return sheet


def generate():
    for (folder,key),layers in textures().items():
        file=TEXTURE/folder/('mm_'+key+'.png')
        file.parent.mkdir(parents=True,exist_ok=True)
        atlas_strip(folder,layers).save(file,optimize=True)
        if len(layers)>1:
            dump(file.with_suffix('.png.mcmeta'),{'animation':{'frametime':12,'frames':[0,1,2,1],'interpolate':True}},True)


def preview(file):
    tex=textures()
    sheet=Image.new('RGB',(7*152,5*152),'#0e1633')
    for n,key in enumerate([*(('item',s.material)for s in STAGES),*(('item',s.product)for s in STAGES),
                            *(('block',s.key+'_lamp')for s in STAGES),
                            *(('block',k)for k in BLOCKS if not k.endswith('_lamp'))]):
        frame=tex[key][0]
        atlas_strip(key[0],tex[key])
        img=frame.resize((128,128),Image.Resampling.NEAREST)
        sheet.paste(img,((n%7)*152+12,(n//7)*152+12),img)
    sheet.save(file)


if __name__=='__main__':
    if sys.argv[1:]:preview(Path(sys.argv[1]))
    else:generate()
