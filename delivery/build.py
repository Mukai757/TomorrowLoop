"""Build the three-folder player bundle from the checked local release and official inputs.
No player profiles, launcher settings, worlds, vanilla jars, patches made from a game or game assets
are collected. External Minecraft files are represented by HTTPS URLs and verified digests only.
"""
import argparse, base64, csv, datetime, hashlib, io, json, os, re, shutil, struct, subprocess
import sys, zipfile
from pathlib import Path, PurePosixPath
from collections import Counter

HERE=Path(__file__).resolve().parent
ROOT=HERE.parent
CORE=ROOT/'mod'
PACK=ROOT/'pack'
NAMES=['01 独立模组','02 整合包','03 挂机游戏']
IDS=['UT-Core','UT-Loop','UT-Loop']
EDITION=['第十三刻','明日环线','回声群岛']
ENTRY=['启动独立版.exe','启动整合包.exe','启动本机服务端.exe']
PLAY='Play'
SERVER='本机服务端'
GAME_NAME='时空编织者·回声群岛.html'
EXE='Plain Craft Launcher 2.exe'
PCL_HASH='8799c6f7dcfd09f02f3f9c74bcda03740210248798702094bca4c08bbfd8f985'
PCL_COMMIT='7076393d4d9b1181e6f0fc17b53dd076d308192d'
JRE_HASH='739d8f2fd286dc2736d55cc8c9260980baefd275ad48cda242335bb0f08e0795'
FORGE_HASH='1912760b4cb6b803d8a826de603c9076b1da71ec2765e9a1f8c1ca78f65278e3'
FORGE_VERSION='1.20.1-47.4.10'
MCP='1.20.1-20230612.114412'
FORGE='net/minecraftforge/forge/'+FORGE_VERSION
MVER='7d22ec1fc932b4fcd0606ad7d076e47c31bb98c9'
def mcfile(side,suffix):
    return 'net/minecraft/'+side+'/'+MCP+'/'+side+'-'+MCP+'-'+suffix
def forgefile(side):
    return FORGE+'/forge-'+FORGE_VERSION+'-'+side+'.jar'
def sha(data):
    return hashlib.sha256(data).hexdigest()
def sha1(data):
    return hashlib.sha1(data).hexdigest()
def jread(p):
    return json.loads(p.read_bytes())
def put(p,b):
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_bytes(b if isinstance(b,bytes) else b.encode('utf-8'))
def win(t):
    return ('\ufeff'+t.strip('\r\n').replace('\r\n','\n').replace('\n','\r\n')+'\r\n').encode('utf8')
def writejson(p,obj):
    put(p,json.dumps(obj,ensure_ascii=False,indent=2)+'\n')
def cp(p,q):
    q.parent.mkdir(parents=True,exist_ok=True)
    shutil.copyfile(p,q)
def safe(s):
    if not s or s.startswith('/') or '\\' in s or ':' in s or '..' in s.split('/') or PurePosixPath(s).as_posix()!=s: raise ValueError(s)
    return s
def sortedfiles(d):
    return sorted(f for f in d.rglob('*') if f.is_file())
def checked(f,h):
    assert f.is_file() and sha(f.read_bytes())==h,f
    return f
def mcref(path,rec):
    data=path.read_bytes()
    assert len(data)==rec.get('size',len(data)) and sha1(data)==rec['sha1'],path
    return data
def validate_main(stage):
    # Pinned vendor release, independent of any personal PCL install.
    with zipfile.ZipFile(stage/'pcl-full.zip') as z:
        assert z.comment.decode()==PCL_COMMIT
        names=z.namelist()
        prefixes=[x for x in ('PCL-main/','PCL-'+PCL_COMMIT+'/') if x+'最新正式版.zip' in names]
        assert len(prefixes)==1,'Expected a pinned PCL source archive'
        prefix=prefixes[0]
        with zipfile.ZipFile(io.BytesIO(z.read(prefix+'最新正式版.zip'))) as pc:
            assert sha(pc.read(EXE))==PCL_HASH
        notice=z.read(prefix+'LICENCE')
        assert sha(notice)=='82a74e444215364581d20b6d51f3d5a3ab3c493fca8f9058fa3e89f657ca80f4'
        put(stage/'PCL-LICENCE.txt',notice)
    checked(stage/'mainver'/EXE,PCL_HASH)
    checked(stage/'temurin.zip',JRE_HASH)

