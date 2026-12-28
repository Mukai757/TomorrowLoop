"""Build a self-contained Chinese station planner from the assembled pack's registry and sources.
Python 3.10+ and Pillow for the illustrated edition. No profile access or network calls.
Usage: python tools/build.py PATH_TO_INSPECTION
The CSV-like registry export requires UTF-8 items.txt and recipes.tsv from UTProbe.
"""
from pathlib import Path
from collections import Counter, defaultdict
from itertools import chain
import json, re, sys
from graphlib import TopologicalSorter

HERE = Path(__file__).resolve().parent
PLAN = HERE.parent
PARTS = PLAN.parent
CORE = PARTS.parents[1] / 'mod/src/main/java/cn/mukai/underneathtime'
RAIL = PARTS / 'railway/src/main/java/cn/mukai/utline'
MACH = PARTS / 'machinery'
ASTRA = PARTS / 'astral/overrides/kubejs/server_scripts/ut_astral.js'
sys.path.insert(0, str(MACH / 'tools'))
from manual import TOWERS, RECOMMEND, materials
from model import SIZES, SIZE_ZH, ITEM, LIQUID, ENERGY

REG = Path(sys.argv[1])
def read(f):
    return f.read_text(encoding='utf-8-sig')
def save(f, s):
    (PLAN/f).write_text(s.rstrip()+'\n', encoding='utf-8', newline='\n')
def data(f):
    return json.loads(read(f))
def j(obj):
    return json.dumps(obj,ensure_ascii=False,separators=(',',':'))
names = dict(row.split('\t',1) for row in read(REG/'items.txt').splitlines())
registry = {x[0]:x[1:] for x in [line.split('\t') for line in read(REG/'recipes.tsv').splitlines()]}
catalog = data(PARTS/'foundry/catalog.json')
line = {row['id']:row['recipe'] for row in catalog['book']}
recipes = {}
tabs = {}
sources = {}
custom = []
U='underneathtime:'
L='kubejs:line_'
K='kubejs:mm_'
A='kubejs:astral_'
M='modularmachinery:'
B='minecraft:'
F='utline:'
C=U+'chronicle/'
R=U+'line/'
J=U+'mm/'
Y='kubejs:astral/'
P='ae2:'
def ut(x):
    return x if ':' in x else U+x
def chk(a, msg):
    if not a:
        raise ValueError(msg)
def stock(s):
    return dict(Counter(s))
def store(k, n, parts, label, source, alt=False, **cost):
    chk(k in names and int(n)>0, k)
    parts = {p:int(q) for p,q in parts.items() if q}
    chk(all((p in names and q>0) for p,q in parts.items()), (k,parts))
    x = dict(n=int(n), parts=parts, label=label, source=source, **{p:int(q) for p,q in cost.items() if q})
    if alt:
        tabs.setdefault(k,[]).append(x)
        return
    chk(k not in recipes, (k, recipes.get(k), x))
    recipes[k]=x
def register(rid, label='工作台', sub=None, **kw):
    t,k,n,parts = registry[rid]
    chk(parts and k != 'minecraft:air', rid)
    parts = stock(parts.split())
    for a,b in (sub or {}).items():
        parts[b] = parts.pop(a)
    store(k,int(n),parts,label,rid,**kw)

# Shape expansion checks the actual crafting results, counts and ingredients after datapack overrides.
def craft_json(r):
    parts = [r['key'][c] for row in r['pattern'] for c in row if c!=' '] if 'pattern' in r else r['ingredients']
    return [x.get('item') for x in parts]
def id_counts(o, key):
    if isinstance(o, dict):
        for k,v in o.items():
            if k==key and isinstance(v,str):
                yield v
            else:
                yield from id_counts(v, key)
    elif isinstance(o, list):
        for v in o:
            yield from id_counts(v,key)
chk(len(line)==150 and len(set(catalog['removed']))==21, 'foundry catalog changed')
chk(set(catalog['removed']) <= line.keys(), 'override id')
fluid_names={x.split('\t')[0] for x in read(REG/'fluids.txt').splitlines()}
for rid, obj in line.items():
    t,k,n,p=registry[rid]
    chk(set(id_counts(obj,'item'))<=names.keys(), (rid, 'item', set(id_counts(obj,'item'))-names.keys()))
    chk(set(id_counts(obj,'fluid'))<=fluid_names, (rid,'fluid',set(id_counts(obj,'fluid'))-fluid_names))
    if obj['type'].startswith('minecraft:crafting_'):
        chk((k,int(n))==(obj['result']['item'],obj['result'].get('count',1)), (rid,k,n))
        expected=craft_json(obj)
        chk(len(expected)==len(p.split()) and all(not a or a==b for a,b in zip(expected,p.split())),(rid,expected,p))
    elif k!='minecraft:air':
        out = obj.get('result',obj.get('results',obj.get('output')))
        if isinstance(out,list):
            out=out[0]
        if isinstance(out,dict) and 'item' in out:
            chk((k,int(n))==(out['item'],out.get('count',1)),(rid,k,n,out))
