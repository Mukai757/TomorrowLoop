package cn.mukai.utline;

import cn.mukai.underneathtime.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import static cn.mukai.underneathtime.UnderneathTime.item;
import static cn.mukai.underneathtime.TimeLedger.*;

public final class Freight {
    public record Order(String title,String a,int ac,String b,int bc,int seconds,String reason) {
        public Item part1(){return item(a);}
        public Item part2(){return item(b);}
    }
    public static final String[] STATIONS={"时砂矿港","白陶城","四相环城"};
    static final String[] STAMPS={"mine","garden","orbit"};
    public static final int[] X={13,-134,543},Z={364,189,271};
    public static final Order[] ALL={
        new Order("清晨六点的柜台","minecraft:bread",12,"minecraft:torch",32,1800,"早班矿工到站前，请把食物和照明送到钟楼。"),
        new Order("再铺一段窄轨","minecraft:rail",48,"minecraft:redstone_torch",8,3600,"东侧巷道延伸了。红石火把留给坡道上的动力段。"),
        new Order("藏在岩层里的光","time_sand",12,"minecraft:amethyst_shard",16,5400,"研究员想知道，黄水晶里的钟会不会和矿井里的同时响。"),
        new Order("一锅两种米香","farmersdelight:rice",24,"minecraft:carrot",32,2700,"食堂要留四份饭给迟到的检票员。稻米要先脱粒。"),
        new Order("一寸枕木","create:andesite_alloy",16,"minecraft:smooth_stone",32,4500,"巷口的传动轴弯了。新轴下垫平整的石板，再上合金。"),
        new Order("修补矿灯","thermal:tin_ingot",16,"minecraft:glowstone_dust",16,5400,"补给行收锡和荧石粉。请用热力系列的锡锭交付。"),
        new Order("海风里的铜绿","brass_plate",12,"minecraft:honeycomb",8,4200,"钟楼顶上的包铜被海风吹旧了。蜂蜡留住金色。"),
        new Order("写给零世界","minecraft:paper",32,"minecraft:ink_sac",8,2400,"战忽局要印一批信纸，寄给尚未走出零世界的人。"),

        new Order("天文台的午后","thermal:invar_ingot",24,"moon_lens",3,21600,"支架会热胀冷缩，快递一箱殷钢和三枚镜片来。"),
        new Order("潮水送来的盐","create:brass_ingot",20,"space_alloy",8,23400,"旧港寄来了两张泡坏的图纸。只能先修好转盘。"),
        new Order("一把会发芽的钥匙","botania:manasteel_ingot",12,"ars_nouveau:source_gem",16,25200,"地下室锁孔里开了一朵花。图书管理员想请两派法师帮忙。"),
        new Order("合金指北针","mekanism:alloy_infused",16,"minecraft:compass",8,21600,"八艘测绘艇约好从不同方向出发，需统一校准。"),
        new Order("不肯褪色的雨","minecraft:blue_ice",4,"farmersdelight:apple_pie",2,25200,"雨季头一天的宴会。冰块和甜点请分开装。"),
        new Order("回望大橡树","twilightforest:torchberries",12,"twilightforest:ironwood_ingot",4,25200,"留一颗浆果放在日晷下，就能看见暮色。"),
        new Order("一封未读的电报","ae2:logic_processor",6,"ae2:fluix_crystal",12,28800,"石英结成的网络从地底爬到商馆门口，等你接上第一根线。"),
        new Order("两盏相隔六时的灯","light_spool",4,"thermal:lumium_ingot",8,28800,"港口熄灯的那一秒，白陶城会亮起。"),

        new Order("第九十九层的风","ae2:engineering_processor",12,"thermal:signalum_gear",4,46800,"空间站升降梯坏了。让掌印室的人先回家。"),
        new Order("遥远的燃料","mekanism:alloy_reinforced",16,"thermal:enderium_ingot",8,50400,"引擎室需要承受跨界冲击的稳定外壳。"),
        new Order("给天空扎一针","botania:mana_pearl",12,"ars_nouveau:air_essence",6,46800,"园丁在修被陨石戳破的夜空，请带上魔力和清风。"),
        new Order("斜阳报站","create:precision_mechanism",4,"immersiveengineering:component_steel",8,54000,"站长不肯换下旧铃。想办法把新机件装进旧壳。"),
        new Order("轨道空间站扩建","create:track",128,"create:railway_casing",6,57600,"铁轨过了天际线还要继续延伸。分开两组带来也可以。"),
        new Order("失物招领处","void_crystal",12,"horizon_plate",6,61200,"遗失物里有一张没有背面的车票。我们需要一道视界。"),
        new Order("修复第三个刻度","chrono_ingot",12,"kubejs:mm_memory_matrix",2,68400,"会议室的挂钟漏掉了三点整。记忆蚀刻室能帮上忙。"),
        new Order("开往群岛的雾灯","kubejs:astral_ephemeris",1,"star_core",2,86400,"海上有人声称，每晚十一点五十九分能听见一声船笛。")
    };
    public static long clock(ServerPlayer p){return p.serverLevel().getServer().overworld().getGameTime();}
    public static int station(ServerPlayer p){
        int i=Transit.which(p)-1;
        return i>=0 && Math.abs(p.getY()-110)<35 && Math.hypot(p.getX()-X[i],p.getZ()-Z[i])<=54?i+1:0;
    }
    public static int count(Player p,Item it){
        if(it==Items.AIR)return 0;
        int n=0;
        for(var s:p.getInventory().items)if(s.is(it)&&!s.hasTag())n+=s.getCount();
        return n;
    }
    private static void debit(ServerPlayer p,Item it,int n){
        for(var s:p.getInventory().items)if(s.is(it)&&!s.hasTag()){
            int take=Math.min(n,s.getCount());s.shrink(take);n-=take;if(n==0)return;
        }
    }
    static int highlight(long time,int station){return (int)((time/12000+station*3)%8);}
    public static int stamps(int done,int city){return Integer.bitCount((done>>>(8*city))&255);}
    public static boolean all(int done){for(int i=0;i<3;i++)if(stamps(done,i)<2)return false;return true;}
    public static String trade(ServerPlayer p,int n) {
        if(n<0||n>=ALL.length||!playing(p)||!isActive(p))return "请先签约，使用生存模式交货。";
        int city=n/8;var r=ALL[n];var d=RingLine.ledger(p);
        if(station(p)!=city+1)return "请在"+STATIONS[city]+"落点附近交货。";
        var now=clock(p);
        if(d.getLong("due"+n)>now)return "这一单已经寄出，等下一班车。";
        if(count(p,r.part1())<r.ac()||count(p,r.part2())<r.bc())return "背包材料不足，不接受额外 NBT。";
        boolean rush=highlight(now,city)==n%8;
        int worth=r.seconds()+(rush?r.seconds()/2:0);
        if(balance(p)>LIMIT-worth)return "时钟余量不足以接收报酬。";
        debit(p,r.part1(),r.ac());debit(p,r.part2(),r.bc());p.getInventory().setChanged();
        int done=d.getInt("punches")|(1<<n);
        d.putInt("punches",done);d.putLong("due"+n,now+24000);
        d.putInt("trips",Math.min(999999,d.getInt("trips")+1));
        credit(p,worth);
        give(p,RingLine.PUNCH.get(),city+1+(rush?1:0));
        RingLine.award(p,"first");
        if(stamps(done,city)>=2)RingLine.award(p,STAMPS[city]);
        if(all(done))RingLine.award(p,"licensed");
        if(done==0xFFFFFF)RingLine.award(p,"all");
        RingLine.sound(p,1.2f);Relay.sync(p,-1);
        return (rush?"加急":"交付")+"完成 · 获得 "+words(worth)+" 和联运戳";
    }
    public static CompoundTag snapshot(ServerPlayer p) {
        var snap=RingLine.ledger(p).copy();
        snap.putInt("city",station(p));snap.putLong("time",clock(p));
        snap.putLong("balance",balance(p));snap.putInt("end",data(p).getInt("ending"));
        snap.putInt("chapter",data(p).getInt("step"));snap.putInt("role",role(p));
        return snap;
    }
}