class Inputs:
    def __init__(self,stage,cache,dist,echo,assets,server_libs):
        self.dist=dist
        self.echo=echo
        self.game=echo/'dist'/GAME_NAME
        self.client=dist/'UT-Loop-1.20.1-1.0.0.mrpack'
        self.server=dist/'UT-Loop-Server-1.20.1-1.0.0.zip'
        self.folio=stage/'compile/UT-Folio-1.20.1.zip'
        self.corekey='mods/underneathtime-1.20.1-1.0.0.jar'
        for f in (self.game, self.client, self.server, dist/'模组与来源.csv', CORE/'tools/folio/build.py'):
            if not f.is_file():
                raise FileNotFoundError(f)
        self.w=stage
        self.u=cache
        self.l=cache/'loader/libraries'
        self.s=server_libs
        self.g=assets
        self.raw=cache/'loader/versions/1.20.1/1.20.1.json'
        self.v=jread(self.raw)
        assert sha1(self.raw.read_bytes())==MVER and self.v['id']=='1.20.1'
        self.installer=checked(cache/'installer.jar',FORGE_HASH)
        with zipfile.ZipFile(self.installer) as z:
            self.f=json.loads(z.read('version.json'))
            self.p=json.loads(z.read('install_profile.json'))
        assert self.f['id']=='1.20.1-forge-47.4.10'
        self.tools={t['downloads']['artifact']['path']:t['downloads']['artifact'] for t in self.p['libraries']+self.f['libraries']}
        assert len(self.tools)==63
        self.vanilla=[t for t in self.v['libraries'] if (not t.get('rules') or t['rules']==[{'action':'allow','os':{'name':'windows'}}]) and not re.search(r'natives-windows-(arm64|x86)$',t['name'])]
        assert len(self.vanilla)==50
        self.public={t['downloads']['artifact']['path']:t['downloads']['artifact'] for t in self.vanilla if not t['name'].startswith('com.mojang:')}
        self.public.update(self.tools)
        assert not any(k.startswith(('net/minecraft/','com/mojang/')) for k in self.public)
        for k,r in self.public.items():mcref(self.l/k,r)
        self.assetIndex=self.g/'indexes/5.json'
        objs=json.loads(mcref(self.assetIndex,self.v['assetIndex']))['objects'].values()
        self.assets={r['hash']:r['size'] for r in objs}
        assert len(self.assets)==3577
        self.manifest={line.split('  ',1)[1]:line.split('  ',1)[0] for line in (dist/'实例文件.sha256').read_text('utf8').splitlines()}
        assert len(self.manifest)==958
        self.jre=stage/'temurin.zip'
        self.pcl=stage/'mainver'/EXE
    def merged(self,name):
        # PCL resolves Forge children before the inherited vanilla libraries. Keep one local
        # instance so that the player cannot accidentally open a second, unmodded version.
        v,f=self.v,self.f
        result={**v,'id':name,'mainClass':f['mainClass']}
        result['arguments']={k:v['arguments'][k]+f['arguments'][k] for k in ('game','jvm')}
        result['libraries']=f['libraries']+self.vanilla
        assert len({r['name'] for r in result['libraries']})==len(result['libraries'])
        assert 'inheritsFrom' not in result
        return result

def tpl(name,**v):
    data=(HERE/name).read_text('utf8')
    for k,t in v.items():
        data=data.replace('@@'+k+'@@',str(t))
    left=re.findall('@@[A-Z_]+@@',data)
    if left:raise ValueError(left)
    return data

