// 首次入包由无界面的原版 inventory_changed 记住，先搭工坊再翻任务书也能补领。
const m = x=>'minecraft:'+x, f = x=>'farmersdelight:'+x, b = x=>'botania:'+x;
const a = x=>'ars_nouveau:'+x, u = x=>'underneathtime:'+x, k = x=>'kubejs:astral_'+x;
export const memories = new Map();
function seen(id,title) {
  const key = id.split(':')[1].replace(/^astral_/,'');
  if (memories.has(key) && memories.get(key)!==id) throw Error('Ambiguous memory '+key);
  memories.set(key,id);
  return {advancement:u('astral/'+key),title:'曾取得'+title};
}
const qty=(item,count=1)=>({item,count}), xp=n=>({xp:n});
const side={optional:true,shape:'rsquare'};
const start={size:1.25,shape:'hexagon'};
const end={size:1.45,shape:'octagon'};
const milestone={shape:'diamond',size:1.18};
const link=(key,x,y)=>({key,x,y,shape:'rsquare',size:1.05});
function q(key,title,icon,x,y,deps,tasks,desc,rewards,opts={}) {
  return {key,title,icon,x,y,deps,tasks,desc,rewards,...opts};
}

const garden={
  key:'astral_garden',group:'life',order:40,title:'星圃食堂',
  icon:k('field_roll'),summary:'在同一条田埂两侧种下月晷稻和晨露花。把收成留一半给远行，一半给魔法工坊。',
  stamp:{x:-5,y:-4,width:3,height:1.25},
  links:[link('astral_mana.dew',6,5.5),link('astral_observatory.thread',8,5.5)],
  quests:[
    q('start','我把灶台搬到了田边',f('cutting_board'),-8,0,['main1.start'],
      [seen(f('cutting_board'),'砧板')],[
        '两根木棍、四块木板做一块砧板。把它放在露天，手持食材右击放下，再用刀右击切开。铁锭和木棍能做一把铁刀。',
        '&e先别急着烧掉背包里的草秆。&r它既能堆肥，后面也能用来压纸。',
        '这一章会记住你拿到过的材料。先下地，再翻任务书，照样能交差。'
      ],[qty(m('wheat_seeds'),4),xp(12)],start),
    q('rice','水里捞回第一把稻',f('rice'),-6,-1.8,['start'],
      [seen(f('rice'),'稻米')],[
        '到水边找野生稻米。收来的稻米穗放上砧板，用刀脱粒，能同时得到稻米和草秆。',
        '普通稻米留一份作水田种源。月晷稻另有自己的种子，生长在锄好的耕地上。'
      ],[qty(m('bone_meal'),3)]),
    q('moonrice','月光落在旱地上',k('moonrice_seed'),-4,-1.8,['rice'],
      [seen(k('moonrice_seed'),'月晷稻种')],[
        '紫水晶碎片和红石粉合出两份&b时之砂&r。取一份，与稻米、小麦种子和另一枚紫水晶碎片一起合成两颗稻种。',
        '在水源旁锄地，种下第一行。留出隔壁一行，与晨露花共用。夜里也想让稻子长，就在田边补光。'
      ],[qty(m('torch'),6)],milestone),
    q('dust','两把红石夹一颗珍珠',u('space_dust'),-6,1.8,['start'],
      [seen(u('space_dust'),'空之尘')],[
        '把一颗末影珍珠和两份红石粉摆在工作台里，换回两份空之尘。留一份育种，另一份能在符文祭坛里唤潮。',
        '先攒齐蒲公英和矢车菊。草地上撒骨粉可以试试当地的花种。'
      ],[qty(m('bone_meal'),4)]),
    q('dawnflower','太阳醒来前的花',k('dawnflower_seed'),-4,1.8,['dust'],
      [seen(k('dawnflower_seed'),'晨露花种')],[
        '把空之尘、蒲公英、矢车菊和小麦种子混合，得到两枚晨露花种。种到月晷稻正旁边，斜对角的植株够不着彼此。',
        '你会看到两条田垄一起提速。给两种作物的生长格都留出&6至少 9 级光照&r。'
      ],[qty(m('sugar_cane'),3)],milestone),
    q('harvest','稻子低头，花开三朵',k('moonrice_head'),-2,0,['moonrice','dawnflower'],
      [seen(k('moonrice_head'),'月晷稻穗'),seen(k('dew_blossom'),'晨露花')],[
        '稻穗泛白、晨露花丛开出三朵金粉色的花，就是成熟的信号。&e空手右击可收割留苗&r，想移栽也能打掉成熟植株，捡回种子再种。',
        '两种作物成熟后各自保底有一份收成，另有 35% 机会再出一份。单独把穗或花放进合成格，能换回对应种子。'
      ],[qty(m('bone_meal'),4),xp(25)],milestone),
    q('grain','砧板的两头',k('pearl_rice'),0,0,['harvest'],
      [seen(k('pearl_rice'),'月珠米'),seen(k('pollen'),'星露粉')],[
        '砧板上，一穗得两粒月珠米和一根草秆，一朵花得两份星露粉。这里最值钱的是那把刀，尽量别磨坏。',
        '已经学会新生魔艺的&d粉碎&r了？把穗或花丢在地上，朝掉落物施法，主产物能出三份，代价是没有草秆。'
      ],[qty(m('iron_nugget'),5),xp(20)]),
    q('compost','给田地也备一餐',f('organic_compost'),0,-2.2,['grain'],
      [seen(f('organic_compost'),'有机肥料')],[
        '取泥土、两根草秆、两份骨粉、稻穗、晨露花、星露粉和树皮各就各位。树皮可以在砧板上用斧头处理原木取得。',
        '将有机肥料作为方块放在水边，留出日照。旁边有蘑菇也能帮上忙。去忙一顿饭的工夫，再回来看看。'
      ],[qty(m('brown_mushroom'),2)]),
    q('soil','沃土有两种去处',f('rich_soil'),2,-2.2,['compost'],
      [seen(f('rich_soil'),'沃土')],[
        '等有机肥料自然转化，再挖起一块沃土。先把一块原样收进仓库，后面附魔装置的中央就要用它。',
        '其余沃土用锄头翻成沃土耕地。光照充足时，每次自身随机刻的生长概率为 1/6。间作或沃土任选其一是 1/3，两者兼具为 1/2。'
      ],[qty(m('bone_meal'),5),xp(25)],milestone),
    q('pattern','只需八株的田间试验',k('dew_blossom'),4,-3.4,['soil'],
      ['check'],[
        '挖一个 3×3 的小方田，中心留给水。四个角落种月晷稻，四条边的中点种晨露花。试试看，任意一株都正好邻着两株搭档。',
        '改造时尽量让四角用沃土、四边用常土，留着做对照。以后拿到星历算片，再回来右击两格核对读数。',
        '&7亲手摆完这块小田后，勾选本项。'
      ],[qty(m('lantern'),2)],side),
    q('pot','锅底要有火',f('cooking_pot'),2,0,['grain'],
      [seen(f('cooking_pot'),'厨锅')],[
        '备好五个铁锭、两块红砖、水桶和木锹，按 JEI 做出厨锅。锅下放燃烧的营火或炉灶，界面里亮起火苗才会工作。',
        '六个食材格各认一项配料。遇到两份月珠米的配方，分成两个格子放。碗和玻璃瓶留给容器格。'
      ],[qty(m('bowl'),3),qty(m('glass_bottle'),2)]),
    q('counter','一碗热饭，一杯花酿',f('apple_cider'),4,-1.2,['pot'],
      [seen(f('cooked_rice'),'米饭'),seen(f('apple_cider'),'苹果酒')],[
        '先单煮月珠米，备一只碗接米饭。接着把两个苹果分两格摆好，再加一撮星露粉，拿玻璃瓶收苹果酒。',
        '热锅还有余温。多出来的米加鸡蛋、胡萝卜、洋葱做炒饭，或是换成两色蘑菇和马铃薯做蘑菇饭。'
      ],[qty(m('apple'),3),xp(18)]),
    q('roll','两站之间吃完',k('field_roll'),4,1.2,['pot'],
      [seen(k('field_roll'),'风行饭卷')],[
        '月珠米、星露粉、卷心菜叶和胡萝卜各一份，出锅两个饭卷。砧板切一颗卷心菜能得到两片叶。',
        '饿了再吃。饭卷咽得快，速度维持&b 90 秒&r，适合下车后最后一段赶路。星露晶滴那条配方还能一次做四个。'
      ],[qty(f('cabbage_seeds'),2),xp(20)],milestone),
    q('end','星圃食堂开张',f('dumplings'),6,0,['counter','roll'],
      [seen(f('dumplings'),'饺子')],[
        '两份月珠米、一捆小麦和一枚鸡蛋揉成三份面团。取一份，与整朵晨露花、洋葱、棕色蘑菇下锅，包出两只素饺子。',
        '现在田边有主食、饮料和赶路的便当。想继续摆摊就看右边的告示牌，想去深海和下界，沿下方的夜班菜单走。'
      ],[qty(m('emerald'),2),xp(45)],end),
    q('sign','东门那块木牌',m('oak_sign'),8,0,['end'],
      ['check'],[
        '&62018 年 7 月 9 日，14:24:45。&r旧影里有人站在东门的踏板上，手里攥着一块木牌。今天轮到你写它。',
        '在食堂口挂一块告示牌，写上本店的菜和一份你愿意收的价。留给下一位过路人一只饭卷。单人也可以寄给下一次远行的自己。',
        '&7这块牌只记菜单。实际回收要看战忽局商店的品种、份量和余额。写好后勾选。'
      ],[qty(m('glow_ink_sac'),1),xp(18)],side),
    q('pie','井下也能看清星图',k('surveyor_pie'),4,3.4,['roll'],
      [seen(k('surveyor_pie'),'星莓酥')],[
        '一份面团、一丛魔源浆果、一撮星露粉和一根金胡萝卜，下锅出两枚星莓酥。采浆果时多留几颗回家栽。',
        '即使饱了也能吃，夜视持续&b两分钟&r。进矿洞前吃一块，仍记得照亮要住人的地方。'
      ],[qty(m('coal'),4)],side),
    q('diver','河豚的第二份工作',k('diver_ration'),6,3.4,['pie','astral_mana.dew'],
      [seen(k('diver_ration'),'潮息粽')],[
        '用刀把鳕鱼切片。厨锅里放月珠米、星露晶滴、海带、河豚和生鳕鱼片，得到两只潮息粽。拿到潮汐符印以后，换生鲑鱼片走五只一锅的船队配方。',
        '下水前就能吃，水下呼吸持续&b三分钟&r。留一半时间返程，尤其是在沉船的舱底。'
      ],[qty(m('prismarine_shard'),2),xp(25)],side),
    q('supper','守夜人串起三个月亮',k('watch_supper'),8,3.4,['diver'],
      [seen(k('watch_supper'),'守夜团子')],[
        '月珠米、星露晶滴、岩浆膏、幻翼膜和洋葱下锅。手里有荒野膜翼、晨光纱和烈焰粉时，查 JEI 走四份的巡逻队配方。',
        '&6抗火三分钟，缓降九十秒。&r走到一半就可能失去缓降。搭桥前先看效果栏，别把两只钟记成同一个。'
      ],[qty(m('fire_charge'),2),xp(35)],side)
  ]
};

