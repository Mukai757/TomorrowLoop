"""Read the exact recipe schemas from user-supplied Forge JARs, never launch the game."""
from __future__ import annotations
import json, os, sys, zipfile, collections, pathlib, re
if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")
JARS=pathlib.Path(os.environ.get('UT_ASTRAL_MODS','mods'))
NAMES={
    'botania':'Botania-1.20.1-450-FORGE.jar',
    'ars_nouveau':'ars_nouveau-1.20.1-4.12.7-all.jar',
    'farmersdelight':'FarmersDelight-1.20.1-1.2.9.jar',
    'kubejs':'kubejs-forge-2001.6.5-build.16.jar',
    'rhino':'rhino-forge-2001.2.3-build.10.jar',
}
def files(key):
    return zipfile.ZipFile(JARS/NAMES[key])
def recipes(key):
    with files(key) as z:
        for p in z.namelist():
            if not p.startswith('data/'+key+'/recipes/') or not p.endswith('.json'):
                continue
            try:
                obj=json.loads(z.read(p))
            except Exception:
                continue
            yield p,obj
def lang(key,code="zh_cn"):
    with files(key) as z:
        d=json.loads(z.read('assets/'+key+'/lang/'+code+'.json').decode('utf-8-sig'))
    prefix=('item.'+key+'.','block.'+key+'.')
    return {k.split('.',2)[-1]:v for k,v in d.items() if k.startswith(prefix)}
if __name__=='__main__':
    mode=sys.argv[1]
    keys=list(NAMES)[:3] if len(sys.argv)<3 or sys.argv[2]=='all' else [sys.argv[2]]
    pat=re.compile(sys.argv[3] if len(sys.argv)>3 else '.',re.I)
    for key in keys:
        print(key)
        if mode=='types':
            print(collections.Counter(o['type'] for p,o in recipes(key)))
        elif mode=='recipe':
            seen=set()
            for p,o in recipes(key):
                if pat.search(o.get('type','')) and o.get('type') not in seen:
                    print(p,json.dumps(o,ensure_ascii=False))
                    seen.add(o['type'])
        elif mode=='get':
            for p,o in recipes(key):
                if pat.search(p):print(p,json.dumps(o,ensure_ascii=False))
        elif mode=='list':
            with files(key) as z:
                print('\n'.join(p for p in z.namelist() if pat.search(p)))
        elif mode=='lang':
            cn,en=lang(key),lang(key,"en_us")
            print('\n'.join(k+' '+cn.get(k,v) for k,v in sorted(en.items()) if pat.search(k)))
