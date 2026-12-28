"""Chinese service notes shared by the quest book and standalone construction guide."""
from model import *
from processes import BY_STAGE
from architecture import TOWERS

NAMES=json.loads((ROOT/'tools/names.json').read_text('utf8'))
for s in STAGES:
    NAMES[s.main]=s.product_name
    NAMES[s.mat]=s.material_name
    NAMES[s.controller]=s.name+'控制器'
for k,(n,*_) in BLOCKS.items(): NAMES[ident('K.'+k)]=n

def trad(id): return NAMES[id]
def stack_line(seq):
    return '、'.join(f'{trad(x.id)} ×{x.amount}' if x.amount>1 else trad(x.id) for x in seq)

# The core bus pushes every five ticks, so single-call JEI limits need 5x headroom.
RECOMMEND={
    'rain':(1,1,0,'空间燃机 Ⅰ 或任意稳定的 8 FE/t 电源。','水桶或流体管道。'),
    'tide':(1,1,1,'空间燃机 Ⅱ，按最高 64 FE/t 准备。','分 · 集时器即可支持单机。'),
    'loom':(1,1,2,'空间燃机 Ⅲ，按最高 320 FE/t 准备。','时 · 集时器。'),
    'archive':(2,2,2,'按最高 880 FE/t 准备，可给多台发电机加储能。','时 · 集时器。'),
    'binary':(2,3,3,'按最高 4,000 FE/t 准备，换摆轮后重新核对功率。','日 · 集时器。'),
    'horizon':(2,4,3,'按最高 16,000 FE/t 准备。','日 · 集时器，建议专线。'),
    'meridian':(3,5,4,'按最高 64,000 FE/t 准备。超频时最高需要 192,000 FE/t。','月 · 集时器。')
}
DETAIL={
    'rain':(
        '先搭雨棚，再等一滴水',
        '找一处空地。塔顶的漏斗只作外观，晴天和地下都能开工。第一台的流体仓接水，之后六台都接时间流体。',
        '最高一层是一圈接雨盘，盘下有两根叠片铜柱。不要用真正的水源方块填塔心。',
        '材料攒够两批玻片，一批做控制器和升级仓，另一批送铸炉。',
        '回收雾中的金属',
        '塔还能省去模块化合金锭需要的荧石粉。第一套仓室要用普通合成，塔启动后再补后续的锭。',
        'modularium'
    ),
    'tide':(
        '把烟囱立在潮线之上',
        '首批青铜锭、殷钢锭和琥珀金锭可沿热力的熔炼或火焰弹配方准备。物品总线按指定物品匹配，认准 JEI 里的热力版本。',
        '左侧换上时间流体输入。两座烟囱顶部各有一块星砂嵌板，岩浆块只用作内部耐火衬层。',
        '至少留一批锚定环做折跃梭。升级强化级仓室也需要锚定环。',
        '合金支线 · 红潮',
        '额外炼出一锭信素，用作后续的板材和齿轮。晨露盐在这里会被消耗，记得保留雨滴塔的生产线。',
        'signalum'
    ),
    'loom':(
        '把经线拉直',
        '先用充能赛特斯石英水晶、下界石英、红石粉做出福鲁伊克斯水晶。石英纤维和石英玻璃可以在 AE2 的配方页里找到。',
        '三道门架之间有两条黄绿色经线。原版玻璃与 AE2 石英玻璃不能混放。两侧各一盏归潮灯。',
        '先留八段丝给主控和纸带。富余的丝再给线缆、蚀相框架和 ME 端口。',
        '让线缆报出通道数',
        '智能线缆可以显示当前使用的频道。按八根一组改造负载大的支路。',
        'smart_cable'
    ),
    'archive':(
        '给昨天编一个地址',
        '先在 AE2 压印器制出逻辑、运算和工程处理器。仓室里有三条批量压印线，但投产前仍要准备首批处理器和电路板。',
        '中央紫水晶记忆柱的两侧是四排检索架。中型输入仓有六格，足够容纳这一站的五种原料。',
        '下一站的光路、存储组件和 ME 端口都要记忆矩阵。建议至少生产两批。',
        '一次压印八枚',
        '织机负责硅板，本机负责最后的压印。同一订单只放一种电路板。逻辑、工程和运算三条线的单批用量相同。',
        'logic'
    ),
    'binary':(
        '给两颗星各留一条光路',
        '先做核心模组的「第一束光」仪式。控制器用一枚月相透镜，开工还需要另一枚。双环沿宽度展开，宽边要留足十三格。',
        '面对控制器，左侧镜筒用聚能石英玻璃，右侧用流明玻璃。若未成型，先核对两侧的镜片是否放反。',
        '两枚分光棱镜做出三枚视差透镜。回收摆轮直接使用分光棱镜，超频摆轮才用成品透镜。',
        '一枚摆轮，两种选择',
        '停机再拆控制器头顶的恒速摆轮。回收摆轮省电，超频摆轮提速。升级只改变工期与功率，单批液量、物料和产量不变。',
        'reclaimer'
    ),
    'horizon':(
        '锻锤越过白线',
        '第一枚星核沿核心模组的路线取得。不要把视界板全塞进控制器里，熔炼引力致密锭还需要两片。',
        '四角各有一根回弯的支柱。4,000,000 mB 的大型流体仓可装下一批整合组件所需的时间流体。',
        '下一站的控制器、时标与最终校准一共需要四枚视界核，点灯还要一枚。做两批，余下一枚备用。',
        '给天仪备好两片 16k',
        '天仪控制器与至点时标各需要一片 16k ME 存储组件。可用 AE2 标准配方，或在这里批量压片。',
        'component'
    ),
    'meridian':(
        '让影子停在正午',
        '用 F3 + G 打开区块边界。场地预留 15 × 15 格、净高 15 格，把控制器放在靠外一边的中点并朝外。建议整座天仪放进同一区块。',
        '外圈立起日珥导轨，内圈藏着第二道时环。一次投八种物品，强化输入仓有九格。大宗生产请先试一批。',
        '子午天枢是七站的联合成品。保留它参与环线重启。正午灯和纪念碑只使用时标及灯具。',
        '把 16k 堆成 64k',
        '取六片 16k 组件做一批。再做第二批，就能送六片 64k 进恒星阵列压成三片 256k。',
        'component'
    )
}

