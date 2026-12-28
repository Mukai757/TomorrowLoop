"""Validate a clean, never-launched Windows player edition and write an Explorer-friendly ZIP."""
from build import *
from urllib.parse import unquote
from html import unescape
from concurrent.futures import ThreadPoolExecutor
import stat, time

ARCHIVE='时空深渊-三合一-PCL版.zip'
def validate(i,out):
    validate_main(i.w)
    assert {x.name for x in out.iterdir()}=={*NAMES,'从这里开始.html'}
    assert not any(t.is_symlink() for t in out.rglob('*'))
    entries=sortedfiles(out)
    names=[f.relative_to(out).as_posix() for f in entries]
    nofiles={'eula.txt','launcher_profiles.json','accounts.json','usercache.json','servers.dat','level.dat','servers.dat_old','optionsof.txt','packwiz-installer.log','usercache.json','usernamecache.json','ops.json','whitelist.json','.ut-ready-1'}
    nofolders={'saves','inspection','logs','crash-reports','world','screenshots','journeymapdata','__pycache__','.git','.gradle','node_modules','session.lock','playerdata','players','UTLoopLocal'}
    invalid={'mcr','mca','pfx','cmd','sh','ps1','lnk','url','pyc','log','dat','bak','part','key','crt','bat','pdb','mrpack'}
    assert len(names)==len(set(x.lower() for x in names))
    for f,n in zip(entries,names):
        safe(n)
        assert len(n)<165 and not re.search(r'[<>:"|?*\r\n]',n),n
        assert f.name.lower() not in nofiles and not any(p in nofolders for p in f.relative_to(out).parts),n
        assert f.suffix.lower().lstrip('.') not in invalid or 'Java17' in f.parts, n
        assert not any(x in n for x in ('/.minecraft/assets/','/libraries/com/mojang/','/libraries/net/minecraft/','-client.jar','-server.jar','utpackaudit')),n
        if f.suffix=='.exe' and 'Java17' not in f.parts:
            assert f.name in (EXE,*ENTRY),n
        if f.suffix.lower() in {'.html','.txt','.md','.json','.ini','.toml','.tsv','.csv','.json5','.snbt','.xaml','.js','.cs','.properties'}:
            s=f.read_text('utf-8-sig',errors='ignore')
            assert not re.search(r'chat\.deepseek\.com|file:/+[A-Za-z]:|[a-z]:[/\\]+users[/\\]+[^/\\\n]+[/\\]+|UTWorkshop-\d+|UTDelivery-\d+|refreshToken["\x27]\s*:\s*["\x27][\w-]+|(?i:BEGIN [A-Z ]*PRIVATE KEY)',s),n
            if f.suffix in ('.md','.html'):
                assert not re.search(r'\.mrpack|04 源码与制作记录|UT-Source-1.0.0.zip|其他启动器/|@@[A-Z]+@@',s),n
                if f.suffix=='.html':
                    locs=re.findall(r'\b(?:href|src|data-src)="([^"\n]{1,300})"|url\("([^"\n]{1,300})"\)',s)
                    dests=[x or y for x,y in locs]
                    dests.extend(re.findall(r"url\('([^'\n]{1,300})'\)",s))
                else:dests=re.findall(r'\]\(([^)\n]{1,300})\)',s)
                for t in dests:
                    if t.startswith(('https:','http:','data:','#',"'")) or '{' in t or " + " in t:continue
                    target=(f.parent/unquote(unescape(t.split('#')[0]))).resolve()
                    assert target.is_file() and out.resolve() in target.parents,(f,t)
                    if '/' in n:
                        assert (out/n.split('/')[0]).resolve() in target.parents,('not independent',n,t)
    for idx in (0,1):
        folder=out/NAMES[idx];play=folder/PLAY;mc=play/'.minecraft';ver=mc/'versions'/IDS[idx]
        assert len(list((mc/'versions').iterdir()))==1
        assert set(p.name for p in play.iterdir())=={'PCL',EXE,'PCL-许可.txt','Forge','.minecraft'}
        assert set(p.name for p in (play/'Forge').iterdir())=={'installer.jar'}
        assert set(p.name for p in (play/'PCL').iterdir())=={'Custom.xaml','sky.png','Setup.ini'}
        assert set(p.name for p in mc.iterdir())=={'PCL.ini','versions','libraries'}
        assert (mc/'PCL.ini').read_text('utf-8-sig').strip()=='Version:'+IDS[idx]
        assert set(p.name for p in (ver/'PCL').iterdir())=={'Setup.ini'}
        assert 'VersionArgumentJavaV2:2' in (ver/'PCL/Setup.ini').read_text('utf-8-sig')
        assert 'VersionArgumentIndieV2:True' in (ver/'PCL/Setup.ini').read_text('utf-8-sig')
        assert not list(ver.glob('*.jar'))
        assert jread(ver/(IDS[idx]+'.json'))==i.merged(IDS[idx])
        assert (play/EXE).read_bytes()==i.pcl.read_bytes()
        assert (play/'PCL-许可.txt').read_bytes()==(i.w/'PCL-LICENCE.txt').read_bytes()
        assert (play/'Forge/installer.jar').read_bytes()==i.installer.read_bytes()
        assert {f.relative_to(mc/'libraries').as_posix() for f in sortedfiles(mc/'libraries')}==set(i.public)
        for key,rec in i.public.items():mcref(mc/'libraries'/key,rec)
        with zipfile.ZipFile(i.jre) as z:
            official={n.split('/',1)[1]:sha(z.read(n)) for n in z.namelist() if not n.endswith('/')}
            assert {f.relative_to(ver/'Java17').as_posix():sha(f.read_bytes()) for f in sortedfiles(ver/'Java17')}==official
        table=(folder/'资料/首装用表.tsv').read_text('utf8').splitlines()
        for line in table:
            kind,key,size,h,url,cache=line.split('\t')
            if not url and kind!='made':checked(folder/key,h)
            else:
                assert not (folder/key).exists(),key
                assert kind=='made' or url.startswith('https://')
        assert sum(bool(r.split('\t')[4]) for r in table)==3588
        assert len(list((ver/'mods').glob('*.jar')))==[1,132][idx]
        checked(ver/i.corekey,i.manifest[i.corekey])
        assert (ver/'resourcepacks/UT-Folio-1.20.1.zip').read_bytes()==i.folio.read_bytes()
        assert 'resourcePacks:["file/UT-Folio-1.20.1.zip"]' in (ver/'options.txt').read_text('utf8')
        if idx==1:
            assert len(list((ver/'config/ftbquests/quests/chapters').glob('*.snbt')))==23
            for k,h in i.manifest.items():
                if k!='options.txt':checked(ver/k,h)
            assert len(list((ver/'kubejs').rglob('*.js')))>0
            with zipfile.ZipFile(i.server) as z:
                mods=0
                for n in z.namelist():
                    if n=='本机联机说明.md':continue
                    dest=(ver if n.startswith('mods/') else folder/SERVER)/n
                    if n.startswith('mods/'):mods+=1
                    assert dest.read_bytes()==z.read(n),n
                assert mods==115
    assert i.game.read_bytes()==(out/NAMES[2]/GAME_NAME).read_bytes()
    print('Clean three-folder package validated',len(names),'files, longest',max(map(len,names)),flush=True)
    return entries

