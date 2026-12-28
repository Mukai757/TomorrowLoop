package cn.mukai.utprobe;

import cn.mukai.underneathtime.*;
import cn.mukai.utline.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fluids.*;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import static cn.mukai.underneathtime.TimeLedger.*;
import static cn.mukai.underneathtime.UnderneathTime.*;
import static cn.mukai.underneathtime.Registry.PLASMA;

/** Station delivery and full, unaccelerated signal cycle. Never runs on an ordinary world. */
public final class LineCheck {
    static ServerPlayer player;
    static int stage, ticks, age, phase;
    static BlockPos hub;
    public static volatile boolean done, assembled, departure;
    public static void run(ServerPlayer p){
        if(!Boolean.getBoolean("ua.enabled") || !p.getServer().isSingleplayer() || !p.getServer().getWorldData().getLevelName().startsWith("Audit-"))return;
        player=p;
        LOG.info("UAL begin");
        MinecraftForge.EVENT_BUS.addListener(LineCheck::tick);
    }
    static void ensure(boolean yes,String message){if(!yes)throw new IllegalStateException("UAL "+message);}
    static void tick(TickEvent.ServerTickEvent e){
        if(done || e.phase!=TickEvent.Phase.END || player==null)return;
        try {
            if(++age>8400)throw new IllegalStateException("UAL timeout");
            if(++ticks<10)return;ticks=0;
            inspect(player);
        }catch(Throwable t){LOG.error("UAL FAIL stage={} phase={}",stage,phase,t);done=true;}
    }
    private static void fill(ServerPlayer p,int n){
        var o=Freight.ALL[n];
        ensure(o.part1()!=Items.AIR && o.part2()!=Items.AIR,"invalid item "+n);
        give(p,o.part1(),o.ac());give(p,o.part2(),o.bc());
    }
    private static void city(ServerPlayer p,int n){
        ensure(Freight.station(p)==n,"wrong station "+n+" at "+p.blockPosition());
        var d=data(p).getCompound("rail");
        for(int i=(n-1)*8;i<n*8;i++){
            p.getInventory().clearContent();
            long balance=balance(p);
            Freight.trade(p,i);ensure(balance(p)==balance && (d.getInt("punches")&(1<<i))==0,"empty sale "+i);
            fill(p,i);
            if(i==0){
                Freight.trade(p,8);
                ensure(d.getInt("punches")==0,"foreign sale");
            }
            String reply=Freight.trade(p,i);
            ensure(balance(p)>balance && (d.getInt("punches")&(1<<i))!=0,"no stamp "+i+" "+reply);
            var order=Freight.ALL[i];
            ensure(Freight.count(p,order.part1())==0&&Freight.count(p,order.part2())==0,"unpaid "+i);
            fill(p,i);
            long after=balance(p);Freight.trade(p,i);
            ensure(balance(p)==after && Freight.count(p,order.part1())==order.ac(),"cooldown "+i);
        }
        LOG.info("UAL station {} 8/8, duplicate requests correctly refused",n);
    }
    private static void destination(ServerPlayer p,int city){
        data(p).putLong("routeCooldown",0);
        ensure(Transit.travel(p,city),"route "+city);
    }
    private static void inspect(ServerPlayer p){
        if(!p.isAlive()||p.isChangingDimension())return;
        var audit=data(p);
        var rail=audit.getCompound("rail");
        switch(stage){
            case 0->{
                p.getInventory().clearContent();p.removeAllEffects();p.setHealth(p.getMaxHealth());
                credit(p,172800);
                city(p,1);Story.signal(p,"echo");destination(p,2);stage=1;
            }
            case 1->{city(p,2);Story.signal(p,"umbra");destination(p,3);stage=2;}
            case 2->{
                city(p,3);
                ensure(Freight.all(rail.getInt("punches"))&&rail.getInt("punches")==0xFFFFFF,"not licensed");
                p.getInventory().clearContent();
                destination(p,0);stage=3;
            }
            case 3->{
                var l=p.serverLevel();hub=new BlockPos(12,199,8);
                l.setDayTime(2000);l.setWeatherParameters(9000,0,false,false);
                for(int i=-13;i<=13;i++)for(int j=-13;j<=13;j++){
                    var ground=hub.offset(i,-1,j);
                    int r2=i*i+j*j,edge=Math.max(Math.abs(i),Math.abs(j));
                    var mat=edge==12||r2>=27&&r2<=32?Blocks.OXIDIZED_CUT_COPPER:edge==11||r2>32&&r2<=40?Blocks.CUT_COPPER:
                            (i==0||j==0)&&r2>17?Blocks.SMOOTH_QUARTZ:Math.abs(i)%5==0&&Math.abs(j)%5==0?Blocks.SEA_LANTERN:
                            edge<3?Blocks.POLISHED_ANDESITE:Blocks.STONE_BRICKS;
                    l.setBlockAndUpdate(ground,mat.defaultBlockState());
                    if(Math.abs(i)%10==0&&Math.abs(j)==10){
                        l.setBlockAndUpdate(ground.above(),Blocks.CUT_COPPER.defaultBlockState());
                        l.setBlockAndUpdate(ground.above(2),Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState());
                        l.setBlockAndUpdate(ground.above(3),Blocks.SEA_LANTERN.defaultBlockState());
                    }
                }
                for(var m:Platform.FRAME)l.setBlockAndUpdate(hub.offset(m.x(),m.y(),m.z()),((BlockItem)item(m.key())).getBlock().defaultBlockState());
                l.setBlockAndUpdate(hub,((BlockItem)item("utline:signal")).getBlock().defaultBlockState());
                for(int x=-1;x<=1;x++)l.setBlockAndUpdate(hub.offset(x,3,7),Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                p.teleportTo(l,hub.getX()+.5,hub.getY()+4,hub.getZ()+7.5,180,32);
                p.setNoGravity(false);
                audit.putInt("step",Story.STEPS.size()-1);Story.choose(p,1);
                ensure(audit.getInt("ending")==1,"ending");
                LOG.info("UAL 24/24 orders complete, frame ready at {}",hub);stage=4;
            }
            case 4->{
                var l=p.serverLevel();
                ensure(l.getBlockEntity(hub) instanceof Platform,"signal missing");
                var platform=(Platform)l.getBlockEntity(hub);
                var pow=platform.getCapability(ForgeCapabilities.ENERGY,null).orElseThrow(IllegalStateException::new);
                var fluid=platform.getCapability(ForgeCapabilities.FLUID_HANDLER,null).orElseThrow(IllegalStateException::new);
                if(phase>=6){
                    ensure(rail.getBoolean("departed") && p.getInventory().countItem(item("utline:commuter"))==1,"pass");
                    p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item("utline:commuter")));
                    p.getMainHandItem().use(p.level(),p,InteractionHand.MAIN_HAND);
                    ensure(audit.getInt("still")>0 && p.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SPEED),"pass effect");
                    p.removeAllEffects();for (String key:java.util.List.of("box","station","foundation","clock")){
                        var a=p.serverLevel().getServer().getAdvancements().getAdvancement(new net.minecraft.resources.ResourceLocation("utline","practice/main8_"+key));
                        ensure(a!=null&&p.getAdvancements().getOrStartProgress(a).isDone(),"automatic construction "+key);
                    }
                    done=departure=true;LOG.info("UAL ALL PASS 24 orders, 6 frame stages, reward and on-board effect. real ticks={}",age);return;
                }
                var plan=Platform.STEPS[phase];
                ensure(plan.key()!=Items.AIR && rail.getInt("stage")==phase,"assembly order "+phase);
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(plan.key()));
                platform.use(p,p.getMainHandItem());
                ensure(!p.getMainHandItem().isEmpty(),"charged before FE");
                ensure(fluid.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER,100),FluidAction.EXECUTE)==0,"water accepted");
                ensure(pow.receiveEnergy(plan.fe(),true)==plan.fe()&&pow.getEnergyStored()==0,"FE simulate");
                ensure(pow.receiveEnergy(plan.fe(),false)==plan.fe(),"power intake");
                ensure(fluid.fill(new FluidStack(PLASMA.get(),plan.mb()),FluidAction.EXECUTE)==plan.mb(),"plasma intake");
                if(phase==0){
                    var cap=hub.offset(-3,2,-3);var before=l.getBlockState(cap);
                    l.setBlockAndUpdate(cap,Blocks.AIR.defaultBlockState());platform.use(p,p.getMainHandItem());
                    ensure(pow.getEnergyStored()==plan.fe()&&!p.getMainHandItem().isEmpty(),"missing corner did not stop start");
                    l.setBlockAndUpdate(cap,before);
                }
                platform.use(p,p.getMainHandItem());
                ensure(p.getMainHandItem().isEmpty()&&pow.getEnergyStored()==0&&fluid.getFluidInTank(0).isEmpty(),"not started "+phase);
                LOG.info("UAL stage {} started at {}",phase+1,age);
                assembled=true;stage=5;
            }
            case 5->{
                if(rail.getInt("stage")>phase){ensure(rail.getInt("stage")==phase+1,"skipped stage");phase++;stage=4;LOG.info("UAL {} finished at {}",phase,age);}
            }
        }
    }
}
