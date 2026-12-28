"""Produce self-contained offline assembly atlas and textual handoff files."""
from __future__ import annotations
import base64
from model import *
from architecture import TOWERS
from processes import PROCESSES, BY_STAGE
from manual import NAMES,RECOMMEND,DETAIL,port_text,materials,bill,stack_line

BASE={
    'F':'418BD7','I':'56AA61','U':'BB5458','E':'CF8750','R':'758893',
    'B':'CA8950','S':'EEC670','V':'5FBAC6','O':'372F50','A':'9A72D0',
    'K':'495566','Q':'D3EEF2','J':'97E2F4','Y':'FBD676','H':'685780',
    'N':'467F8B','c':'3BA4B7','b':'84CFEB','g':'86CA60','r':'BB4D49',
    'p':'9961CD','o':'ED8233','w':'E7F2F1','s':'A4ADB4','m':'AD5037',
}
def data_uri(path):
    return 'data:image/png;base64,'+base64.b64encode(path.read_bytes()).decode('ascii')

def stage_data(t):
    s=t.s
    i,l,e,feed,fluid=RECOMMEND[s.key]
    names={'I':SIZE_ZH[i]+'物品输入仓','U':'微型物品输出仓','F':SIZE_ZH[l]+'流体输入仓','E':SIZE_ZH[e]+'能源输入仓'}
    color={**BASE,'@':s.tone}
    for code,value in t.palette.items():
        if value.startswith('kubejs:mm_'):
            color[code]=BLOCKS[value[10:]][1]
    stock={
        c:dict(name=names.get(c,NAMES[t.palette[c]]),id=t.palette[c],count=n,color='#'+color[c])
        for c,n in sorted(t.table().items(),key=lambda p:(0 if p[0] in '@RIFUE' else 1,-p[1],p[0]))
    }
    rows=[dict(name=r.name,id=r.id,feed=stack_line(r.items),product=stack_line(r.outputs),
               unit=r.fluid_name,mb=r.fluid,fe=r.power,t=r.ticks,hint=r.hint,
               primary=r.key==s.product,icon=r.outputs[0].id)
          for r in BY_STAGE[s.key]]
    return dict(key=s.key,title=s.name,tone='#'+s.tone,lead=DETAIL[s.key][0],story=s.inscription,
                intro=DETAIL[s.key][1],build=DETAIL[s.key][2],tip=DETAIL[s.key][3],
                sources=feed+' '+fluid,ports=port_text(s),amps=e,
                product=s.product_name,icon=s.main,dims=t.size,quantity=t.total,
                codes=stock,levels=t.layers(),recipes=rows)

def atlas():
    from illustrate import atlas_art,template
    machines=[stage_data(t) for t in TOWERS]
    obj=dict(machines=machines,gear=ENERGY,sizes=SIZE_ZH,images=atlas_art(machines,data_uri))
    write(GUIDE/'七座观测站.html',template().replace('/* EMBED_ARCHIVE */',json.dumps(obj,ensure_ascii=False,separators=(',',':'))))

