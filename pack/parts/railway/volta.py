"""Railway tickets, astral terminus and three illustrated apertures of the travel desk."""
from starlit import *
import rituals
def stock():
    q=Cell()
    q.tri(g[1],(1,10),(25,4),(30,21),(6,27))
    q.tri(g[4],(2,10),(25,4),(29,20),(6,26))
    q.tri(n[2],(3,11),(24,6),(28,19),(7,24))
    q.line(s[4],(6,12),(24,7))
    q.line(g[4],(8,21),(25,17))
    q.line(g[2],(20,6),(24,21));q.line(g[4],(23,9),(25,17))
    q.c(13,15,6,b[1]);q.c(13,15,6,g[4],1);q.halo(13,15,8,3,-.5,s[4]);q.star(13,15,6,a)
    q.spark(22,8,3,g)
    q.finish().save(ART/'textures/item/commuter.png')
    q=Cell()
    q.line(g[2],(11,24),(10,29),(16,26),(21,29),(20,23),w=4)
    q.rim(16,14,12,g,3,n)
    for i in range(8):
        u=tau*i/8
        q.jewel(16+round(10*cos(u)),14+round(10*sin(u)),2,2,s)
    q.c(16,14,8,b[3],1)
    q.star(16,14,8,g);q.jewel(16,14,3,5,a)
    q.spark(8,6,3,s)
    q.finish().save(ART/'textures/item/punch.png')
    q=rituals.liber(0)
    q.tri(n[1],(10,10),(25,7),(25,19),(10,22))
    q.tri(s[3],(10,10),(25,7),(25,19),(10,22))
    q.tri(s[5],(11,10),(24,8),(24,18),(11,21))
    q.c(18,14,6,g[3]);q.c(18,14,5,n[1]);q.line(g[5],(18,10),(18,14),(21,15))
    q.spark(21,11,2,a);q.jewel(18,23,2,3,a)
    q.finish().save(ART/'textures/item/timetable.png')
def slab(seed):
    q=Cell()
    rand=random.Random(seed)
    for y in range(32):
        for x in range(32):
            z=2 if y>22 else 3 if y>6 else 4
            if cos(.6*y+x*.22+cos(x*.60))<-.89:z+=rand.choice([-1,0])
            q.p(x,y,s[z+rand.choice([0,1,1,1])])
    return q