const mana={
  key:'astral_mana',group:'arcana',order:40,title:'池边星历',
  icon:k('ephemeris'),summary:'从一朵白雏菊起步，把魔力送到祭坛。让星盘记录的第一束光落在稻穗上。',
  stamp:{x:-6,y:-2.2,width:3,height:1.25},
  links:[link('astral_garden.grain',0,3.8),link('astral_observatory.gem',8,2.2)],
  quests:[
    q('start','夹着树叶的辞典',b('lexicon'),-8,0,['main1.start'],
      [seen(b('lexicon'),'植物魔法辞典')],[
        '一本书和一株树苗合出植物魔法辞典。挑一块离农田不远的空地，中间留水，旁边给发射器留条没有遮挡的直线。',
        '一路捡白色、棕色、红色、淡灰色的神秘花。花放进合成格能拆出花瓣。颜色不够就去翻辞典里的花肥条目。'
      ],[qty(m('bone_meal'),4),xp(12)],start),
    q('apothecary','六块圆石围一片花瓣',b('apothecary_default'),-6,0,['start'],
      [seen(b('apothecary_default'),'花药台')],[
        '合出普通圆石花药台，放在水源旁。用水桶给它灌满，再把配方要求的花瓣和材料一件件丢进去。',
        '等台上显示配方已齐，再投一粒小麦种子收尾。每做完一份，记得补水。'
      ],[qty(m('wheat_seeds'),6)]),
    q('daisy','白雏菊的八个座位',b('pure_daisy'),-4,0,['apothecary'],
      [seen(b('pure_daisy'),'白雏菊')],[
        '四片白色神秘花瓣，最后一粒种子。把白雏菊栽到能种花的地面，花的同一高度留出一圈八个空位。',
        '四块石头、四段原木先试一圈。圆石需要先烧成石头。想一次多做些，就并排摆两朵，别让加工区重叠。'
      ],[qty(m('stone'),4),qty(m('oak_log'),4)]),
    q('wood','第一分钟的收成',b('livingwood_log'),-2,0,['daisy'],
      [seen(b('livingwood_log'),'活木原木'),seen(b('livingrock'),'活石')],[
        '待在白雏菊附近约一分钟，看到材质变了再收。活木留给法杖和发射器，活石用来砌池、修祭坛和完成每一轮符文。',
        '第一圈只够试手。建议把原木和石头各加工十几块，按箱分开。'
      ],[qty(m('stone'),8),xp(20)]),
    q('wand','把光束调直',b('twig_wand'),-2,-2.2,['wood'],
      [seen(b('twig_wand'),'森林法杖')],[
        '两段活木原木斜放，做出活木枝。三枝加两片任意颜色的神秘花瓣即可组装森林法杖。',
        '手持时看向魔力设备读储量。绑定模式下潜行右击发射器，再潜行右击目标池，让两者之间的光路畅通。'
      ],[qty(m('copper_ingot'),2)]),
    q('flame','锅炉开出一朵花',b('endoflame'),-4,2.1,['apothecary'],
      [seen(b('endoflame'),'火红莲')],[
        '给花药台补水，投两片棕色、一片红色和一片淡灰色神秘花瓣，最后加种子。把火红莲种在发射器旁。',
        '先丢一块木炭就好。它一次只吃一件燃料，烧完才吃下一件。用漏斗花自动收货时，把燃料投放区和收货区隔开。'
      ],[qty(m('charcoal'),5)]),
    q('chain','从火红莲到魔力池',b('mana_pool'),0,0,['wand','flame'],
      [seen(b('mana_spreader'),'魔力发射器'),seen(b('mana_pool'),'魔力池')],[
        '用五块活石拼出魔力池。六段活木原木、一块铜锭与一片神秘花瓣做发射器。排成&b火红莲 → 发射器 → 魔力池&r。',
        '用森林法杖查看绑定和池内储量。看见光束飞出，池底仍不涨？站到发射器侧面，看看光束是否撞在栏杆上。'
      ],[qty(m('charcoal'),6),xp(30)],milestone),
    q('dew','雨水凝在池底',k('dewdrop'),2,1.8,['chain','astral_garden.grain'],
      [seen(k('dewdrop'),'星露晶滴')],[
        '把一撮星露粉丢进储量足够的魔力池，消耗&b 900 魔力&r，捞起一枚星露晶滴。拿整朵晨露花试，会得到花肥。',
        '饭卷、潮息粽、守夜团子、晨光纱和潮汐符印都能用到它。再往前，灌注室里也能做出晶滴。'
      ],[qty(m('glass'),5),xp(22)],milestone),
    q('pearl','第二枚珍珠给魔力池',b('mana_pearl'),0,-2.2,['chain'],
      [seen(b('mana_pearl'),'魔力珍珠')],[
        '先备六千魔力，往池里投入末影珍珠。还有余力就再放铁锭、红石粉，做魔力钢锭与魔力尘。',
        '如果手里只有月晷稻穗，把整穗投入池子也能变成魔力尘。先看投影，再扔整组。'
      ],[qty(m('redstone'),4)]),
    q('altar','闪电亮起再放活石',b('runic_altar'),2,-2.2,['pearl'],
      [seen(b('runic_altar'),'符文祭坛')],[
        '五块活石与魔力珍珠合成符文祭坛。另做一台发射器贴着魔力池，朝准祭坛。别把负责给池子充能的那台拆走。',
        '手持材料逐项右击祭坛。集齐配方后等待它吸足魔力，见到闪电，朝顶上投一块活石，再用森林法杖右击完成。',
        '&7未开始吸收魔力时，潜行空手右击可取回最后放入的一件。'
      ],[qty(m('stone'),6),xp(20)],milestone),
    q('water','一支钓竿换两道潮',b('rune_water'),4,-2.2,['altar'],
      [seen(b('rune_water'),'水之符文')],[
        '魔力尘、魔力钢锭、骨粉、甘蔗和一根钓鱼竿上坛。让发射器送入 5200 魔力，再走一遍活石和法杖的收尾步骤。',
        '一批得到两枚水之符文。需要连续开炉时，先备齐背包里的材料，再尝试完工后立即空手右击祭坛复用上次配料。'
      ],[qty(m('string'),4)]),
    q('tide','海岛和内陆的两张单子',k('tide_rune'),4,0,['water','dew'],
      [seen(k('tide_rune'),'潮汐符印')],[
        '水之符文、星露晶滴、魔力尘、月珠米、空之尘上坛。最后一格二选一，海晶砂粒走海路，新生魔艺的水之精华走内陆路线。',
        '两条路线分别需 7600 和 8400 魔力，每批都是两枚。&6符印是耗材&r，星历算片、四季种核、天幕织网各要一枚。'
      ],[qty(m('kelp'),6),xp(32)],milestone),
    q('moon','回主线借一束光',u('moon_lens'),4,2.2,['dew'],
      [seen(u('moon_lens'),'月相透镜')],[
        '白天在露天处手持星盘，校准三环，记录&6曙光&r。把时流祭坛放在露天下，东南西北各隔一个空格放时砂基座。',
        '四座分别放两份时之砂、两块玻璃，一座一件，顺序不限。最后手持钟右击中心，完成“第一束光”。这一炉出两枚月相透镜。',
        '在时之书里核对余额，给仪式成本再多留一秒。'
      ],[qty(m('amethyst_shard'),3),xp(32)]),
    q('ingot','织星机里的金属',u('chrono_ingot'),6,2.2,['moon'],
      [seen(u('chrono_ingot'),'时锭')],[
        '把一枚时间钻石和两份空间合金送入织星机。先让机器具备电力和所需时间，等这轮完成收两块时锭。',
        '旁边预留一条通往符文祭坛的路。这里拿一块做算片，第二块留给“长夜星核”。'
      ],[xp(35)]),
    q('end','星历恰好翻到今天',k('ephemeris'),8,0,['tide','ingot','astral_observatory.gem'],
      [seen(k('ephemeris'),'星历算片')],[
        '回到植物魔法的符文祭坛。放时锭、月相透镜、潮汐符印、魔力钻石、魔源宝石和魔力玻璃。充入&b 16000 魔力&r，补活石，敲法杖，一次出两片。',
        '手持一片右击月晷稻或晨露花丛，可以读到成熟度、光照、土壤和间作状态。用它找出缺光的一格，读数不会消耗算片。',
        '另一片留给“八座天幕”。多出来的算片可以在附魔装置里批量刻录升阳或落月的仪式之板。'
      ],[qty(m('glowstone_dust'),4),xp(65)],end),
    q('chronostice','另有一种花偏爱夜色',u('chronostice'),-4,4.2,['flame'],
      [seen(u('chronostice_petals'),'时隙花瓣')],[
        '一份时间碎片、一份时之砂和一朵蒲公英能合出时隙花。把它栽在泥土上，夜里更容易成熟。亮起来后空手右击采一到两片花瓣，植株留下再长。',
        '将花瓣加进花药台，跟着 JEI 的星圃育种配方，能一次拿四粒月晷稻种或晨露花种。记得用普通种子收尾。'
      ],[qty(m('dandelion'),3),xp(20)],side),
    q('spring','春天在祭坛多留一刻',b('rune_spring'),6,-2.2,['water'],
      [seen(b('rune_spring'),'春之符文')],[
        '按 JEI 另做火之符文。水、火两枚符文加树苗、月晷稻穗、晨露花和时隙花瓣，祭坛吸收 8500 魔力后，收尾换来春之符文。',
        '也可以沿用三株树苗加小麦的老方子。别把最后一株至高木树苗用掉，魔艺工坊还需要木料。'
      ],[qty(m('oak_sapling'),3)],side),
    q('helper','让花照顾花',b('agricarnation'),8,-2.2,['spring'],
      [seen(b('agricarnation'),'田园康乃馨')],[
        '红石粉加剪下来的草或蕨做红石根。花药台里放红石根、春之符文、黄绿色与绿色神秘花瓣、晨露花和星露晶滴，用种子收尾。',
        '把康乃馨栽在试验田边，绑定有储量的魔力池。它消耗魔力帮附近植物生长，先观察几轮，再决定要不要扩建。'
      ],[qty(m('bone_meal'),6),xp(24)],side)
  ]
};

