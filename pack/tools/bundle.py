"""Build the private, local 1.20.1 client from the pinned library inventory and project outputs."""
from __future__ import annotations
from pathlib import Path, PurePosixPath
import argparse
import csv
import hashlib
import io
import json
import os
import re
import shutil
import urllib.request
import zipfile
from concurrent.futures import ThreadPoolExecutor

ROOT = Path(__file__).resolve().parents[1]
DIR = ROOT.parent
BASE = 'UT-Loop-1.20.1-1.0.0'
VERSION = '1.0.0'
MC = '1.20.1'
FORGE = '47.4.10'
NAME = '时空深渊 · 明日环线'
DEV = DIR/'mod'/'build'/'libs'
LOCK = json.loads((ROOT/'libraries.lock.json').read_text('utf8'))
PRIVATE = '个人本机游玩。第三方文件仍受各自许可约束，未经核对请勿公开转发。'

def sha(buf):
    return hashlib.sha256(buf).hexdigest()

def safe(key):
    p = PurePosixPath(key)
    if not key or p.is_absolute() or '..' in p.parts or '\\' in key or ':' in key or key != p.as_posix():
        raise ValueError(key)
    return key

def encoded(obj):
    return (json.dumps(obj, indent=2, ensure_ascii=False)+'\n').encode('utf8')

def library(cache, rec, fetch=False):
    name = safe(rec['name'])
    assert name.endswith('.jar') and '/' not in name
    for loc in [cache, cache/'lib-cache', cache/'mm-libs', cache/'jei']:
        path = loc/name
        if path.is_file():
            raw = path.read_bytes()
            if sha(raw) != rec['sha256'] or len(raw) != rec['size'] or hashlib.sha512(raw).hexdigest() != rec['sha512']:
                raise ValueError('Integrity mismatch: '+str(path))
            return path
    if not fetch:
        raise FileNotFoundError('Missing '+name+' (see --fetch or place a verified copy in --cache)')
    reasons = []
    for url in rec['downloads']:
        if not url.startswith('https://'):
            raise ValueError('HTTPS required')
        try:
            req = urllib.request.Request(url,headers={'User-Agent':'Mukai-UT-rebuild/1.0.0'})
            with urllib.request.urlopen(req,timeout=90) as source:
                raw = source.read(rec['size']+1)
            if len(raw) != rec['size'] or sha(raw) != rec['sha256'] or hashlib.sha512(raw).hexdigest() != rec['sha512']:
                raise ValueError('File content mismatch')
            cache.mkdir(parents=True,exist_ok=True)
            with (cache/name).open('xb') as dst:
                dst.write(raw)
            return cache/name
        except (OSError,ValueError) as e:
            reasons.append(str(e))
    raise OSError(f"Cannot obtain {name}. See {rec['source']}: {reasons}")

def runtime(cache, fetch):
    assert len(LOCK)==130 and len(set(i['name'].casefold() for i in LOCK))==len(LOCK)
    with ThreadPoolExecutor(max_workers=4) as pool:
        jars=dict(zip([r['name'] for r in LOCK],pool.map(lambda rec:library(cache,rec,fetch), LOCK)))
    meta = [x.copy() for x in LOCK]
    for modid,title in [('underneathtime','核心模组'),('utline','整合包附属')]:
        p=DEV/f'{modid}-{MC}-{VERSION}.jar'
        raw=p.read_bytes()
        with zipfile.ZipFile(io.BytesIO(raw)) as z:
            assert z.testzip() is None and 'META-INF/mods.toml' in z.namelist()
            assert all(not re.search(r'/(test|utprobe|preview)/|^data/.+/structures/empty.nbt',n) for n in z.namelist())
            assert ('cn/mukai/utline/RingLine.class' in z.namelist())==(modid=='utline')
            assert ('cn/mukai/underneathtime/UnderneathTime.class' in z.namelist())==(modid=='underneathtime')
            if modid=='underneathtime':
                assert 'cn/mukai/underneathtime/EmptyVessel.class' in z.namelist()
                assert 'cn/mukai/underneathtime/compat/AbyssJei.class' in z.namelist()
        meta.append(dict(name=p.name,category=title,mods=[modid],license='本地项目',source='mod/' if modid=='underneathtime' else 'pack/parts/railway/',size=len(raw),sha256=sha(raw)))
        jars[p.name]=p
    contents={'mods/'+k:v for k,v in jars.items()}
    assert len(jars)==132
    for base in sorted((ROOT/'parts').glob('*/overrides')):
        for p in sorted(base.rglob('*')):
            if not p.is_file():continue
            key=safe(p.relative_to(base).as_posix())
            assert key.split('/')[0] in {'config','kubejs','defaultconfigs','resourcepacks','options.txt'}, key
            assert not p.is_symlink() and p.suffix not in ('.log','.tmp','.bak','.class','.jar','.exe','.ps1','.bat'),p
            if key in contents and contents[key].read_bytes()!=p.read_bytes():
                raise ValueError(f'Duplicate {key} from {contents[key]} and {p}')
            if p.suffix=='.json':
                json.loads(p.read_text('utf8'))
            contents[key]=p
    assert len([k for k in contents if k.startswith('config/ftbquests/quests/chapters/') and k.endswith('.snbt')])==23
    assert len({k.casefold() for k in contents})==len(contents)
    assert len([k for k in contents if '/advancements/practice/' in k])==213
    return contents,meta