def generated_icon(w,title,idx):
    # The PNG-compressed icon uses the project's own 128px sprite verbatim.
    icon=(PACK/'docs'/'utline.png').read_bytes()
    assert struct.unpack('>II',icon[16:24])==(128,128)
    out=w/('icon'+str(idx)+'.ico')
    put(out,struct.pack('<HHHBBBBHHII',0,1,1,128,128,0,0,1,32,len(icon),22)+icon)
    return out

def copy_runtime(i,root,idx):
    play=root/PLAY
    mc=play/'.minecraft'
    ver=mc/'versions'/IDS[idx]
    name=IDS[idx]
    cp(i.pcl,play/EXE)
    cp(i.w/'PCL-LICENCE.txt',play/'PCL-许可.txt')
    cp(i.installer,play/'Forge/installer.jar')
    for path in sorted(i.public):
        cp(i.l/path,mc/'libraries'/safe(path))
    with zipfile.ZipFile(i.jre) as z:
        for entry in z.infolist():
            folder,sep,rel=entry.filename.partition('/')
            assert sep and folder=='jdk-17.0.21.1+2-jre'
            if not entry.is_dir():put(ver/'Java17'/safe(rel),z.read(entry))
    if not idx:
        # Take the exact core used to build this pack, even if mod/build has since changed.
        with zipfile.ZipFile(i.client) as z:
            payload=z.read('overrides/'+i.corekey)
        assert sha(payload)==i.manifest[i.corekey]
        put(ver/i.corekey,payload)
        options='version:3465\nlang:zh_cn\nautoJump:false\nguiScale:2\nrenderDistance:10\nsimulationDistance:6\ntutorialStep:none\n'
    else:
        with zipfile.ZipFile(i.client) as z:
            assert json.loads(z.read('modrinth.index.json'))['files']==[]
            for f,s in i.manifest.items():
                b=z.read('overrides/'+safe(f))
                assert sha(b)==s,f
                put(ver/f,b)
        options=(ver/'options.txt').read_text('utf-8')
    cp(i.folio,ver/'resourcepacks/UT-Folio-1.20.1.zip')
    assert 'resourcePacks:' not in options
    put(ver/'options.txt',options.rstrip('\n')+'\nresourcePacks:["file/UT-Folio-1.20.1.zip"]\n')
    writejson(ver/(name+'.json'),i.merged(name))
    put(mc/'PCL.ini',win('Version:'+name))
    put(play/'PCL/Setup.ini',win('LaunchFolderSelect:$.minecraft\\\nLaunchArgumentWindowType:3\nLaunchArgumentWindowWidth:1280\nLaunchArgumentWindowHeight:720\nUiCustomType:1\n'))
    # Leave Java choice portable. Runtime is in the individual instance, never a host path.
    put(ver/'PCL/Setup.ini',win('VersionArgumentIndie:1\nVersionArgumentIndieV2:True\nVersionArgumentJavaV2:2\nVersionRamType:0\nIsStar:True\nCustomInfo:时空深渊 · '+EDITION[idx]+'    |    1.20.1 Forge 47.4.10\n'))
    cp(CORE/'docs/screens/72_orbit.png' if not idx else PACK/'docs/utline-cover.png',play/'PCL/sky.png')
    put(play/'PCL/Custom.xaml',win(tpl('home.xaml',TITLE=EDITION[idx],ID=name,
       KIND='整合包     /     132 个模组' if idx else '独立模组     /     第十三刻',
       SUB='在三座旧城之间，修好一列从未发车的火车。' if idx else '你寻求力量，而我会赠予你知识。',
       NOTES='按 M 打开任务书，输入 /ring 查看货单。' if idx else '用英文单引号打开时之书，输入 /ut atlas 查工艺。')))
    if idx:
        cp(i.dist/'模组与来源.csv',root/'资料/模组与来源.csv')
    return ver

def server_contents(i,out):
    root=out/NAMES[1]/SERVER
    with zipfile.ZipFile(i.server) as z:
        # 115 identical jars already travel in the client. Materialize on first server use.
        for n in z.namelist():
            safe(n)
            if n.startswith('mods/'):
                assert i.manifest[n]==sha(z.read(n))
            elif n!='本机联机说明.md':
                put(root/n,z.read(n))
    return root