def control():
    folder=ART/'textures/block'
    for key in ('base','face','side','roof','strut'):
        q=slab(7752)
        if key=='base':
            q.rect(0,9,32,14,n[1])
            q.rect(0,4,32,2,g[3]);q.rect(0,6,32,2,g[5])
            q.rect(0,23,32,2,g[2]);q.rect(0,25,32,3,n[0])
            for x in range(1,32,6):q.rect(x,10,2,10,b[2]);q.rect(x+1,10,1,9,g[4])
        if key in ('face','roof','side'):
            for y in [0,30]:q.rect(0,y,32,2,g[2]);q.rect(0,y,32,1,g[4])
            q.rect(2,2,28,28,n[0]);q.rect(3,3,26,26,n[2]);q.rect(4,4,24,24,n[1])
        if key=='strut':
            q.rect(0,0,32,32,n[3]);q.rect(4,0,24,32,g[2]);q.rect(8,0,16,32,s[5]);q.rect(11,0,10,32,s[3])
            for y in (0,29):q.rect(0,y,32,3,g[3])
            q.jewel(16,16,11,12,g);q.jewel(16,16,7,9,a)
        if key=='side':
            for x in range(6,27,5):
                q.rect(x,5,3,22,n[3]);q.rect(x+1,8,1,16,s[4])
            q.line(g[4],(3,16),(28,16));q.star(16,16,9,g);q.jewel(16,16,4,7,a)
        if key=='roof':
            q.c(16,16,14,s[5]);q.rim(16,16,13,g,3,n)
            q.halo(16,16,12,5,-.44,a[3]);q.halo(16,16,12,5,.44,g[4])
            q.star(16,16,11,a);q.spark(16,16,5,g)
        if key=='face':
            q.c(16,15,12,g[3]);q.c(16,15,11,s[4]);q.c(16,15,10,n[1])
            for i in range(12):
                u=tau*i/12
                q.c(16+round(9*cos(u)),15+round(9*sin(u)),1 if i%3==0 else 0,g[5])
            q.line(g[4],(16,7),(16,15),(22,10),w=2)
            q.spark(16,15,4,a)
            for x in (3,28):q.jewel(x,16,2,3,g)
            q.rect(7,26,18,3,s[3])
            q.rect(8,26,16,2,n[0])
            q.line(a[3],(10,27),(21,27))
        q.im.save(folder/('signal_'+key+'.png'))
    model={'parent':'minecraft:block/block','textures':{'particle':'utline:block/signal_side',**{k:'utline:block/signal_'+k for k in ['base','face','side','roof','strut']}},'elements':[]}
    def box(a0,b0,tex,top=None,light=0):
        faces={}
        for side in ('up','down','north','west','south','east'):
            t=(top or tex) if side=='up' else tex
            faces[side]={'texture':'#'+t,'uv':[0,0,16,16]}
            if light:faces[side]['forge_data']={'block_light':light,'sky_light':light,'ambient_occlusion':False}
        model['elements'].append({'from':a0,'to':b0,'faces':faces})
    box([0,0,0],[16,2,16],'base','roof')
    box([.5,2,.5],[15.5,3,15.5],'side','base')
    box([2,3,2],[14,13,14],'face','roof',9)
    for i in [0,13.5]:
        for j in [0,13.5]:
            box([i,2.96,j],[i+2.5,4,j+2.5],'base')
            box([i+.29,4,j+.29],[i+2.21,12,j+2.21],'strut')
            box([i,12,j],[i+2.5,13,j+2.5],'base')
            box([i+.32,14.8,j+.32],[i+2.18,15.97,j+2.18],'strut','roof',10)
    box([0,13,0],[16,14.85,16],'base','roof',5)
    box([2,14.85,2],[14,15.85,14],'side','roof',12)
    save_json(ART/'models/block/signal.json',model)
def rail():
    # Fine enamel track framing three small illustrated city windows.
    p=Pen(290,68,6)
    for j in range(3):
        x=98*j
        p.fill(n[1],(x,0),(x+94,0),(x+94,68),(x,68))
        p.poly(g[3],.84,(x+.5,.5),(x+93.5,.5),(x+93.5,67.5),(x+.5,67.5))
        p.poly(s[3],.44,(x+2,2),(x+92,2),(x+92,66),(x+2,66))
        p.circ(x+47,32,28,s[3],.8)
        for i in range(32):
            p.circ(x+47+30*cos(i*pi/16),32+30*sin(i*pi/16),.49,g[5])
        for side in [-1,1]:
            p.rh(x+47+side*39,33,3.65,6,g[4])
            p.rh(x+47+side*39,33,2.34,4,a[3])
            p.star(x+47+side*39,33,3,W)
    p.stroke(g[4],1.1,(4,62),(286,62))
    for x in range(4,289,5):p.stroke(g[5],.42,(x,61),(x,64))
    for x in (47,145,243):p.rh(x,62,4,4,g[4]);p.rh(x,62,2,2,a[5])
    p.done(3).save(GUI/'line.png')
def metal():
    q=Cell(128,128)
    for i,(pal,lvl) in enumerate([(n,1),(b,2),(g,4),(s,4),(a,4),(g,5),(l,2),(n,3)]):
        q.rect(0,i*16,128,16,pal[lvl])
        q.rect(0,i*16+3,128,1,pal[lvl+1])
        q.rect(0,i*16+11,128,1,pal[lvl-1])
    q.im.save(ART/'textures/block/carriage.png')
def build():
    stock();control();rail();metal()
if __name__=='__main__':build()
