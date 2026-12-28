import { readFileSync } from 'node:fs';
import {join} from 'node:path';
import {resources} from '../schema.mjs';
import {qty,xp,loc,adv,hours} from './common.mjs';

const quests=[];
const entry=['main1.start'];
const header='&6三城散步  &7只需靠近，坐标按 X Y Z 排列';
function station(x,key,prev,title,icon,target,text,reward) {
  quests.push({key,title,subtitle:header,icon,x,y:0,size:1.22,shape:'rsquare',deps:[prev],
    tasks:[target],desc:text.flatMap((s,i)=>i?['',s]:[s]),rewards:[reward,xp(18)]});
}
station(-8,'start','main1.start','一张没有作废的纸','minecraft:paper',loc('world',13,109,357,[3,3,3],'一世界 · 旧渡口'),[
  '2018 年，矿港有块写着六小时的牌。今天站在 &e13 110 357&r 附近，你仍能读到那段旧价。新城里的钟楼、船和温室是后来修的。沿着旧坐标，找找当年的路。',
  '中间一排是人人都能走的路线。上下两排收录二十条回忆与九项挑战。身份限定的记录不会拦住你去下一站。'],qty('minecraft:paper',6));
station(-6,'stone','start','一组圆石的分量','minecraft:cobblestone',loc('world',26,109,378,[4,3,4],'矿港 · 补给行'),[
  '一世界 &e26 110 378&r。旧回执里，一组 64 块圆石总共花掉 &612 分 12 秒&r。站在柜台旁对比时之书的 32 块回收价，算一次来回能剩多少。',
  '只看价就好。第一次右击只报价，松开一小会再于六秒内右击同一块牌才会成交。看完报价别急着连点。'],qty('minecraft:stone_bricks',16));
station(-4,'logs','stone','两种木纹，同一张收据','minecraft:acacia_log',loc('world_normal',-135,109,270,[5,3,4],'白陶城 · 原木柜'),[
  '二世界西厅，靠近 &e−135 110 269&r 和 &e−135 110 272&r 两块柜牌。旧回执留下的只有 LOG_2，没写清木种。',
  '因此两种候选木材都上了架。64 根深色橡木或金合欢原木，每批同为 &615 小时&r。旧名里留下的那一个空格，留给你决定。'],qty('minecraft:acacia_sapling',2));
station(-2,'bone','logs','比一天多一小时','minecraft:bone',loc('world_normal',-135,109,275,[4,3,3],'白陶城 · 骨头柜'),[
  '在 &e−135 110 275&r 找到骨头柜。旧价 64 根骨头共 &61 天 1 小时&r。回头看看磨粉机里一根骨头能出多少骨粉。',
  '重制版的回收价另行平衡。这条路线展示的是有回执可核对的购买价，逛店无需真的消费。'],qty('minecraft:bone_meal',12));
station(0,'pearl','bone','五天的路，十六颗珍珠','minecraft:ender_pearl',loc('world_dev',517,109,260,[4,3,4],'环城 · 西边商行'),[
  '到三世界，沿金道进入北侧商行。&e517 110 260&r 那块牌的旧价是 &616 颗末影珍珠共五天&r。在白陶城西厅也能看到同一笔价格。',
  '回收柜与购买柜分开。木牌回收额度最多累计两小时，生存在线每秒恢复五秒，同时受通用回收额度限制。'],qty('minecraft:ender_pearl',2));
station(2,'gate','pearl','往蓝色的门走','minecraft:blue_concrete',loc('world_dev',611,109,278,[5,3,6],'环城 · 东门接驳处'),[
  '回到白色圆盘，沿蓝路向东，走到 &e611 110 278&r 附近。这里往北通向一块金踏板，往南两步可见两条免费接驳线路。',
  '三张旧影都从这扇门出发。记录来自截图、当年的牌文和小地图。室内散落的生活痕迹，留给今天的旅客续写。'],qty('minecraft:glow_ink_sac',4));

const memory = (key,x,y,icon,seconds,text,prev=null) => {
  const detail=JSON.parse(readFileSync(join(resources,'data/underneathtime/advancements/memory',key+'.json'),'utf8')).display;
  const n=quests.filter(q=>q.memory).length+1;
  const role=key==='awaken'?'觉醒者限定':key==='free_pass'?'生存者限定':prev?'三张旧影':'旅途偶遇';
  quests.push({key,title:detail.title.text,subtitle:'&d底片 '+String(n).padStart(2,'0')+'  &7'+role,
    x,y,icon,shape:prev?'diamond':key.startsWith('field_')?'gear':'circle',size:prev?1.48:1,
    deps:prev?[prev]:entry,optional:!prev,tasks:[adv('memory/'+key,'旧日手记 · '+detail.title.text)],
    desc:[text[0],'',text[1],'','&7首次唤醒这条手记，时之书自动存入 &b'+hours(seconds)+'&7。'],
    rewards:prev?[xp(72),qty('minecraft:amethyst_shard',4)]:[xp(36)],memory:true});
};
memory('old_plate',4,0,'minecraft:light_weighted_pressure_plate',7200,[
  '2018 年 7 月 9 日，14:24:45。有人停在 &e615 66 263&r，手里拿着木牌。后来重建时，环城的路面升高了。',
  '现在去 &e616 109 263&r，黑曜石边上的金质测重压力板。先读「要不要踩呢」，再决定。要留下旧影，请真的踩下去。'],'gate');
