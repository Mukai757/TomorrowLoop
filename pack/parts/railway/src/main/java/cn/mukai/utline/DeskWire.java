package cn.mukai.utline;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

public final class DeskWire {
    private static final SimpleChannel BUS=NetworkRegistry.newSimpleChannel(RingLine.id("dispatch"),()->"1","1"::equals,"1"::equals);
    record Request(int order){}
    record Snapshot(CompoundTag d, int page, String message){}
    public static void register(){
        BUS.messageBuilder(Request.class,0,NetworkDirection.PLAY_TO_SERVER)
            .encoder((v,b)->b.writeInt(v.order())).decoder(b->new Request(b.readInt()))
            .consumerMainThread((v,ctx)->{
                var p=ctx.get().getSender();if(p==null||v.order()<0||v.order()>=Freight.ALL.length)return;
                var d=RingLine.ledger(p);
                long now=Freight.clock(p);
                if(now<d.getLong("wait"))return;
                d.putLong("wait",now+3);
                String message=Freight.trade(p,v.order());
                BUS.send(PacketDistributor.PLAYER.with(()->p),new Snapshot(Freight.snapshot(p),-2,message));
            }).add();
        BUS.messageBuilder(Snapshot.class,1,NetworkDirection.PLAY_TO_CLIENT)
            .encoder((v,b)->{b.writeNbt(v.d());b.writeInt(v.page());b.writeUtf(v.message(),256);})
            .decoder(b->new Snapshot(b.readNbt(),b.readInt(),b.readUtf(256)))
            .consumerMainThread((v,ctx)->Dispatch.receive(v.d(),v.page(),v.message())).add();
    }
    static void request(int order){BUS.sendToServer(new Request(order));}
    static void open(ServerPlayer p,int page){
        if(p.connection==null || p instanceof net.minecraftforge.common.util.FakePlayer)return;
        BUS.send(PacketDistributor.PLAYER.with(()->p),new Snapshot(Freight.snapshot(p),page,""));
    }
}
