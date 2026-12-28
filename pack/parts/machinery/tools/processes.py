"""Recipes have mutually exclusive input sets. No recipes replace upstream machines."""
from model import ST, Process, stacks

def production():
    rows = []
    def run(key, name, consume, yield_, liquid, power, seconds, tip):
        rows.append(Process(ST[stage], key, name, stacks(consume), stacks(yield_),
                            liquid, power, int(seconds*20), tip))

    stage = 'rain'
    run('dew_salt','接住第一场雨',
        'U.time_sand*4 amethyst_shard*2', 'K.dew_salt*8', 1000, 8, 8,
        '这台塔只喝水。普通水桶正好能析出一批晨露盐。')
    run('hourglass','封存水纹',
        'K.dew_salt*2 glass*8 U.time_fragment U.brass_plate*2', 'K.hourglass*4', 500, 8, 12,
        '两批共用一桶水。记得为下一座铸炉留一沓玻片。')
    run('modularium','冷凝镀膜',
        'K.dew_salt iron_ingot*4 gold_ingot*2 redstone*4', 'M.itemmodularium*10', 500, 8, 15,
        '省下荧石粉，优先升级输入仓再扩建塔群。')
    run('quartz','湿法磨砂',
        'K.dew_salt quartz*4', 'T.quartz_dust*4', 500, 8, 5,
        '石英粉可用在热力的硬化玻璃等配方里，配方用途请按 U。')
    run('rubber','热雨硫化',
        'T.rubber*8 coal K.dew_salt','T.cured_rubber*10',1000,8,12,
        '从蒲公英或藤蔓制取橡胶，再用塔内余热硫化。')
    run('quartz_glass','毛细玻璃',
        'glass*8 A.certus_quartz_dust*2 K.hourglass','A.quartz_glass*12',1000,8,14,
        '在玻璃上压出微沟道。以后建织机时可以少磨几次石英。')
    run('lamp','初雨归档',
        'K.hourglass glass*4 glowstone_dust*2 blue_dye','K.rain_lamp*4',1000,8,12,
        '第一盏灯。每座观测站都会用到上一站的灯，请额外留一盏。')

    stage = 'tide'
    run('tide_brass','退潮取铜',
        'K.hourglass T.bronze_ingot*4 T.invar_ingot*2 redstone*4','K.tide_brass*8',240,32,12,
        '从此处开始改接时间流体。别把上一台塔的水管接过来。')
    run('anchor_ring','退火定锚',
        'K.tide_brass*2 T.electrum_ingot*2 U.space_coil','K.anchor_ring*4',360,40,16,
        '锚定环将装入织机的梭座。相位丝也要用到它。')
    run('invar','恒温共熔',
        'iron_ingot*4 T.nickel_ingot*2 K.dew_salt','T.invar_ingot*7',240,32,12,
        '同一炉次提纯一份炉渣，六锭入炉可收回七锭殷钢。')
    run('signalum','红潮合金',
        'copper_ingot*3 T.silver_ingot redstone*8 K.dew_salt*2','T.signalum_ingot*5',480,48,16,
        '这条线适合备制信素齿轮和后续的超频零件。')
    run('obsidian_glass','驯服火山玻璃',
        'obsidian*4 quartz*4 K.tide_brass T.lead_ingot*2','T.obsidian_glass*8',660,64,18,
        '含铅玻璃层耐热，适合包覆高温管路。')
    run('invar_gear','失蜡浇轮',
        'T.invar_ingot*6 K.tide_brass*2 K.hourglass','T.invar_gear*2',360,48,12,
        '批量浇成一对齿轮，无需给冲压机换模具。')
    run('lamp','潮痕归档',
        'K.anchor_ring glass*4 glowstone_dust*2 orange_dye','K.tide_lamp*4',600,40,16,
        '第二盏灯。留两盏摆在织机下层的经轴座。')

    stage = 'loom'
    run('phase_shuttle','把距离绕上梭子',
        'K.anchor_ring A.quartz_fiber*2 U.space_alloy*2 U.resonant_wire*4','K.phase_shuttle*4',1200,160,12,
        '第一只梭子就位后再引入福鲁伊克斯水晶。')
    run('phase_fiber','单向引纬',
        'K.phase_shuttle A.fluix_crystal U.resonant_wire*4 string*6','K.phase_fiber*8',1800,240,16,
        '一只梭子拉出八段丝，建议分配给存储网和记忆蚀刻室各四段。')
    run('smart_cable','缝上频道刻度',
        'K.phase_fiber*2 A.fluix_glass_cable*8 redstone*4 glowstone_dust*4','A.fluix_smart_cable*8',2400,200,12,
        '把玻璃线缆直接包覆成智能线缆，用亮点读出通道数。')
    run('fluix','点亮交叉点',
        'A.charged_certus_quartz_crystal*4 quartz*4 redstone*4 K.anchor_ring','A.fluix_crystal*10',3600,320,18,
        '保留充能赛特斯的工序。用锚定环稳定晶格，额外得到两枚水晶。')
    run('silicon','织硅',
        'A.silicon*8 K.phase_fiber*2 T.copper_plate','A.printed_silicon*8',3600,280,16,
        '印刷硅板可交回压印器，或送入记忆蚀刻室。')
    run('wool','反向拆线',
        'white_wool*8 K.phase_shuttle','string*32',1200,160,10,
        '折跃梭会在这一步耗尽，输出仓要留出半组空间。')
    run('lamp','经纬归档',
        'K.phase_fiber*2 A.quartz_glass*4 glowstone_dust*2 lime_dye','K.loom_lamp*4',2400,200,16,
        '第三盏灯。绿色灯带为独立的档案柜编号。')

    stage = 'archive'
    run('punched_tape','打下第一行地址',
        'K.phase_fiber*2 U.memory_foil*2 A.logic_processor paper*8','K.punched_tape*6',12000,600,16,
        '第一次必须自己完成逻辑处理器。此后可用侧线成批压印。')
    run('memory_matrix','三轴寻址',
        'K.punched_tape*2 A.engineering_processor A.calculation_processor A.quartz_glass*2 U.space_alloy',
        'K.memory_matrix*3',24000,800,20,
        '每块记忆矩阵保留三个方向的信息。把输入仓升级到至少六格。')
    for key, title in [('logic','逻辑'),('calculation','运算'),('engineering','工程')]:
        run(key,'八联压印 · '+title,
            f'K.punched_tape A.printed_{key}_processor*6 A.printed_silicon*6 redstone*8',
            f'A.{key}_processor*8',18000,640,16,
            '六套电路与硅板压成八枚处理器。三种电路分开排单，避免串仓。')
    run('component','叠层磁带',
        'A.cell_component_1k*6 K.memory_matrix A.calculation_processor*2 T.signalum_plate*2',
        'A.cell_component_4k*3',48000,880,24,
        '把六个小型存储组件合为三片 4k 组件，后面锻台也会用到。')
    run('lamp','底片归档',
        'K.memory_matrix A.quartz_glass*4 glowstone_dust*2 purple_dye','K.archive_lamp*4',24000,720,20,
        '第四盏灯。交给双星干涉仪，替两侧镜筒各保管一幅底片。')

    stage = 'binary'
    run('splitter','分昼为夜',
        'K.memory_matrix U.moon_lens A.quartz_vibrant_glass*2 T.lumium_ingot*4',
        'K.splitter*4',86400,2000,24,
        '先举行第一束光仪式取得月相透镜。这里把月光分向左右两臂。')
    run('parallax_lens','两道光的距离',
        'K.splitter*2 U.chrono_ingot*2 U.light_spool*2 T.signalum_plate*2 K.phase_fiber*2',
        'K.parallax_lens*3',172800,3200,30,
        '三枚透镜中至少留一枚给最后的天仪。')
    run('lumium','光石回流',
        'T.tin_ingot*6 T.silver_ingot*2 glowstone_dust*8 K.punched_tape',
        'T.lumium_ingot*10',86400,1600,18,
        '先回流一炉流明，再开始分光。这里不消耗月相透镜。')
    run('enderium','捕获偏振末影',
        'T.lead_ingot*6 ender_pearl*4 T.diamond_dust*2 K.splitter',
        'T.enderium_ingot*8',259200,3600,32,
        '这炉合金将装进锻台。先确认流体输入仓容得下三天的时间流体。')
    run('reclaimer','以慢换省',
        'K.regulator K.splitter*2 T.lumium_gear A.energy_card*2','K.reclaimer',172800,2400,24,
        '停机后替换控制器头顶摆轮。每刻功率减半，用时增加四分之一。')
    run('accelerator','追赶落日',
        'K.regulator K.parallax_lens T.signalum_gear A.speed_card*2','K.accelerator',345600,4000,24,
        '停机后替换控制器头顶摆轮。用时减半，每刻功率变为三倍。')
    run('lamp','交食归档',
        'K.parallax_lens T.lumium_glass*4 glowstone_dust*2 yellow_dye','K.binary_lamp*4',172800,2400,22,
        '第五盏灯。锻台两侧的灯是引力坍缩时唯一稳定的参照。')

    stage = 'horizon'
    run('event_ingot','将星核锻成薄片',
        'K.parallax_lens U.star_core T.enderium_ingot*4 U.horizon_plate*2',
        'K.event_ingot*6',864000,6400,30,
        '第一枚星核请按核心模组的指引取得。多备一枚，以免耽误后续装配。')
    run('horizon_core','落过白线',
        'K.event_ingot*2 K.memory_matrix A.cell_component_4k U.void_pearl T.enderium_plate*2',
        'K.horizon_core*3',1728000,12000,40,
        '先腾空输出仓。最后一座天仪还需要同批的三枚视界核。')
    run('spatial','折叠储存',
        'A.spatial_cell_component_2*6 K.event_ingot A.engineering_processor*2 U.void_crystal*2',
        'A.spatial_cell_component_16*3',2592000,16000,45,
        '这是空间存储组件，不能装进普通物品存储元件。')
    run('component','引力压层',
        'A.cell_component_4k*6 K.event_ingot A.calculation_processor*2 T.enderium_plate*2',
        'A.cell_component_16k*3',1296000,11200,35,
        '压成 16k 存储组件，留一枚装进至点时标。')
    run('orbital','轨道排轮',
        'U.space_alloy*6 U.time_crystal*3 K.anchor_ring K.event_ingot',
        'U.orbital_gear*12',518400,4800,22,
        '供已有空间合金生产线批量扩建。小批量仍推荐空间辊压机。')
    run('thermal','谐振稳定',
        'T.upgrade_augment_2*2 K.horizon_core T.enderium_gear*2 T.enderium_glass*2',
        'T.upgrade_augment_3*3',2592000,14800,36,
        '保留热力第二档整合组件的生产线，批量将它们升级。')
    run('lamp','界外归档',
        'K.horizon_core T.enderium_glass*4 glowstone_dust*2 magenta_dye','K.horizon_lamp*4',1296000,9600,30,
        '第六盏灯。两盏立在子午线天仪的门柱上，另一盏入藏。')

    stage = 'meridian'
    run('solstice','读出两次至点',
        'K.horizon_core U.spacetime_alloy*2 A.cell_component_16k K.tide_brass*4 U.light_spool*4',
        'K.solstice*2',7776000,24000,48,
        '两枚时标分别记录最长和最短的一天，它们要一起送进下一道工序。')
    run('meridian_heart','七站同时对表',
        'K.hourglass*8 K.anchor_ring*4 K.phase_fiber*8 K.memory_matrix*2 K.parallax_lens*2 K.horizon_core*2 K.solstice*2 U.spacetime_alloy*2',
        'K.meridian_heart',31104000,48000,72,
        '加强到九格的输入仓一次接收八项。别忘了保留足够的能源持续工作。')
    run('component','沿子午线排片',
        'A.cell_component_16k*6 K.solstice A.calculation_processor*2 U.spacetime_alloy',
        'A.cell_component_64k*3',10368000,32000,48,
        '大宗存储扩容线路，已有 16k 产线才能获益。')
    run('dense','恒星阵列',
        'A.cell_component_64k*6 K.horizon_core K.solstice A.calculation_processor*2 U.spacetime_alloy*2',
        'A.cell_component_256k*3',23328000,56000,64,
        '先备两批 64k 组件，再开动末级压片。')
    run('join','同步空间',
        'A.spatial_cell_component_16*6 K.solstice A.engineering_processor*2 U.spacetime_alloy*2',
        'A.spatial_cell_component_128*3',23328000,56000,64,
        '128³ 是组件的等级。实际空间传输还需要闭合的空间塔与充足 AE 电力。')
    run('lamp','正午归档',
        'K.solstice T.lumium_glass*4 glowstone_dust*2 white_dye','K.meridian_lamp*4',10368000,30000,50,
        '第七盏灯。找齐七种灯，回到同一台天仪完成纪念碑。')
    run('observatory','没有影子的午后',
        'K.rain_lamp K.tide_lamp K.loom_lamp K.archive_lamp K.binary_lamp K.horizon_lamp K.meridian_lamp U.station_clock',
        'K.observatory',31104000,64000,90,
        '特藏线路。每种灯消耗一盏，纪念碑只用于展示，不会消耗子午天枢。')
    return rows

PROCESSES = production()
BY_STAGE = {key:[r for r in PROCESSES if r.stage.key==key] for key in ST}