def rows(i,out,mode):
    """kind, local target, size, SHA-256, acquisition, cache path relative to .minecraft."""
    server=mode==2
    idx=min(1,mode)
    name=IDS[idx]
    root=out/NAMES[idx]
    play=root/PLAY
    mc=play/'.minecraft'
    ver=mc/'versions'/name
    table=[]
    def row(kind,target,b,fetch='',cache=''):
        target=safe(target)
        assert target not in seen, target
        seen.add(target)
        if isinstance(b,Path):b=b.read_bytes()
        table.append((kind,target,str(len(b)),sha(b),fetch,cache))
    def local(group,path):
        row(group,path.relative_to(root).as_posix(),path)
    def net(kind,target,path,r,cache):
        url=r['url']
        assert url.startswith(('https://piston-meta.mojang.com/','https://piston-data.mojang.com/','https://libraries.minecraft.net/','https://resources.download.minecraft.net/')), url
        row(kind,target,mcref(path,r),url,cache)
    seen=set()
    local('binary',play/'Forge/installer.jar')
    for f in sortedfiles(ver/'Java17'):
        local('java',f)
    if not server:
        local('pcl',play/EXE)
        local('version',ver/(name+'.json'))
        for f in sortedfiles(ver):
            rel=f.relative_to(ver).as_posix()
            if rel.startswith('Java17/') or rel==name+'.json': continue
            kind='mod' if rel.startswith('mods/') else 'setting'
            local(kind,f)
        for f in [play/'PCL/Setup.ini',play/'PCL/Custom.xaml',play/'PCL/sky.png',mc/'PCL.ini']:
            local('setting',f)
    else:
        with zipfile.ZipFile(i.server) as z:
            for n in sorted(z.namelist()):
                if not n.startswith('mods/') and n!='本机联机说明.md':
                    f=root/SERVER/n
                    assert f.read_bytes()==z.read(n)
                    local('setting',f)
        with zipfile.ZipFile(i.server) as z:
            for n in sorted(z.namelist()):
                if n.startswith('mods/'):
                    row('modcopy',SERVER+'/'+safe(n),z.read(n),'',(ver/n).relative_to(root).as_posix())
    for path in sorted(i.public):
        if path in i.tools:local('forge',mc/'libraries'/path)
        elif not server:local('lib',mc/'libraries'/path)
    if server:
        for path,rec in [('net/minecraft/server/1.20.1/server-1.20.1.jar','server'),(mcfile('server','mappings.txt'),'server_mappings')]:
            net('base',SERVER+'/libraries/'+path,i.s/path,i.v['downloads'][rec],'libraries/'+path)
        for attach in sorted(i.tools):
            row('toolcopy',SERVER+'/libraries/'+attach,i.l/attach,'',PLAY+'/.minecraft/libraries/'+attach)
        for n in sortedfiles(i.s):
            attach=n.relative_to(i.s).as_posix()
            if attach in i.tools or attach=='net/minecraft/server/1.20.1/server-1.20.1.jar': continue
            if not attach.endswith(('.jar','/win_args.txt','/unix_args.txt')):continue
            row('made',SERVER+'/libraries/'+attach,n,'','libraries/'+attach)
    else:
        for t in i.vanilla:
            r=t['downloads']['artifact']
            if r['path'] not in i.public:
                net('mc',PLAY+'/.minecraft/libraries/'+r['path'],i.l/r['path'],r,'libraries/'+r['path'])
        bas='versions/1.20.1/1.20.1.'
        net('base',PLAY+'/.minecraft/versions/'+name+'/'+name+'.jar',i.u/'loader'/(bas+'jar'),i.v['downloads']['client'],bas+'jar')
        net('base',PLAY+'/Forge/vanilla.json',i.raw,{'url':'https://piston-meta.mojang.com/v1/packages/'+MVER+'/1.20.1.json','sha1':MVER},bas+'json')
        mapping='libraries/'+mcfile('client','mappings.txt')
        net('base',PLAY+'/.minecraft/'+mapping,i.u/'loader'/mapping,i.v['downloads']['client_mappings'],mapping)
        for attach in [mcfile('client','extra.jar'),mcfile('client','srg.jar'),forgefile('client')]:
            row('made',PLAY+'/.minecraft/libraries/'+attach,i.l/attach,'','libraries/'+attach)
        net('index',PLAY+'/.minecraft/assets/indexes/5.json',i.assetIndex,i.v['assetIndex'],'assets/indexes/5.json')
        for h,size in sorted(i.assets.items()):
            obj=h[:2]+'/'+h
            net('asset',PLAY+'/.minecraft/assets/objects/'+obj,i.g/'objects'/obj,
                {'size':size,'sha1':h,'url':'https://resources.download.minecraft.net/'+obj},'assets/objects/'+obj)
    assert all('\t' not in v and '\n' not in v for r in table for v in r)
    return table

