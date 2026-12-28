package cn.mukai.utprobe;

import cn.mukai.underneathtime.*;
import cn.mukai.underneathtime.magic.Celestial;
import cn.mukai.underneathtime.magic.Pedestal;
import cn.mukai.underneathtime.magic.Rites;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.slf4j.Logger;

import java.util.*;

import static cn.mukai.underneathtime.TimeLedger.*;
import static cn.mukai.underneathtime.UnderneathTime.item;
import static net.minecraft.world.InteractionHand.*;

/**
 * Disposable integrated-server probe, never included in the pack.
 * Player inventory, time of day and balance are fixtures. Star records are acquired exclusively
 * through the real astrolabe's tuning actions. All ritual outcomes come from placed blocks.
 */
public final class RiteCheck {
    public static volatile boolean done,success;
    public static volatile String summary="";
    private static final Logger LOG=LogUtils.getLogger();
    private static RiteCheck active;
    private static final String[] KEYS={"dawn","dusk","quiet"};
    private static final int[][] TARGETS={{7,11,5},{0,5,0},{5,11,7}};
    private static final Direction[] DIR={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
    private static final MobEffect[] BUFF={MobEffects.DAMAGE_BOOST,MobEffects.NIGHT_VISION,MobEffects.DAMAGE_RESISTANCE};

    // A fixed oracle independent of both the altar's lookup and its JEI display.
    // aspect, base seconds, output count, product, hand, four interchangeable offerings
    private record Spec(int aspect,int seconds,int count,String product,String focus,List<String> supplies) {
        static Spec parse(String s){
            String[] a=s.split(" ");
            return new Spec(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]),
                    a[3],a[4],List.of(a[5],a[6],a[7],a[8]));
        }
        int price(boolean tuned){return tuned?seconds*3/4:seconds;}
    }
    private static final List<Spec> JOBS=("""
            0 60 2 moon_lens minecraft:clock time_sand time_sand minecraft:glass minecraft:glass
            0 60 1 dawn_dial minecraft:sunflower brass_plate brass_plate time_crystal minecraft:redstone
            1 120 1 dusk_dial minecraft:lapis_lazuli time_crystal time_crystal space_alloy space_alloy
            2 300 1 quiet_dial minecraft:obsidian moon_lens moon_lens space_coil space_coil
            0 90 2 dispatch minecraft:paper space_alloy time_crystal minecraft:redstone minecraft:lapis_lazuli
            0 300 1 echo_seal moon_lens space_alloy time_diamond space_alloy time_crystal
            1 900 1 backtrack_compass minecraft:compass time_diamond space_alloy chrono_ingot minecraft:ender_pearl
            1 720 1 fate_pocket_watch minecraft:clock time_diamond light_spool light_spool chrono_ingot
            1 900 1 umbra_seal minecraft:blaze_rod chrono_ingot chrono_ingot orbital_gear void_pearl
            2 1200 1 star_core void_pearl chrono_ingot light_spool time_diamond moon_lens
            2 600 2 zenith_prism minecraft:amethyst_block light_spool void_crystal prismatic_dust moon_lens
            0 60 2 dawn_scroll minecraft:paper chronostice_petals chronostice_petals time_sand time_sand
            1 60 2 vigil_scroll minecraft:paper minecraft:ink_sac minecraft:ink_sac time_sand time_sand
            0 1800 1 time_wings minecraft:elytra light_spool light_spool chrono_ingot chrono_ingot
            1 1800 1 space_wings minecraft:elytra void_pearl void_pearl horizon_plate horizon_plate
            2 3600 1 abyss_seal star_core spacetime_alloy yesterday tomorrow zenith_prism
            2 7200 1 spacetime_wings midnight time_wings space_wings void_frame spacetime_alloy
            2 14400 1 eternal_watch fate_pocket_watch eternity midnight star_core void_frame
            0 3600 1 eternity midnight minecraft:dragon_breath minecraft:dragon_breath star_core spacetime_alloy
            2 1200 2 minecraft:dragon_breath minecraft:glass_bottle void_crystal void_crystal minecraft:end_crystal horizon_plate
            """).strip().lines().map(Spec::parse).toList();
    private final ServerPlayer p;
    private final MinecraftServer server;
    private final ServerLevel level;
    private final Level world;
    private final Player actor;
    private final LivingEntity body;
    private final Entity entity;
    private final Inventory inv;
    private final CompoundTag oldLedger;
    private final ListTag oldInventory;
    private final int oldSlot;
    private final long oldTime;
    private final double oldX,oldY,oldZ;
    private final float oldYaw,oldPitch;
    private final BlockPos centre;
    private final Map<BlockPos,BlockState> original=new LinkedHashMap<>();
    private final Map<String,ItemStack> products=new HashMap<>();
    private final Set<UUID> existing=new HashSet<>();
    private int phase,ticks,job,checks,denials,base,discount,unseen,awards,perms,extras;
    private boolean lowSky;
    private String context="prepare";

    private static boolean safe(ServerPlayer p,MinecraftServer s) {
        if(!Boolean.getBoolean("ua.enabled") || s==null || !s.isSameThread() || !s.isSingleplayer()
                || s.isDedicatedServer() || s.isPublished() || !s.isSingleplayerOwner(((Player)p).getGameProfile())
                || s.getPlayerList().getPlayerCount()!=1 || s.getPlayerList().getPlayer(((Entity)p).getUUID())!=p
                || p.serverLevel()!=s.overworld())return false;
        var name=s.getWorldData().getLevelName();
        var dir=s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
        return name!=null && name.startsWith("Audit-") && dir!=null && dir.toString().startsWith("Audit-");
    }
    public static void run(ServerPlayer p) {
        if(active!=null)return;
        done=success=false;summary="RiteCheck starting";
        try{
            if(p==null || !safe(p,p.serverLevel().getServer()) || !playing(p) || role(p)!=0 || Transit.which(p)!=0)
                throw new IllegalStateException("Requires a fresh, unsigned survival player in a private Audit-* overworld");
            var session=new RiteCheck(p);
            active=session;
            session.prepare();
            MinecraftForge.EVENT_BUS.register(session);
            LOG.info("UA_RITE started 3 skies and {} rituals at {}",JOBS.size(),session.centre);
        }catch(Throwable t){
            if(active!=null)active.finish(t);
            else{summary="UA_RITE refused "+t.getMessage();LOG.error(summary,t);done=true;}
        }
    }
    private RiteCheck(ServerPlayer player){
        p=player;actor=p;body=p;entity=p;inv=actor.getInventory();level=p.serverLevel();world=level;server=level.getServer();
        oldLedger=data(p).copy();oldInventory=inv.save(new ListTag());oldSlot=inv.selected;
        oldX=entity.getX();oldY=entity.getY();oldZ=entity.getZ();oldYaw=entity.getYRot();oldPitch=entity.getXRot();
        oldTime=world.getDayTime();
        BlockPos b=entity.blockPosition();
        // Fit all fixtures in the current loaded chunk, in untouched air high above terrain.
        int x=(b.getX()&~15)+8,z=(b.getZ()&~15)+8,y=Math.max(132,b.getY()+16);
        while(y+8<world.getMaxBuildHeight()&&!emptySite(x,y,z))y+=9;
        need(y+8<world.getMaxBuildHeight(),"no vacant sky site");
        centre=new BlockPos(x,y,z);
        for(MobEffect e:BUFF)need(!body.hasEffect(e),"existing potion effect");
        for(String key:KEYS)need(!Story.has(data(p),key),"existing star record "+key);
        for(String key:List.of("dawn_scroll","vigil_scroll"))
            need(!actor.getCooldowns().isOnCooldown(item(key)),"existing scroll cooldown");
        for(Entity e:loose())existing.add(e.getUUID());
    }
    private boolean emptySite(int x,int y,int z){
        for(int a=x-3;a<=x+3;a++)for(int b=z-3;b<=z+3;b++)
            for(int h=y-1;h<=y+6;h++)if(!world.isEmptyBlock(new BlockPos(a,h,b)))return false;
        return world.canSeeSky(new BlockPos(x,y+1,z));
    }
    private void need(boolean good,String msg){
        checks++;if(!good)throw new IllegalStateException("UA_RITE "+context+": "+msg);
    }
    private void ledger(long value){data(p).putLong("balance",value);}
    private static Item get(String id){
        Item i=item(id);
        if(i==null || i==Items.AIR)throw new IllegalStateException("Unknown ritual ID "+id);
        return i;
    }
    private static ItemStack one(String key){return new ItemStack(get(key));}
    private void kit(){
        inv.clearContent(); inv.selected=0;
    }
    private ItemStack main(){return body.getMainHandItem();}
    private void hand(ItemStack stack){body.setItemInHand(MAIN_HAND,stack);}
    private void off(ItemStack stack){body.setItemInHand(OFF_HAND,stack);}
    private List<ItemEntity> loose(){
        return world.getEntitiesOfClass(ItemEntity.class,new AABB(centre).inflate(7),
                e->!((Entity)e).isRemoved()&&!existing.contains(((Entity)e).getUUID()));
    }
    private int count(Item i){return inv.countItem(i);}
    private int count(String id){return count(get(id));}
    private void time(boolean day){
        level.setDayTime((oldTime/24000L)*24000L+(day?6000:18000));world.updateSkyBrightness();
        need(world.isDay()==day,"sky phase did not update");
    }
    private BlockPos at(int i){return centre.relative(DIR[i],2);}
    private Pedestal pedestal(int i){return (Pedestal)world.getBlockEntity(at(i));}
    private void set(BlockPos target,Block block){
        if(!original.containsKey(target)){
            need(world.isEmptyBlock(target),"occupied "+target);
            original.put(target,world.getBlockState(target));
        }
        if(!world.getBlockState(target).is(block))
            need(world.setBlock(target,block.defaultBlockState(),Block.UPDATE_ALL),"cannot place "+block);
    }
    private void roof(boolean build){
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
            set(centre.offset(x,5,z),build?Blocks.STONE:Blocks.AIR);
    }
    private void move(BlockPos feet){
        p.teleportTo(level,feet.getX()+.5,feet.getY()+.01,feet.getZ()+.5,0,22);entity.fallDistance=0;
    }
    private BlockHitResult hit(BlockPos b){return new BlockHitResult(Vec3.atCenterOf(b).add(0,.375,0),Direction.UP,b,false);}
    private void click(BlockPos b){
        var v=p.gameMode.useItemOn(p,world,main(),MAIN_HAND,hit(b));
        need(v.consumesAction(),"right click rejected at "+b+" ("+v+")");
    }
    private void useMain(){
        var result=p.gameMode.useItem(p,world,main(),MAIN_HAND);
        need(result.consumesAction(),"item use rejected "+result);
    }
    private void prepare(){
        oracle();
        kit();
        hand(one("astrolabe"));
        useMain();
        need(!data(p).contains("dial0") && role(p)==0,"unsigned observation");
        Celestial.tune(p,9);
        need(!Story.has(data(p),"dawn"),"unsigned tuning");
        sign(p,3);
        need(role(p)==3 && isActive(p) && p.serverLevel()==level,"awakening registration");
        ledger(100000);
        for(int a=-3;a<=3;a++)for(int b=-3;b<=3;b++)set(centre.offset(a,-1,b),Blocks.SMOOTH_STONE);
        set(centre,Celestial.ALTAR.get());
        for(int i=0;i<4;i++)set(at(i),Celestial.PEDESTAL.get());
        need(Celestial.ring(world,centre).size()==4,"four cardinal pedestals");
        roof(true);
        move(centre.above());
        time(true);
    }
    private void oracle(){
        need(JOBS.size()==20&&Rites.ALL.size()==20,"unexpected ritual table size");
        for(Spec spec:JOBS){
            var records=Rites.ALL.stream().filter(r->r.product().equals(spec.product)).toList();
            need(records.size()==1,"duplicate result "+spec.product);
            var row=records.get(0);
            need(row.aspect()==spec.aspect && row.cost()==spec.seconds && row.count()==spec.count && row.focus().equals(spec.focus),
                    "oracle mismatch "+spec.product);
            for(int a=0;a<4;a++)for(int b=0;b<4;b++)if(b!=a)for(int c=0;c<4;c++)if(c!=a&&c!=b){
                int d=6-a-b-c;
                var items=new ArrayList<ItemStack>();
                for(int n:new int[]{a,b,c,d})items.add(one(spec.supplies.get(n)));
                var hand=one(spec.focus);
                need(row.matches(hand,items) && Rites.ALL.stream().filter(q->q.matches(hand,items)).count()==1,
                        "ambiguous permutation "+spec.product);
                items.set(c,ItemStack.EMPTY);
                need(!row.matches(hand,items),"partial recipe "+spec.product);
                perms++;
            }
        }
        for(int i=0;i<3;i++)for(int r=0;r<3;r++)need(Celestial.target(i,r)==TARGETS[i][r],"dial target "+i+"/"+r);
    }
    private void tune(int code){Celestial.tune(p,code);}
    private int angle(int ring){return data(p).getInt("dial"+ring);}
    private void turn(int ring,boolean plus){
        int before=angle(ring);
        tune(3+2*ring+(plus?0:1));
        need(angle(ring)==Math.floorMod(before+(plus?1:-1),12),"ring step "+ring);
    }
    private void align(int sky){
        tune(sky);need(data(p).getInt("study")==sky,"study "+sky);
        for(int r=0;r<3;r++){
            int d=Math.floorMod(TARGETS[sky][r]-angle(r),12);
            for(int n=0;n<Math.min(d,12-d);n++)turn(r,d<=6);
            need(angle(r)==TARGETS[sky][r],"alignment "+sky+"/"+r);
        }
    }
    private void covered(){
        context="covered sky";
        move(centre.above());time(true);
        kit();hand(one("astrolabe"));useMain();
        for(int r=0;r<3;r++)need(data(p).contains("dial"+r)&&angle(r)>=0&&angle(r)<12,"star dial init "+r);
        int a=angle(0);
        hand(ItemStack.EMPTY);
        tune(3);need(angle(0)==a,"empty-hand turn");
        off(one("astrolabe"));
        turn(0,true); turn(0,false);
        off(ItemStack.EMPTY);hand(one("astrolabe"));
        for(int r=0;r<3;r++){
            int v=angle(r);
            for(int n=0;n<12;n++)turn(r,true);
            need(angle(r)==v,"full circle "+r);
        }
        for(int sky=0;sky<3;sky++) {
            align(sky);
            need(!Celestial.visible(p,sky),"cover failed "+sky);
            tune(9);tune(10);
            need(!Story.has(data(p),KEYS[sky]) && data(p).getInt("aspect")==0 && count("time_fragment")==0,
                "learned or tuned under a roof "+sky);
        }
        fill(JOBS.get(0),0);
        denied(centre,"通向天空");
        reclaim();
        roof(false);
    }
    private void signs(){
        context="direct observation";
        kit();hand(one("astrolabe"));
        // Check the height boundary only in an exposed, loaded column. Never terraform terrain to make one.
        outer:for(int dx=-14;dx<=14;dx++)for(int dz=-14;dz<=14;dz++){
            BlockPos pos=new BlockPos(centre.getX()+dx,95,centre.getZ()+dz);
            if(!world.hasChunkAt(pos)||!world.isEmptyBlock(pos)||!world.canSeeSky(pos.above()))continue;
            move(pos);time(false);align(2);
            need(!Celestial.visible(p,2),"quiet visible below 96");
            tune(9);need(!Story.has(data(p),"quiet"),"low altitude accepted");
            move(pos.above());need(Celestial.visible(p,2),"quiet missing at 96");lowSky=true;break outer;
        }
        move(centre.above());
        for(int i=0;i<3;i++){
            context="observe "+KEYS[i];
            align(i);
            long was=balance(p);
            int frags=count("time_fragment");
            tune(10);need(data(p).getInt("aspect")!=i+1,"retuned an unobserved sky");
            if(i<2){
                time(i==1);
                need(!Celestial.visible(p,i),"wrong hour accepted");
                tune(9);
                need(!Story.has(data(p),KEYS[i])&&frags==count("time_fragment"),"award at wrong hour");
            }
            time(i==0);
            need(Celestial.visible(p,i),"correct sky invisible");
            for(int r=0;r<3;r++){
                turn(r,true);tune(9);
                need(!Story.has(data(p),KEYS[i])&&frags==count("time_fragment"),"accepted wrong ring "+r);
                turn(r,false);
            }
            tune(9);
            need(Story.has(data(p),KEYS[i]) && data(p).getInt("aspect")==i+1,"missing discovery");
            need(count("time_fragment")==frags+2,"expected two fragments");
            tune(9);
            need(count("time_fragment")==frags+2 && balance(p)==was,"discovery paid twice");
            awards++;
        }
        need(count("time_fragment")==6,"total discovery reward");
        LOG.info("UA_RITE PASS skies=3 fragments=6 low-altitude-boundary={}",lowSky);
    }
    private void switchTo(int aspect){
        off(one("astrolabe"));tune(aspect);tune(10);off(ItemStack.EMPTY);
        need(data(p).getInt("aspect")==aspect+1,"retuning failed");
    }
    private void place(int n,ItemStack offer){
        Pedestal be=pedestal(n);
        need(be.stack().isEmpty(),"uncleared pedestal "+n);
        ItemStack saved=offer.copy();
        hand(offer);click(at(n));
        need(main().getCount()==saved.getCount()-1,"offering count "+n);
        need(be.stack().getCount()==1 && ItemStack.isSameItemSameTags(saved,be.stack()) && be.owns(p),"stored offering "+n);
        hand(ItemStack.EMPTY);
    }
    private void take(int n){
        ItemStack stored=pedestal(n).stack().copy();
        need(!stored.isEmpty(),"nothing on pedestal "+n);
        hand(ItemStack.EMPTY);
        int prior=count(stored.getItem());
        click(at(n));
        need(pedestal(n).stack().isEmpty() && count(stored.getItem())==prior+1,"retrieval "+n);
        boolean found=false;
        for(int j=0;j<inv.getContainerSize();j++)if(ItemStack.isSameItemSameTags(inv.getItem(j),stored))found=true;
        need(found,"retrieved different tag");
    }
    private void reclaim(){
        for(int i=0;i<4;i++)if(!pedestal(i).stack().isEmpty())take(i);
        kit();need(loose().isEmpty(),"unexpected world drop");
    }
    private void focus(Spec spec){
        ItemStack hand=one(spec.focus);
        if(hand.getMaxStackSize()>1)hand.setCount(2);
        hand(hand);
    }
    private void fill(Spec spec,int order){
        kit();
        for(int i=0;i<4;i++){
            var stack=one(spec.supplies.get(Math.floorMod(order-i,4)));
            if(stack.getMaxStackSize()>1)stack.setCount(2);
            place(i,stack);
        }
        focus(spec);
    }
    private List<CompoundTag> state(){
        List<CompoundTag> out=new ArrayList<>();
        for(int i=0;i<4;i++){
            BlockEntity be=world.getBlockEntity(at(i));
            out.add(be==null?new CompoundTag():be.saveWithoutMetadata());
        }
        return out;
    }
    private void denied(BlockPos target,String reason){
        ListTag held=inv.save(new ListTag());
        var offers=state();
        long cash=balance(p),spent=data(p).getLong("spent");
        int seq=data(p).getInt("noticeId");
        click(target);
        String text=data(p).getString("notice");
        need(data(p).getInt("noticeId")>seq && text.contains(reason),"expected rejection "+reason+", got "+text);
        need(balance(p)==cash && data(p).getLong("spent")==spent,"charged on rejection");
        need(held.equals(inv.save(new ListTag())) && offers.equals(state()),"inventory changed on rejection");
        need(loose().isEmpty(),"item dropped on rejection");
        denials++;
    }
    private void physical(){
        Spec first=JOBS.get(0);
        context="structure and wrong inputs";
        // A diagonal replacement or a pedestal only one block away must not complete the ring.
        kit();focus(first);
        set(at(2),Blocks.AIR);BlockPos near=centre.south();set(near,Celestial.PEDESTAL.get());
        need(Celestial.ring(world,centre).size()==3,"pedestal spacing");
        denied(centre,"3 / 4");
        set(near,Blocks.AIR);set(at(2),Celestial.PEDESTAL.get());
        need(Celestial.ring(world,centre).size()==4,"ring restoration");
        denied(centre,"供物未共鸣");
        fill(first,1);
        hand(new ItemStack(Items.PAPER));denied(centre,"供物未共鸣");
        take(0);
        place(0,one("minecraft:glass"));focus(first);
        denied(centre,"供物未共鸣");
        reclaim();
        context="tag and owner persistence";
        kit();
        ItemStack marked=one("minecraft:glass");
        marked.getOrCreateTag().putInt("probe",437);
        place(0,marked);
        var be=pedestal(0);
        BlockEntity vanilla=be;
        CompoundTag saved=vanilla.saveWithoutMetadata();
        need(saved.hasUUID("owner")&&saved.getUUID("owner").equals(entity.getUUID()),"serialized owner missing");
        // Reload the real tile's saved representation through its public vanilla API.
        vanilla.load(saved.copy());
        need(pedestal(0).owns(p) && pedestal(0).stack().getOrCreateTag().getInt("probe")==437,"save/load identity");
        take(0);need(!vanilla.saveWithoutMetadata().contains("owner"),"empty tile retained owner");
        kit();
        context="two players";
        // An ephemeral in-memory player, never connected to a world or an account.
        var second=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"UTOffering"));
        Player guest=second;
        ((LivingEntity)guest).setItemInHand(MAIN_HAND,one("time_sand"));
        need(world.getBlockState(at(0)).use(world,guest,MAIN_HAND,hit(at(0))).consumesAction(),"foreign deposit");
        need(!pedestal(0).owns(p) && pedestal(0).owns(second),"foreign lock");
        hand(ItemStack.EMPTY);denied(at(0),"另一位术士");
        place(1,one("time_sand"));place(2,one("minecraft:glass"));place(3,one("minecraft:glass"));
        focus(first);denied(centre,"自己的四份供物");
        ((LivingEntity)guest).setItemInHand(MAIN_HAND,ItemStack.EMPTY);
        need(world.getBlockState(at(0)).use(world,guest,MAIN_HAND,hit(at(0))).consumesAction(),"foreign retrieval");
        need(pedestal(0).stack().isEmpty() && guest.getInventory().countItem(get("time_sand"))==1,"foreign item lost");
        reclaim();
        context="pedestal break";
        kit();
        var stack=one("minecraft:paper");stack.getOrCreateTag().putString("probe","return");
        place(0,stack.copy());set(at(0),Blocks.AIR);
        drop(stack,1);set(at(0),Celestial.PEDESTAL.get());
        context="full inventory retrieval";
        place(1,stack.copy());fillBag();click(at(1));
        need(pedestal(1).stack().isEmpty() && count(Items.STONE)==36*64,"full bag was overwritten");
        drop(stack,1);kit();
        LOG.info("UA_RITE PASS geometry, owner, NBT, retrieval and break");
    }
    private void fillBag(){for(int n=0;n<36;n++)inv.setItem(n,new ItemStack(Items.STONE,64));}
    private void drop(ItemStack expected,int n){
        var all=loose();
        need(all.size()==1,"expected one loose result, got "+all.size());
        var e=all.get(0);
        need(ItemStack.isSameItemSameTags(e.getItem(),expected) && e.getItem().getCount()==n,"wrong loose item "+e.getItem());
        ((Entity)e).discard();
        need(loose().isEmpty(),"duplicated loose item");
        extras++;
    }
    private void success(Spec spec,boolean tuned,int offset){
        int cost=spec.price(tuned);
        context=(tuned?"discount ":"base ")+spec.product;
        kit();
        switchTo((spec.aspect+(tuned?0:1))%3);
        fill(spec,offset);
        ledger(cost);
        denied(centre,"另留一秒");
        ledger(cost+1L);
        long spent=data(p).getLong("spent");
        int in=count(spec.focus),out=count(spec.product);
        need(out==0,"product already present");
        click(centre);
        need(balance(p)==1 && data(p).getLong("spent")==spent+cost,"expected cost "+cost+" remaining "+balance(p));
        need(count(spec.focus)==in-1,"lost focus stack or duplicated charge");
        need(count(spec.product)==spec.count,"yield "+count(spec.product)+" instead of "+spec.count);
        int net=0;
        for(int n=0;n<inv.getContainerSize();n++){
            ItemStack candidate=inv.getItem(n);
            net+=candidate.getCount();
            if(candidate.is(get(spec.product)))products.put(spec.product,candidate.copy());
        }
        need(net==in-1+spec.count&&loose().isEmpty(),"unexpected output");
        need(Story.has(data(p),"rite"),"rite flag missing");
        if(!spec.product.contains(":"))need(Story.has(data(p),spec.product),"story flag "+spec.product);
        for(int i=0;i<4;i++){
            BlockEntity tile=pedestal(i);
            need(pedestal(i).stack().isEmpty()&&!tile.saveWithoutMetadata().contains("owner"),"offering or owner not cleared "+i);
        }
        if(tuned)discount++;else base++;
        ledger(100000);kit();
    }
    private void overflow(){
        context="overflow product";
        var spec=JOBS.get(0);
        kit();switchTo(0);fill(spec,2);fillBag();focus(spec);
        long v=balance(p);
        click(centre);
        need(count(Items.STONE)==35*64&&count(spec.focus)==1&&count(spec.product)==0,"overflow damaged inventory");
        need(balance(p)==v-spec.price(true),"overflow payment");
        drop(one(spec.product),spec.count);
        for(int i=0;i<4;i++)need(pedestal(i).stack().isEmpty(),"overflow retained payment");
        kit();
    }
    private void checksForProducts(){
        context="dial effects";
        need(products.size()==20,"did not collect 20 actual products");
        kit();
        for(int i=0;i<3;i++){
            String k=KEYS[i]+"_dial";
            for(boolean day:new boolean[]{true,false}){
                time(day);
                off(products.get(k).copy());
                for(MobEffect marker:BUFF)body.removeEffect(marker);
                Relics.tick(p);
                boolean expected=i==1 || (i==0)==day;
                need(body.hasEffect(BUFF[i])==expected,"wrong "+k+" effect day="+day);
                if(expected){
                    var effect=body.getEffect(BUFF[i]);
                    need(effect!=null && effect.getAmplifier()==0 && effect.getDuration()==(i==1?260:45),"dial lifetime "+k);
                }
                for(int t=0;t<3;t++)if(t!=i)need(!body.hasEffect(BUFF[t]),"unrelated buff "+k);
                need(body.getOffhandItem().is(get(k)),"dial consumed");
                off(ItemStack.EMPTY);body.removeEffect(BUFF[i]);
            }
        }
        context="scroll usage and cooldown";
        for(int i=0;i<2;i++){
            kit();switchTo(2);
            String k=i==0?"dawn_scroll":"vigil_scroll";
            // Use the actual two-item ritual output at the opposite time of day.
            time(i==1);
            hand(products.get(k).copy());
            long before=balance(p);
            useMain();
            need(count(k)==1&&data(p).getInt("aspect")==i+1,"failed to activate "+k);
            need(actor.getCooldowns().isOnCooldown(get(k)),"scroll lacks cooldown");
            p.gameMode.useItem(p,world,main(),MAIN_HAND);
            need(count(k)==1&&count("time_fragment")==0&&balance(p)==before,"scroll replay exploit");
        }
        kit();
        LOG.info("UA_RITE PASS six dial states, both scrolls and cooldowns, overflow product");
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void tick(TickEvent.ServerTickEvent event){
        if(event.phase!=TickEvent.Phase.END || event.getServer()!=server || active!=this)return;
        try{
            need(safe(p,server)&&playing(p)&&role(p)==3&&isActive(p),"temporary world lost isolation");
            need(++ticks<400,"timeout at phase "+phase);
            switch(phase){
                case 0->{
                    if(ticks<3||world.canSeeSky(centre.above())||world.canSeeSky(centre.above(2)))return;
                    covered();phase=1;
                }
                case 1->{
                    if(!world.canSeeSky(centre.above())||!world.canSeeSky(centre.above(2)))return;
                    move(centre.above());job=0;phase=2;
                }
                case 2->{
                    Spec spec=JOBS.get(job);
                    context="unobserved "+spec.product;
                    fill(spec,job);
                    hand(new ItemStack(Items.STICK));denied(centre,"供物未共鸣");
                    focus(spec);denied(centre,"还未在星盘上观测");unseen++;
                    take(job%4);place(job%4,new ItemStack(Items.STICK));
                    focus(spec);denied(centre,"供物未共鸣");
                    reclaim();
                    if(++job==JOBS.size()){job=0;phase=3;}
                }
                case 3->{signs();kit();physical();phase=4;}
                case 4->{
                    Spec spec=JOBS.get(job);
                    success(spec,false,job);
                    success(spec,true,job+1);
                    LOG.info("UA_RITE PASS {}/20 {} x{} paid {}/{} s",job+1,spec.product,spec.count,spec.price(false),spec.price(true));
                    if(++job==JOBS.size())phase=5;
                }
                case 5->{
                    overflow();checksForProducts();
                    need(awards==3&&base==20&&discount==20&&perms==480&&unseen==20&&extras==3,"coverage");
                    finish(null);
                }
                default->throw new IllegalStateException("phase "+phase);
            }
        }catch(Throwable t){finish(t);}
    }
    private void cleanup(){
        if(!safe(p,server))return;
        for(MobEffect e:BUFF)body.removeEffect(e);
        for(String id:List.of("dawn_scroll","vigil_scroll"))actor.getCooldowns().removeCooldown(get(id));
        for(ItemEntity e:loose())((Entity)e).discard();
        p.teleportTo(level,oldX,oldY,oldZ,oldYaw,oldPitch);
        entity.fallDistance=0;
        for(BlockPos pos:original.keySet()){
            if(world.getBlockEntity(pos) instanceof Pedestal be&&!be.stack().isEmpty())be.put(p,ItemStack.EMPTY);
        }
        for(var e:original.entrySet())world.setBlock(e.getKey(),e.getValue(),Block.UPDATE_ALL);
        inv.clearContent();inv.load(oldInventory);inv.selected=oldSlot;
        actor.getPersistentData().put(TimeLedger.KEY,oldLedger.copy());
        level.setDayTime(oldTime);world.updateSkyBrightness();
        actor.inventoryMenu.broadcastChanges();
        need(inv.save(new ListTag()).equals(oldInventory),"inventory restore failed");
        need(data(p).equals(oldLedger),"ledger restore failed");
        for(BlockPos pos:original.keySet())need(world.getBlockState(pos).equals(original.get(pos)),"fixture restore failed "+pos);
    }
    private void finish(Throwable error){
        active=null;
        try{MinecraftForge.EVENT_BUS.unregister(this);}catch(Throwable t){if(error==null)error=t;}
        try{cleanup();}catch(Throwable t){if(error==null)error=t;else error.addSuppressed(t);}
        success=error==null;
        summary="UA_RITE "+(success?"PASS":"FAIL "+context)+" stars="+awards+"/3 standard="+base+"/20 tuned="+discount+
                "/20 unseen="+unseen+"/20 denied="+denials+" permutations="+perms+" drops="+extras+" altitude95_96="+lowSky+
                " checks="+checks+" ticks="+ticks;
        if(success)LOG.info(summary);else LOG.error(summary,error);
        done=true;
    }
}