def seal(i,out):
    files=validate(i,out)
    final=out.parent/ARCHIVE
    tmp=out.parent/(ARCHIVE+'.pending')
    def digest(f):
        return sha(f.read_bytes())
    with ThreadPoolExecutor(4) as ex:
        hashes=dict(zip((f.relative_to(out).as_posix() for f in files),ex.map(digest,files)))
    # All files have a non-ASCII path so the UTF-8 flag is always set.
    with zipfile.ZipFile(tmp,mode='x',compression=zipfile.ZIP_DEFLATED,compresslevel=6,allowZip64=False) as z:
        for n in sorted(hashes,key=lambda x:(x!='从这里开始.html',x)):
            f=out/n
            raw=f.read_bytes()
            assert sha(raw)==hashes[n]
            info=zipfile.ZipInfo(n,(2026,12,22,14,0,0)); info.create_system=0;info.external_attr=0x20
            z.writestr(info,raw,compress_type=zipfile.ZIP_DEFLATED,compresslevel=5 if f.suffix in ('.png','.jar','.zip') else 8)
    with zipfile.ZipFile(tmp) as z:
        assert set(z.namelist())==set(hashes) and len(z.namelist())==len(files)
        assert all(x.flag_bits&0x800 for x in z.infolist())
        for n,h in hashes.items():assert sha(z.read(n))==h,n
    tmp.replace(final)
    put(out.parent/(out.name+'-sealed.sha256'),''.join(h+'  '+n+'\n' for n,h in hashes.items()))
    with final.open('rb') as stream:h=hashlib.file_digest(stream,'sha256').hexdigest()
    put(out.parent/'package.sha256',h+'  '+ARCHIVE+'\n')
    print('PASS',final.name,len(hashes),'files',final.stat().st_size,h,flush=True)
