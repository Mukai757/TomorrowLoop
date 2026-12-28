"""Build a private, loopback-only UT Loop 1.20.1 server overlay from the full local .mrpack.
Python 3.11+ standard library. No requests, installation, EULA update or server launch.
"""
from __future__ import annotations
import argparse
import collections
import hashlib
import io
import json
import os
from pathlib import Path
import re
import tomllib
import zipfile

HERE=Path(__file__).resolve().parent
MC='1.20.1'
FORGE='47.4.10'
OWN={'underneathtime-1.20.1-1.0.0.jar':'underneathtime','utline-1.20.1-1.0.0.jar':'utline'}
OMIT={
    'athena':'Chipped 烘焙模型加载器，对方仅在 CLIENT 声明必需',
    'fusion':'Connected Glass 连纹模型，对方仅在 CLIENT 声明必需',
    'betteradvancements':'进度界面',
    'betterf3':'调试界面',
    'controlling':'按键检索界面',
    'durabilitytooltip':'物品耐久提示',
    'embeddium':'客户端渲染管线，含 Rubidium 兼容标识',
    'entityculling':'视野遮挡剔除',
    'jecharacters':'拼音检索',
    'jeresources':'JEI 资源与掉落页，专服不做额外采样',
    'justenoughprofessions':'JEI 职业页',
    'modelfix':'模型缝隙修复',
    'mousetweaks':'鼠标操作',
    'oculus':'光影加载器',
    'searchables':'本包供 Controlling 检索控件使用',
    'sodiumdynamiclights':'动态光源渲染',
    'sodiumoptionsapi':'客户端图形选项接口'
}
PREFIX='overrides/'
OWN_REQUIRED={
    'config/ftbquests/quests/data.snbt',
    'config/ftbquests/quests/chapter_groups.snbt',
    'config/modularmachinery-common.toml',
    'kubejs/startup_scripts/ut_astral.js',
    'kubejs/startup_scripts/ut_mm_registry.js',
    'kubejs/startup_scripts/utline_items.js',
    'kubejs/server_scripts/ut_astral.js',
    'config/ftbquests/quests/chapters/freight.snbt',
    'config/ftbquests/quests/chapters/machinery.snbt',
    *{'config/ftbquests/quests/chapters/main%d.snbt'%i for i in range(1,8)}
}
SERVER_PROPS="""# UT Loop local server. Bind only to this computer. Keep online account verification enabled.
server-ip=127.0.0.1
server-port=25565
online-mode=true
enforce-secure-profile=true
enable-rcon=false
enable-query=false
enable-status=true
enable-command-block=false
white-list=false
level-name=UTLoopLocal
gamemode=survival
difficulty=normal
max-players=6
view-distance=8
simulation-distance=5
spawn-protection=0
motd=UT Loop 13  |  Local Forge 1.20.1
"""
def check(ok,problem):
    if not ok:raise ValueError(str(problem))

def sha(buf):
    return hashlib.sha256(buf).hexdigest()

def guard(name):
    check(name and not name.startswith('/') and '\\' not in name and not re.search(r'[\x00-\x1f:"<>|?*]',name),('unsafe path',name))
    for part in name.split('/'):
        check(part not in ('','.','..') and part.rstrip(' .')==part and not re.match(r'^(?:CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(?:\.|$)',part,re.I),('unsafe path segment',part))
    check('utpackaudit' not in name.casefold(), 'test probe detected')

def kind(name):
    if name.startswith('mods/') and name.endswith('.jar') and name.count('/')==1:return 'jar'
    if name.startswith('kubejs/data/') and name.endswith('.json'):return 'data'
    if name.startswith('config/modularmachinery/machinery/') and name.endswith('.json'):return 'machines'
    if name.startswith('config/modularmachinery/recipes/') and name.endswith('.json'):return 'processes'
    if name.startswith('config/ftbquests/quests/') and name.endswith('.snbt'):return 'quests'
    if name=='config/modularmachinery-common.toml':return 'settings'
    if name.startswith(('kubejs/startup_scripts/','kubejs/server_scripts/')) and name.endswith('.js'):return 'scripts'
    if name.startswith(('kubejs/assets/','kubejs/client_scripts/')) or name=='options.txt':return 'skip'
    raise ValueError('Unexpected override. Check the pack version and review '+name)