def section():
    header=[
        '# 七座观测站',
        '',
        '这是「时空深渊 · 明日环线」的模块化机械分支。打开同目录的 **七座观测站.html** 可旋转整机、逐层查看蓝图、点选材料并切换摆轮测算能耗。全部资源内嵌，离线可读。',
        '',
        '## 先把雨滴塔开起来',
        '',
        '1. 打开 FTB 任务书的工业分组。搜索雨滴蒸馏塔控制器，按 R 看合成、U 看用途。备齐控制器、恒速摆轮、四个仓口与下表材料。',
        '2. 找一块宽五格、深五格、净高七格的空地，再给正面留出走道。站在外侧朝里放下控制器，让面板朝向自己。主手拿木棍，站直右击控制器，等材料逐块装好。缺料时按清单补齐，也可手动分层搭建。',
        '3. 面对所有七台机器，从左到右固定是 **流体输入 → 物品输入 → 控制器 → 物品输出 → 能源输入**。恒速摆轮放控制器正上方。普通物品仓与流体仓可用同方向的更高级型号。',
        '4. 第一站用水桶右击最左边的流体仓。最右边接上空间燃机 Ⅰ 或稳定的 8 FE/t 电源。把时之砂 4 份和紫水晶碎片 2 份送入第二格所在的物品输入仓。八秒后取出 8 份晨露盐。',
        '5. 只留 2 份盐在输入仓，再放玻璃 8 块、时间碎片 1 枚、黄铜压板 2 片，补足 500 mB 水。十二秒后得到 4 片时间玻片。先拿进背包，再交给下一站，任务书会记录首次持有。',
        '6. 第二站起，左端全部接时间流体。每站各有一款专属灯具，一次出四盏。两盏嵌进下一站，一盏留给末站纪念碑。最后一站制出的子午天枢用于环线重启，造纪念碑不会消耗天枢。',
        '',
        '## 七站投产顺序',
        '',
        '| 站名 | 宽 × 深 × 高 | 总方块 | 本站材料 → 主产物 | 推荐物品输入 / 供液 / 供能仓 |',
        '|---|---|---:|---|---|'
    ]
    for t in TOWERS:
        s=t.s
        w,h,d=t.size
        i,l,e,*_=RECOMMEND[s.key]
        header.append(f'| {s.name} | {w} × {d} × {h} | {t.total} | {s.material_name} → **{s.product_name}** | {SIZE_ZH[i]} / {SIZE_ZH[l]} / {SIZE_ZH[e]} |')
    header+=[
        '',
        '表内总数包括控制器、摆轮与四个仓口。推荐仓室可覆盖本站的基准工序，输出仓用微型即可。各站用本站的专属控制器更容易定位预览。末站 15 × 15 的底座可放在一个区块内，建议用 F3 + G 对齐。',
        '',
        '## 调速与接线',
        '',
        '| 摆轮 | 每刻耗能 | 时间 | 整批耗能 |',
        '|---|---:|---:|---:|',
        '| 恒速摆轮 | 100% | 100% | 100% |',
        '| 回收摆轮 | 50% | 125% | 62.5% |',
        '| 超频摆轮 | 300% | 50% | 150% |',
        '',
        '摆轮在第五站制造。停机后替换控制器正上方的方块，每台只装一个。生产中的机器拆开会损失这一批材料。单批物料、液量与产量不会因换轮改变。',
        '',
        '核心双相导管约每五刻向邻接仓室推送一次。给每次接收预留五倍于配方 FE/t 的额度，可减少断续。能源上限按单次调用计，液量必须能一次装下单批消耗。升级前请先取空仓室。',
        '',
        '| 等级 | 物品格数 | 流体容量 mB | 能源仓单次上限 FE |',
        '|---|---:|---:|---:|'
    ]
    for index,z in enumerate(SIZE_ZH):
        header.append('| '+('真空 / 终极' if index==7 else z)+f' | {ITEM[index] if index<len(ITEM) else "—"} | {LIQUID[index]:,} | {ENERGY[index]:,} |')
    header+=[
        '',
        '输入、输出物品仓和输入流体仓可换成相应的 ME 机械总线。接入已通电且有空闲通道的 AE2 网络，再配置标记。先用小订单试运转。大宗时间流体优先采用普通大容量仓与管线。',
        '',
        '## 故障排查',
        '',
        '- **结构没有成型**　先核对专属控制器朝向、四个端口方向、摆轮、两盏上站灯和区块加载情况。逐层检查那些名称接近的玻璃。',
        '- **有电但无法启动**　检查是否有红石信号。原料按 JEI 里的具体物品匹配，同名的其他模组锭可能不通用。雨滴塔只收水，另六台只收时间流体。',
        '- **工序在半途停住**　核对每刻耗能、单次接收上限和电网总供给。缺电会保留进度，先恢复电力。若满进度没有出货，请取空输出仓。',
        '- **任务没有记住成品**　主产物及配套控制器的检测基于背包变化。自动化直接送仓库的物品，需要取入背包一次。已完成的隐藏进度会保留。',
        '',
        '## 按站查表',
    ]
    for index,t in enumerate(TOWERS):
        s=t.s
        _,intro,body,usage,*_=DETAIL[s.key]
        header+=['',f'### {index+1}　{s.name}','','> '+s.inscription,'',intro+body,'',
                 '**结构用料**　除控制器、摆轮和四个仓口，另需 '+bill(t)+'。','',
                 '**推荐接法**　'+port_text(s)+''.join(RECOMMEND[s.key][3:]),'',
                 '| 工序 | 物品输入 | '+('水' if not index else '时间流体')+' mB | FE/t | 秒 | 产出 |',
                 '|---|---|---:|---:|---:|---|']
        for r in BY_STAGE[s.key]:
            header.append(f'| {r.name} | {stack_line(r.items)} | {r.fluid:,} | {r.power:,} | {r.ticks/20:g} | {stack_line(r.outputs)} |')
        header+=['',usage]
    write(GUIDE/'装配手册.md','\n'.join(header))

def handoff():
    files=['station\tcontroller\tcontroller_recipe\tquest\tproduct\tprocess_id\tadvancement\tlamp\tintermediate\tstation_blocks']
    for t in TOWERS:
        s=t.s
        files.append('\t'.join([s.key,s.controller,'underneathtime:mm/'+s.key+'_controller',
                  'machinery.'+s.key,s.main,s.machine+'_'+s.product,'underneathtime:mm/'+s.key,s.lamp,s.mat,str(t.total)]))
    write(ROOT/'INTERFACE.tsv','\n'.join(files))
    rows=['mmc_registry_name\tmachine\tinput_items\tfluid\tmB\tFE_per_tick\tticks\toutput_items\tFE_total']
    for r in PROCESSES:
        rows.append('\t'.join([r.id,r.stage.machine,', '.join(x.short() for x in r.items),r.liquid,
                     str(r.fluid),str(r.power),str(r.ticks),', '.join(x.short() for x in r.outputs),str(r.consumption)]))
    write(ROOT/'PROCESSES.tsv','\n'.join(rows))

if __name__=='__main__':
    section()
    handoff()
    atlas()
