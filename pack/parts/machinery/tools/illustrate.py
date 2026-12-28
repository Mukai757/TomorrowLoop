"""Refresh textures and offline views without touching registries or gameplay data."""
import runpy
from model import ROOT,TEXTURE
from pixel import (Sheet, slab, footing, trim, corner, K, INK, REEF, DUSK,
                   VEIL, CLOUD, SILVER, GOLDHI, MOON, AMETHYST, mix,
                   generate)

LIB=runpy.run_path(str(ROOT.parents[2]/'mod/tools/atlas/artbook.py'))
ASSETS=LIB['GALLERY']/'textures'


def swatch(id,code,tint):
    """Assembly symbols, used only for blocks from other mods and Minecraft."""
    if 'glass' in id:
        q=Sheet(32,mix(tint,INK,.22))
        q.poly([(0,18),(18,0),(23,0),(0,23)],mix(tint,MOON,.35))
        q.poly([(10,31),(31,10),(31,15),(15,31)],mix(tint,MOON,.17))
        q.l([(18,28),(28,18)],mix(tint,MOON,.36))
        q.l([(3,14),(14,3)],mix(tint,MOON,.5))
        q.rect(0,0,31,31,None,mix(tint,INK,.4))
        q.rect(1,1,30,30,None,mix(tint,MOON,.7))
        if id.startswith('ae2:'):
            q.diamond(16,16,6,7,mix(tint,INK,.27),mix(tint,MOON,.68))
            q.diamond(16,16,2,3,MOON)
        if id.startswith('thermal:'):
            q.l([(3,8),(8,3),(23,3),(28,8),(28,23),(23,28),(8,28),(3,23),(3,8)],
                mix(tint,INK,.36))
    elif id.startswith('modularmachinery:'):
        q=slab(style='noct')
        footing(q,False)
        trim(q,2,VEIL)
        trim(q,3,DUSK)
        q.chamfer(4,4,27,27,3,tint,INK)
        q.rect(6,6,25,25,INK,REEF)
        q.chamfer(8,8,23,23,3,mix(tint,INK,.75),tint)
        if code=='@':
            q.star(15.5,15.5,7,7,(K,INK,REEF,DUSK,tint,GOLDHI,MOON))
        elif code=='F':
            q.poly([(16,10),(11,17),(12,20),(16,21),(20,20),(21,17)],tint)
            q.l([(13,18),(14,16)],MOON)
        elif code=='E':
            q.poly([(14,10),(19,10),(16,14),(20,14),(13,22),(15,17),(11,17)],tint)
        else:
            y,z=(10,21) if code=='I' else (21,10)
            q.l([(10,y),(16,(2*z+y)/3),(21,y)],tint,3)
            q.l([(10,(2*y+z)/3),(16,z),(21,(2*y+z)/3)],tint,3)
        for a in (2,29):
            for b in (2,29):
                q.dot(a,b,CLOUD)
    elif id=='minecraft:amethyst_block':
        q=slab(style='violet')
        for x,y,r in ((3,6,7),(14,5,6),(24,10,9),(9,18,9),(3,29,5),(20,25,7),(31,26,6)):
            q.jewel(x,y,r,r+2,AMETHYST)
    elif id=='minecraft:magma_block':
        q=slab(style='midnight')
        for x,y in ((2,2),(14,-1),(25,6),(8,15),(20,18),(30,25),(2,26),(16,31)):
            q.chamfer(x-5,y-6,x+5,y+6,3,'#722f33','#fe9042')
            q.chamfer(x-3,y-4,x+4,y+4,2,'#422236')
    else:
        q=slab(style='noct' if id.endswith('deepslate')else 'mist')
        footing(q,id.endswith('smooth_stone'))
    return LIB['as_uri'](q.img,lossless=True)


def atlas_art(machines,uri):
    pics={'kubejs:'+p.stem:uri(p) for p in sorted(TEXTURE.rglob('mm_*.png'))}
    for station in machines:
        for c,entry in station['codes'].items():
            k=entry['id']
            if k in pics: continue
            if k.startswith('underneathtime:'):
                pics[k]=uri(ASSETS/'block'/(k.split(':')[1]+'.png'))
            else:
                assert not k.startswith('kubejs:'), k
                pics[k]=swatch(k,c,entry['color'])
    pics['underneathtime:orbital_gear']=uri(ASSETS/'item/orbital_gear.png')
    return pics


def template():
    body=(ROOT/'tools/reader.template.html').read_text('utf8')
    body=body.replace('/*__STATIONS__*/',(ROOT/'tools/sky.css').read_text('utf8'))
    return LIB['include'](body)


if __name__=='__main__':
    from guide import atlas
    generate()
    atlas()
    print('Refreshed 30 assets and the offline station atlas.')

