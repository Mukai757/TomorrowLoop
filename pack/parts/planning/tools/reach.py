"""Conservative forward check for workshop unlocks. Use the same argv as build.py."""
from build import *
from collections import namedtuple

Rule=namedtuple('Rule','source parts output')
rules=[]
def rule(src,parts,products):
    if isinstance(products,str): products=[products]
    rules.append(Rule(src,set(parts),set(products)))
def mat(o):
    if isinstance(o,str):
        return {o} if ':' in o else set()
    return set(id_counts(o,'item'))|set(id_counts(o,'fluid'))

energy='@power'
plasma=U+'chronoplasm'
magic='@altar'
pins={'ae2:inscriber','ae2:charger','ae2:condenser'}
mek={'mekanism:enriching':'mekanism:enrichment_chamber','mekanism:crushing':'mekanism:crusher','mekanism:combining':'mekanism:combiner'}
thermal={'thermal:'+x:'thermal:machine_'+x for x in 'bottler chiller crucible pulverizer press smelter'.split()}
factory={**mek,**thermal,'ae2:inscriber':'ae2:inscriber','ae2:charger':'ae2:charger','create:mechanical_crafting':'create:mechanical_crafter'}
precursors=set(chain.from_iterable([pins,mek.values(),thermal.values()]))|{P+'singularity'}
for rid in catalog['removed']:precursors.add(registry[rid][1])
raw_chapter=read(CORE.parents[3]/'resources/underneathtime/chronicle.txt')
for rid,(typ,out,n,parts) in registry.items():
    if rid in line:continue
    if typ=='crafting' and (rid.startswith((C,U+'gear/')) or out in precursors):
        rule(rid,parts.split(),out)
    if typ=='ae2:inscriber' and rid.startswith('ae2:') and 'minecraft:air' not in out and parts:
        precursors.add(out)
        rule(rid,parts.split()+[energy,P+'inscriber'],out)
for rid,raw in line.items():
    o=raw.get('result',raw.get('results',raw.get('output')))
    # Ignore stochastic secondary outputs. They cannot be used as the sole route into a required component.
    if isinstance(o,list):o=o[0]
    feed=mat({k:v for k,v in raw.items() if k not in ('result','results','output','secondaries')})
    typ=raw['type']
    if typ in factory:feed.add(factory[typ])
    if typ.startswith(('ae2:','thermal:','mekanism:')):feed.add(energy)
    rule(rid,feed,mat(o))
    chk(mat(o),(rid,'unknown result',o))
rule('collect time',[U+'second_producer'],plasma)
rule('generate power',[U+'space_producer_0'],energy)
rule('rite station',[U+'astrolabe',U+'pedestal',U+'time_altar'],magic)
for name,aspect,a,b,c,d,e,cost,v,n in re.findall(r'rite\("([^"]+)",(\d+),"([^"]+)","([^"]+)","([^"]+)","([^"]+)","([^"]+)",(\d+),"([^"]+)",(\d+)\)',RITES):
    rule('rite '+name,[magic,*map(ut,[a,b,c,d,e])],ut(v))
for k,a,na,b,nb,v,n,t,mb,fe in raw_plans:
    feed=[U+k.lower(),ut(a)]
    if nb:feed.append(ut(b))
    if mb:feed.append(plasma)
    if fe:feed.append(energy)
    if k in ('SPINDLE','DISTILLER','RIFT_MINER'):
        feed.extend(U+s for s in ('brass_casing','star_inlay','obsidian_bricks','rift_glass'))
    rule('core '+k+' '+a+' + '+b,feed,ut(v))
rule('gather petals',[U+'chronostice'],U+'chronostice_petals')
rule('early freight',[F+'timetable',B+'bread',B+'torch'],F+'punch')
rule('meteorite without silk touch',[P+'mysterious_cube'],[P+x+'_press' for x in ('silicon','logic_processor','engineering_processor','calculation_processor')])
rule('AE2 condenser',[P+'condenser',P+'cell_component_64k'],P+'singularity')
rule('star garden harvest',[A+'moonrice_seed'],A+'moonrice_head')
rule('star garden harvest',[A+'dawnflower_seed'],A+'dew_blossom')
for rid,(typ,out,n,parts) in registry.items():
    if rid.startswith(Y) and parts:
        rule(rid,parts.split(),out)
    if rid==J+'regulator':
        rule(rid,parts.split(),out)