for key in 'obsidian_bricks star_inlay brass_casing station_clock time_fragment time_diamond space_coil'.split():
    register(C+key)
for key in 'signal bogie tunnel ephemeron conductor singularity midnight engine bearing ringing box relay manual directory prism image band filament cinder'.split():
    register(R+key)
register(R+'cutting/tracker','动力锯')
register(R+'inscriber/logic','压印器 · 压合')
register(R+'inscriber/matrix','压印器 · 压合')
for name,machine in [('alloy/invar','合金窑'), *[('enriching/line_'+x,'富集仓') for x in ('band','pulse','charged')]]:
    rid=R+name
    raw=line[rid]
    keys = [raw[x]['item'] for x in ('input0','input1')] if 'input0' in raw else [raw['input']['ingredient']['item']]
    store(registry[rid][1], int(registry[rid][2]),stock(keys),machine,rid)
# Include native storage components, not disk shells. For the quantum ring, accept a white dense smart cable.
for size in (1,4,16,64):
    register('ae2:network/cells/item_storage_components_cell_'+str(size)+'k_part')
for ext in ('','_0'):
    register('ae2:network/cells/spatial_components'+ext)
register('ae2:network/blocks/quantum_ring')
register(R+'trade_ore','工作台 · 货单换料')

# Core machine table. Use only a single fixed route per output, with separately selectable alternatives.
PLANS = read(CORE/'industry/Plans.java')
raw_plans=[]
for k,a,na,b,nb,v,n,t,mb,fe in re.findall(r'add\((\w+),"([^"]+)",(\d+),"([^"]*)",(\d+),"([^"]+)",(\d+),(\d+),(\d+),(\d+)(?:,\d+)?\);',PLANS):
    raw_plans.append((k,a,int(na),b,int(nb),v,int(n),int(t),int(mb),int(fe)))
for a,v,n,mb,fe in re.findall(r'grind\("([^"]+)","([^"]+)",(\d+),(\d+),(\d+)\);',PLANS):
    raw_plans.append(('TIME_PULVERIZER',a,1,'',0,v,int(n),80,int(mb),int(fe)))
for k,a,na,b,nb,v,n,t,mb,fe in raw_plans:
    if (k=='TIME_PULVERIZER' and a.split(':')[-1] in ('amethyst_shard','quartz','glowstone_dust','obsidian')
        or k=='ALLOY_PRESS' and v!='dispatch'
        or k=='PARADOX_FURNACE' and v=='void_pearl'
        or k=='STAR_LOOM' and v in ('light_spool','chrono_ingot','void_crystal')
        or k=='SPINDLE' and v in ('spacetime_alloy','void_frame','midnight','star_core','eternity')
        or k=='DISTILLER' and v in ('yesterday','tomorrow','eternity')):
        parts = {ut(a):na}
        if nb: parts[ut(b)]=nb
        store(ut(v),n,parts,names[U+k.lower()],'核心 · '+k,alt=k=='SPINDLE' and v=='eternity',mb=mb,fe=fe,ticks=t)
RITES=read(CORE/'magic/Rites.java')
for name,aspect,a,b,c,d,e,cost,v,n in re.findall(r'rite\("([^"]+)",(\d+),"([^"]+)","([^"]+)","([^"]+)","([^"]+)","([^"]+)",(\d+),"([^"]+)",(\d+)\)',RITES):
    if v in ('moon_lens','zenith_prism'):
        store(U+v,n,stock(map(ut,[a,b,c,d,e])),'仪式 · '+name,'核心 · '+name,seconds=cost)

