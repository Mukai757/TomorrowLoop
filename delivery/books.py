"""Player-only, offline help pages. Project archives, link-only chats and history stay with the author."""
from build import *
from urllib.parse import unquote
from html import escape
import posixpath
import welcome
C,P,G=[x+'/资料' for x in NAMES]
S=NAMES[1]+'/'+SERVER
def privacy(s):
    s=re.sub(r'\[([^\]]+)\]\(https://chat\.deepseek\.com/[^)]+\)',r'\1',s)
    s=s.replace('你分享的','').replace('原始讨论《','《').replace('你后来的企划','后期企划').replace('你的企划','最初的企划')
    if 'deepseek.com' in s:raise ValueError('personal share')
    return s
def read(p):
    return privacy(p.read_text(encoding='utf-8-sig'))
def quick(idx):
    name=IDS[idx]
    return f"""## 在 Windows 上开玩

1. 在总包上右键选择「全部解压」。请用本地短路径，例如 `D:\\UT`。进入 **{NAMES[idx]}**，双击 **{ENTRY[idx]}**。请保留旁边的 Play 文件夹。
2. 点「准备并打开 PCL」。模组、Java 17、Forge 安装工具、星图工坊界面包和中文配置已备好。程序会查找同包另一版本和系统默认 .minecraft 中可复用的游戏文件。也可以先选「选择已有游戏目录」指定其他位置。
3. 第一次没有任何缓存时，程序会从 Minecraft 官方来源取得约 655 MiB 的原版游戏和资源。无需找模组或导入整合包。进度可以暂停，完成后自动打开 PCL。以后再双击相同入口即可。
4. 在 **PCL** 内使用拥有 Minecraft Java 版的微软账号登录。确认「启动游戏」下方是 **{name}**。若出现更新说明，先读完提示。首次进游戏可按需要选辅助功能并点「继续」。
5. 新建普通生存世界。第一次生成城市需要一点时间。右击时之书或输入 `/ut`，推荐先选「生存者」。""" + ('按 **M** 打开 FTB 任务书，用 **R / U** 查配方与用途，输入 **/ring** 看货单。' if idx else '输入 **/ut atlas** 查工艺。按英文单引号可以重新打开书。')
def support(idx):
    folder='Play/.minecraft/versions/'+IDS[idx]
    return f"""## 启动与存档

- 支持 Windows 10 / 11 的 x64 电脑。首次同时解压和准备两套 Minecraft 建议预留 5 GiB 以上空间，另给长期存档留出余量。整合包建议至少 16 GiB 系统内存。PCL 中可从「版本设置」调整游戏内存。
- 启动器、游戏和个人存档都在各自的文件夹里。当前实例的世界位于 `{folder}/saves`。搬家或换包前先退出游戏并备份。不要直接合并两个版本的世界。
- 准备完毕后也能直接运行 `Play/Plain Craft Launcher 2.exe`。如果 PCL 已自动更新并提示发生变化，请确认来源后使用新版 PCL。正版登录仍可能需要联网。若版本没有选中，在 PCL 的版本选择中选择 **{IDS[idx]}**。
- 断网时可以选择已有的 `.minecraft` 目录，再重试。部分官方资源未完成时，PCL 可能在启动阶段补齐。若中断，已核验的文件会保留。联网流量还会受到登录、原版资源更新与模组自带版本检查的影响。
- 需要重新核对时，按住 Shift 双击本目录的启动入口。若发现随包模组受损，可点「从总包修复」，选收到的原始 ZIP。只会从相同清单读取核验过的发行文件。发生替换时保留原文件的 .bak 备份。工具不备份整个世界。
- 注意保留 `Play` 的相对位置。建议将整套放在可写的本地目录。路径太长或带有 !、#、+、%、$、分号时，请移至短路径。准备记录会写入 `Play/Forge/准备记录.txt`。
- 星图工坊已放在实例的资源包文件夹并预先启用。要换回原版背包和箱子，可到「选项 → 资源包」中停用 UT-Folio。光影默认关闭。

[准备工具与文件来源](组件说明.md)"""
def server_doc():
    return """# 明日环线 · 本机服务端

**玩单人世界时，直接打开上一层的「启动整合包.exe」。** 此页供想在同一台电脑另开 Forge 专用服务端的人使用，监听地址为 127.0.0.1。

## 第一次运行

1. 保持「本机服务端」与 Play 文件夹同级。双击本目录的 **启动本机服务端.exe**，选择「准备并启动本机服务端」。首次会从客户端复制已校验的 115 个服务端模组，本地补齐 Forge 运行库。若没有现成的官方服务端文件，约需从官方获取 51 MiB。此过程与客户端相互独立。
2. 首次启动会生成 eula.txt 并退出。请阅读 [Minecraft EULA](https://www.minecraft.net/zh-hans/eula)，自行决定是否接受并按文件提示操作。程序不会替你接受。若不接受，可以停在这里。
3. 如已自行完成许可步骤，再双击同一个入口。等待控制台显示 Done 后，在这台电脑上用「启动整合包.exe」进入游戏。在「多人游戏 → 直接连接」输入 `127.0.0.1:25565`。
4. 如需关服，在控制台输入 `stop`，等保存结束。备份时保留整个本机服务端目录，世界位于 UTLoopLocal。

## 连接和限制

保留了正版身份验证与本机回环监听。此入口不会开放公网、局域网或防火墙端口。客户端与服务端使用同一份配方、结构、任务及游戏逻辑。启动时客户端和服务端都要留出内存，服务端上限为 5 GiB。单独复制本机服务端文件夹会缺少运行环境。

准备阶段可选择已有的 Forge 1.20.1 服务端目录，仅读取核验通过的官方游戏文件。若需要修复随包文件，选择三合一的原始 ZIP。请勿将两套已玩过的服务端文件夹直接叠加。

本机测试验证到官方许可提示，尚未验证接受后的建世界、连接和长期多人运行。"""
def components(i,idx):
    return f"""# 随包组件与来源

时空深渊是独立制作的玩家项目，与 Mojang、Microsoft、PCL 及其他模组的作者无官方从属关系。Minecraft Java 版需由玩家自行取得并登录。Minecraft 客户端、服务端本体和游戏资源没有随 ZIP 分发。

## 启动工具做了什么

1. 检查本地文件，优先从用户指定目录、默认 .minecraft 或同一总包的另一份实例复用完全匹配的原版文件。这里只读取游戏版本、依赖和资源，不读取账号、密码或世界。准备程序没有登录界面。
2. 缺少的原版文件由 Mojang 下载站、资源服务器及 Minecraft 依赖库通过 HTTPS 提供，逐个检查长度和 SHA-256。下载进度和失败原因保存在本机。Forge 使用随包依赖在独立的临时目录安装。
3. 完成后启动 PCL 正式版。PCL 和各模组会按自身功能联网，账号登录由玩家在 PCL 内完成。请保留收到的原始 ZIP，分享时不要把自己登录或游玩过的目录重新压缩。
4. 准备工具由本项目编译，未作商业代码签名。源代码和编译说明放在「资料/准备工具」中。只使用来源可信的包，遇到安全警告先核实文件，不需要管理员权限。

## 版本

- [Plain Craft Launcher](https://github.com/Meloong-Git/PCL/tree/{PCL_COMMIT}) 2.99.2.0 正式版，由龙腾猫跃及贡献者制作。原版程序保持未修改。随附 [PCL 许可](../Play/PCL-许可.txt)及本地自定义主页。发行时 EXE 的 SHA-256 为 `{PCL_HASH}`。
- [Eclipse Temurin](https://adoptium.net/temurin/releases/?version=17) 17.0.21.1+2，Windows x64 JRE。发行版的 legal 和 NOTICE 随 Java17 目录保留。[对应的 OpenJDK 源码](https://github.com/adoptium/jdk17u/tree/41b754a57540)和[构建工具](https://github.com/adoptium/temurin-build/tree/8d9fd6fa96e5066571a13823b07c2934e5958d8b)由 Adoptium 提供。上游压缩包 SHA-256 为 `{JRE_HASH}`。
- [Minecraft Forge](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html) 47.4.10。保留官方安装器，项目由 Forge 团队开发。[官方仓库](https://maven.minecraftforge.net/net/minecraftforge/forge/1.20.1-47.4.10/)提供原件。安装器 SHA-256 为 `{FORGE_HASH}`。
- [游戏使用协议](https://www.minecraft.net/zh-hans/eula)与[游戏使用指南](https://www.minecraft.net/zh-hans/usage-guidelines)。各组件保留自己的许可与署名。当前包没有代表第三方授予转发或再分发权。如要公开发布，请先逐项确认授权。

[运行依赖列表](运行依赖.csv) · [准备工具文件核对表](首装用表.tsv)""" + (' · [整合包模组与许可](模组与来源.csv)' if idx else '')
def player_docs(i,out):
    from manuals import copy_guides
    copy_guides(out,i.echo)
    for idx,path in enumerate((C,P)):
        d=out/path
        put(d/'组件说明.md',components(i,idx))
        source=d/'准备工具'
        for f in ('Desk.cs','Prepare.cs','window.xaml','application.manifest'):
            cp(HERE/f,source/f)
        for mode in ([0] if idx==0 else [1,2]):
            cp(i.w/'compile/release'/str(mode)/'Product.cs',source/(str(mode)+'-Product.cs'))
        cp(i.w/'compile/release'/str(idx)/('icon'+str(idx)+'.ico'),source/'star.ico')
        put(source/'阅读说明.txt',win('''本目录仅供检查随包的首次准备工具，正常游玩不需要编译。
程序不含 PCL 源码，PCL 是独立的官方发行文件。
Desk.cs 为窗口，Prepare.cs 为本地安装和校验逻辑。Product.cs 选择作品。
将这里的文件复制到空目录，用 .NET Framework 4.8 的 x64 C# 编译器构建。
使用 /target:winexe /platform:x64 /codepage:65001 /optimize+，引用
System、System.Core、System.Xaml、System.Windows.Forms、System.Drawing、
System.IO.Compression、System.IO.Compression.FileSystem、System.Net.Http、
WPF/PresentationFramework、WPF/PresentationCore、WPF/WindowsBase。
指定 /win32manifest:application.manifest 和 /win32icon:star.ico。
编入 Prepare.cs、Desk.cs，另选本目录的 0-、1- 或 2-Product.cs 其中一个。
资源文件 window.xaml 的逻辑名称为 window，Play/PCL/sky.png 的逻辑名称为 cover。
资料/首装用表.tsv 对应客户端，资料/本机服务端用表.tsv 对应本机服务端。
选择对应 TSV 后按原始字节作为名为 checks 的资源编入，不要改变字符编码与行尾。
编译器时间戳可能不同。不要用自编文件覆盖收到的程序。
'''))
        with (d/'运行依赖.csv').open('w',encoding='utf-8-sig',newline='') as f:
            writer=csv.writer(f)
            writer.writerow(['文件','字节','SHA-256','上游地址'])
            for k,v in sorted(i.public.items()):
                writer.writerow([k,v['size'],sha((i.l/k).read_bytes()),v['url']])
    from manuals import guides
    guides(out,i.echo,quick,support,server_doc)
    for fn in (out/P/'随行资料').glob('*.html'):
        txt=read(fn).replace('../../从这里开始.html','../../使用说明.html')
        txt=txt.replace('../../01%20时空深渊%20·%20第十三刻/guide/','../guide/')
        put(fn,txt)
    put(out/P/'体验与兼容.md',"""# 星图美术版 · 体验与兼容

## 玩家版的实际内容

- 独立模组与整合包采用两个独立 PCL 目录。每套都有 Java 17，资源包已启用。挂机游戏可直接离线打开，不需要 PCL。
- 原版游戏、音频、语言文件等由首次准备程序从玩家的本地游戏文件或官方来源取得。没有预设账户、世界、登录配置或 EULA 同意记录。个人成绩与按键不属于发行文件。
- 明日环线的 132 个模组中包含核心模组和环线附属。FTB 任务书包含 23 章、537 项任务，主线占 8 章。整合包有自己的配方，请以当前实例里的 JEI 为准。

## 原版玩家包的历史测试范围

- 下列记录来自此前的星图美术版，重新打包后需要复验。Windows x64 临时目录中核对了自动准备、缓存复用、中文路径和暂停后继续。无缓存时从官方获取了 3,588 份游戏文件。完整的本地缓存可以复用相同数量的文件。首装的时间取决于磁盘和网络。
- PCL 2.99.2.0 能显示自定义首页并选中 UT-Loop。没有代玩家登录。游戏测试在单独的 Forge 测试世界里使用辅助角色、预置材料及加速布置，正式包不含测试工具或测试存档。
- 整合包检查了新世界、时之书、城市往返、FTB 任务和部分实际领奖，完成 24 张货单、六阶段装车与发车。核心原有 22 项 Forge 测试以及时之书两轮 61 步主线回归已通过。这些测试不代表玩家开荒时长。
- 挂机游戏已做 25 轮数值模拟，覆盖 55 项成就和 3 个结局。准备搬动 HTML 文件时，请使用游戏内的存档导出功能。

## 可见限制

- 旧服只有部分地图地表缓存、标记与图像资料可供复建。时砂矿港和缺失的内景按重制设定设计。[三城资料](guide/旧服取证与复建说明.md)
- 日志中，部分第三方模组的联网版本检查可能超时。下界乐事的皮革、线两项额外战利品条件有兼容警告，JEI Resources 的制图师贸易预览也有警告。相关展示或额外掉落可能不完整。实测不影响上述任务链。
- 本机专用端只在回环地址运行。CoFH Core 引用客户端类时会有 Mixin 日志提示。本机测试继续到许可提示。未代为接受许可，也没有验证许可后的开服和多人联机。""")

