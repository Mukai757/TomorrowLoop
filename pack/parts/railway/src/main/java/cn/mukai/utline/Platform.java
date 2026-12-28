package cn.mukai.utline;

import cn.mukai.underneathtime.*;
import cn.mukai.underneathtime.Registry;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.*;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.*;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.util.*;
import static cn.mukai.underneathtime.TimeLedger.*;
import static cn.mukai.underneathtime.UnderneathTime.item;
import static cn.mukai.utline.RingLine.*;

public final class Platform extends BlockEntity {
    public record Phase(String id,String title,String voice,int fe,int mb,int time){
        public Item key(){return item("kubejs:line_"+id);}
    }
    public static final Phase[] STEPS={
        new Phase("bogie","鸣笛试行","矿港答复。最后一车铜锭已装好，机车内还剩一个空位。",2400000,1080000,20),
        new Phase("tunnel","贯通隧道","白陶城答复。蓝顶的灯又亮了，今天没有人错过末班车。",6000000,5184000,25),
        new Phase("ephemeron","校准星图","轨道站答复。窗外出现了第十三颗星，正在靠近。",12000000,15552000,30),
        new Phase("conductor","列车长就位","列车长将一枚吊坠放在控制台上。里面装着一片刚发芽的种子。",24000000,31104000,36),
        new Phase("singularity","接通子午线","环形轨道终于闭合。车厢里的人一起数到了十二，却没有人继续。",48000000,93312000,45),
        new Phase("midnight","首班车","当你喊出十三，始发站的名字从昨天变成明天。",96000000,311040000,60)
    };
    public static final String[] EPILOGUE={"","你留下的光照亮了每一扇车窗。","每一张返程票上，都不再写着票价。","列车每经过一座城，就有人接到一封装着清晨的信。"};
    private static final int FE_MAX=120000000,M_MAX=400000000;
    int fe,mb,phase,ticks,scene;
    boolean active;
    private UUID owner;
    private ItemStack pending=ItemStack.EMPTY;
    private LazyOptional<IEnergyStorage> power;
    private LazyOptional<IFluidHandler> liquid;
    public Platform(BlockPos pos,BlockState state){super(PLATFORM.get(),pos,state);ports();}
    private void ports(){
        power=LazyOptional.of(()->new IEnergyStorage(){
            @Override public int receiveEnergy(int max,boolean simulate){
                int n=Math.min(FE_MAX-fe,Math.max(0,max));
                if(!simulate && n>0){fe+=n;setChanged();}
                return n;
            }
            @Override public int extractEnergy(int max,boolean simulate){return 0;}
            @Override public int getEnergyStored(){return fe;}
            @Override public int getMaxEnergyStored(){return FE_MAX;}
            @Override public boolean canExtract(){return false;}
            @Override public boolean canReceive(){return true;}
        });
        liquid=LazyOptional.of(()->new IFluidHandler(){
            @Override public int getTanks(){return 1;}
            @Override public @NotNull FluidStack getFluidInTank(int tank){return tank!=0||mb==0?FluidStack.EMPTY:new FluidStack(Registry.PLASMA.get(),mb);}
            @Override public int getTankCapacity(int tank){return tank==0?M_MAX:0;}
            @Override public boolean isFluidValid(int tank,FluidStack s){return tank==0&&s.getFluid()==Registry.PLASMA.get();}
            @Override public int fill(FluidStack s,FluidAction action){
                if (!isFluidValid(0,s))return 0;
                int n=Math.min(M_MAX-mb,Math.max(0,s.getAmount()));
                if(action.execute()&&n>0){mb+=n;setChanged();}return n;
            }
            @Override public @NotNull FluidStack drain(FluidStack s,FluidAction a){return FluidStack.EMPTY;}
            @Override public @NotNull FluidStack drain(int n,FluidAction a){return FluidStack.EMPTY;}
        });
    }
    @Override public void invalidateCaps(){super.invalidateCaps();liquid.invalidate();power.invalidate();}
    @Override public void reviveCaps(){super.reviveCaps();ports();}
    @Override public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap,@Nullable Direction side){
        if(cap==ForgeCapabilities.ENERGY)return power.cast();
        if(cap==ForgeCapabilities.FLUID_HANDLER)return liquid.cast();
        return super.getCapability(cap,side);
    }
    public record Mark(int x,int y,int z,String key){}
    public static final List<Mark> FRAME=frame();
    static List<Mark> frame(){
        var list=new ArrayList<Mark>();
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
            if(Math.max(Math.abs(x),Math.abs(z))==3)
                list.add(new Mark(x,-1,z,(x==0||z==0)?"star_inlay":"obsidian_bricks"));
            if(Math.abs(x)==3&&Math.abs(z)==3){
                list.add(new Mark(x,0,z,"brass_casing"));
                list.add(new Mark(x,1,z,"rift_glass"));
                list.add(new Mark(x,2,z,"station_clock"));
            }
        }
        return List.copyOf(list);
    }
    private Mark missing(){
        for(var m:FRAME){
            var at=worldPosition.offset(m.x,m.y,m.z);
            if(!level.hasChunkAt(at)||level.getBlockState(at).getBlock().asItem()!=item(m.key))return m;
        }
        return null;
    }
    private void inform(){
        setChanged();
        if(level!=null && !level.isClientSide)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
    }
    private void status(ServerPlayer p,int next){
        Phase s=STEPS[next];tell(p,"§6"+(next+1)+"/6  "+s.title()+"  §f"+s.key().getDescription().getString());
        tell(p,"§e"+fe+" / "+s.fe()+" FE   §b"+mb+" / "+s.mb()+" mB");
    }
    public void use(ServerPlayer p,ItemStack held){
        var d=ledger(p);
        if(active){
            tell(p,"§b"+STEPS[phase].title()+" "+ticks/20+" / "+STEPS[phase].time()+" 秒。留在 48 格内，保持框架完整。");
            if(!p.getUUID().equals(owner))tell(p,"等待本轮货主回来。拆除会退回部件，已经付清的能量和时流不退。");
            else if(missing()!=null)tell(p,"缺少 "+missing().key()+"，修复框架后自动继续。");
            return;
        }
        if(d.getBoolean("departed")){
            if(!p.getInventory().contains(new ItemStack(PASS.get()))){
                if(!held.is(PUNCH.get())||held.getCount()<12){tell(p,"已发车。丢失通票时手持 12 个联运戳补办。");return;}
                held.shrink(12);give(p,PASS.get(),1);tell(p,"已补办明日通票。");
            } else {scene=650;inform();tell(p,"列车再次进站。持通票右击可为附近旅客提供旅途祝福。");}
            return;
        }
        int next=Math.min(5,Math.max(0,d.getInt("stage")));
        Mark cell=missing();
        if(cell!=null){
            BlockPos pos=worldPosition.offset(cell.x,cell.y,cell.z);
            p.serverLevel().sendParticles(ParticleTypes.END_ROD,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,24,.4,.4,.4,.025);
            tell(p,"缺少 "+item(cell.key).getDescription().getString()+" 于 "+pos.toShortString()+"。潜行空手右击查图纸。");
            return;
        }
        status(p,next);
        if(!Freight.all(d.getInt("punches"))){tell(p,"每座主城交两张不同的货单，取得三枚站印。");return;}
        if(data(p).getInt("ending")==0){tell(p,"请先在时之书中写下你的结局。");return;}
        Phase s=STEPS[next];
        if(held.isEmpty()||!held.is(s.key())){tell(p,"按顺序手持所需部件右击。框架检查通过。");return;}
        if(fe<s.fe()||mb<s.mb()){tell(p,"等待电力或时流充足，再装配部件。");return;}
        fe-=s.fe();mb-=s.mb();pending=held.split(1);
        owner=p.getUUID();phase=next;ticks=0;active=true;
        inform();sound(p,1.05f);tell(p,"§6出发倒计时已启动。请留在 48 格内。");
    }
    void eject(){
        if(!pending.isEmpty()&&level!=null){Block.popResource(level,worldPosition,pending);pending=ItemStack.EMPTY;}
        active=false;owner=null;ticks=0;inform();
    }
    private void finish(ServerPlayer p){
        var d=ledger(p);
        if(phase!=d.getInt("stage")||d.getBoolean("departed")){eject();return;}
        pending=ItemStack.EMPTY;active=false;owner=null;ticks=0;
        d.putInt("stage",phase+1);award(p,"phase"+(phase+1));
        // The operator may have commissioned the whole station through AE2. A running train is
        // stronger evidence than moving ingredients through a particular player's inventory.
        if(phase==0)for(String key:List.of("box","station","foundation","clock")){
            var a=p.serverLevel().getServer().getAdvancements().getAdvancement(id("practice/main8_"+key));
            if(a!=null)for(String k:a.getCriteria().keySet())p.getAdvancements().award(a,k);
        }
        scene=phase==5?920:130;
        inform();sound(p,1.8f);
        tell(p,"§6"+STEPS[phase].voice());
        if(phase==5){
            d.putBoolean("departed",true);
            give(p,PASS.get(),1);award(p,"last");credit(p,31104000);
            p.connection.send(new ClientboundSetTitlesAnimationPacket(22,115,28));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("§b开往所有明天  ·  旅客请上车")));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("§6首班车  00:00")));
            tell(p,"§b"+EPILOGUE[Math.max(1,Math.min(3,data(p).getInt("ending")))]+"  §e+1 年");
            level.playSound(null,worldPosition,SoundEvents.END_PORTAL_SPAWN,SoundSource.BLOCKS,.32f,1.3f);
        }
    }
    public static void tick(Level level,BlockPos pos,BlockState b,Platform e){
        if(!(level instanceof ServerLevel l))return;
        if(e.scene>0){
            e.scene--;
            if(e.scene==0)e.inform();
            if(e.scene>0 && e.scene%10==0){
                double a=e.scene*.04;
                l.sendParticles(ParticleTypes.END_ROD,pos.getX()+.5+Math.sin(a)*3,pos.getY()+2,pos.getZ()+.5+Math.cos(a)*3,8,.22,.28,.22,.03);
                if(e.scene%20==0 && e.scene>710){
                    int[] notes={6,10,13,15,13,10,8,6,1,3,6};
                    l.playSound(null,pos,SoundEvents.NOTE_BLOCK_CHIME.value(),SoundSource.BLOCKS,.7f,(float)Math.pow(2,(notes[(920-e.scene)/20]-10)/12.));
                }
            }
        }
        if(!e.active || e.owner==null)return;
        ServerPlayer p=l.getPlayerByUUID(e.owner) instanceof ServerPlayer sp?sp:null;
        if(p==null||!isActive(p)||!playing(p)||!p.blockPosition().closerThan(pos,48))return;
        if(e.ticks%20==0 && e.missing()!=null)return;
        e.ticks++;
        if(e.ticks%10==0){
            double a=e.ticks*.05;
            l.sendParticles(ParticleTypes.ELECTRIC_SPARK,pos.getX()+.5+Math.sin(a)*1.5,pos.getY()+1.3,pos.getZ()+.5+Math.cos(a)*1.5,6,.12,.12,.12,.015);
        }
        if(e.ticks%20==0){e.setChanged();p.displayClientMessage(Component.literal("§6"+STEPS[e.phase].title()+"  §b"+e.ticks/20+" / "+STEPS[e.phase].time()+" s"),true);}
        if(e.ticks>=STEPS[e.phase].time()*20 && e.missing()==null)e.finish(p);
    }
    @Override public AABB getRenderBoundingBox(){return new AABB(worldPosition).inflate(5);}
    @Override protected void saveAdditional(CompoundTag t){
        super.saveAdditional(t);t.putInt("fe",fe);t.putInt("mb",mb);t.putInt("phase",phase);
        t.putInt("scene",scene);t.putBoolean("active",active);t.putInt("ticks",ticks);
        if(owner!=null)t.putUUID("owner",owner);
        if(!pending.isEmpty())t.put("pending",pending.serializeNBT());
    }
    @Override public void load(CompoundTag t){
        super.load(t);fe=Math.max(0,Math.min(FE_MAX,t.getInt("fe")));mb=Math.max(0,Math.min(M_MAX,t.getInt("mb")));
        phase=Math.max(0,Math.min(5,t.getInt("phase")));scene=Math.max(0,Math.min(920,t.getInt("scene")));ticks=Math.max(0,t.getInt("ticks"));
        owner=t.hasUUID("owner")?t.getUUID("owner"):null;pending=ItemStack.of(t.getCompound("pending"));
        active=t.getBoolean("active")&&owner!=null&&!pending.isEmpty();
    }
    @Override public CompoundTag getUpdateTag(){return saveWithoutMetadata();}
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}