def port_text(s):
    i,l,e,_,_=RECOMMEND[s.key]
    return f'建议 {SIZE_ZH[i]}物品输入仓（{ITEM[i]} 格）、微型物品输出仓、{SIZE_ZH[l]}流体输入仓（{LIQUID[l]:,} mB）和{SIZE_ZH[e]}能源输入仓。'

def materials(b):
    return {b.palette[c]:n for c,n in b.table().items() if c not in '@IFUER'}

def bill(b):
    return '、'.join(f'{trad(k)} ×{n}' for k,n in sorted(materials(b).items(),key=lambda a:(-a[1],a[0])))

def process_text(row):
    return [
        '&7投入 &f'+stack_line(row.items)+'。',
        f'&b{row.fluid_name} &f{row.fluid:,} mB　&6供电 &f{row.power:,} FE/t，运行 {row.ticks/20:g} 秒。',
        '&a产出 &f'+stack_line(row.outputs)+'。'+row.hint,
    ]

def advancement(key,title): return {'advancement':'underneathtime:mm/'+key,'title':title}
def reward(id,count=1): return {'item':ident(id),'count':count}
def quest_book():
    q=[]
    def entry(key,title,x,y,icon,desc,deps,task='check',rewards=None,shape='circle',size=1,subtitle=None,optional=False):
        row=dict(key=key,title=title,x=x,y=y,icon=ident(icon),desc=desc,
                 deps=[deps] if isinstance(deps,str) else deps,tasks=task if isinstance(task,list) else [task],
                 rewards=rewards or [],shape=shape,size=size,optional=optional)
        if subtitle:row['subtitle']=subtitle
        q.append(row)
    entry('start','七份迟到的值班表',0,-3,'K.regulator',[
        '雨声里夹着一个报站的声音。值班表上共有七站，最后一行只盖了个空白的钟面。',
        '沿着任务图一行一行往下走。每一行从控制器开始，装好机器、做出半成品，再加工出本站的作品。七台机器共用同一种接线顺序。',
        '专属控制器和作品用隐藏进度记录。领到后先让它进入你的背包，再放置或交给自动化网络。'], 'main1.end',
        rewards=[reward('stick'),reward('blue_dye',2)],shape='hexagon',size=1.4)
    entry('supplies','先做一批雨青机匣',2,-3,'K.casing',[
        '把平滑石头、铜锭、青色染料和黄铜压板送上工作台。一次制成十六个，雨滴塔本体需要二十一个。',
        '云瓷隔热瓦需要方解石。去紫晶洞采时之砂原料时，顺便取一些白色的外壳。'],
        'start',advancement('casing','备妥雨青机匣'),[reward('clay_ball',8)])
    entry('governor','把一只钟装到头顶',4,-3,'K.regulator',[
        '钟和两段叠片铜柱组成恒速摆轮。所有观测站都把它放在控制器正上方。',
        '第五站能制造两种新摆轮。运行时拆机可能损失已投入的材料，请等物品全部输出后再换。'],
        'supplies',advancement('regulator','制成恒速摆轮'),[reward('redstone',8)])
    entry('ports','五格面板，四个仓口',6,-3,'M.blockinputbus',[
        '面对控制器，从左到右依次是&b流体输入仓&f、&a物品输入仓&f、控制器、&6物品输出仓&f、&c能源输入仓&f。正面留一排检修通道。',
        '物品输入仓请从小型四格起步。微型只有一格，能让外壳成型，却放不下所有原料。对照任务里的推荐等级或选更大的仓。',
        '升级前先取空，工作台需要上一级的仓。点 R 找到配方后，核对物品名称、容量和等级。'],
        'governor',rewards=[reward('chest',2)])
    entry('assembly','主手拿一根木棍',8,-3,'stick',[
        '在 JEI 中查找专属控制器，按 U 查看结构与加工配方。站在空地外沿朝里放下控制器，机器从它的背面向里生长。',
        '主手拿木棍，站直右击控制器。生存模式会检查材料并逐块搭建。缺料就补齐后再试，也可以按预览逐层手搭。',
        '预览会轮换可替代的仓室。首次只准备四个普通仓口，按对应任务的推荐等级选，不用把所有候选都做一遍。'],
        'ports',rewards=[reward('torch',6)])
    entry('repair','机修手册 · 有电却不工作',10,-3,'U.conduit',[
        '无法成型时，先检查控制器朝向、缺失的方块、上一站的两盏灯，以及结构跨越的区块是否加载。',
        '已经成型时，检查红石信号、仓室输入方向、流体种类与总容量。所有原料按 JEI 标出的具体物品匹配，同名异模组材料可能不通用。',
        '缺电会暂停进度。双相导管约每五刻推送一次，仓室每次接收上限最好达到平均 FE/t 的五倍。进度满却没出货时请清空输出仓。'],
        'assembly',rewards=[{'xp':20}],optional=True)
    for i,(b,s) in enumerate(zip(TOWERS,STAGES)):
        k=s.key
        title,intro,construction,util,side_title,side_hint,side_id=DETAIL[k]
        y=i*3.25
        w,h,d=b.size
        mat,main,*_=BY_STAGE[k]
        lamp=next(r for r in BY_STAGE[k] if r.key=='lamp')
        extra=next(r for r in BY_STAGE[k] if r.key==side_id)
        previous=STAGES[i-1] if i else None
        gate='assembly' if not previous else previous.key
        first_note='在下界找到荧石，就能合成第一批模块化合金锭。普通机械控制器用于合成本站的专属控制器。' if not previous else f'新站的前面板需要上站的两盏{previous.lamp_name}。上站开一批可出四盏，留一盏做纪念。'
        entry(k+'_controller',f'第{i+1}站 · {s.name}',0,y,s.controller,[
            intro,first_note,port_text(s)],
            gate,advancement(k+'_controller','拿起'+s.name+'控制器'),[{'xp':16+i*6}],
            'gear',1.32,title)
        entry(k+'_build',title,2,y,'K.regulator',[
            f'&b宽 {w} × 深 {d} × 高 {h}&f，共 {b.total} 块，含控制器。'+construction,
            '除控制器、四个仓口和恒速摆轮，另需 '+bill(b)+'。',
            '&6供电 &f'+RECOMMEND[k][3]+'　&b供液 &f'+RECOMMEND[k][4],
            '检查机器成型，确认能源和流体能送入对应仓室后打勾。'],
            k+'_controller',rewards=[{'xp':20+i*5}],shape='rsquare',subtitle='结构检修 · '+str(b.total)+' 块')
        entry(k+'_material',mat.name,4,y,s.mat,process_text(mat),k+'_build',
            advancement(k+'_material','取出'+s.material_name),[{'xp':20+i*5}],shape='diamond')
        entry(k,s.product_name,6,y,s.main,process_text(main)+[util],k+'_material',
            advancement(k,'取出'+s.product_name),[{'xp':30+i*10}],shape='hexagon',size=1.35,subtitle=main.name)
        future=STAGES[i+1] if i+1<len(STAGES) else None
        note=f'把其中两盏嵌进{future.name}。另留一盏，供最终展品使用。' if future else '每座站各取一盏。旧档案里有把七盏灯装进同一块纪念碑的方法。'
        entry(k+'_extra',s.lamp_name,8,y,s.lamp,['&7'+s.inscription]+process_text(lamp)+[note],k,
            advancement(k+'_lamp','收藏'+s.lamp_name),[reward('glowstone_dust',2)],shape='pentagon',optional=not future)
        # The side exercise is retrospective about ordinary ingredients and does not gate further stations.
        entry(k+'_service',side_title,10,y,extra.outputs[0].id,[
            side_hint]+process_text(extra)+['本节按背包里的成品检测，已有同种成品也可完成。'],
            k+'_extra',{'item':extra.outputs[0].id,'count':1},[{'xp':24+i*4}],optional=True)
    entry('network','把仓口接入 ME 网络',12,9.75,'M.blockmeiteminputbus',[
        '用中型物品输入仓、记忆矩阵、相位丝和 ME 输出总线制作 ME 机械物品输入总线。ME 网络向机器输出，机器这端接收。',
        '停机后替换原物品输入仓，接通供电与通道。在 ME 仓中标记要供应的材料。取料失败时先检查频道、标记和库存。',
        '还有两种可替代端口，分别用于物品输出与流体输入。大额流体订单请优先测试普通的大容量流体仓。'],
        'archive_service',advancement('me_item_input','制成 ME 机械物品输入总线'),[{'xp':60}],optional=True)
    entry('governors','同一副机架的两种节奏',12,13,'K.accelerator',[
        '回收摆轮令功率减半、工期增加四分之一，整批节约 37.5% 电量。',
        '超频摆轮令功率增至三倍、工期减半，整批多耗 50% 电量。换上前先看电网余量。',
        '两种摆轮只能选一块装在控制器正上方。分别做出两块并让它们进过背包即可完成。'],
        'binary_service',[advancement('reclaimer','回收摆轮'),advancement('accelerator','超频摆轮')],[{'xp':65}],optional=True)
    exhibit=BY_STAGE['meridian'][-1]
    entry('observatory','没有影子的午后',8,22.75,'K.observatory',[
        '值班表终于填满。翻过来，是当年站台上的一排方格，每一格都画着一种颜色的灯。']+
        process_text(exhibit)+['把纪念碑立在常走的那条路旁。灯亮了，留一盏给晚归的人。'],
        'meridian_extra',advancement('observatory','制成环线纪念碑'),[{'xp':140}],shape='heart',size=1.55,optional=True)
    return {'key':'machinery','group':'industry','order':45,'title':'七座观测站','icon':ident('K.meridian_heart'),
            'summary':'沿着每行的控制器装起大型多方块。七站交班，子午线合拢。','quests':q}