const observatory={
  key:'astral_observatory',group:'arcana',order:41,title:'八座天幕',
  icon:k('orbit_weave'),summary:'让田里的生长为工坊供能。把算片、种核和一颗长夜星核织成巡田用的天幕。',
  stamp:{x:-5,y:-2.5,width:3,height:1.25},
  links:[link('astral_mana.tide',6,-2.0),link('astral_garden.soil',6,2.0),link('astral_mana.end',8,-4.2)],
  quests:[
    q('start','翻到沾着泥的那页',a('worn_notebook'),-8,0,['main1.start'],
      [seen(a('worn_notebook'),'破旧的笔记本')],[
        '一本书加青金石，做出《破旧的笔记本》，翻到新生魔艺的入门页。沿途找至高木，收木头也收树苗，回家在田边种上一排。',
        '在工坊留出两块互相隔开的地面。一块搭灌注室，另一块给附魔装置。两边都用奥术基座，离得太近容易串料。'
      ],[qty(m('torch'),5),xp(12)],start),
    q('chamber','给木头镶两颗金牙',a('imbuement_chamber'),-6,0,['start'],
      [seen(a('imbuement_chamber'),'灌注室')],[
        '灌注室的左右两列各摆三块至高木木板，上下中点各放一块金锭，中心留空。把做好的灌注室放到地面。',
        '它自己就会缓慢积累魔源。附近有储量的魔源罐可以提速，先把两格以内的位置空出来。'
      ],[qty(m('lapis_lazuli'),3)]),
    q('gem','宝石不用下矿碰运气',a('source_gem'),-4,0,['chamber'],
      [seen(a('source_gem'),'魔源宝石')],[
        '手持青金石或紫水晶碎片右击空灌注室。此时不需要基座，攒满 500 魔源后收走宝石。',
        '建议先攒一小把。下一步农艺魔源通道用两颗，魔源石与每一座奥术基座也都要用。做星历算片时再留一颗。'
      ],[qty(m('lapis_lazuli'),4),xp(20)],milestone),
    q('source','把长势存进罐子',a('agronomic_sourcelink'),-2,-1.9,['gem'],
      [seen(a('agronomic_sourcelink'),'农艺魔源通道'),seen(a('source_jar'),'魔源罐')],[
        '两枚魔源宝石、两块金锭和小麦做农艺魔源通道。把它放到种植区，五格内放魔源罐。让灌注室离罐子至多两格。',
        '先用小麦、魔源浆果丛和至高木树苗观察自然生长带来的收益。骨粉催熟不供魔源。可以接比较器看储量，别光盯着玻璃。'
      ],[qty(m('wheat_seeds'),5),xp(22)]),
    q('stone','一颗宝石砌八块石',a('sourcestone'),-2,1.9,['gem'],
      [seen(a('sourcestone'),'魔源石')],[
        '中心放魔源宝石，围八块可用石材，一次出八块魔源石。JEI 能轮播可用的石种。',
        '一座奥术基座用四块魔源石，做满八座至少要备三十二块。中央设备和底座另算，先做够五批会轻松些。'
      ],[qty(m('andesite'),8)]),
    q('pedestal','先搭三座，再补到八座',a('arcane_pedestal'),0,0,['stone'],
      [seen(a('arcane_pedestal'),'奥术基座')],[
        '每座基座要一枚魔源宝石、四块魔源石和四颗金粒。先做三座，紧挨灌注室摆放，格与格之间不要留空。',
        '灌注时把三种辅助物分开放上基座，再投中心原料。要换精华就把上次的辅助物收好，尤其别让那块泥土混进下一轮。'
      ],[qty(m('gold_nugget'),5),xp(20)]),
    q('earth','一撮土里的四季',a('earth_essence'),2,-1.9,['pedestal','source'],
      [seen(a('earth_essence'),'土之精华')],[
        '普通路线把铁锭、小麦种子、泥土分放在紧邻灌注室的三座基座上。星圃路线用铁锭、有机肥料、晨露花。中心放魔源宝石，需 2000 魔源。',
        '土之精华会进入四季种核，也能做收获与繁茂的仪式之板。打算做自动田就多制备几枚。'
      ],[qty(m('iron_nugget'),6),xp(24)]),
    q('apparatus','把核心放在装置正下方',a('enchanting_apparatus'),2,1.9,['pedestal'],
      [seen(a('arcane_core'),'奥术核心'),seen(a('enchanting_apparatus'),'附魔装置')],[
        '另找一块空地，底层放奥术核心，上面放附魔装置。把八座奥术基座摆在装置三格内，每座只放一种材料，周围清空闲置的配料。',
        '先摆外围，后拿中心试剂右击装置。附魔装置的外围材料&6会被消耗&r。把有储量的魔源罐也搬到旁边。'
      ],[qty(m('gold_nugget'),6),xp(24)],milestone),
    q('bloom','法师也要亲手锄地',a('magebloom_crop'),4,1.9,['apparatus'],
      [seen(a('magebloom_crop'),'法师之花种子'),seen(a('magebloom_fiber'),'法师之花纤维')],[
        '在附魔装置周围的四座基座上各放一颗魔源宝石。其余基座清空。手持小麦种子右击装置，制得法师之花种子。',
        '播种后留下一朵完整的法师之花给种核，第二朵拆成四根纤维。把花田靠近农艺魔源通道，等它慢慢长。'
      ],[qty(m('string'),5),xp(24)]),
    q('thread','两种魔法共用一根线',k('dawn_thread'),4,0,['bloom'],
      [seen(k('dawn_thread'),'晨光纱')],[
        '将线投入植物魔法的魔力池，得到蕴魔丝线。回到灌注室，旁边摆法师之花纤维、星露晶滴、时之砂，中心放蕴魔丝线，1800 魔源得两根晨光纱。',
        '另一条路走符文祭坛。两根蕴魔丝线、两根纤维、一滴晶滴和一份时之砂，加 6300 魔力和收尾的活石，正好得三根。',
        '做一张天幕需要三根，种核用一根，织网用两根。'
      ],[qty(m('honeycomb'),2),xp(28)],milestone),
    q('core','沃土记得每一次播种',k('verdant_core'),6,0,
      ['thread','earth','astral_mana.tide','astral_garden.soil'],
      [seen(k('verdant_core'),'四季种核')],[
        '在符文祭坛做地之符文。除了原方，也能用魔力尘、魔力钢锭、有机肥料、煤炭块、晨露花制成一对。',
        '回附魔装置，外围八座各放一件。&a土之精华、地之符文、时间碎片、潮汐符印、晨光纱、晨露花、月珠米、法师之花&r。备 4200 魔源，最后手持&6沃土&r右击中心。',
        '拿种核右击星圃作物，能读到同高度 3×3 内的总株数、成熟数和间作数。试试中心水田旁的四角，读数取决于点中的那一株。'
      ],[xp(50)],milestone),
    q('manipulation','把钟藏进精华里',a('manipulation_essence'),2,-4.2,['earth'],
      [seen(a('manipulation_essence'),'操纵之精华')],[
        '三座辅助基座换成石按钮、红石粉、钟，中央的灌注室仍放魔源宝石。2000 魔源完成一枚操纵之精华。',
        '如果钟已经用去做月相透镜，另一套摆法是红石粉、时间碎片、晨光纱，需 2200 魔源。'
      ],[qty(m('redstone'),5)]),
    q('star','高处的静夜',u('star_core'),6,-4.2,['manipulation'],
      [seen(u('star_core'),'星核')],[
        '在主世界找能看到天空、&b高度至少 96&r 的位置，手持星盘校准静夜。这里看高度，不用特意等到天黑。',
        '给时流祭坛四周的时砂基座各放一份时锭、光线轴、时间钻石、月相透镜。手持虚空珠右击中心，完成“长夜星核”。',
        '先确认时之书里的余额。没有同调优惠时成本为 1200 秒，另留一秒，给回程再多攒一点。'
      ],[xp(45)],milestone),
    q('end','一张网，三座世界',k('orbit_weave'),8,0,['core','star','astral_mana.end'],
      [seen(k('orbit_weave'),'天幕织网')],[
        '在附魔装置周围放星历算片、四季种核、晨光纱两根、潮汐符印、操纵之精华、魔力钻石、共振线。&6两根纱要占两座&r。备 7500 魔源，最后用星核点中心。',
        '右击月晷稻或晨露花丛，织网会读出同层 5×5 内的成熟、间作、沃土与缺光株数。先用织网找哪一片出问题，再用算片查到具体一格。',
        '&6车站的备料单&r　若要做三、四、六号部件各一件，连同四份白昼底本，合计做四炉算片、五枚种核和三张织网。中间件已计入，还余一片算片巡田。',
        '从潮汐符印和晨光纱开始备货，分别是十二枚、十一根。想试个正好？符文祭坛织一次三根，灌注室做四次八根。'
      ],[qty(m('diamond'),1),xp(80)],end),
    q('brazier','值夜的火盆',a('ritual_brazier'),-2,4.1,['stone'],
      [seen(a('ritual_brazier'),'仪式火盆')],[
        '用额外一座奥术基座、一块魔源宝石块和三块金锭合成火盆。建议建在一小片试验田边，旁边摆箱子，六格内摆魔源罐。',
        '手持仪式之板右击火盆，确认配置再空手右击激活。激活会消耗材料，红石信号能叫停正在运行的仪式。'
      ],[qty(m('redstone'),3)],side),
    q('harvest','一箱收成等你回来',a('ritual_harvest'),0,4.1,['brazier'],
      [seen(a('ritual_harvest'),'收获仪式之板')],[
        '繁茂至高木原木、土之精华、铁锄合出收获仪式之板。想做四份就用四季种核作中心，走附魔装置里的批量路线。',
        '先在小麦田试运行。收获时会消耗魔源，产物进入相邻容器。看见掉了一地，先查箱子是否紧贴火盆、有没有空位。'
      ],[qty(m('chest'),1),xp(25)],side),
    q('overgrowth','繁茂也有代价',a('ritual_overgrowth'),2,4.1,['harvest'],
      [seen(a('ritual_overgrowth'),'繁茂仪式之板')],[
        '一段繁茂至高木、三朵法师之花和两枚土之精华合出繁茂仪式之板。有多余的四季种核时，附魔装置一次可做三份。',
        '它会用魔源催熟周围植物。单独留一条自然生长的魔源浆果带，对比开关仪式前后的魔源罐读数。催熟那部分不能指望农艺魔源通道把消耗全补回来。'
      ],[qty(m('comparator'),1),xp(25)],side),
    q('nightshift','会议室最后一份宵夜',k('watch_supper'),8,2.1,['end'],
      [{advancement:u('memory/old_station'),title:'读过空间站会议室的旧影'},seen(k('watch_supper'),'守夜团子')],[
        '翻到 1.9.4 留下的那张小地图，只有一个坐标还写着名字。去三世界东门内的轨道站，从主舱换乘，找&b 411，13，176 &r附近的会议室，读一读旧牌。',
        '窗外早已没有列车了，门边那把椅子还歪着。夜班厨师端来一份守夜团子，正好三颗。每经过一个世界，吃一颗。',
        '&7已经读过旧影的旅客，只需确认自己也做过一份守夜团子。'
      ],[qty(m('glow_item_frame'),1),xp(45)],{optional:true,shape:'heart',size:1.15})
  ]
};

export default [garden,mana,observatory];
