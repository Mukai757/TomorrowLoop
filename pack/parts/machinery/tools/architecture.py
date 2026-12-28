"""Purpose-built block models. +Z points away from a controller facing north."""
from __future__ import annotations
from collections import Counter
from itertools import product
from model import STAGES, ST, ident

# Default preview. Accepted alternatives at the item / fluid ports are extra states.
BLOCK = {
    'C':'K.casing','P':'K.porcelain','D':'K.conductor','X':'K.eclipse',
    'G':'K.gilt','R':'K.regulator','B':'U.brass_casing','S':'U.star_inlay',
    'V':'U.rift_glass','O':'U.obsidian_bricks','A':'amethyst_block',
    'K':'polished_deepslate','Q':'A.quartz_glass','J':'A.quartz_vibrant_glass',
    'Y':'T.lumium_glass','H':'T.obsidian_glass','N':'T.enderium_glass',
    'c':'cyan_stained_glass','b':'light_blue_stained_glass','g':'lime_stained_glass',
    'r':'red_stained_glass','p':'purple_stained_glass','o':'orange_stained_glass',
    'w':'white_stained_glass','s':'smooth_stone','m':'magma_block',
    'F':'M.blockfluidinputhatch','I':'M.blockinputbus',
    'U':'M.blockoutputbus','E':'M.blockenergyinputhatch'
}
EXTRA = {
    'I':['M.blockmeiteminputbus'], 'U':['M.blockmeitemoutputbus'],
    'F':['M.blockmefluidinputbus']
}

def ring(radius):
    """A connected, fourfold-symmetric raster circle with no diagonal jumps."""
    out=set()
    outer=(radius+.5)**2
    for x in range(-radius,radius+1):
        for y in range(-radius,radius+1):
            a,b=abs(x),abs(y)
            if a*a+b*b<=outer and (a+1)**2+(b+1)**2>outer:
                out.add((x,y))
    return sorted(out)

def rng(n):
    return range(-n,n+1)