def compile_helper(i,out,mode,qa=False):
    idx=min(1,mode)
    w=i.w/'compile'/('qa' if qa else 'release')/str(mode)
    w.mkdir(parents=True,exist_ok=True)
    root=out/NAMES[idx]
    base=root/SERVER if mode==2 else root
    target=(w/'check.exe') if qa else base/ENTRY[mode]
    data=rows(i,out,mode)
    print('Edition',mode,'QA',qa,'manifest',len(data),Counter(r[0] for r in data),flush=True)
    lock='\n'.join('\t'.join(r) for r in data)+'\n'
    put(w/'data.tsv',lock)
    cfg='internal static class Product { public const string Id="'+IDS[idx]+'", Name="'+EDITION[idx]+'", ServerDir="'+SERVER+'", Other="'+NAMES[1-idx]+'", OtherID="'+IDS[1-idx]+'"; public static readonly int Mode='+str(mode)+'; }\n'
    put(w/'Product.cs',win(cfg))
    # No pack-specific account or login logic. The only launcher process is the upstream PCL.
    cover=root/PLAY/'PCL/sky.png'
    ico=generated_icon(w,'UT',idx)
    csc=Path(os.environ['WINDIR'])/'Microsoft.NET/Framework64/v4.0.30319'
    libs=['System.dll','System.Core.dll','System.Xaml.dll','System.Windows.Forms.dll','System.Drawing.dll','System.IO.Compression.dll','System.IO.Compression.FileSystem.dll','System.Net.Http.dll',
          'WPF/PresentationCore.dll','WPF/PresentationFramework.dll','WPF/WindowsBase.dll']
    args=[str(csc/'csc.exe'),'/nologo','/target:'+('exe' if qa else 'winexe'),'/optimize+','/platform:x64','/codepage:65001','/utf8output','/out:'+str(target),
          '/win32icon:'+str(ico),'/win32manifest:'+str(HERE/'application.manifest'),'/resource:'+str(w/'data.tsv')+',checks',
          '/resource:'+str(cover)+',cover','/resource:'+str(HERE/'window.xaml')+',window',
          *['/reference:'+str(csc/x) for x in libs],str(w/'Product.cs'),str(HERE/'Prepare.cs'),str(HERE/'Desk.cs')]
    if qa:args+=['/main:Tests',str(HERE/'Tests.cs')]
    result=subprocess.run(args,capture_output=True)
    if result.returncode:
        print(result.stdout.decode('utf8','replace'),result.stderr.decode('utf8','replace'),flush=True)
        raise SystemExit(result.returncode)
    if result.stdout:print(result.stdout.decode('utf8','replace')[:600])
    if not qa:cp(w/'data.tsv',root/'资料'/('本机服务端用表.tsv' if mode==2 else '首装用表.tsv'))
    print(target.name,target.stat().st_size,flush=True)