memory('old_station',6,0,'minecraft:oak_stairs',7200,[
  '在 &e611 110 278&r 搭轨道站快线，到 &e779 194 198&r。面朝南，点击 &e777 195 200&r 的接驳牌。连续换乘请间隔一秒。',
  '会议室的小地图标记仍是 &e411 13 176&r。环顾四周，猜猜那张没有归位的椅子曾属于谁。北面返回主舱，西面可直接回城。'],'old_plate');
memory('old_balloon',8,0,'minecraft:minecart',7200,[
  '2018 年 7 月 8 日，22:34:20。海晶灯下有一把黑紫格子伞，矿车一直没等到合适的轨道。回东门，在 &e611 110 283&r 改乘沙庭东农庄线。',
  '背对瓜田，右击 &e855 110 417&r 的留影牌。站到四格外，亲手截一张今天的照片。东侧 &e860 110 417&r 可回环城。'],'old_station');
memory('awaken',-8,-2.15,'minecraft:stone_pickaxe',10800,[
  '&d觉醒者专属&r。签约后留在零世界，开局 20 分钟。挖 32 块石头，或击败三只敌怪。做完任一项再从时之书航线进入一世界。',
  '你有足够时间从一棵树开始。其他身份不用改档，也不用为这张底片放弃已有行程。']);
memory('free_pass',-8,2.15,'minecraft:clock',3600,[
  '&a生存者限时机会&r。三小时保护结束后，三分钟内用 &e/enter&r，或从航线页免费前往二世界。护期内先准备好背包，看到提醒再走。',
  '确认愿意放弃剩余保护，才考虑 /skipprotect。错过仍可用六小时旧票前往二世界。免票未能替代一世界的试炼。']);
memory('insured',-6,-2.15,'minecraft:golden_apple',3600,[
  '时之书银行里可以投保。死亡险在预计损失大于保费两倍时承接损失。时尽险花一小时，在生命归零时自动回拨 30 分钟。',
  '真正赔付才会留下记录。投保后正常旅行就好，主动耗光余额并不划算。']);
memory('reclaim',-6,2.15,'memory_locket',1800,[
  '若在野外意外死亡，先读重生消息。只有留下死亡回声、存在可返还的额度时，这张底片才会显影。',
  '回到同一维度，走近上次死亡位置六格内。普通环境死亡可取回一半损失。找不到路时，带回声吊坠并预留超过十分钟。']);
memory('rewind',-4,-2.15,'fate_pocket_watch',3600,[
  '手持宿命怀表，吃饱后潜行右击记下状态。走一段路后普通右击重现这份生命与饱食记录。',
  '重现一次后记录会清除。永恒怀表也能触发这张底片，但会连位置一起回溯，记录前最好站在家里。']);
memory('last_chance',-4,2.15,'backtrack_compass',7200,[
  '在可靠的安全落点潜行右击绑定回溯罗盘。普通背包里带上它，账户保留超过一小时，且罗盘不在冷却中。',
  '致命伤真正触发回溯才有记录。刚从危险中脱身时，先吃点东西，等一分钟冷却结束。此处没有要求你冒险。']);
memory('petal',-2,-2.15,'chronostice_petals',1800,[
  '找到时隙花，等它盛开后右击采下一两片花瓣。别破坏花本身，留着它以后继续生长。',
  '手持时隙花瓣右击，生命时钟短暂停留并获得五秒速度。冲过一段坡道，试着把这五秒用在看得见的地方。']);
memory('lucky',-2,2.15,'time_diamond',3600,[
  '用合适的工具亲自开采钻石矿石或深层钻石矿石。不要附精准采集。每次符合条件的破坏有八分之一机会落下时间钻石。',
  '买来、合成或从宝箱取得时间钻石都不能替代这个瞬间。挖够八次也不代表必出，继续正常开矿即可。']);
memory('rhythm',0,-2.15,'metronome',1800,[
  '亲自轻敲赋格节拍器，尽量每秒一次。它允许相邻两拍相隔 17 至 23 个游戏刻。连续六次后，听一听最后一拍的音高。',
  '每拍送入 250 乘当前连拍数的 FE，最多八连。若频繁掉拍，试着跟随游戏内的节拍提示。']);
memory('binding',0,2.15,'time_binder',1800,[
  '时间同步器设为绑定。放一把普通耐久工具与一只时间容器，提供 60 mB 和 1200 FE。拿走工具后用 /ut charge 充能、/ut boost 切换加速。',
  '刻盘装备已有专属接口，不能重复绑定。想取出原容器时选解绑，材料栏留空，并清走旧产物。']);