class Observatory:
    def __init__(self,key):
        self.s = ST[key]
        self.p = {}
        self.palette = {k:ident(v) for k,v in BLOCK.items()}
        self.palette['@'] = self.s.controller
        index = STAGES.index(self.s)
        if index:
            self.palette['L'] = STAGES[index-1].lamp
    def put(self,x,y,z,code):
        assert code in self.palette
        self.p[(x,y,z)]=code
    def box(self,x1,x2,y1,y2,z1,z2,code):
        for x,y,z in product(range(x1,x2+1),range(y1,y2+1),range(z1,z2+1)):
            self.put(x,y,z,code)
    def row(self,z,y,s):
        assert len(s)%2==1
        for index,c in enumerate(s):
            if c!='.': self.put(index-len(s)//2,y,z,c)
    def console(self):
        # View from the operator is mirrored horizontally.
        self.row(0,0,'EU@IF')
        self.row(0,1,'DCRCD')
        if 'L' in self.palette:
            self.row(0,1,'L...L')
    def stack(self,x,z,y,s):
        for dy,v in enumerate(s):
            if v!='.': self.put(x,y+dy,z,v)
    def neighbours(self,p):
        x,y,z=p
        return ((x+1,y,z),(x-1,y,z),(x,y+1,z),(x,y-1,z),(x,y,z+1),(x,y,z-1))
    def groups(self):
        todo = set(self.p)
        groups = []
        while todo:
            seed = todo.pop()
            q=[seed]
            group=[seed]
            while q:
                for pos in self.neighbours(q.pop()):
                    if pos in todo:
                        todo.remove(pos)
                        group.append(pos)
                        q.append(pos)
            groups.append(sorted(group))
        return sorted(groups,key=len,reverse=True)
    @property
    def size(self):
        return tuple(max(s)-min(s)+1 for s in zip(*self.p))
    @property
    def total(self):
        return len(self.p)
    def table(self):
        return dict(sorted(Counter(self.p.values()).items()))
    def ordered(self):
        return sorted(self.p.items(),key=lambda t:(t[0][1],t[0][2],-t[0][0]))
    def layers(self):
        w,h,d=self.size
        return [[''.join(self.p.get((x,y,z),'.') for x in reversed(rng(w//2)))
                 for z in reversed(range(d))] for y in range(h)]
    def json(self):
        def slot(key):
            ids=[self.palette[key]]+[ident(k) for k in EXTRA.get(key,[])]
            return ids if len(ids)>1 else ids[0]
        def rule(target,n):
            return dict(target='modularmachinery:'+target,io='input',operation=1,multiplier=n)
        def upgrade(key,desc,t,e):
            return dict(elements=ident('K.'+key),x=0,y=1,z=0,description=desc,
                        modifier=rule('duration',t),modifiers=[rule('energy',e)])
        return {
            'registryname':self.s.machine,'localizedname':self.s.name,
            'color':self.s.tone,'has-factory':False,'requires-blueprint':False,
            'parallelizable':False,'parallelism':1,'max-parallelism':1,'failure-action':'still',
            'parts':[dict(x=x,y=y,z=z,elements=slot(v))
                     for (x,y,z),v in self.ordered() if v!='@'],
            'modifiers':[
                upgrade('reclaimer','控制器正上方换回收摆轮，耗时 ×1.25，FE/t ×0.5',1.25,.5),
                upgrade('accelerator','控制器正上方换超频摆轮，耗时 ×0.5，FE/t ×3',.5,3.)
            ]
        }

def rain():
    b=Observatory('rain')
    # Funnel, a vertical visible condenser and twin copper downpipes.
    for z,pattern in enumerate(['.....','sPCPs','CBsBC','sPCPs','.sCs.']): b.row(z,0,pattern)
    for side in (-1,1):
        b.stack(2*side,2,1,'DDCDD')
        b.stack(side,1,1,'PCcCP')
        b.stack(side,3,1,'PCcCP')
        b.stack(side,2,1,'PcccP')
    for z in (1,3): b.stack(0,z,1,'CbbbC')
    b.stack(0,2,1,'S.c.S')
    for z in (1,3):
        b.row(z,5,'.PDP.')
    for x,z in ring(2):
        b.put(x,6,2+z,'D' if x*z==0 else 'P')
    b.row(2,5,'DCVCD')
    b.row(0,5,'.PPP.')
    b.row(4,5,'.PPP.')
    b.row(0,2,'.PDP.')
    b.console()
    return b

def tide():
    b=Observatory('tide')
    for z,pattern in enumerate(['.CCCCC.','sDDCDDs','KKmmmKK','sDDCDDs','.sCKCs.']): b.row(z,0,pattern)
    for side in (-1,1):
        b.stack(side*2,2,1,'DmCDCPS')
        b.stack(side*3,2,1,'CcPPCP')
        for z in (1,3):
            b.stack(side*2,z,1,'CDoPCP')
            b.stack(side, z,1,'DDoD')
            b.stack(side*3,z,1,'CKKC')
        b.stack(side,2,1,'CoooP')
        b.stack(side*2,4,1,'DCP')
    for z in (1,3): b.stack(0,z,1,'CooDC')
    b.stack(0,2,1,'mmoSP')
    b.row(0,2,'.PCDCP.')
    b.row(4,2,'.PCDCP.')
    b.row(4,1,'.CCCCC.')
    b.row(2,4,'PDDCDDP')
    b.console()
    return b

def loom():
    b=Observatory('loom')
    b.row(0,0,'.CCCCC.')
    for z in range(1,9):
        b.row(z,0,'PPDCDPP' if z in (1,4,7) else 'C.sPs.C')
        if z==8: b.row(z,0,'CCPDPCC')
    # Three warp frames. Thin optical rails remain visible between them.
    for side in (-1,1):
        for z in range(1,9):
            b.put(side*3,1,z,'D' if z%3==1 else 'C')
            b.put(side,2,z,'g' if z%3 else 'Q')
        for z in (1,4,7):
            b.stack(side*3,z,1,'DPQDC')
            b.stack(side*2,z,1,'BQVSC')
            b.stack(side,z,4,'CD')
        b.stack(side*2,8,1,'CDP')
    for z in (1,4,7):
        b.row(z,5,'CDDSDDC')
        b.stack(0,z,1,'CQP')
    for z in range(1,8):
        b.put(0,4,z,'D' if z in (1,7) else 'V')
        if z%3!=1: b.put(0,1,z,'w')
    b.row(8,1,'.PCDCP.')
    b.row(8,2,'.DDDDD.')
    b.row(0,2,'.DCD.')
    b.console()
    return b

def archive():
    b=Observatory('archive')
    for z,s in enumerate(['..CCCCC..','KPPDDDPPK','CCPKKKPCC','DPCCBCCPD','CCPKKKPCC','KPPDDDPPK','.CCCPCCC.']):
        b.row(z,0,s)
    # Four narrow card stacks with exposed retrieval windows.
    for x in (-3,3):
        for z in (2,4):
            b.stack(x,z,1,'DQDQDSD')
            for dx in (-1,1): b.stack(x+dx,z,1,'CQVQVC')
            b.stack(x,z-1 if z<3 else z+1,1,'CPpPpC')
            for dx in (-1,1): b.stack(x+dx,z-1 if z<3 else z+1,1,'DQCQCP')
        b.stack(x,3,1,'CVPVPCD')
        b.stack(x-1,3,6,'P')
        b.stack(x+1,3,6,'P')
    # Reading desk and a raised memory prism in the central void.
    b.row(1,1,'..PCPCP..')
    b.row(5,1,'..PCPCP..')
    b.row(3,1,'..CDCDC..')
    b.stack(0,3,1,'DSAAASD')
    for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
        b.stack(dx,3+dz,2,'DpVpD')
    for z in (1,3,5):
        b.row(z,6,'PCDSPSDCP')
    b.row(0,2,'..PSP..')
    b.console()
    return b

def binary():
    b=Observatory('binary')
    # Two joined interferometer rings on independent lifting carriages.
    for z in range(1,7):
        for x in rng(6):
            a=abs(x)
            if z in (2,4) and a<=5: b.put(x,0,z,'X' if a%2 else 'C')
            if a in (2,4) and z<=5: b.put(x,0,z,'D' if z%2 else 'O')
            if z==3: b.put(x,0,z,'X' if a%2 else 'P')
            if a==0: b.put(x,0,z,'C')
    b.row(1,0,'..CCCDCDCCC..')
    b.row(5,0,'..CCCDCDCCC..')
    b.row(6,0,'...CCDDDCC...')
    for side in (-1,1):
        x0=side*3
        for z in (2,3,4): b.row(z,1,'..XDX...XDX..')
        for x,y in ring(3):
            code='S' if x*y==0 else ('D' if abs(x)==2 else 'X')
            b.put(x+x0,y+5,3,code)
            if x*y==0 or abs(x)==abs(y):
                for z in (2,4): b.put(x+x0,y+5,z,'C' if x*y==0 else 'P')
        for z in (1,5):
            b.stack(x0,z,1,'CCDXC')
        for x,y in ring(1):
            b.put(x0+x,5+y,3,'Y' if side<0 else 'J')
        b.stack(x0,3,3,'YYSYY' if side<0 else 'JJAJJ')
        for z in (1,2,4,5):
            b.put(x0,5,z,'Y' if side<0 else 'J')
        b.stack(5*side,3,1,'XDP')
        b.stack(side,3,1,'CQP')
    b.stack(0,3,1,'DXXSXDX')
    for z in (1,2,4,5): b.stack(0,z,1,'CD')
    b.row(0,2,'.PDP.')
    b.console()
    return b

def horizon():
    b=Observatory('horizon')
    # Four linked return yokes and a vented crucible.
    for x,z in product(rng(5),repeat=2):
        a=max(abs(x),abs(z))
        if a<=3:
            b.put(x,0,z+5,'X' if a==3 else 'O')
        elif abs(x)+abs(z)<=6 or a==4:
            b.put(x,0,z+5,'O' if a==5 else 'C')
    for side in (-1,1):
        for other in (-1,1):
            x,z=3*side,5+3*other
            b.stack(x,z,0,'ODXXXXXSXD')
            b.stack(x+side,z,1,'ODCNNCDX')
            b.stack(x,z+other,1,'ODCNNCDX')
            b.stack(x+side,z+other,0,'OXDXX')
            b.stack(x-side,z,6,'DSC')
            b.stack(x,z-other,6,'DSC')
            b.stack(x-side,z-other,7,'XN')
        for z in (1,9):
            b.stack(2*side,z,1,'XP')
        b.stack(4*side,5,1,'DX')
        b.stack(5*side,5,1,'X')
    for y in range(1,8):
        radius=(3,3,2,2,2,2,3)[y-1]
        for x,z in ring(radius):
            code = ('O','D','X','r','N','X','N')[y-1]
            if x*z==0: code = ('X','S','D','S','D','S','D')[y-1]
            b.put(x,y,z+5,code)
    b.stack(0,5,1,'mmSAAASD')
    for x,z in ((-1,0),(1,0),(0,-1),(0,1)):
        b.stack(x,5+z,1,'OmrrrN')
    b.row(1,1,'..DCD..')
    b.row(9,1,'..DCD..')
    b.row(0,2,'.XDX.')
    b.console()
    return b

def meridian():
    b=Observatory('meridian')
    # A 15 x 15 footprint fits in one well-chosen chunk.
    for x,z in ring(6): b.put(x,0,7+z,'G' if x*z==0 else 'O')
    for x,z in ring(4): b.put(x,0,7+z,'X' if (abs(x)+abs(z))%2 else 'D')
    for x,z in product(rng(6),repeat=2):
        if min(abs(x),abs(z))==0: b.put(x,0,7+z,'C')
        if abs(x)==abs(z) and abs(x)<=4: b.put(x,0,7+z,'O')
        if max(abs(x),abs(z))<=2: b.put(x,0,7+z,'X')
    for dz in (-1,1):
        b.row(7+6*dz,0,'CCGDGCC')
        b.row(7+7*dz,0,'..CDDDC..')
    # Outer meridian ring, an inner hour ring, and horizontal equator.
    for x,y in ring(7):
        b.put(x,7+y,7,'S' if x*y==0 else ('D' if x%3==0 else 'G'))
        if x*y==0 or abs(x)==abs(y) or abs(x)==5 and abs(y)==4:
            for z in (6,8): b.put(x,7+y,z,'C' if x*y==0 else 'G')
    for z,y in ring(6):
        b.put(0,7+y,7+z,'S' if z*y==0 else ('X' if y%2 else 'V'))
    for x,z in ring(5):
        b.put(x,7,7+z,'J' if x*z==0 else ('D' if z%2 else 'P'))
    # Quadrant braces, driven from the four compass points.
    for side in (-1,1):
        b.stack(6*side,7,0,'ODXDNXDSX')
        b.stack(0,7+5*side,0,'ODXDNXDSX')
        for a in (-1,1):
            b.stack(5*side,7+a,0,'XDDX')
            b.stack(a,7+5*side,0,'XDDX')
            b.stack(4*side,7+4*a,0,'XGD')
            b.stack(4*side,7+3*a,0,'ODPGXPGD')
            b.stack(3*side,7+4*a,0,'ODPGXPGD')
    b.stack(0,7,0,'XSGGVSNSNSVGGSG')
    for x,z in ring(2):
        for y in (6,7,8):
            b.put(x,y,7+z,('Y' if x*z==0 else 'p') if y==7 else ('G' if x*z==0 else 'V'))
    for y in (5,9):
        for x,z in ring(1): b.put(x,y,7+z,'S' if x*z==0 else 'G')
        for x,z in ((0,1),(0,-1),(1,0),(-1,0)): b.put(x*2,y,7+2*z,'D')
    b.row(0,2,'.GSG.')
    b.console()
    return b

def build():
    return [f() for f in (rain,tide,loom,archive,binary,horizon,meridian)]

TOWERS=build()