def inspect(raw,depth=0):
    """Forge metadata incl. bundled JiJ libraries. Never load classes."""
    check(depth<6,'excessive nested jar depth')
    ids=set()
    hard=[]
    with zipfile.ZipFile(io.BytesIO(raw)) as jar:
        entries=set(jar.namelist())
        if 'META-INF/mods.toml' in entries:
            doc=tomllib.loads(jar.read('META-INF/mods.toml').decode('utf-8-sig'))
            mids={m['modId'] for m in doc.get('mods',[])}
            check(not any('utpackaudit' in k.lower() for k in mids),'audit mod must not be bundled')
            ids.update(mids)
            dep=doc.get('dependencies',{})
            if isinstance(dep,list):dep={'/'.join(sorted(mids)):dep}
            for frm,reqs in dep.items():
                for r in reqs:
                    if r.get('mandatory') and r.get('side','BOTH') in ('BOTH','SERVER'):
                        hard.append((frm,r['modId']))
        if 'META-INF/jarjar/metadata.json' in entries:
            for sub in json.loads(jar.read('META-INF/jarjar/metadata.json')).get('jars',[]):
                path=sub['path']
                guard(path)
                check(path in entries,('missing nested jar',path))
                ns,nd=inspect(jar.read(path),depth+1)
                ids.update(ns)
                hard.extend(nd)
    return ids,hard

def discover(archive,lock):
    source=json.loads(lock.read_text('utf-8-sig'))
    ref={row['name']:row for row in source}
    check(len(source)==len(ref)==130,'Expected a 130-entry libraries.lock.json')
    index=json.loads(archive.read('modrinth.index.json'))
    check(index['game']=='minecraft' and index['formatVersion']==1,'Wrong modpack format')
    check(index['dependencies']==dict(minecraft=MC,forge=FORGE),'Wrong MC/Forge release')
    check(not index.get('files'),'Use the full local .mrpack with embedded overrides/mods')
    all_paths={}
    insensitive=set()
    for entry in archive.infolist():
        if entry.is_dir() or entry.filename=='modrinth.index.json':continue
        check(entry.filename.startswith(PREFIX),'Unexpected archive member '+entry.filename)
        path=entry.filename[len(PREFIX):]
        guard(path)
        check(path.casefold() not in insensitive,('duplicate path',path))
        insensitive.add(path.casefold())
        check(entry.file_size<160*1024*1024, ('oversize file',path))
        check((entry.external_attr>>16)&0o170000!=0o120000,('symlink',path))
        all_paths[path]=kind(path)
    check(OWN_REQUIRED<=all_paths.keys(),('missing required files',OWN_REQUIRED-all_paths.keys()))
    check({k[5:] for k,v in all_paths.items() if v=='jar'}==ref.keys()|OWN.keys(),'JAR set differs from 130 locked files plus core and railway')
    counters=collections.Counter(all_paths.values())
    check(counters['machines']==7 and counters['processes']==49,'Expected 7 machines and 49 processes')
    check(counters['data']>0 and counters['scripts']>=4 and counters['quests']>=20,'Missing gameplay files')
    active=set()
    hard=[]
    omitted={}
    rows=[]
    selected=[]
    jars={}
    for path,category in sorted(all_paths.items()):
        if category=='skip':continue
        if category!='jar':
            payload=archive.read(PREFIX+path)
            check(bool(payload),('empty payload',path))
            if path.endswith('.json'):json.loads(payload)
            if path.endswith('.toml'):tomllib.loads(payload.decode('utf-8-sig'))
            selected.append(path)
            continue
        name=path[5:]
        raw=archive.read(PREFIX+path)
        digest=sha(raw)
        r=ref.get(name)
        if r:
            check(digest==r['sha256'] and len(raw)==r['size'],('Locked jar differs',name))
        ids,links=inspect(raw)
        check(ids,('No Forge metadata',name))
        if name in OWN:check(OWN[name] in ids,('Unknown custom mod',name,ids))
        ignore=ids&OMIT.keys()
        if ignore:
            check(len(ignore)==1,(name,ignore))
            mask=next(iter(ignore))
            check(mask not in omitted,('duplicate client module',mask))
            omitted[mask]=name
        else:
            active.update(ids)
            hard.extend(links)
            selected.append(path)
            jars[path]=digest
        rows.append(dict(file=name,sha256=digest,ids=sorted(ids),side='client' if ignore else 'both',
                         source=r.get('source','') if r else '本地自研',license=r.get('license','') if r else '随本地整合包提供'))
    missing={pair for pair in hard if pair[1] not in active|{'minecraft','forge','java'}}
    check(not missing,('Missing SERVER/BOTH dependency IDs',missing))
    check(omitted.keys()==OMIT.keys(),('Check client-only rules',OMIT.keys()-omitted.keys()))
    check({'underneathtime','utline','ftbquests','ae2','kubejs','thermal','modularmachinery','jei','jade'}<=active,'Required gameplay mod missing')
    check(len(jars)==132-len(OMIT),'Unexpected server JAR count')
    counts=dict(collections.Counter(all_paths[p] for p in selected))
    return selected,jars,dict(version=index['versionId'],minecraft=MC,forge=FORGE,
          checked_forge_ids=len(active),checked_hard_links=len(hard),counts=counts,files=rows,
          client_modules=[dict(modId=k,file=omitted[k],reason=v) for k,v in OMIT.items()])

