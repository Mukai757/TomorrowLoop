"""Generate workshop supplements, tier-aware hatch recipes and startup registries."""
from __future__ import annotations
from model import *

def state(size):
    return '{BlockStateTag:{size:"'+size+'"}}'

def shaped(pattern, keys, result, count=1, size=None):
    obj=dict(item=ident(result),count=count)
    if size:
        obj['nbt']=state(size)
    def ingredient(key):
        if isinstance(key,tuple):
            base,s=key
            return {'type':'forge:partial_nbt','item':ident(base),'nbt':state(s)}
        return {'item':ident(key)}
    rows=pattern.split('/')
    assert all(len(row)==len(rows[0]) for row in rows), pattern
    assert set(pattern).difference(' /')==set(keys),(pattern,keys)
    return dict(type='minecraft:crafting_shaped',category='misc',pattern=rows,
                key={k:ingredient(v) for k,v in keys.items()},result=obj)

def workshop():
    files={}
    def put(id,pattern,keys,out=None,count=1,size=None):
        assert id not in files
        files[id]=shaped(pattern,keys,out or 'K.'+id,count,size)
    # Structural supplies. Multiples of eight or sixteen keep a large build affordable.
    put('casing','SCS/DBD/SCS',dict(S='smooth_stone',C='copper_ingot',D='cyan_dye',B='U.brass_plate'),count=16)
    put('conductor','BIB/CRC/BIB',dict(B='copper_ingot',C='U.brass_plate',R='redstone',I='iron_nugget'),count=16)
    put('porcelain','QWQ/SCS/QWQ',dict(Q='clay_ball',W='white_dye',S='smooth_stone',C='calcite'),count=16)
    put('eclipse','ODO/PCP/ODO',dict(O='U.obsidian_bricks',D='U.space_alloy',P='K.phase_fiber',C='K.casing'),count=16)
    put('gilt','GCG/DUD/GCG',dict(G='gold_ingot',C='K.conductor',D='T.lumium_ingot',U='K.event_ingot'),count=24)
    put('regulator',' R /DCD/ B ',dict(R='redstone',D='K.conductor',C='clock',B='U.brass_plate'))
    # The structure itself needs lamps made by its predecessor. Generic MMC controllers
    # remain valid alternatives, without granting a way around the process dependency.
    recipes=[
        ('U.time_fragment','U.space_coil','K.casing','glass','U.brass_plate'),
        ('K.hourglass','T.rf_coil','K.conductor','T.invar_gear','T.bronze_ingot'),
        ('K.anchor_ring','A.quartz_fiber','U.space_alloy','A.fluix_crystal','K.conductor'),
        ('K.phase_fiber','A.logic_processor','T.machine_frame','U.memory_foil','A.quartz_glass'),
        ('K.memory_matrix','U.chrono_ingot','K.eclipse','U.moon_lens','T.lumium_ingot'),
        ('K.parallax_lens','A.engineering_processor','K.eclipse','U.horizon_plate','T.enderium_ingot'),
        ('K.horizon_core','U.spacetime_alloy','K.gilt','A.cell_component_16k','K.eclipse')
    ]
    for s,(head,effect,edge,bottom,body) in zip(STAGES,recipes):
        put(s.key+'_controller','EFE/BCB/ADA',
            dict(E=edge,F=head,B=body,C='M.blockcontroller',D=bottom,A=effect),s.controller)
    # The jar provides tiny + small. From normal onward, require the previous *size*.
    # A loose item ID would allow the cheapest hatch to jump directly to endgame.
    progression=[
        ('normal','K.hourglass','T.bronze_ingot'),
        ('reinforced','K.anchor_ring','T.invar_ingot'),
        ('big','K.phase_fiber','T.signalum_ingot'),
        ('huge','K.memory_matrix','U.space_alloy'),
        ('ludicrous','K.parallax_lens','T.enderium_ingot'),
        ('vacuum','K.horizon_core','U.horizon_plate')
    ]
    for stem,profile,n,core in [
        ('item_input','M.blockinputbus',5,'chest'),
        ('item_output','M.blockoutputbus',5,'chest'),
        ('fluid_input','M.blockfluidinputhatch',6,'bucket'),
        ('fluid_output','M.blockfluidoutputhatch',6,'bucket'),
        ('energy_input','M.blockenergyinputhatch',6,'T.rf_coil'),
        ('energy_output','M.blockenergyoutputhatch',6,'T.rf_coil')
    ]:
        for idx,(grade,gate,trim) in enumerate(progression[:n]):
            actual='ultimate' if grade=='vacuum' and stem.startswith('energy') else grade
            old=profile,SIZES[idx+1]
            put(stem+'_'+actual,' A /TBT/ C ',dict(A=gate,B=old,C=core,T=trim),profile,1,actual)
    for stem,port,bus,item in [
        ('item_input','blockinputbus','blockmeiteminputbus','A.export_bus'),
        ('item_output','blockoutputbus','blockmeitemoutputbus','A.import_bus'),
        ('fluid_input','blockfluidinputhatch','blockmefluidinputbus','A.export_bus')
    ]:
        put('me_'+stem,' L /PBP/ C ',dict(L='K.memory_matrix',P='K.phase_fiber',
            B=('M.'+port,'normal'),C=item),'M.'+bus)
    return files