# MMC process requirements are consumed at normal speed and energy, without optional upgrades.
towers=[]
for ix,tower in enumerate(TOWERS):
    s=tower.s
    for x in (s.material, s.product, 'lamp', *(['component'] if ix in (3,5,6) else [])):
        rid='ut_'+s.key+'_'+x
        q=data(MACH/'overrides/config/modularmachinery/recipes'/(rid+'.json'))
        out,= [e for e in q['requirements'] if e['io-type']=='output']
        parts={e['item']:e['amount'] for e in q['requirements'] if 'item' in e and e['io-type']=='input'}
        fluids={e['fluid']:e['amount'] for e in q['requirements'] if 'fluid' in e}
        chk(set(fluids)<={U+'chronoplasm',B+'water'},rid)
        fe,= [e['energyPerTick'] for e in q['requirements'] if 'energyPerTick' in e]
        store(out['item'],out['amount'],parts,str(ix+1)+' · '+s.name,rid,alt=x=='component',
              fe=fe*q['recipeTime'],mb=fluids.get(U+'chronoplasm',0),water=fluids.get(B+'water',0),ticks=q['recipeTime'])
    register(J+s.key+'_controller')
    parts=Counter(materials(tower))
    # The printed inventory lists the governor outside its shell tally.
    # A complete, simultaneously operable new station needs this block too.
    parts[K+'regulator']+=1
    parts[M+'ut_'+s.key+'_controller']+=1
    ports={}
    for side,i in zip(('item_input','fluid_input','energy_input','item_output'),(*RECOMMEND[s.key][:3],0)):
        pid='port:'+side+'_'+SIZES[i]
        ports[side]=i
        parts[pid]+=1
    towers.append(dict(stage=s.key, name=s.name, parts=dict(parts),ports=ports))
for k in ('casing','eclipse','gilt','porcelain','conductor','regulator'):
    register(J+k)
for k in ('controller','casing_plain','modularium_ingot'):
    register(M+k)
for side in ('item_input','fluid_input','energy_input','item_output'):
    for i in range(max(t['ports'][side] for t in towers)+1):
        short=side+'_'+SIZES[i]
        rid=(M if i<2 else J)+short
        _,raw,n,p=registry[rid]
        pid='port:'+short
        names[pid]=SIZE_ZH[i]+names[raw]
        ingredients=stock(p.split())
        if i:
            ingredients['port:'+side+'_'+SIZES[i-1]]=ingredients.pop(raw)
        store(pid,int(n),ingredients,'工作台 · 仓体',rid)
register('thermal:rf_coil')
register('thermal:machine_frame',sub={'botania:mana_glass':'minecraft:glass'})
for x in ('ceramic','strip'):
    register(R+x)
register(R+'smelting/mica','熔炉')

# Read altar and apparatus ingredient arrays directly. Imbuements expose no result in the generic registry dump.
js=read(ASTRA)
alias=dict(re.findall(r"const (\w+) = '([\w:]+)';",js))
def resolve(x):
    return x.strip("'") if x.startswith("'") else alias[x]
def ring(txt):
    return [resolve(k.strip()) for k in txt.split(',')]
for name,dst,n,cost,spec in re.findall(r"altar\('(\w+)', (\w+), (\d+), (\d+), \[(.*?)\]\);",js,flags=re.S):
    if name not in ('coastal_tide','dawn_thread','ephemeris'):continue
    rid=Y+'altar/'+name
    chk((resolve(dst),n,stock(ring(spec)))==(registry[rid][1],registry[rid][2],stock(registry[rid][3].split())),rid)
    store(resolve(dst),n,stock(ring(spec)+['botania:livingrock']),'符文祭坛',rid,mana=cost)
for name,src,dst,n,cost,spec in re.findall(r"enchant\('(\w+)', ([\w':]+), (\w+), (\d+), (\d+), \[(.*?)\]\);",js,flags=re.S):
    if name not in ('orbit_weave','verdant_core'):continue
    rid=Y+'apparatus/'+name
    chk(registry[rid][0]=='ars_nouveau:enchanting_apparatus',rid)
    store(resolve(dst),n,stock([resolve(src)]+ring(spec)),'附魔装置',rid,ars=cost)
register(Y+'board/moonrice','砧板 · 刀')
register(Y+'board/dawnflower','砧板 · 刀')
mana=int(re.search(r"pool\('distill', pollen, drop, 1, (\d+)\);",js)[1])
register(Y+'pool/distill','魔力池',mana=mana)
for name,src,dst,n,cost,spec in re.findall(r"imbue\('(\w+)', ([\w':]+), (\w+), (\d+), (\d+), \[(.*?)\]\);",js,flags=re.S):
    if name!='dawn_thread':continue
    rid=Y+'chamber/'+name
    chk(registry[rid][0]=='ars_nouveau:imbuement',rid)
    store(resolve(dst),n,stock([resolve(src)]+ring(spec)),'灌注室',rid,alt=True,ars=cost)
chk(len(tabs)==5,'Missing route')
# Mana values from Botania 1.20.1-450. Water runes are dropped for reuse by the survival altar.
for k,fee in [('mana_diamond',10000),('manasteel',3000),('mana_glass',150),('mana_pearl',6000),('mana_string',1250),('mana_powder_dust',500)]:
    register('botania:mana_infusion/'+k,'魔力池',mana=fee)