def add(zipout,path,payload):
    guard(path)
    info=zipfile.ZipInfo(path,(2026,1,1,0,0,0))
    info.create_system=3
    info.external_attr=0o100644<<16
    info.compress_type=zipfile.ZIP_STORED if path.endswith('.jar') else zipfile.ZIP_DEFLATED
    zipout.writestr(info,payload)

def build(args):
    with zipfile.ZipFile(args.pack) as source:
        selected,jars,report=discover(source,args.lock)
        print('Checked',report['checked_forge_ids'],'Forge IDs and',report['checked_hard_links'],'mandatory SERVER/BOTH declarations')
        print('Archive contents',report['counts'],'| client omissions',len(OMIT))
        if args.check:return
        target=args.output.absolute()
        check(target.suffix.lower()=='.zip','Output must be a new .zip file')
        check(not target.exists(),'Output already exists. Choose a different filename.')
        manual=(HERE/'本机联机说明.md').read_bytes()
        generated={
          'server.properties':SERVER_PROPS.encode('ascii'),
          '本机联机说明.md':manual,
          '联机文件清单.json':json.dumps(report,ensure_ascii=False,indent=2).encode('utf8'),
          '客户端保留项.tsv':('\ufeff模组 ID\t仅客户端保留文件\t本变体剔除理由\n'+
              '\n'.join('\t'.join((r['modId'],r['file'],r['reason'])) for r in report['client_modules'])+'\n').encode('utf8')}
        target.parent.mkdir(parents=True,exist_ok=True)
        with zipfile.ZipFile(target,'x',allowZip64=True) as output:
            for path in selected:add(output,path,source.read(PREFIX+path))
            for path,payload in generated.items():add(output,path,payload)
    with zipfile.ZipFile(target) as output:
        check(output.testzip() is None,'Archive checksum failed')
        check(set(output.namelist())==set(selected)|generated.keys(),'Output contents differ from plan')
        for p,digest in jars.items():check(sha(output.read(p))==digest,('Modified jar',p))
    with target.open('rb') as f:
        print('SHA256',hashlib.file_digest(f,'sha256').hexdigest())
    print('Ready',target)

if __name__=='__main__':
    cli=argparse.ArgumentParser(description='UT Loop private dedicated-server bundle, no installation or downloads.')
    cli.add_argument('pack',type=Path,help='Full local .mrpack with 132 JARs in overrides/mods/')
    cli.add_argument('output',nargs='?',type=Path,help='New .zip file, existing files are never overwritten')
    cli.add_argument('--check',action='store_true',help='Validate only')
    cli.add_argument('--lock',type=Path,default=HERE.parent/'libraries.lock.json')
    conf=cli.parse_args()
    if not conf.output and not conf.check:cli.error('Please provide a new .zip output path or use --check')
    build(conf)