def rewritten(base,s,pages):
    # Markdown formatter resolves references against the package root. Rebase each new page.
    def link(m):
        key=m[2]
        if key.startswith(('https:','http:','#','data:')):return m[0]
        if key in pages:key=pages[key]
        return m[1]+'="'+posixpath.relpath(key,base)+'"'
    return re.sub(r'(src|href)="([^"]+)"',link,s)

def relative(path,folder):
    return posixpath.relpath(path,folder)

def pages(out):
    sources={
        'core':('第十三刻 · 独立模组',C+'/README.md'),
        'pack':('明日环线 · 整合包',P+'/README.md'),
        'game':('回声群岛 · 挂机游戏',G+'/README.md'),
        'folio':('星图工坊 · 界面资源包',C+'/可选资源包/星图工坊.md'),
        'cities':('三城随行册',C+'/guide/三城随行册.md'),
        'old':('三座旧城的前身',C+'/guide/旧服取证与复建说明.md'),
        'garden':('星圃食堂与天幕',P+'/随行资料/星圃食堂与天幕.md'),
        'mac':('七站装配与排障',P+'/随行资料/装配手册.md'),
        'parts':('始发站备料与分工',P+'/随行资料/始发站备料与分工.md'),
        'server':('明日环线 · 本机服务端',S+'/联机说明.md'),
        'idle':('群岛经济与多周目设计',G+'/DESIGN.md'),
        'idleqa':('回声群岛 · 测试记录',G+'/QA.md'),
        'qa':('测试范围与已知限制',P+'/体验与兼容.md'),
        'build':('准备工具与文件来源',P+'/组件说明.md'),
        'corebuild':('独立版组件与文件来源',C+'/组件说明.md'),
        'pcities':('三城随行册',P+'/guide/三城随行册.md'),
        'pold':('三座旧城的前身',P+'/guide/旧服取证与复建说明.md'),
    }
    rendered={}
    sourceHtml={k:v[1].rsplit('.',1)[0]+'.html' for k,v in sources.items()}
    sourceHtml.update(core=NAMES[0]+'/使用说明.html',pack=NAMES[1]+'/使用说明.html',game=NAMES[2]+'/使用说明.html',server=S+'/使用说明.html')
    urls={v[1]:sourceHtml[k] for k,v in sources.items()}
    for k,(title,path) in sources.items():
        y=welcome.md(read(out/path),posixpath.dirname(path))
        rendered[k]=y
        dest=sourceHtml[k];base=posixpath.dirname(dest)
        idx=NAMES.index(path.split('/')[0])
        hero=[C+'/docs/screens/72_orbit.png',P+'/随行资料/utline-cover.png',G+'/qa/harbor.png'][idx]
        links=([
            ('星图画册',C+'/guide/时空深渊星图画册.html'),
            ('搭观测台',C+'/guide/星穹观测台搭建图.html'),
            ('工艺图录',C+'/guide/时之书工艺图录.html'),
            ('配装台',C+'/guide/时序刻盘配装台.html'),
            ('三城地图',C+'/guide/三城导览.html'),
            ('界面包',sourceHtml['folio']),
            ('组件来源',sourceHtml['corebuild'])] if idx==0 else [
            ('随身任务书',P+'/随行资料/环线随身任务书.html'),
            ('观测站搭建',P+'/随行资料/七座观测站.html'),
            ('备料核算',P+'/随行资料/始发站备料核算.html'),
            ('三城地图',P+'/guide/三城导览.html'),
            ('星穹观测台',P+'/guide/星穹观测台搭建图.html'),
            ('工艺图录',P+'/guide/时之书工艺图录.html'),
            ('配装台',P+'/guide/时序刻盘配装台.html'),
            ('更多资料','#more')] if idx==1 else [
            ('开始游戏',NAMES[2]+'/'+GAME_NAME),('游戏设计',sourceHtml['idle']),('测试记录',sourceHtml['idleqa'])])
        isroot=k in ('core','pack','game','server')
        launch='';cards=''
        if idx==1:
            other=[('装配手册',sourceHtml['mac']),('备料分工',sourceHtml['parts']),('星圃与天幕',sourceHtml['garden']),('星图画册',P+'/guide/时空深渊星图画册.html'),('组件来源',sourceHtml['build']),('模组清单',P+'/模组与来源.csv'),('本机联机',sourceHtml['server']),('兼容情况',sourceHtml['qa'])]
            extra='<nav id="more" class="find" style="margin-top:24px">'+''.join('<a href="'+relative(addr,base)+'">'+label+'</a>' for label,addr in other if addr!=dest)+'</nav>'
        else:extra=''
        if isroot:
            head='Windows 10 / 11　·　x64' if idx<2 else 'HTML　·　可离线游玩'
            if k=='server':
                lead='仅在这台电脑上运行。如果只玩单人，请回到上层目录启动整合包。'
                boot=ENTRY[2]
                steps=[('启动服务端','保持它与上层 Play 的相对位置，准备程序会自动复制 115 个模组。'),('决定是否接受许可','首次退出后阅读 eula.txt。接受与否由你本人决定。'),('连接本机世界','如已完成许可步骤，再打开一次。就绪后在客户端连接 127.0.0.1。')]
                links=[('整合包使用说明',sourceHtml['pack']),('来源与许可',sourceHtml['build']),('已知限制',sourceHtml['qa'])]
            elif idx==2:
                boot=GAME_NAME
                lead='港口收到了退役四十年的渡船发来的靠岸请求。长按怀表，点亮群岛。'
                steps=[('打开浏览器','点击上方按钮即可开始。游戏本体是单个 HTML，音乐与插画都可离线使用。'),('长按怀表','按住空格也能持续织时。买下第一件计时器，就能获得自动收益。'),('备份进度','时间会自动记录在当前浏览器。换位置、清理数据或换电脑前，请先导出存档。')]
            else:
                boot=ENTRY[idx];lead= ('你寻求力量，而我会赠予你知识。' if idx==0 else '全部 132 个模组与 537 项任务已放好。直接使用包里的 PCL。')
                steps=[('先完整解压','在 ZIP 上右键选「全部解压」，保留 '+NAMES[idx]+' 中所有文件。建议用 D:\\UT 这样的短路径。'),
                       ('双击'+ENTRY[idx],'点「准备并打开 PCL」。优先复用已有游戏，首次无缓存时从官方获取约 655 MiB。'),
                       ('登录并启动','在 PCL 中登录拥有 Java 版的微软账号。确认选中 '+IDS[idx]+'，点「启动游戏」，新建普通生存世界。')]
            cards='<div class="cards">'+''.join(f'<div class="card"><span>0{j}</span><b>{label}</b><p>{body}</p></div>' for j,(label,body) in enumerate(steps,1))+'</div>'
            if idx==2:
                launch=f'<div class="launcher"><a class="go" href="{GAME_NAME}">立即游玩　→</a><span class="path">无需安装</span></div>'
            else:
                launch=f'<div class="launcher"><span class="path">在文件夹中双击　<b>{boot}</b></span></div>'
            kick= '本机专用端　/　127.0.0.1' if k=='server' else ('回声群岛　/　月汐星图版' if idx==2 else 'PCL　/　'+IDS[idx]+'　/　Forge 1.20.1')
        else:
            head=EDITION[idx]+'　·　随行资料'
            lead='此页可离线阅读。按需查阅同一作品的其他手册。'
            links=[('返回使用说明',NAMES[idx]+'/使用说明.html')]+links
            kick='时空深渊　/　'+EDITION[idx]
        body=rewritten(base,y,urls)
        body=re.sub(r'^<h1>.*?</h1>\s*','',body,count=1)
        nav=''.join('<a href="'+(relative(addr,base) if not addr.startswith('#') else addr)+'">'+label+'</a>' for label,addr in links if addr!=dest)
        html=tpl('book.html',TITLE=title,ART=relative(hero,base),HEAD=head,KICK=kick,LEAD=lead,CALL=launch,CARDS=cards,LINKS=nav,BODY=body+extra)
        put(out/dest,html)
    for d in (C,P):
        f=out/d/'guide/三城导览.html'
        new=read(f)
        for md in ('三城随行册','旧服取证与复建说明'):
            new=new.replace(md+'.md',md+'.html')
        put(f,new)
    return sources,rendered,sourceHtml,urls