register('botania:terra_plate/terrasteel_ingot','泰拉凝聚板',mana=500000)
for k in ['earth','water']:
    rid='botania:runic_altar/'+k
    register(rid,'符文祭坛',mana=5200)
    recipes[registry[rid][1]]['parts']['botania:livingrock']=1
for essence, ingredients in [('earth',('iron_ingot','wheat_seeds','dirt')),('manipulation',('stone_button','redstone','clock'))]:
    k=essence+'_essence'
    rid='ars_nouveau:imbuement_'+k
    chk(registry[rid][0]=='ars_nouveau:imbuement',rid)
    store('ars_nouveau:'+k,1,stock(['ars_nouveau:source_gem']+[B+s for s in ingredients]),'灌注室',rid,ars=2000)

platform=read(RAIL/'Platform.java')
phases=[dict(item=L+k,title=title,fe=int(fe),mb=int(mb),s=int(t))
        for k,title,fe,mb,t in re.findall(r'new Phase\("(\w+)","([^"]+)","[^"]+",(\d+),(\d+),(\d+)\)',platform)]
frame={F+'signal':1,U+'obsidian_bricks':20,U+'star_inlay':4,U+'station_clock':4,U+'brass_casing':4,U+'rift_glass':4}
for k in frame:
    chk(k in recipes and (k==F+'signal' or k.split(':')[1] in platform), k)
chk(len(phases)==6 and sum(frame.values())==37,'frame')
orders=[dict(title=title, parts={ut(a):int(na),ut(b):int(nb)},seconds=int(fee))
        for title,a,na,b,nb,fee in re.findall(r'new Order\("([^"]+)","([^"]+)",(\d+),"([^"]+)",(\d+),(\d+),',read(RAIL/'Freight.java'))]
chk(len(orders)==24 and all(row['parts'].keys()<=names.keys() for row in orders),orders)
suggest=[0,1,9,14,20,21]
graph={k:set(x['parts']) for k,x in recipes.items()}
for k,other in tabs.items():
    for sub in other: graph[k].update(sub['parts'])
