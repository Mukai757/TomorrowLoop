"""Original 32px break-dust fragments for two retired particle sprite IDs.
Only these two missing atlas slots are filled. No replacement models, code or jar modifications.
"""
from pathlib import Path
import json
import random
from PIL import Image,ImageDraw

ROOT=Path(__file__).resolve().parent/'overrides/kubejs/assets'
ATLAS=ROOT/'minecraft/atlases/blocks.json'
DEST=ROOT/'utline/textures/debris'

def sample(seed, colors, bright):
    rng=random.Random(seed)
    img=Image.new('RGB',(32,32))
    pix=img.load()
    # Each 8x8 crop must have several interesting cuts even away from the border.
    for y in range(32):
        for x in range(32):
            cut=((x+y*2)//7+x//8-y//8)%4
            v=1+cut//2+rng.randrange(2)
            if (x-y*2+4)%13==0: v=4
            if (x+y*2)%11==0: v=0
            pix[x,y]=colors[v]
    d=ImageDraw.Draw(img)
    for i in range(4):
        for j in range(4):
            x=8*i+rng.randint(2,5)
            y=8*j+rng.randint(2,5)
            d.line((x-1,y+1,x+1,y-1),bright[0])
            if (i+j)%3==0:
                d.point((x,y-1),bright[1]);d.point((x,y+1),bright[1]);d.point((x+1,y),bright[1])
    return img

def build():
    ATLAS.parent.mkdir(exist_ok=True,parents=True)
    DEST.mkdir(exist_ok=True,parents=True)
    atlas=[]
    for key,sprite,seed,colors,glint in [
        ('blue_steel','create:block/chute_block',7151,
         [0x353342,0x45465b,0x535768,0x62697a,0x81849b],[0x9ca6b8,0xe4cb90]),
        ('amethyst','ars_nouveau:blocks/agronomic_sourcelink',9814,
         [0x2e1b45,0x47316c,0x66407f,0x8252ac,0xb591d9],[0xd99c51,0xffda83])]:
        rgb=lambda n:((n>>16)&255,(n>>8)&255,n&255)
        sample(seed,list(map(rgb,colors)),list(map(rgb,glint))).save(DEST/(key+'.png'))
        atlas.append({'type':'minecraft:single','resource':'utline:debris/'+key,'sprite':sprite})
    ATLAS.write_text(json.dumps({'sources':atlas},indent=2)+'\n',encoding='utf8',newline='\n')

if __name__=='__main__':
    build()