def main():
    opts=argparse.ArgumentParser(description=__doc__)
    opts.add_argument('--stage',type=Path,required=True,help='Isolated staging area containing the three pinned vendor inputs')
    opts.add_argument('--cache',type=Path,required=True,help='Read-only Forge installer and loader cache')
    opts.add_argument('--assets',type=Path,help='Directory with indexes/5.json and objects/ (default: CACHE/gradle/caches/forge_gradle/assets)')
    opts.add_argument('--server-libs',type=Path,help='Clean Forge server libraries/ (default: CACHE/server/libraries)')
    opts.add_argument('--pack-dir',type=Path,default=ROOT/'dist',help='Output from python tools/build.py --server')
    opts.add_argument('--echo',type=Path,default=ROOT.parent/'EchoIsles',help='EchoIsles source checkout including its built HTML')
    opts.add_argument('steps',nargs='+',choices=('fresh','compile','qa','books','check','zip'))
    a=opts.parse_args()
    if not __debug__:
        opts.error('Run Python without -O. Checks must remain enabled.')
    w=a.stage.resolve()
    cache=a.cache.resolve()
    root=w/'player'
    readonly=[ROOT,cache,a.pack_dir,a.echo] + [d for d in (a.assets,a.server_libs) if d]
    if any(w.is_relative_to(d.resolve()) or d.resolve().is_relative_to(w) for d in readonly):
        opts.error('Use a separate staging directory outside the checkouts, pack output and cache.')
    if 'fresh' in a.steps and (a.steps[0]!='fresh' or root.exists() or (w/'compile').exists()):
        opts.error('Start fresh in a new stage, with only the vendor inputs.')
    if 'fresh' not in a.steps and not root.is_dir():
        opts.error('The player folder is missing. Run fresh first.')
    if len(a.steps)!=len(set(a.steps)) or ('zip' in a.steps and a.steps[-1]!='zip'):
        opts.error('Specify each step once and put zip last.')
    if any((w/f).exists() for f in ('package.sha256','时空深渊-三合一-PCL版.zip','时空深渊-三合一-PCL版.zip.pending')):
        opts.error('This staging area has an archive or a pending build. Use a clean stage.')
    validate_main(w)
    inputs=Inputs(w,cache,a.pack_dir.resolve(),a.echo.resolve(),
                  (a.assets or cache/'gradle/caches/forge_gradle/assets').resolve(),
                  (a.server_libs or cache/'server/libraries').resolve())
    if not inputs.s.is_dir():
        raise FileNotFoundError(inputs.s)
    for cmd in a.steps:
        if cmd=='fresh':
            subprocess.run([sys.executable,'-B',str(PACK/'tools/bundle.py'),'--verify',str(inputs.client)],cwd=ROOT,check=True)
            subprocess.run([sys.executable,'-B',str(CORE/'tools/folio/build.py'),'--output',str(inputs.folio)],cwd=CORE,check=True)
            subprocess.run([sys.executable,'-B',str(CORE/'tools/folio/verify.py'),str(inputs.folio)],cwd=CORE,check=True)
            for d in NAMES:(root/d).mkdir(parents=True,exist_ok=True)
            for mode in (0,1):copy_runtime(inputs,root/NAMES[mode],mode)
            assert set(f.name for f in root.iterdir())==set(NAMES)
            assert [len(list((root/NAMES[idx]/PLAY/".minecraft/versions"/IDS[idx]/"mods").glob("*.jar"))) for idx in (0,1)]==[1,132]
            server_contents(inputs,root)
            cp(inputs.game,root/NAMES[2]/GAME_NAME)
            print('Player folders ready',root)
        elif cmd in ['compile','qa']:
            for mode in (0,1,2):compile_helper(inputs,root,mode,qa=cmd=='qa')
        elif cmd=='check':
            from seal import validate
            validate(inputs,root)
        elif cmd=='books':
            from books import books
            books(inputs,root)
        elif cmd=='zip':
            from seal import seal
            seal(inputs,root)
        else: raise ValueError(cmd)
if __name__=='__main__':main()