def zipper(path,records):
    dest=path.with_suffix(path.suffix+'.building')
    with zipfile.ZipFile(dest,'w') as z:
        for n,src in records:
            k=safe(n)
            entry=zipfile.ZipInfo(k,(2026,12,20,13,0,0))
            entry.create_system=3
            entry.external_attr=0o100644<<16
            buf=src.read_bytes() if isinstance(src,Path) else src
            z.writestr(entry,buf,compress_type=zipfile.ZIP_STORED if k.endswith(('.jar','.png')) else zipfile.ZIP_DEFLATED,compresslevel=7)
    with zipfile.ZipFile(dest) as z:
        assert z.testzip() is None
        assert len(z.namelist())==len(set(z.namelist()))
        assert all('utpackaudit' not in f for f in z.namelist())
    dest.replace(path)
    print(path.name,path.stat().st_size)

def verify(pack,contents=None):
    with zipfile.ZipFile(pack) as z:
        index = json.loads(z.read('modrinth.index.json'))
        assert index['formatVersion']==1 and index['game']=='minecraft' and index['files']==[]
        assert index['dependencies']=={'minecraft':MC,'forge':FORGE}
        paths={safe(k):z.getinfo(k).file_size for k in z.namelist()}
        assert all(k.startswith('overrides/') or k=='modrinth.index.json' for k in paths)
        assert len([k for k in paths if k.startswith('overrides/mods/') and k.endswith('.jar')])==132
        inventory={k[10:]:sha(z.read(k)) for k in sorted(paths) if k.startswith('overrides/')}
        if contents is not None:
            assert inventory=={k:sha(p.read_bytes()) for k,p in contents.items()}
        return inventory

def make(out,cache,fetch=False,multi=False):
    out.mkdir(exist_ok=True,parents=True)
    contents,meta=runtime(cache,fetch)
    index=dict(formatVersion=1,game='minecraft',versionId=VERSION,name=NAME,
        summary='跟随第十三刻的钟声，穿过三座旧城，修复七座观测站，让明天的第一班列车出站。'+PRIVATE,
        files=[],dependencies={'minecraft':MC,'forge':FORGE})
    archive=out/(BASE+'.mrpack')
    zipper(archive,[('modrinth.index.json',encoded(index)),*[('overrides/'+k,contents[k]) for k in sorted(contents)]])
    hashes=verify(archive,contents)
    (out/'实例文件.sha256').write_text(''.join(f'{sig}  {k}\n' for k,sig in hashes.items()),encoding='utf8')
    with (out/'模组与来源.csv').open('w',encoding='utf-8-sig',newline='') as dst:
        writer=csv.writer(dst)
        writer.writerow(['类别','模组标识','文件','字节数','SHA-256','文件声明的许可','来源或对应源码'])
        for x in sorted(meta,key=lambda x:(x['category'],x['name'])):
            writer.writerow([x['category'],' + '.join(x['mods']),x['name'],x['size'],x['sha256'],x['license'],x['source']])
    if multi:
        component=dict(formatVersion=1,components=[
            {'uid':'org.lwjgl3','version':'3.3.1','dependencyOnly':True},
            {'uid':'net.minecraft','version':MC,'important':True},
            {'uid':'net.minecraftforge','version':FORGE}])
        cfg='[General]\nInstanceType=OneSix\nname='+NAME+'\niconKey=utline\nOverrideMemory=true\nMinMemAlloc=1024\nMaxMemAlloc=8192\n'
        multi=out/'其他启动器'
        multi.mkdir(exist_ok=True)
        m=multi/(BASE+'-MultiMC.zip')
        entries=[('UT-Loop/instance.cfg',cfg.encode('utf8')),('UT-Loop/mmc-pack.json',encoded(component)),('UT-Loop/utline.png',ROOT/'docs/utline.png')]
        zipper(m,entries+[('UT-Loop/.minecraft/'+k,contents[k]) for k in sorted(contents)])
        with zipfile.ZipFile(m) as z:
            assert all(sha(z.read('UT-Loop/.minecraft/'+k))==sig for k,sig in hashes.items())
    print('Byte-for-byte verified',len(hashes),'files including',len(meta),'mods')
    return archive

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--out',type=Path,default=ROOT/'dist')
    parser.add_argument('--cache',type=Path,default=Path(os.environ.get('UT_CACHE',ROOT/'.library-cache')))
    parser.add_argument('--fetch',action='store_true',help='Fetch only missing third-party files from the lockfile URLs and verify both hashes')
    parser.add_argument('--multi',action='store_true',help='Also package a MultiMC layout')
    parser.add_argument('--verify',type=Path,help='Read an installed modpack archive without changing files')
    cli=parser.parse_args()
    if cli.verify:
        print('Verified',len(verify(cli.verify)),'entries in',cli.verify.name)
    else:
        make(cli.out,cli.cache,cli.fetch,cli.multi)