memory('turbo',2,-2.15,'space_producer_1',1800,[
  '给自己放置的空间燃机送入时间流体和燃料，接一台正在耗电的设备。切到增压，让燃机实际消耗一份 mB。',
  '只拨旋钮不会留下记录。电量已经满时先找个用电端释放缓冲，别再往里塞煤。']);
memory('paradox_loss',2,2.15,'minecraft:iron_nugget',1800,[
  '悖论熔炉的两成失败率也会留下纪念。若想低成本试验，可用一铁锭和一份时之砂，做还原铁矿石的这批加工。',
  '失败时得到三粒铁粒。记得随时清空产物槽。留下一枚作纪念，余下的还能慢慢拼回铁锭。']);
memory('field_0',4,-2.15,'minecraft:wheat',3600,[
  '星辉时钟座设为加速。在周围六格内种一片小麦，把本模组的加工机放在旁边，准备每秒 720 mB 与 2400 FE。',
  '加速能影响附近符合条件的核心设备，也会抽查作物。普通第三方机器按它们自己的节奏运行。']);
memory('parcel',4,2.15,'relay_station',7200,[
  '同一玩家放两台跨界收发台，选择同号频道。一台发送纸张，一台接收。两边各准备 360 mB 和 4800 FE。',
  '接收台完成时才会记录。收不到请检查输出、所属玩家和编号，编号范围为 1 到 8。两端区块都要保持运转。']);
memory('field_1',6,-2.15,'minecraft:powder_snow_bucket',3600,[
  '把同一座星辉时钟座切到时停。蓝色粒子会沿边缘亮起，附近普通敌怪的行动和攻击受到抑制。',
  '保持成型与供能，等待实际工作一秒即可。裂隙首领不吃这一套，别把召唤场直接搬进生产区。']);
memory('soar',6,2.15,'spacetime_wings',86400,[
  '将时之翼、空之翼、虚空框架和时空合金放上四方，以午夜作引，在静夜仪式中合成时空之翼。穿在胸甲位，余额要超过四秒。',
  '生存模式在平地等一秒再双击跳跃，保持飞行至少一秒。无论哪种结局，起飞前都要检查耐久和余额。']);
memory('field_2',8,-2.15,'minecraft:beacon',3600,[
  '把时钟座切换到庇护。留在八格内，等待再生与抗性生效。记录由运行的设备送给放置者。',
  '庇护还会让生命时钟短暂停住。离开范围后再看余额，就知道一盏灯照得到多远。']);
for(const [base,title,icon,first,steps] of [
  ['survive','持续挑战','grand_watch',-8,[
    ['2 小时','一个小时的开局不够撑到第一站奖励。先学会出售原木、收集时间碎片，再考虑跨界。','1 小时'],
    ['50 小时','按在线生存时间累计。把一周的积累分成几段，每次出门前给自己留足返程费用。','5 天'],
    ['300 小时','只在想继续玩的日子里回来。停下脚步不会清除已累计的时间。','30 天及一枚永恒之心']]],
  ['rich','生存保障','minecraft:diamond',-2,[
    ['3 天','看的是账户曾达到的最高余额。沙漏、银行和装备里的时间不算在手上。','15 颗钻石'],
    ['30 天','大型工厂稳定后，给回收柜和供电留独立库存，避免为冲余额卖掉下一批原料。','64 颗钻石'],
    ['180 天','这是一条长线收藏。历史峰值达到目标即可，之后仍然可以正常消费。','128 颗钻石']]],
  ['stone','矿产狂魔','gear_pickaxe',4,[
    ['1000 次','开一个真正用得上的地下车间。亲手挖石头、深板岩或圆石都能积累。','64 块牛排'],
    ['10000 次','扩建仓库和隧道时可以带上增广。把探隙镐的热负荷控制在可负担范围内。','192 块牛排'],
    ['50000 次','设备产出矿物不会替你挥镐。把这条漫长的地下铁路，修到最后一盏灯亮起来。','384 块牛排']]]
]) {
  steps.forEach(([goal,body,reward],i)=>{
    const key=base+(i+1);
    const prefix=base==='survive'?'累计在线生存 ':base==='rich'?'身上生命余额峰值达到 ':'亲手挖石 ';
    quests.push({key,title:title+' '+['Ⅰ','Ⅱ','Ⅲ'][i],subtitle:'&d挑战者专属  &7'+goal,icon,
      x:first+i*2,y:4.3,shape:'octagon',optional:true,deps:i?[base+i]:entry,
      tasks:[adv('challenge/'+key,prefix+goal)],
      desc:['&6仅挑战者身份&r  '+prefix+goal+'。'+body,'','时之书自动发放 '+reward+'。其他身份无需完成。'],
      rewards:[xp([32,64,128][i])]});
  });
}
export default {
  key:'legacy',title:'&3旧日底片 &r· 三城与二十个瞬间',icon:'minecraft:filled_map',group:'legacy',order:1,
  summary:['沿中间一排走回旧截图，遇见二十张底片。','最下排只为挑战者保留，其他身份不影响主线。'],
  stamp:{x:0,y:-4.15,width:3.25,height:1.125},
  quests:quests.map(({memory,...q})=>q)
};
