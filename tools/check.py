"""Check pinned inputs and game data without starting Minecraft or fetching mods."""
from __future__ import annotations
import argparse
import json
import re
import subprocess
import sys
from pathlib import Path
from urllib.parse import urlsplit
import zipfile

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / 'pack'
REF = 'pack/qa/reference'
MOD = ROOT / 'mod'
PARTS = PACK / 'parts'
REVIEW = PARTS / 'quests/review'
PY = sys.executable


def run(*args):
    print('+', *args, flush=True)
    subprocess.run(args, cwd=ROOT, check=True)


def load(path):
    return json.loads(path.read_text(encoding='utf-8-sig'))


def module():
    if not (MOD/'gradlew').is_file() or not (MOD/'src/main/resources/underneathtime/chronicle.txt').is_file():
        raise SystemExit('Missing core. Clone with --recurse-submodules or run git submodule update --init --recursive.')
    if (ROOT/'.git').exists():
        git = lambda *a: subprocess.check_output(['git', *a],cwd=ROOT,text=True).strip()
        index = git('ls-files', '--stage', '--', 'mod').split()
        if len(index) < 2 or index[0] != '160000':
            raise SystemExit('Expected a gitlink at mod. Use the repository checkout with its pinned submodule.')
        actual = git('-C','mod','rev-parse','HEAD')
        if actual != index[1]:
            raise SystemExit('Core differs from the indexed pin. Review the change, then git add mod or restore the pinned revision.')
        if git('-C','mod','status','--porcelain','--untracked-files=normal'):
            raise SystemExit('Uncommitted files inside mod. Keep changes on a core branch, commit them and update the pin.')
        print('Core revision', actual, flush=True)


def lock_and_overrides():
    records=load(PACK/'libraries.lock.json')
    seen=set()
    hosts={'media.forgecdn.net','mediafilez.forgecdn.net','edge.forgecdn.net','github.com','cdn.modrinth.com'}
    for record in records:
        name=record['name']
        assert re.fullmatch(r'[^/\\:]+\.jar',name) and name.casefold() not in seen, name
        seen.add(name.casefold())
        assert record['mods'] and record['license'] and record['size']>0 and record['downloads'],name
        assert urlsplit(record['source']).scheme=='https', name
        for key,n in [('sha256',64),('sha512',128)]:
            assert re.fullmatch('[a-fA-F0-9]{'+str(n)+'}',record[key]),name
        for link in record['downloads']:
            u=urlsplit(link)
            assert u.scheme=='https' and u.hostname in hosts and not u.username and not u.password, name
    assert len(records)==130, 'Review the release manifest before changing third-party count'
    outputs={}
    for base in sorted(PARTS.glob('*/overrides')):
        for p in sorted(base.rglob('*')):
            if not p.is_file():
                continue
            key=p.relative_to(base).as_posix()
            assert key.split('/')[0] in {'kubejs','options.txt','config','defaultconfigs','resourcepacks'},key
            assert not p.is_symlink() and p.suffix.lower() not in {'.class','.jar','.log','.exe','.bat','.ps1','.zip','.dll','.bak','.tmp'},key
            if key.casefold() in outputs:
                old,previous=outputs[key.casefold()]
                assert key==old and p.read_bytes()==previous.read_bytes(), (p,previous)
            outputs[key.casefold()]=(key,p)
            if p.suffix in {'.json','.mcmeta'}:
                load(p)
    assert len(outputs)==826, 'Review added/removed overrides before accepting a new baseline'
    print(f'{len(records)} external dependencies / {len(outputs)} override paths', flush=True)


def story():
    run('node','pack/parts/quests/build.mjs','--dump='+REF,'--strict','--check')
    data=load(REVIEW/'manifest.json')
    baseline=load(ROOT/'tools/quest-ids-1.0.0.json')
    for semantic,ftbid in baseline.items():
        assert data['ids'].get(semantic)==ftbid, f'FTB identity changed: {semantic} ({ftbid})'
    counts={c['key']: c['quests'] for c in data['chapters']}
    assert len(counts)==23 and sum(counts.values())==data['quests']==len(data['ids'])==537
    assert sum(counts['main'+str(i)] for i in range(1,9))==146
    path=PARTS/'quests/overrides/config/ftbquests/quests/chapters'
    assert {x.stem for x in path.glob('*.snbt')}==set(counts), 'Missing or stale SNBT chapter'
    assert not data['warnings'] and data['uniqueIds']==1743
    run(PY,'-B','pack/qa/survival/check.py',REF)
    run('node','pack/parts/astral/tools/audit.mjs',REF+'/items.txt',REF+'/recipes.tsv')
    run(PY,'-B','pack/parts/machinery/tools/verify.py')
    run(PY,'-B','pack/parts/planning/tools/reach.py',REF)
    run('node','pack/parts/planning/tools/check.cjs')


def jars():
    expected={'underneathtime':'cn/mukai/underneathtime/UnderneathTime.class',
              'utline':'cn/mukai/utline/RingLine.class'}
    for ident,entry in expected.items():
        file=MOD/'build/libs'/f'{ident}-1.20.1-1.0.0.jar'
        with zipfile.ZipFile(file) as z:
            names=set(z.namelist())
            assert z.testzip() is None and entry in names,file
            assert 'META-INF/mods.toml' in names
            assert f'modId="{ident}"' in z.read('META-INF/mods.toml').decode('utf8')
            assert all(not any(t in n for t in ('/test/','/preview/','/utprobe/','/structures/empty.nbt')) for n in names)
            assert all(other==ident or item not in names for other,item in expected.items())
            assert all(not name.startswith('cn/mukai/') or name.startswith(f'cn/mukai/{ident}/') or name.endswith('/') for name in names)
            if ident=='underneathtime':
                assert 'cn/mukai/underneathtime/compat/AbyssJei.class' in names
                assert 'cn/mukai/underneathtime/EmptyVessel.class' in names
            print('Verified',file.name)


def main():
    ap=argparse.ArgumentParser(description=__doc__)
    ap.add_argument('--jars-only',action='store_true',help='Check both production JARs after Gradle; no external mods needed.')
    args=ap.parse_args()
    if not __debug__:
        raise SystemExit('Run Python without -O.')
    module()
    if args.jars_only:
        jars()
    else:
        lock_and_overrides()
        story()
    print('TomorrowLoop checks passed.')


if __name__=='__main__':
    main()
