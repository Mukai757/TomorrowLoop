"""Materialize player-facing guides from the three source trees, without copying a working directory."""
import re
from build import CORE, PACK, NAMES, GAME_NAME, SERVER, cp, put

C, P, G = [name+'/资料' for name in NAMES]
ARTBOOKS = [
    'tools/pavilion/星穹观测台搭建图.html',
    'tools/gallery/时空深渊星图画册.html',
    'tools/atlas/时之书工艺图录.html',
    'tools/bench/时序刻盘配装台.html',
]
CITY = ['三城导览.html','三城随行册.md','旧服取证与复建说明.md',
        '01-mine-port.png','02-terrace.png','03-ring.png','04-orbit.png']
EXTRAS = [
    'parts/machinery/guide/装配手册.md',
    'parts/machinery/guide/七座观测站.html',
    'parts/planning/始发站备料与分工.md',
    'parts/planning/始发站备料核算.html',
    'docs/环线随身任务书.html',
]
CORE_IMAGES = ('01_intro 13_port 14_terrace 15_ring 17_lab 19_socket 28_plate 40_cabinet '
               '50_constellation 54_folio 58_gate 59_meridian 70_pavilion 71_observatory '
               '72_orbit 78_survey 83_2_prize').split()
PACK_BRANDING = ('utline','utline-cover','utline-mark','utline-panorama')
PACK_IMAGES = ('00_title 07_quests 24_main8 26_freight_book 27_transit 65_observatory '
               '67_observatory boss33').split()
ECHO_IMAGES = ('dawn harbor keepsake letter loom-mobile loom market-mid relics-album '
               'reply sky-sails stage view1440 view390').split()


def copy_guides(out,echo):
    for d in [out/C, out/P]:
        for item in ARTBOOKS:
            cp(CORE/item, d/'guide'/item.split('/')[-1])
        for item in CITY:
            source=CORE/'heritage/guide'/item
            if item=='旧服取证与复建说明.md':
                # Developer-only script links do not exist inside a player bundle.
                text=source.read_text('utf-8-sig')
                text=re.sub(r'改价格看 .*?既有区块不会自动重新生成。',
                            '路线见[三城随行册](三城随行册.md)。既有区块不会自动重新生成。',text)
                put(d/'guide'/item,text)
            else:
                cp(source,d/'guide'/item)
    cp(CORE/'docs/atelier.png',out/C/'docs/atelier.png')
    for item in CORE_IMAGES:
        cp(CORE/'docs/screens'/(item+'.png'),out/C/'docs/screens'/(item+'.png'))
    for item in EXTRAS:
        cp(PACK/item,out/P/'随行资料'/item.split('/')[-1])
    for item in PACK_BRANDING:
        cp(PACK/'docs'/(item+'.png'),out/P/'随行资料'/(item+'.png'))
    for item in PACK_IMAGES:
        cp(PACK/'docs/screens'/(item+'.png'),out/P/'随行资料/实机'/(item+'.png'))
    cp(echo/'qa/checks.txt',out/G/'qa/checks.txt')
    for item in ECHO_IMAGES:
        cp(echo/'qa'/(item+'.png'),out/G/'qa'/(item+'.png'))


def between(s,start,end):
    """Fail explicitly when a source manual changes its section headings."""
    a=s.index(start)+len(start) if start else 0
    return s[a:s.index(end,a) if end else None].strip()


def guides(out,echo,quick,support,server_doc):
    def read(file):
        return file.read_text('utf-8-sig')
    core=between(read(CORE/'README.md'),'## 玩家手册','\n## 开发')
    core='# 时空深渊 · 第十三刻\n\n'+core
    core=core.replace('heritage/guide/','guide/').replace('tools/folio/README.md','可选资源包/星图工坊.md')
    for name in ARTBOOKS:
        core=core.replace(name,'guide/'+name.split('/')[-1])
    core=core.replace('## 在夜里试试',quick(0)+'\n\n## 在夜里试试')
    core=re.sub(r'^1\. 用常用启动器建立.*$','1. 已预装独立版。希望搭配 FTB 任务、AE2 和多方块时，请使用整合包《明日环线》。',core,flags=re.M)
    core=re.sub(r'^4\. 推荐可选组合.*$','4. 时之书内可查工作台、机械、仪式和分层结构图。',core,flags=re.M)
    put(out/C/'README.md',core+'\n\n'+support(0))
    folio=between(read(CORE/'tools/folio/README.md'),None,'\n## 构建与复核')
    folio=re.sub(r'^把生成的 .*$', '两个 PCL 实例都已预装并启用界面包。可在选项中的资源包页面关闭。',folio,flags=re.M)
    put(out/C/'可选资源包/星图工坊.md',folio)
    pack=read(PACK/'README.md')
    pack=between(pack,None,'**玩过上一份')+'\n\n'+quick(1)+'\n\n## 第一晚\n\n'+between(pack,'\n## 第一晚\n','- 以下说明针对本地')
    pack=pack.replace('https://github.com/Mukai757/UnderneathTime/blob/main/','')
    for name in ARTBOOKS:
        pack=pack.replace(name,'guide/'+name.split('/')[-1])
    for name in EXTRAS:
        pack=pack.replace(name,'随行资料/'+name.split('/')[-1])
    pack=pack.replace('heritage/guide/','guide/').replace('parts/astral/README.md','随行资料/星圃食堂与天幕.md')
    pack=pack.replace('docs/screens/','随行资料/实机/').replace('server/本机联机说明.md','../本机服务端/联机说明.md')
    pack=re.sub(r'完整清单在 本机构建.*$', '需要还原时请从原始 ZIP 解压至新的位置。',pack,flags=re.M)
    put(out/P/'README.md',pack+'\n\n'+support(1))
    put(out/P/'随行资料/星圃食堂与天幕.md',between(read(PACK/'parts/astral/README.md'),None,'## 合包与校验'))
    put(out/NAMES[1]/SERVER/'联机说明.md',server_doc())
    game=read(echo/'README.md')
    intro=between(game,'**月汐星图版','## 直接游玩')
    directions='双击「03 挂机游戏」中的 [单文件 HTML](../'+GAME_NAME+') 即可离线游玩。移动游戏前请先在设置中导出存档。'
    game='# 时空编织者 · 回声群岛\n\n**月汐星图版 '+intro+'\n\n'+directions+'\n\n## 看懂星盘\n\n'+between(game,'## 看懂星盘','- src 包含运行源码')
    put(out/G/'README.md',game.replace('测试记录与重建方法','测试记录'))
    qa=between(read(echo/'QA.md'),None,'## 从源码重建').replace('，详见[交接记录](docs/HANDOFF.md)','')
    put(out/G/'QA.md',qa)
    cp(echo/'DESIGN.md',out/G/'DESIGN.md')
