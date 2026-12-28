package cn.mukai.utprobe;

import cn.mukai.underneathtime.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import static cn.mukai.underneathtime.TimeLedger.*;

public final class RescueCheck {
    public static volatile boolean done,pass;
    static ServerPlayer subject;
    static int phase,age,count;
    static BlockPos safe;
    static void require(boolean ok,String key){if(!ok)throw new AssertionError(key);}
    public static void run(ServerPlayer p) {
        if(!Boolean.getBoolean("ua.enabled")||p.serverLevel().getServer().isDedicatedServer())throw new IllegalStateException();
        var d=data(p);
        safe=p.blockPosition();
        Transit.save(d,"origin",p);
        d.putInt("protection",0);
        d.putInt("still",0);
        d.putLong("balance",1);
        give(p,Items.REDSTONE,3);
        count=p.getInventory().countItem(Items.REDSTONE);
        subject=p;
        MinecraftForge.EVENT_BUS.register(RescueCheck.class);
    }
    static void alive(ServerPlayer p){
        var d=data(p);
        require(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL && !d.getBoolean("adrift"),"not restored");
        require(!d.contains("bodyDim")&&!d.contains("relocating")&&!d.contains("driftLeft"),"tags");
        require(p.isAlive() && p.blockPosition().distSqr(safe)<30,"unsafe");
        require(p.getInventory().countItem(Items.REDSTONE)==count,"inventory");
        require(balance(p)>570&&balance(p)<=600,"balance "+balance(p));
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) {
        var p=subject;
        if(p==null||e.phase!=TickEvent.Phase.END||done)return;
        try {
            var d=data(p);
            require(++age<900,"timeout phase "+phase);
            if(phase==0 && d.getBoolean("adrift")){
                require(balance(p)==0&&p.isSpectator()&&d.getInt("driftLeft")==30,"time-up");
                d.putLong("bodyPos",new BlockPos(30001000,70,0).asLong());
                // Leave the stored body outside the world border and move the spectator inside stone.
                p.teleportTo(safe.getX()+.5,safe.getY()-5,safe.getZ()+.5);
                rebirth(p);alive(p);
                long amount=balance(p);
                rebirth(p);require(balance(p)==amount,"double relief");
                UnderneathTime.LOG.info("UAR PASS unsafe body, safe fallback, inventory, no duplicate");
                phase=1;
            } else if(phase==1&&age>85){
                d.putLong("balance",1);phase=2;
            } else if(phase==2&&d.getBoolean("adrift")){
                require(p.isSpectator(),"auto start");
                phase=3;age=0;
            } else if(phase==3&&!d.getBoolean("adrift")){
                require(age>=599&&age<=601,"timer "+age);
                alive(p);
                UnderneathTime.LOG.info("UAR PASS natural return, inventory, 600 seconds relief, ticks={}",age);
                phase=4;
            } else if(phase==4){
                d.putLong("balance",1);
                d.putBoolean("lifePolicy",true);phase=5;
            } else if(phase==5&&!d.getBoolean("lifePolicy")){
                require(balance(p)==5400&&Story.has(d,"insured")&&!p.isSpectator()&&!d.getBoolean("adrift"),"first policy and one-time memory");
                d.putLong("balance",1);
                d.putBoolean("lifePolicy",true);phase=6;
            } else if(phase==6&&!d.getBoolean("lifePolicy")){
                require(balance(p)==1800&&!p.isSpectator()&&!d.getBoolean("adrift"),"repeat policy");
                UnderneathTime.LOG.info("UAR ALL PASS 4/4 first and repeated policy, automated return, invalid body");
                done=pass=true;
            }
        } catch(Throwable t){done=true;UnderneathTime.LOG.error("UAR FAIL",t);}
    }
}