def landing(out,sources,rendered,sourceHtml,urls):
    page=(welcome.TOOLS/'welcome.html').read_text(encoding='utf8').replace('@starcss@',(welcome.TOOLS/'welcome.css').read_text(encoding='utf8'))
    page=re.sub(r'@I:([a-z0-9_]+)@',welcome.icon,page)
    files={'core':NAMES[0]+'/'+ENTRY[0],'pack':NAMES[1]+'/'+ENTRY[1],'server':S+'/'+ENTRY[2],'game':NAMES[2]+'/'+GAME_NAME,
        'folio':NAMES[0]+'/Play/.minecraft/versions/UT-Core/resourcepacks/UT-Folio-1.20.1.zip'}
    page=re.sub(r'^const file=.*?;$','const file='+json.dumps(files,ensure_ascii=False)+';',page,flags=re.M)
    page=page.replace('第十三号始发站','三合一 · PCL 版').replace('星图美术版','星图美术版 · PCL')
    page=page.replace('安装整合包 →','怎样启动 →').replace('安装独立模组 →','怎样启动 →')
    page=page.replace('初次游玩建议导入<em>明日环线</em>，','初次游玩建议打开 <em>02 整合包</em>，双击 <em>启动整合包.exe</em>。在 PCL 登录后，')
    page=page.replace('含独立模组　·　Forge 1.20.1　·　Java 17','完整解压 → 02 整合包 → 双击「启动整合包.exe」')
    page=page.replace('仅需一个 JAR　·　Forge 1.20.1　·　Java 17','完整解压 → 01 独立模组 → 双击「启动独立版.exe」')
    page=page.replace('三座城的钟，停在午夜前一秒。用星光唤醒工厂，为一列从未发车的列车签字。','三座城的钟停在午夜前一秒。点亮天球，重启工厂，让第一班车驶向明天。模组已装好，首次准备会从官方补齐缺少的游戏文件。')
    page=page.replace('安装与主线','启动与主线').replace('整合包安装与按键','整合包启动与按键').replace('本机专服安装与限制','本机服务端与限制')
    page=page.replace('背包与工作台的可选资源包','已启用，可按需停用')
    page=page.replace('@P@/专用服务端/本机联机说明.md',sourceHtml['server']).replace('@G@/'+GAME_NAME,NAMES[2]+'/'+GAME_NAME)
    page=page.replace('<a href="设计取舍与旧服对照.md" data-doc="design">三次讨论与玩法取舍</a>','<a href="@C@/guide/时之书工艺图录.html">时之书工艺图录</a>')
    page=page.replace('<a href="验证记录.md" data-doc="qa">','<a href="'+sourceHtml['qa']+'" data-doc="qa">')
    page=page.replace('<a href="@S@/如何构建.md" data-doc="build">源码与构建说明</a>','<a href="'+sourceHtml['build']+'" data-doc="build">PCL 与随包组件</a>')
    page=page.replace('<a href="全部文件.sha256">交付文件校验清单</a>','<a href="@P@/运行依赖.csv">运行环境与来源 · CSV</a>')
    page=page.replace('其他启动器 ↗','图解说明 ↗').replace("'@P@/其他启动器/UT-Loop-1.20.1-1.0.0-MultiMC.zip'","t.dataset.src")
    page=page.replace("$('#other').hidden=id!=='pack';","$('#other').hidden=!['pack','core','server'].includes(id);")
    page=page.replace(' id="format"',' id="format" style="font-size:14px;line-height:1.8;color:#ffdf9a"')
    page=page.replace('打开文件夹 ↗','浏览目录 ↗').replace('>原文</a>','>单页阅读</a>')
    for code,path in zip('CPG',(C,P,G)): page=page.replace('@'+code+'@',path)
    for path,url in urls.items():page=page.replace(path,url)
    sheets=[]
    for k,(title,path) in sources.items():
        content=rewritten('.',rendered[k],urls)
        sheets.append(f'<template data-text="{k}" data-title="{title}" data-src="{sourceHtml[k]}">'+content+'</template>')
    page=page.replace('@sheets@','\n'.join(sheets))
    assert not re.search(r'@([CPGS]|sheets)@|\.mrpack|[Cc]hat\.deepseek|其他启动器|UT-Loop-Server-|UT-Source-|04 源码',page)
    put(out/'从这里开始.html',page)

def books(i,out):
    player_docs(i,out)
    sources,rendered,urls,mapping=pages(out)
    landing(out,sources,rendered,urls,mapping)
    print('Player reading room:',len(sources),'articles. Pages and links ready for browser testing.')
