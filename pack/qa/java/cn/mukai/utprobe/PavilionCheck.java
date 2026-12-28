package cn.mukai.utprobe;

import cn.mukai.underneathtime.Registry;
import cn.mukai.underneathtime.Story;
import cn.mukai.underneathtime.magic.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.*;
import static cn.mukai.underneathtime.TimeLedger.*;
import static cn.mukai.underneathtime.UnderneathTime.*;
import static java.lang.Math.*;

/** Real structure and block event check; fixtures confined to WorldAudit's throwaway level. */
final class PavilionCheck {
    private static final Direction[] DIR={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
    static volatile BlockPos centre;
    static volatile int seen,paid;
    private static int previous;
    private static final int[] PICKS={0,2,3,17};
    private static void need(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static void observe(Celestial.Projection e){
        if(!e.centre.equals(centre))return;
        seen++;
        LOG.info("UAP event {} {} {}",seen,e.rite.name(),e.rite.product());
    }
    static void setup(ServerPlayer p){
        need(p.serverLevel().dimension()==Level.OVERWORLD,"expected overworld");
        sign(p,3);
        var level=p.serverLevel();
        need(level.dimension()==Level.OVERWORLD && isActive(p),"registration");
        credit(p,100000);
        for(String key:Celestial.KEYS)Story.signal(p,key);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,level.getServer());
        level.setWeatherParameters(20000,0,false,false);
        level.setDayTime(4000);
        var origin=new BlockPos(p.blockPosition().getX()-17,202,p.blockPosition().getZ()-16);
        centre=origin.offset(17,5,16);
        var id=new ResourceLocation("underneathtime","star_pavilion");
        var template=level.getStructureManager().get(id).orElseThrow();
        need(template.getSize().equals(new Vec3i(35,23,35)),"dimensions");
        for(int x=0;x<=34;x++)for(int y=0;y<23;y++)for(int z=0;z<=34;z++)
            need(level.isEmptyBlock(origin.offset(x,y,z)),"room above terrain");
        need(template.placeInWorld(level,origin,origin,new StructurePlaceSettings().setIgnoreEntities(true),level.random,Block.UPDATE_ALL),"place template");
        int count=0;
        for(int x=0;x<=34;x++)for(int y=0;y<23;y++)for(int z=0;z<=34;z++)
            if(!level.isEmptyBlock(origin.offset(x,y,z)))count++;
        need(level.getBlockState(centre).is(Celestial.ALTAR.get())&&level.canSeeSky(centre.above()),"clear altar");
        need(Celestial.ring(level,centre).size()==4,"four real block entities");
        for(var dir:DIR)need(level.getBlockState(centre.relative(dir,6).above(dir.getAxis()==Direction.Axis.X?5:-1)).is(Registry.INLAY.get()),"markers");
        LOG.info("UAP placed size={} count={} centre={} clearSky=true",template.getSize(),count,centre);
        p.setGameMode(GameType.SPECTATOR);
        view(p,0,2,6,3,5500);
    }
    static void view(ServerPlayer p,double x,double y,double z,double aim,int day) {
        var l=p.serverLevel();
        if(day>=0)l.setDayTime(day);
        p.teleportTo(l,centre.getX()+.5+x,centre.getY()+y,centre.getZ()+.5+z,
                (float)toDegrees(atan2(x,-z)),(float)toDegrees(atan2(y+1.62-aim,hypot(x,z))));
        p.fallDistance=0;
    }
    static void outline(ServerPlayer p,boolean completed) {
        var l=p.serverLevel();
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Registry.INLAY.get()));
        for(var dir:DIR){
            boolean tall=dir.getStepX()!=0;
            BlockPos pos=centre.relative(dir,6).above(tall?5:-1);
            l.setBlock(pos,completed?Registry.INLAY.get().defaultBlockState():Blocks.AIR.defaultBlockState(),3);
            if(tall)for(int i=0;i<4;i++)
                l.setBlock(pos.relative(DIR[i]),completed?(i%2==0?Blocks.LIGHT_BLUE_STAINED_GLASS:Blocks.CHISELED_QUARTZ_BLOCK).defaultBlockState():Blocks.AIR.defaultBlockState(),3);
        }
        view(p,4.9,4.2,10.4,2.1,17430);
    }
    static void mark(ServerPlayer p,boolean add) {
        p.serverLevel().setBlock(centre.west(6).above(5),add?Registry.INLAY.get().defaultBlockState():Blocks.SMOOTH_QUARTZ.defaultBlockState(),3);
    }
    static void load(ServerPlayer p,int step){
        if(step==0)p.setGameMode(GameType.SURVIVAL);
        var rite=Rites.ALL.get(PICKS[step]);
        var level=p.serverLevel();
        view(p,1.65,.02,4.15,2.18,17800);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item(rite.focus())));
        for(int i=0;i<4;i++){
            var b=level.getBlockEntity(centre.relative(DIR[i],2));
            need(b instanceof Pedestal,"missing pedestal");
            ((Pedestal)b).put(p,new ItemStack(item(rite.ring()[i])));
        }
        previous=seen;
    }
    static void fire(ServerPlayer p,int step){
        var level=p.serverLevel();
        var rite=Rites.ALL.get(PICKS[step]);
        long before=balance(p);
        int old=p.getInventory().countItem(item(rite.product()));
        var hit=new BlockHitResult(Vec3.atCenterOf(centre).add(0,.375,0),Direction.UP,centre,false);
        var action=p.gameMode.useItemOn(p,level,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        need(action.consumesAction() && balance(p)<before,"real activation "+rite.name());
        need(p.getInventory().countItem(item(rite.product()))==old+rite.count(),"result quantity");
        need(Celestial.ring(level,centre).stream().allMatch(e->e.stack().isEmpty()),"consumed offerings");
        LOG.info("UAP paid={} product={} x{}",before-balance(p),rite.product(),rite.count());
        paid++;
    }
    static void stacks(net.minecraft.client.multiplayer.ClientLevel l,boolean empty){
        var ring=Celestial.ring(l,centre);
        need(ring.size()==4 && ring.stream().allMatch(e->e.stack().isEmpty()==empty),"client offerings empty="+empty);
        LOG.info("UAP confirmed all four client slots empty={}",empty);
    }
    static void after(int i) {
        need(previous==i&&seen==i+1&&paid==seen,"exactly one projection for each paid rite "+seen+"/"+paid);
    }
}