CRAFT=workshop()

def startup():
    item_lines=[
        '// 七座观测站。静态注册，不轮询玩家，也不改写外部模组的配方。',
        "StartupEvents.registry('item', event => {"
    ]
    def item(key,name,description):
        item_lines.append("  event.create('kubejs:mm_"+key+"').displayName('"+name+"')")
        item_lines.append("    .texture('kubejs:item/mm_"+key+"').tooltip('"+description+"')")
    for i,s in enumerate(STAGES):
        item(s.material,s.material_name,f'§7{s.name} · 下一道工序可制成{s.product_name}')
        purpose='交给'+STAGES[i+1].name if i<6 else '环线重启'
        item(s.product,s.product_name,f'§b第{i+1}站 §8｜ §7{s.name} · {purpose}')
    item_lines.extend(["})","","StartupEvents.registry('block', event => {"])
    for id,(name,primary,accent,light) in BLOCKS.items():
        light=min(1,(light+.03)/15) if light else 0
        sound='stoneSoundType()' if id=='porcelain' else "soundType('metal')"
        item_lines.append("  event.create('kubejs:mm_"+id+"').displayName('"+name+"')")
        item_lines.append("    .textureAll('kubejs:block/mm_"+id+"')."+sound+".hardness(2.5).resistance(8)")
        item_lines.append("    .requiresTool(true).tagBlock('minecraft:mineable/pickaxe').lightLevel("+format(light,'.5f')+")")
    item_lines.append("})")
    return '\n'.join(item_lines)

def hints():
    text={
        'regulator':['装在控制器的正上方。','可换为回收摆轮或超频摆轮。'],
        'reclaimer':['每刻耗能 ×0.5，耗时 ×1.25','空闲时替换恒速摆轮，整批节省 37.5% 电量。'],
        'accelerator':['每刻耗能 ×3，耗时 ×0.5','空闲时替换恒速摆轮，整批多用 50% 电量。'],
        'observatory':['七灯归位，环线合拢。','展品 · 亮度 15'],
        'gilt':['天仪外环的金色标尺，亮度 4。']
    }
    for s in STAGES:
        text[s.key+'_lamp']=[s.inscription,'观测站收藏 · 亮度 14']
    lines=["ItemEvents.tooltip(event => {"]
    for key,body in text.items():
        for i,s in enumerate(body):
            lines.append("  event.add('kubejs:mm_"+key+"', '"+('§b' if i==0 else '§7')+s+"')")
    for i,s in enumerate(STAGES):
        source='水' if not i else '时间流体'
        lines.append("  event.add('"+s.controller+"', '§b第"+str(i+1)+"站 §8｜ §7"+source+" → §f"+s.product_name+"')")
        lines.append("  event.add('"+s.controller+"', '§7主手持木棍右击自动搭建，按 U 查看工序。')")
    lines.append("})")
    return '\n'.join(lines)

def criteria():
    result={}
    for s in STAGES:
        result[s.key+'_controller']=s.controller
        result[s.key+'_material']=s.mat
        result[s.key]=s.main
        result[s.key+'_lamp']=s.lamp
    for k in ('casing','regulator','reclaimer','accelerator','observatory'):
        result[k]=ident('K.'+k)
    for k,port in [('item_input','blockmeiteminputbus'),('item_output','blockmeitemoutputbus'),('fluid_input','blockmefluidinputbus')]:
        result['me_'+k]=ident('M.'+port)
    return {k:{'criteria':{'seen':{'trigger':'minecraft:inventory_changed',
                                   'conditions':{'items':[{'items':[id]}]}}}} for k,id in result.items()}

ADVANCEMENTS=criteria()