for m,name,src,dst,spec in re.findall(r"(imbue|enchant)\('(\w+)', ([\w':]+), ([\w':]+), \d+, \d+, \[(.*?)\]\);",js,flags=re.S):
    rid=Y+('apparatus/' if m=='enchant' else 'chamber/')+name
    feed=[resolve(src)]+ring(spec)
    chk(rid in registry and set(feed)<=names.keys() and resolve(dst) in names,rid)
    rule(rid,feed,resolve(dst))
for name,src,dst in re.findall(r"crush\('(\w+)', (\w+), (\w+), \d+\);",js):
    rule(Y+'crush/'+name,[resolve(src)],resolve(dst))
for k,r in recipes.items():
    rid=r['source']
    if rid.startswith(('core ','核心 ·','ut_',Y)) or rid in line:continue
    if k.startswith((K,A,M,'port:',P)):
        if k.startswith(P):precursors.add(k)
        rule(rid,r['parts'].keys(),k)
for t in towers:
    rule('assemble '+t['stage'],t['parts'].keys(),'@'+t['stage'])
for q in sorted((MACH/'overrides/config/modularmachinery/recipes').glob('ut_*.json')):
    x=data(q)
    clauses=x['requirements']
    in_items=[c['item'] for c in clauses if 'item' in c and c['io-type']=='input']
    in_fluid=[c['fluid'] for c in clauses if 'fluid' in c and c['io-type']=='input']
    out_items=[c['item'] for c in clauses if 'item' in c and c['io-type']=='output']
    rule(q.stem,['@'+x['machine'].removeprefix('ut_'),energy,*in_items,*in_fluid],out_items)
    chk(set(in_items+out_items)<=names.keys(),q.name)
    chk(set(in_fluid)<=fluid_names,q.name)
# External seeds are vanilla/third-party components, registered raw ores and ordinary fluids.
# AE2 printed circuits and workbench dependencies are expanded above. No rewards or boss drops are seeded.
def internal(k):
    return k.startswith((U,L,A,F,K,M,'port:','@')) or k in precursors
external=set(x for r in rules for x in r.parts if not internal(x))
seeds=external|{U+k for k in ('timesand_ore','deep_time_ore','void_ore')}
def solve(blocked=()):
    known=seeds.copy()
    route={}
    while True:
        more=set()
        for rule_no,(rid,inputs,outputs) in enumerate(rules):
            if not inputs<=known:continue
            for k in outputs-known-more-set(blocked):
                route[k]=rule_no
                more.add(k)
        if not more:return known,route
        known.update(more)

known,route=solve()
def unknown(rules):
    return {r.source:sorted(r.parts-known) for r in rules if not r.parts<=known}
def report():
    print('Fixed point:',len(known),'keys and',len(route),'discoveries from',len(seeds),'seeds')
    print('Catalog:',sum(r.parts<=known for r in rules if r.source in line),'of',len(line))
    print('Native MMC:',sum(r.parts<=known for r in rules if r.source.startswith('ut_')),'of 49')
    print('Astral:',sum(r.parts<=known for r in rules if r.source.startswith(Y)),'of 63')
    needed={k for k in order if internal(k)}|{p['item'] for p in phases}
    needed|={U+y for y in ('gear_socket','gear_sword','umbra_seal','echo_seal','abyss_seal','year_producer','eternity')}
    needed|={U+x.split('|')[1] for x in raw_chapter.splitlines() if '|' in x and U+x.split('|')[1] in names}
    print('Required targets missing',sorted(needed-known))
    print('Unsolved catalog',unknown([r for r in rules if r.source in line]))
    print('Unsolved MMC',unknown([r for r in rules if r.source.startswith('ut_')]))
    print('Unsolved star garden',unknown([r for r in rules if r.source.startswith(Y)]))
    for t in towers:
        minus,_=solve({'@'+t['stage']})
        block=[n for n in ('day_producer','spindle','month_producer','year_producer','eternity') if U+n not in minus]
        caps=[str(i+1) for i,q in enumerate(phases) if q['item'] not in minus]
        print(t['stage'],'stops',','.join(block) or 'no UT machines','and stages',','.join(caps) or 'none')
    return needed
if __name__=='__main__':
    required=report()
    chk(not required-known,'missing key production path')
    chk(sum(r.source.startswith(Y) for r in rules)==63,'star garden catalog changed')
    chk(sum(r.source.startswith('ut_') for r in rules)==49,'MMC catalog changed')
    chk(not unknown([r for r in rules if r.source in line or r.source.startswith(('ut_',Y))]),'missing production branch')
