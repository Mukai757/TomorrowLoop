"""Read-only checks. Optional --probe-dir and --probe-log compare fresh in-game telemetry."""
from __future__ import annotations
from argparse import ArgumentParser
from collections import Counter
import hashlib
from itertools import combinations
import re
import tomllib
from model import *
from architecture import TOWERS
from processes import PROCESSES, BY_STAGE
from assembly import CRAFT, ADVANCEMENTS, startup, hints
from manual import RECOMMEND, quest_book
import pixel

parser=ArgumentParser()
parser.add_argument('--probe-dir',type=Path,help='WorldAudit inspection folder')
parser.add_argument('--probe-log',type=Path,help='log file with UAM results')
parser.add_argument('--save-evidence',action='store_true',help='save anonymous test counters and batch results')
args=parser.parse_args()
EVIDENCE=ROOT/'evidence'

def read(path): return json.loads(path.read_text('utf8'))
def ensure(ok,message):
    if not ok: raise AssertionError(message)

def docs():
    ids=set()
    for t in TOWERS:
        expected=t.json()
        ensure(read(MM/'machinery'/(t.s.machine+'.json'))==expected,t.s.key+' stale JSON')
        ensure(len(t.groups())==1,t.s.key+' has floating parts')
        x,y,z=t.size
        ensure(max(t.size)<=15 and (x%2,z%2)==(1,1),'chunk dimensions '+t.s.key)
        ensure(t.total==sum(v.count(c) for c in t.table() for level in t.layers() for v in level),'layer coverage '+t.s.key)
        ensure(all(t.table().get(c)==1 for c in '@IFUER'),t.s.key+' incorrect port count')
        ensure(t.layers()[0][-1][x//2-2:x//2+3]=='FI@UE','operator side '+t.s.key)
        ensure(len(expected['parts'])+1==t.total,'controller issue '+t.s.key)
        ensure(t.p[(0,1,0)]=='R',t.s.key+' regulator missing')
        if t.s.key!='rain': ensure(t.table()['L']==2,t.s.key+' lamps')
        ids.update(t.palette[c] for c in t.table())
        for part in expected['parts']:
            value=part['elements']
            if isinstance(value,list):ids.update(value)
        for mod in expected['modifiers']: ids.add(mod['elements'])
        i,l,e,*_=RECOMMEND[t.s.key]
        sets=[]
        for r in BY_STAGE[t.s.key]:
            ensure(r.fluid<=LIQUID[l],r.id+' fluid bottleneck')
            ensure(r.power*5<=ENERGY[e],r.id+' conduit power bottleneck')
            ensure(len(r.items)<=ITEM[i],r.id+' input bottleneck')
            ensure(len(r.outputs)<=1,r.id+' output bottleneck')
            ensure(all(1<=a.amount<=64 for a in r.items+r.outputs),r.id+' stack overflow')
            inputs=set(a.id for a in r.items)
            ensure(len(inputs)==len(r.items),r.id+' duplicate inputs')
            sets.append(inputs)
        for a,b in combinations(sets,2):ensure(not (a<=b or b<=a),t.s.key+' ambiguous recipe')
    ensure(len(set(r.id for r in PROCESSES))==49,'process IDs')
    for r in PROCESSES:
        ensure(read(MM/'recipes'/(r.id+'.json'))==r.as_json(),r.id+' stale JSON')
        ids.update(a.id for a in r.items+r.outputs)
    for key,d in CRAFT.items():
        ensure(read(DATA/'recipes/mm'/(key+'.json'))==d,key+' stale JSON')
        ids.add(d['result']['item'])
        ids.update(x['item'] for x in d['key'].values())
    for key,d in ADVANCEMENTS.items():
        ensure(read(DATA/'advancements/mm'/(key+'.json'))==d,key+' stale JSON')
        ids.add(d['criteria']['seen']['conditions']['items'][0]['items'][0])
    check_graph(ids)
    q=quest_book()
    ensure(read(ROOT/'quests/machinery.json')==q,'stale quest file')
    ids.add(q['icon'])
    graph={};spots=set()
    for node in q['quests']:
        k=node['key']
        p=(node['x'],node['y'])
        ensure(p not in spots and k not in graph,'duplicate point or key '+k)
        spots.add(p);ids.add(node['icon'])
        graph[k]=set(node['deps'])
        for task in node['tasks']+node['rewards']:
            if task=='check':continue
            if 'advancement' in task:
                ensure(task['advancement'].split('/')[-1] in ADVANCEMENTS,k+' missing advancement')
            if 'item' in task: ids.add(task['item'])
    known={'main1.end'}
    for _ in graph:
        known.update(k for k,d in graph.items() if d<=known)
    ensure(set(graph)<=known,'unreachable quests '+str(set(graph)-known))
    ensure(len(q['quests'])==51,'quest count')
    ensure((KUBE/'startup_scripts/ut_mm_registry.js').read_text('utf8').strip()==startup(),'stale startup')
    ensure((KUBE/'client_scripts/ut_mm_tooltips.js').read_text('utf8').strip()==hints(),'stale client hints')
    pngs=pixel.textures()
    ensure(len(pngs)==30,'textures')
    for (directory,k),frames in pngs.items():
        path=TEXTURE/directory/('mm_'+k+'.png')
        data=path.read_bytes()
        ensure(data[:8]==b'\x89PNG\r\n\x1a\n','invalid PNG '+str(path))
        expected=pixel.atlas_strip(directory,frames)
        with pixel.Image.open(path)as tile:
            ensure(tile.size==expected.size,'dimensions '+k)
            ensure(tile.convert('RGBA').tobytes()==expected.tobytes(),'stale texture '+k)
        if len(frames)>1:
            ensure(max(read(path.with_suffix('.png.mcmeta'))['animation']['frames'])<len(frames),k+' animation')
    html=(GUIDE/'七座观测站.html').read_text('utf8')
    ensure('/* EMBED_ARCHIVE */' not in html and '<script src=' not in html,'atlas')
    for s in STAGES: ensure(s.name in html and s.product_name in html,'atlas '+s.key)
    fd=tomllib.loads((OVR/'config/modularmachinery-common.toml').read_text('utf8'))
    ensure(tuple(fd['fluidhatch'].get(k) for k in SIZES)==LIQUID,'fluid capacities')
    ensure(ENERGY==tuple(v//10 for v in fd['energyhatch']['size'].values()),'energy capacities')
    ensure(all(v==0 for v in fd['energyhatch']['limit'].values()),'energy rate flags')
    return ids

def check_graph(ids):
    """Model local dependencies, with the base game's and upstream items as external supplies."""
    local=lambda i:i.startswith(('kubejs:mm_','modularmachinery:ut_'))
    available={i for i in ids if not local(i)}
    made=set()
    for t in TOWERS:
        # Alternatives such as ME hatches are not required for the standard boot path.
        stages=set()
        for _ in range(24):
            for craft in CRAFT.values():
                if all(a['item'] in available for a in craft['key'].values()):available.add(craft['result']['item'])
            if not all(t.palette[c] in available for c in t.table()):continue
            for recipe in BY_STAGE[t.s.key]:
                if all(a.id in available for a in recipe.items):
                    available.update(a.id for a in recipe.outputs)
                    made.add(recipe.id)
                    stages.add(recipe.id)
        ensure(t.s.main in available and t.s.lamp in available,t.s.key+' bootstrap dependency')
        ensure(len(stages)==7,t.s.key+' unavailable side recipes')
    ensure(all(i in available for i in ids),'unmade local items '+str(ids-available))
    ensure(len(made)==49,'unreachable recipes')

def probe(folder,ids):
    contents={line.split('\t')[0] for line in (folder/'items.txt').read_text('utf8').splitlines()}
    ensure(ids<=contents,'missing items '+str(ids-contents))
    fluids=set((folder/'fluids.txt').read_text('utf8').splitlines())
    ensure({PLASMA,'minecraft:water'}<=fluids,'fluids')
    adv=set((folder/'advancements.txt').read_text('utf8').splitlines())
    ensure(all('underneathtime:mm/'+id in adv for id in ADVANCEMENTS),'missing advancement')
    rows={}
    for line in (folder/'recipes.tsv').read_text('utf8').splitlines():
        bits=line.split('\t')
        if bits[0].startswith('underneathtime:mm/'): rows[bits[0].split('/')[-1]]=bits
    ensure(set(rows)==set(CRAFT),'missing or unexpected crafting recipes')
    for key,obj in CRAFT.items():
        ensure(rows[key][2]==obj['result']['item'] and int(rows[key][3])==obj['result']['count'],key+' crafting result')
    print(f'PASS actual registry {len(ids)} referenced items, {len(rows)} recipes, {len(ADVANCEMENTS)} advancements')

def digest():
    d=hashlib.sha256()
    for folder in (MM,DATA):
        for file in sorted(folder.rglob('*.json')):
            d.update(file.relative_to(OVR).as_posix().encode())
            d.update(json.dumps(read(file),sort_keys=True,ensure_ascii=False).encode('utf8'))
    d.update(json.dumps(tomllib.loads((OVR/'config/modularmachinery-common.toml').read_text('utf8')),sort_keys=True).encode())
    return d.hexdigest()

def runtime(log):
    src=log.read_text('utf8',errors='replace')
    ensure('UAM ALL PASS batches=51 failures=0 tiers=34' in src,'missing run completion')
    ensure('UAM loaded 50 workbench recipes, 34 tier recipes with exact NBT on input and output' in src,'missing NBT check')
    expected={r.id:r for r in PROCESSES}
    records=['recipe\tobserved_output\tquantity\tmeasured_ticks\tFE_used']
    seen=set()
    for key,obj,amount,ticks,power in re.findall(r'UAM PASS (\w+(?:\+\w+)?) -> ([^ ]+) x(\d+) ticks=(\d+) consumed=(\d+) FE',src):
        base,_,gear=key.partition('+')
        row=expected[base]
        factor={'':1,'accelerator':1.5,'reclaimer':.625}[gear]
        duration={'':1,'accelerator':.5,'reclaimer':1.25}[gear]
        ensure(key not in seen,key+' repeated result')
        seen.add(key)
        ensure(row.outputs[0]==Stack(obj,int(amount)),key+' actual output')
        ensure(row.consumption*factor==int(power),key+' energy')
        ensure(0<=int(ticks)-row.ticks*duration<=50,key+' tick time')
        records.append('\t'.join([key,obj,amount,ticks,power]))
    ensure(set(expected)<=seen and len(seen)==51,'batch coverage')
    print('PASS all 49 recipes and two regulator variants used expected energy and yielded expected outputs.')
    if args.save_evidence:
        write(EVIDENCE/'batches.tsv','\n'.join(records))
        write(EVIDENCE/'logic.sha256',digest())
    return records

if __name__=='__main__':
    ids=docs()
    print(f'PASS {len(TOWERS)} structures, {sum(t.total for t in TOWERS)} blocks, {sum(t.size[1] for t in TOWERS)} layers, 49 recipes, 51 quests and 30 images')
    if args.probe_dir:probe(args.probe_dir,ids)
    if args.probe_log:runtime(args.probe_log)
    f=EVIDENCE/'logic.sha256'
    if f.exists():
        ensure(digest()==f.read_text('utf8').strip(),'production logic changed since evidence was taken')
        print('PASS logic matches audited versions.')