order=list(reversed(tuple(TopologicalSorter({k:sorted(v) for k,v in graph.items()}).static_order())))
used=set(chain.from_iterable([order,frame]+[t['parts'].keys() for t in towers]+[x['parts'].keys() for x in orders]))
labels={k:names[k] for k in sorted(used)}
order+=sorted(used-set(order))
model=dict(labels=labels,recipes=recipes,order=order,tabs=tabs,frame=frame,phases=phases,towers=towers,orders=orders,suggest=suggest)
def calc(passengers=1,stage=range(6),new=True,build=(),jobs=(),stash=None,
         presses=0,void=False,silk=False,fail=0):
    wish=Counter(frame if new else {})
    fees=Counter()
    orders_pay=Counter()
    stash=stash or {}
    for i in build: wish.update(towers[i]['parts'])
    for i in stage:
        p=phases[i]
        wish[p['item']]+=passengers
        for key in ('fe','mb','s'): fees[key]+=p[key]*passengers
    for i in jobs:
        ticket=orders[i]
        wish.update({k:v*passengers for k,v in ticket['parts'].items()})
        orders_pay['seconds']+=ticket['seconds']*passengers
        orders_pay['punch']+=(i//8+1)*passengers
    costs=Counter()
    jobs_done={}
    baseline=wish.copy()
    demand=wish.copy()
    raw={}
    extra={}
    for k in order:
        if wish[k]<=0:continue
        n=wish[k]
        if k=='botania:rune_water':n=1
        demand[k]=n
        n=max(0,n-stash.get(k,0))
        if n==0:continue
        if k not in recipes:
            raw[k]=n
            continue
        alt=(void and k==U+'eternity' or silk and k==A+'dawn_thread' or
             presses>=1 and k in (P+'cell_component_4k',P+'cell_component_16k') or
             presses>=2 and k==P+'cell_component_64k')
        r=tabs[k][0] if alt else recipes[k]
        size=r['n']
        count=(n+size-1)//size
        if count*size>n: extra[k]=count*size-n
        if k==U+'void_pearl': count+=fail
        jobs_done[k]=count
        wish.update({u:v*count for u,v in r['parts'].items()})
        for word in ('fe','mb','water','ticks','mana','ars','seconds'):costs[word]+=r.get(word,0)*count
    return dict(base=baseline,demand=demand,batches=jobs_done,extra=extra,raw=raw,fees=fees,costs=costs,pay=orders_pay)
default=calc()
def qa():
    # Cross-check the entire mechanical build against the runtime JSON.
    # The physical controller occupies the origin and is not listed in parts.
    hatch_ids={'fluid_input':'blockfluidinputhatch','energy_input':'blockenergyinputhatch',
               'item_input':'blockinputbus','item_output':'blockoutputbus'}
    for station in towers:
        code=station['stage']
        cfg=data(MACH/'overrides/config/modularmachinery/machinery'/('ut_'+code+'.json'))
        unit={('port:'+side+'_'+SIZES[idx]):M+hatch_ids[side] for side,idx in station['ports'].items()}
        request=Counter()
        for key,n in station['parts'].items():
            request[unit.get(key,key)]+=n
        actual=Counter({M+'ut_'+code+'_controller':1})
        positions={(0,0,0)}
        for part in cfg['parts']:
            pos=tuple(part[a]for a in 'xyz')
            chk(pos not in positions,(code,'duplicate position',pos))
            positions.add(pos)
            candidates=part['elements']
            key=candidates if isinstance(candidates,str) else candidates[0]
            if pos==(0,1,0):chk(key==K+'regulator',(code,'governor'))
            actual[key]+=1
        chk(actual==request,(code,actual-request,request-actual))
    chk(sum(sum(t['parts'].values())for t in towers)==1884,'station block count')
    chk(default['demand'].get(K+'regulator',0)==0,'no deployed governors charged')
    chk(calc(build=range(7),passengers=4)['demand'][K+'regulator']==7,'one per build')
    chk(not calc(build=[5,6],stash={K+'regulator':2})['batches'].get(K+'regulator'),'reused governors')
    chk(default['fees']=={'fe':188400000,'mb':457272000,'s':216},'controller totals')
    chk(default['demand'][U+'eternity']==2,'eternity')
    chk(default['demand'][P+'singularity']==2,'singularities')
    chk(default['demand'][A+'ephemeris']==7,'charts')
    chk(default['demand'][A+'orbit_weave']==3,'weave')
    chk(default['demand'][A+'verdant_core']==5,'cores')
    chk(default['demand'][A+'dawn_thread']==11,'thread')
    chk(default['demand'][A+'tide_rune']==12,'seals')
    chk(not calc(stash=default['demand'])['raw'],'stash')
    chk(not calc(stage=(),new=False)['raw'],'empty')
    chk(calc(jobs=suggest)['pay']['punch']==12,'punch')
    for jobs in [[],suggest,range(24)]:
        for build in (range(7),[],[5,6]):
            for presses in range(3):
                for n in (1,2,7):
                    a=calc(passengers=n,build=build,presses=presses,jobs=jobs)
                    chk(a['fees']['fe']==188400000*n,'shared station')
                    chk(a['demand'][U+'eternity']==n+1,'shared eternity')
                    for raw_key,count in a['raw'].items():
                        chk(count>0 and raw_key in names,(raw_key,count))
                        if raw_key.startswith((K,A,L,U,M,'port:')):
                            chk(raw_key in {A+'dew_blossom', A+'moonrice_head'},raw_key)
                    for key,count in a['batches'].items():
                        route=recipes[key]
                        if presses>0 and key.startswith(P+'cell_component_') and key in tabs and (presses==2 or key!=P+'cell_component_64k'):
                            route=tabs[key][0]
                        chk(count*route['n']==a['demand'][key]+a['extra'].get(key,0),key)
    return True
qa()
def emit():
    from printbook import render
    html=render(j(model).replace('<',r'\u003c'))
    chk(not any(tag in html for tag in ['/*MODEL*/','/*ENGINE*/','/*VIEW*/']), 'template marker')
    save('始发站备料核算.html',html)
    flat=[]
    for scenario,kw in [('七站就绪',{}),('省料线路',dict(presses=1)),('补建末两站',dict(build=[5,6])),('全工程含推荐单',dict(build=range(7),jobs=suggest))]:
        x=calc(**kw)
        for k in reversed(order):
            if k not in x['demand']:continue
            route=recipes.get(k)
            if kw.get('presses') and k in (P+'cell_component_4k',P+'cell_component_16k'):route=tabs[k][0]
            flat.append([scenario,k,names[k],x['demand'][k],x['batches'].get(k,''),x['extra'].get(k,''),route['source'] if route else '外采'])
    out='情景\t键\t名称\t需用\t批数\t余料\t配方或来源\n'+'\n'.join('\t'.join(map(str,row)) for row in flat)
    save('tools/核算底表.tsv',out)
if __name__=='__main__':
    emit()
    print('Verified',len(recipes),'routes and',len(order),'items across',len(line),'catalog recipes.')
    print('Baseline',dict(default['costs']))
