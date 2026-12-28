package cn.mukai.utprobe;

import cn.mukai.underneathtime.Story;
import cn.mukai.underneathtime.Transit;
import cn.mukai.underneathtime.heritage.Heritage;
import cn.mukai.underneathtime.magic.Chronarch;
import cn.mukai.underneathtime.magic.Eclipses;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static cn.mukai.underneathtime.TimeLedger.*;
import static cn.mukai.underneathtime.UnderneathTime.item;
import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;

/**
 * Ephemeral, single-owner production QA. Never put this test mod in a distribution.
 * After the survivor has signed and arrived, call run(p) once on the server thread.
 * Poll shot from the render thread (11 red, 22 blue, 33 gold). Do not steer the player.
 * Only the test player's kit, position and health are assisted. Every fight uses a real
 * key, server cooldown, active AI, ordinary charged sword attacks and the actual travel API.
 * No boss setters, direct summons, kill commands, forced story flags, grants or time skips.
 */
public final class TrialCheck {
    private static final Logger LOG=LogUtils.getLogger();
    private static final int[] X={13,-134,543}, Z={364,189,271}, HP={96,190,360};
    private static final int[] PRIZE={25200,48600,86400}, FARE={21600,43200};
    private static final String[] LOOT={"chrono_ingot","star_core","midnight"};
    private static final String[] DROP={"time_diamond","void_pearl","star_core"};
    private static final String[] TELLS={"red","blue","gold"};
    private static final int TIMEOUT=4150;
    public static volatile int boss, phase, shot;
    public static volatile boolean done, success;
    public static volatile String summary="";
    private static TrialCheck active;

    private enum Step { CITY, ROOF, FIELD, TRACK, FIGHT, CLEAR }
    private Step step=Step.CITY;
    private final MinecraftServer server;
    private final ServerPlayer player;
    private final Map<EquipmentSlot,ItemStack> saved=new EnumMap<>(EquipmentSlot.class);
    private final Map<BlockPos,Block> tiles=new HashMap<>();
    private final ItemStack blade=new ItemStack(Items.NETHERITE_SWORD);
    private final ItemStack key=new ItemStack(item("rift_key"));
    // The timed telegraphs are not serialized. Observe read-only fields on our own mod class.
    private final Field warning=readField("warning"), pattern=readField("pattern");
    private final Field mark=readField("mark"), axis=readField("axis");
    private int city, age, elapsed, ticks, kills, routes, heals, melee, magic, damageEvents;
    private int lastPhase, phaseMask, seenAttacks, patternMask, lastHit, swings, hits, keyStart;
    private int cue=-1, cuePhase, cueStart, magicAtCue;
    private boolean repeat, duplicateChecked, roof, onKit, aimed, environmentalChecked;
    private BlockPos centre, start;
    // Keep inherited call sites on the vanilla owner for the production Mojang -> SRG remapper.
    private LivingEntity foe;
    private long openingBalance;
    private float maxStrike;

    private TrialCheck(ServerPlayer p) {
        player=p;
        server=p.serverLevel().getServer();
        blade.enchant(Enchantments.SHARPNESS,5);
    }
    private static Field readField(String name) {
        try {
            var f=Chronarch.class.getDeclaredField(name);
            require(f.trySetAccessible(),"Cannot observe Chronarch."+name);
            return f;
        } catch (ReflectiveOperationException e) { throw new IllegalStateException("UAT "+name,e); }
    }
    private static void require(boolean ok,String what) {
        if(!ok) throw new IllegalStateException("UAT "+what);
    }
    private static boolean safe(MinecraftServer s,ServerPlayer p) {
        if(!Boolean.getBoolean("ua.enabled") || s==null || !s.isSameThread()
                || !s.isSingleplayer() || s.isPublished() || !s.isSingleplayerOwner(p.getGameProfile())
                || s.getPlayerList().getPlayerCount()!=1 || s.getPlayerList().getPlayer(p.getUUID())!=p) return false;
        String name=s.getWorldData().getLevelName();
        var dir=s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
        return name.startsWith("Audit-") && dir!=null && dir.toString().startsWith("Audit-");
    }
    public static void run(ServerPlayer p) {
        if(active!=null || p==null || !Boolean.getBoolean("ua.enabled")) return;
        var s=p.serverLevel().getServer();
        if(!safe(s,p)) {
            summary="UAT skipped outside a private disposable Audit-* world";
            LOG.warn(summary);
            success=false; done=true;
            return;
        }
        done=false; success=false; shot=boss=phase=0;
        try {
            require(playing(p) && role(p)==1 && isActive(p) && Transit.which(p)==1,"Sign as a survivor in city 1 first");
            require(data(p).getInt("protection")>300 && data(p).getInt("pass")==0,"Fresh protection without a pass required");
            require(!Story.has(data(p),"echo") && !Story.has(data(p),"umbra") && !Story.has(data(p),"abyss"),
                    "Use an unplayed instance");
            require(!p.hasEffect(MobEffects.DAMAGE_BOOST) && !p.hasEffect(MobEffects.DAMAGE_RESISTANCE),
                    "Test kit cannot replace existing potion effects");
            require(p.serverLevel().getDifficulty()!=Difficulty.PEACEFUL,"At least easy difficulty required");
            var session=new TrialCheck(p);
            MinecraftForge.EVENT_BUS.register(session);
            active=session;
            summary="UAT started";
            LOG.info("UAT start world={} tick={} difficulty={} health={} protection={}",
                    s.getWorldData().getLevelName(),s.getTickCount(),p.serverLevel().getDifficulty(),p.getHealth(),data(p).getInt("protection"));
        } catch (RuntimeException t) {
            summary="UAT FAIL preparation "+t.getMessage();
            LOG.error(summary,t);
            done=true;
        }
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void tick(TickEvent.ServerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END || e.getServer()!=server || active!=this) return;
        try {
            require(safe(server,player),"Lost isolated owner session");
            require(++ticks<TIMEOUT,"Timeout at "+step+" boss="+boss+" age="+age);
            require(playing(player) && role(player)==1 && isActive(player),"Lost living survivor");
            require(data(player).getInt("protection")>0 && data(player).getInt("pass")==0,"Protection or pass changed");
            elapsed++;
            if(onKit && player.getHealth()<player.getMaxHealth()*.8f) {
                player.heal(player.getMaxHealth());
                heals++;
            }
            switch(step) {
                case CITY -> arrival();
                case ROOF -> roofTest();
                case FIELD -> summon();
                case TRACK -> track();
                case FIGHT -> duel();
                case CLEAR -> next();
            }
        } catch(Throwable error) {
            LOG.error("UAT FAIL step="+step+" city="+(city+1)+" repeat="+repeat+" ticks="+ticks+
                    " age="+age+" pos="+player.blockPosition(),error);
            finish(false,error.toString());
        }
    }
    @SubscribeEvent
    public void stop(ServerStoppingEvent e) {
        if(active==this && e.getServer()==server) finish(false,"Server stopped before trial end");
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void hit(LivingAttackEvent e) {
        if(active!=this || foe==null || e.getEntity()!=player || e.getSource().getEntity()!=foe) return;
        if(e.getSource().is(DamageTypes.INDIRECT_MAGIC)) magic++;
        else melee++;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void damaged(LivingDamageEvent e) {
        if(active==this && foe!=null && e.getEntity()==player && e.getSource().getEntity()==foe && e.getAmount()>0) damageEvents++;
    }

    private ServerLevel level() { return player.serverLevel(); }
    private void go(Step state) { step=state; elapsed=0; }
    private void equip() {
        for(var slot:EquipmentSlot.values()) saved.put(slot,player.getItemBySlot(slot).copy());
        onKit=true;
        player.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.NETHERITE_HELMET));
        player.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.NETHERITE_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.NETHERITE_LEGGINGS));
        player.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.NETHERITE_BOOTS));
        // No invulnerability. LivingAttack and LivingDamage still have to fire.
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,TIMEOUT+200,2,false,false,false));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,TIMEOUT+200,2,false,false,false));
        openingBalance=balance(player);
        LOG.info("UAT fixtures netherite, sharpness V, strength III, resistance III and assisted healing. Initial seconds={}",openingBalance);
    }
    private void arrival() {
        if(elapsed<30 || player.isChangingDimension() || !player.onGround() || player.getCooldowns().isOnCooldown(key.getItem())) {
            require(elapsed<260,"City arrival timeout");return;
        }
        int world=city+1;
        var d=data(player);
        require(Transit.which(player)==world && d.getInt("highest")==world && Story.has(d,"city"+world),"City flag "+world);
        require(Math.hypot(player.getBlockX()-X[city],player.getBlockZ()-Z[city])<10,"Not at city landing "+world);
        if(!onKit) equip();
        if(world<3) {
            int route=world+1;
            long before=balance(player);
            String lock=Transit.lock(d,route);
            require(!lock.isBlank() && !Transit.travel(player,route),"Crossed before first victory "+world);
            require(d.getString("notice").contains(lock) && balance(player)==before && Transit.which(player)==world,
                    "Locked transit did not preserve origin and funds");
            LOG.info("UAT blocked travel {} -> {} reason={} debit=0",world,route,lock);
        }
        hands(city);
        denied("city","112","城外");
        makeArena();
        roof=true;
        for(int x=-1;x<=1;x++) for(int z=-1;z<=1;z++) place(start.offset(x,4,z),Blocks.DEEPSLATE_TILES);
        face(Vec3.atBottomCenterOf(start),Vec3.atBottomCenterOf(start.east(6)).add(0,1,0));
        go(Step.ROOF);
    }

    // A flat sky platform in two-by-two chunks, in empty air well outside each protected city.
    private void makeArena() {
        tiles.clear();
        int ax=Math.round((X[city]-144)/16f)*16, az=Math.round(Z[city]/16f)*16;
        int y=141;
        for(int x=-15;x<=15;x++) for(int z=-15;z<=15;z++) if(x*x+z*z<=225)
            y=Math.max(y,level().getHeight(Heightmap.Types.WORLD_SURFACE,ax+x,az+z)+5);
        require(y<level().getMaxBuildHeight()-10 && Math.hypot(ax-X[city],az-Z[city])>130,"Unsafe test site");
        centre=new BlockPos(ax,y+1,az);start=centre.west(3);
        Block accent=new Block[]{Blocks.WAXED_OXIDIZED_CUT_COPPER,Blocks.AMETHYST_BLOCK,Blocks.WAXED_CUT_COPPER}[city];
        Block lamp=city==2?Blocks.SHROOMLIGHT:Blocks.SEA_LANTERN;
        for(int x=-15;x<=15;x++) for(int z=-15;z<=15;z++) {
            double r=Math.hypot(x,z);
            if(r>15) continue;
            int u=Math.min(Math.abs(x),Math.abs(z));
            boolean hand=u==0 || Math.abs(x)==Math.abs(z);
            Block b=Blocks.POLISHED_DEEPSLATE;
            if(r>14.1 || r<1) b=Blocks.CHISELED_DEEPSLATE;
            else if(hand && r>5.5 && r<13.6) b=r>12?lamp:accent;
            else if(Math.abs(r-5.5)<.36 || Math.abs(r-12)<.47) b=accent;
            else if(r>12 || u==1 || (x+z)%5==0) b=Blocks.DEEPSLATE_TILES;
            place(centre.offset(x,-1,z),b);
            if(hand && r>=14 && r<14.5) {
                place(centre.offset(x,0,z),Blocks.POLISHED_BLACKSTONE_BRICKS);
                place(centre.offset(x,1,z),accent);
                place(centre.offset(x,2,z),lamp);
                place(centre.offset(x,3,z),Blocks.DEEPSLATE_TILES);
            }
        }
        LOG.info("UAT arena world={} centre={} blocks={}",city+1,centre.toShortString(),tiles.size());
    }
    private void place(BlockPos at,Block b) {
        require(!Heritage.protectedAt(level(),at) && level().getBlockState(at).isAir(),"Occupied site "+at);
        require(level().setBlock(at,b.defaultBlockState(),3),"Failed to place "+at);
        tiles.put(at,b);
    }
    private void roofTest() {
        if(elapsed<20 || !player.onGround() || level().canSeeSky(player.blockPosition().above())) {
            require(elapsed<135,"Roof/teleport did not settle");return;
        }
        require(start.equals(player.blockPosition()),"Missing temporary landing");
        hands((city+1)%3);
        denied("wrong seal","副手");
        hands(city);
        denied("under roof","露天");
        clearRoof();
        go(Step.FIELD);
    }
    private void clearRoof() {
        if(!roof) return;
        for(int x=-1;x<=1;x++) for(int z=-1;z<=1;z++) {
            BlockPos at=start.offset(x,4,z);
            Block owned=tiles.remove(at);
            if(owned==Blocks.DEEPSLATE_TILES && level().getBlockState(at).is(owned)) level().removeBlock(at,false);
        }
        roof=false;
    }

    private List<Chronarch> nearby() {
        return level().getEntitiesOfClass(Chronarch.class,player.getBoundingBox().inflate(96));
    }
    private void hands(int stage) {
        player.setItemInHand(MAIN_HAND,key);
        player.setItemInHand(OFF_HAND,new ItemStack(item(Eclipses.SEALS[stage]),2));
    }
    private void use() {
        require(player.getMainHandItem().is(key.getItem()),"Actual key required");
        player.gameMode.useItem(player,level(),player.getMainHandItem(),MAIN_HAND);
        require(player.getMainHandItem().is(key.getItem()) && player.getMainHandItem().getCount()==1,"Key consumed");
    }
    private void denied(String what,String... reasons) {
        int n=nearby().size(), last=data(player).getInt("noticeId");
        long funds=balance(player);
        var seal=player.getOffhandItem().copy();
        use();
        String why=data(player).getString("notice");
        require(nearby().size()==n && ItemStack.matches(seal,player.getOffhandItem()) && funds==balance(player),
                what+" changed arena, seal or funds");
        require(!player.getCooldowns().isOnCooldown(key.getItem()) && data(player).getInt("noticeId")>last
                && List.of(reasons).stream().anyMatch(why::contains),"Wrong refusal for "+what+" = "+why);
        LOG.info("UAT refusal {} world={} message={}",what,city+1,why);
    }
    private boolean activeChunks() {
        // The level may already accept blocks while its entity sections are still hidden.
        for(int x=-10;x<=10;x+=20) for(int z=-10;z<=10;z+=20) {
            BlockPos pos=centre.offset(x,0,z);
            if(!level().isPositionEntityTicking(pos) || !level().areEntitiesLoaded(ChunkPos.asLong(pos))) return false;
        }
        return true;
    }
    private void summon() {
        if(elapsed<12 || !player.onGround() || !level().canSeeSky(player.blockPosition().above())
                || player.getCooldowns().isOnCooldown(key.getItem()) || !activeChunks()) {
            require(elapsed<380,"Arena readiness timeout");return;
        }
        require(start.equals(player.blockPosition()) && nearby().isEmpty(),"Bad origin or lingering boss");
        require(Story.has(data(player),Eclipses.FLAGS[city])==repeat,"Unexpected trial flags");
        hands(city);
        keyStart=player.tickCount;
        use();
        require(player.getOffhandItem().getCount()==1 && player.getCooldowns().isOnCooldown(key.getItem()),
                "Summon rejected: "+data(player).getString("notice"));
        go(Step.TRACK);
        track();
    }
    private void track() {
        var all=nearby();
        if(all.isEmpty() && elapsed<100) return;
        require(all.size()==1,"Summon failed: "+data(player).getString("notice"));
        Chronarch encounter=all.get(0);
        foe=encounter;
        require(encounter.form()==city && foe.getMaxHealth()==HP[city] && foe.getHealth()==HP[city],
                "Unexpected form/HP "+encounter.form()+"/"+foe.getMaxHealth());
        require(foe.getName().getString().contains(Eclipses.NAMES[city]) && foe.getPersistentData().getBoolean("utTrial"),
                "Trial metadata");
        require(foe.blockPosition().equals(start.east(6)),"Unsafe summoned position "+foe.blockPosition());
        var nbt=read();
        require(nbt.getUUID("UTOwner").equals(player.getUUID()) && nbt.getInt("UTForm")==city
                && BlockPos.of(nbt.getLong("UTCenter")).equals(foe.blockPosition()),"Owner/home mismatch");
        require(player.getOffhandItem().getCount()==1 && player.getCooldowns().isOnCooldown(key.getItem()),
                "Expected one seal consumed plus cooldown");
        int last=data(player).getInt("noticeId");
        use();
        require(nearby().size()==1 && player.getOffhandItem().getCount()==1 && data(player).getInt("noticeId")==last,
                "Cooldown accepted another use");
        player.setItemInHand(MAIN_HAND,blade);
        // Negative probes only. All actual HP loss, including the kill, must come from Player.attack().
        require(!foe.hurt(player.damageSources().playerAttack(player),8) && foe.getHealth()==HP[city],"No spawn immunity");
        age=phaseMask=seenAttacks=patternMask=swings=hits=0;
        lastPhase=cue=-1;lastHit=-100;
        duplicateChecked=environmentalChecked=false;
        maxStrike=0;
        boss=city+1; phase=1; shot=0;
        LOG.info("UAT spawn {} repeat={} hp={} pos={} sealDelta=-1 cooldown=true immunity=true",
                Eclipses.NAMES[city],repeat,foe.getHealth(),foe.blockPosition());
        go(Step.FIGHT);
    }
    private CompoundTag read() {
        var tag=new CompoundTag();
        foe.saveWithoutId(tag);
        return tag;
    }
    private Vec3 middle() { return Vec3.atBottomCenterOf(centre); }
    private static Vec3 flat(Vec3 v) {
        var out=v.multiply(1,0,1);
        return out.lengthSqr()>.0001?out.normalize():new Vec3(-1,0,0);
    }
    private static Vec3 side(Vec3 v) { return new Vec3(-v.z,0,v.x); }
    private void face(Vec3 pos,Vec3 focus) {
        var to=focus.subtract(pos).subtract(0,player.getEyeHeight(),0);
        float yaw=(float)Math.toDegrees(Math.atan2(to.z,to.x))-90;
        float pitch=(float)-Math.toDegrees(Math.atan2(to.y,to.horizontalDistance()));
        player.teleportTo(level(),pos.x,pos.y+.025,pos.z,yaw,pitch);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance=0;
    }
    private void move(Vec3 spot,Vec3 focus) {
        double d=spot.subtract(middle()).horizontalDistance();
        require(d<13.7,"Shot outside the practice floor "+d);
        face(new Vec3(spot.x,centre.getY(),spot.z),focus);
    }

    private void beginCue(int left,int current) throws ReflectiveOperationException {
        cue=pattern.getInt(foe);
        cueStart=age;cuePhase=current;magicAtCue=magic;aimed=false;
        require(cue>=0 && cue<=(city==0?1:2) && left==48-current*5,"Bad telegraph "+cue+"/"+left);
        var point=(Vec3)mark.get(foe);
        var line=flat((Vec3)axis.get(foe));
        var inward=flat(middle().subtract(point));
        Vec3 camera=point.add(inward.scale(cue==1?10.6:8.2));
        if(cue==2) {
            // View from outside the lethal strip; look along the rails, back to the caster.
            var along=point.add(line.scale(8));
            var offset=side(line).scale(3.5);
            Vec3 a=along.add(offset),b=along.subtract(offset);
            camera=a.distanceToSqr(middle())<b.distanceToSqr(middle())?a:b;
            if(camera.subtract(middle()).horizontalDistance()>12.8) camera=point.add(inward.scale(9));
        }
        move(camera,foe.position().add(0,.2,0));
        LOG.info("UAT warning boss={} phase={} skill={} ticks={} age={}",city+1,current+1,TELLS[cue],left,age);
    }
    private void respond() throws ReflectiveOperationException {
        var point=(Vec3)mark.get(foe);
        var line=flat((Vec3)axis.get(foe));
        Vec3 safe;
        if(cue==0) {
            // Deliberately step into the first ring. Stand far enough from melee to observe its own damage.
            Vec3 away=flat(point.subtract(foe.position()));
            safe=point.add(away.scale(2.6+city*.34));
            if(safe.subtract(middle()).horizontalDistance()>12) safe=point.add(flat(middle().subtract(point)).scale(2.65));
        } else if(cue==1) {
            safe=point.add(flat(middle().subtract(point)).scale(4.1));
        } else {
            var shift=side(line).scale(3.8);
            Vec3 a=point.add(shift),b=point.subtract(shift);
            safe=a.distanceToSqr(middle())<b.distanceToSqr(middle())?a:b;
        }
        move(safe,foe.position().add(0,1,0));
        aimed=true;
    }
    private void cueEnded() {
        shot=0;
        int count=magic-magicAtCue;
        require(aimed && age-cueStart==48-5*cuePhase,"Warning timing drift "+(age-cueStart));
        require((cue==0 && count>0) || (cue!=0 && count==0),
                TELLS[cue]+" unexpected magic attempts "+count);
        if(cue==0) require(player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"Red hit missed slowness");
        patternMask|=1<<cue;
        seenAttacks|=1<<cuePhase;
        LOG.info("UAT resolve boss={} phase={} skill={} result={} magic={} elapsed={}",
                city+1,cuePhase+1,TELLS[cue],cue==0?"hit":"dodged",count,age-cueStart);
        cue=-1;
        move(middle(),foe.position().add(0,1,0));
    }

    private void duel() throws ReflectiveOperationException {
        require(foe!=null && foe.isAlive() && foe.level()==level(),"Unexpected death or despawn");
        require(elapsed<1100 && player.getY()>centre.getY()-2,"Timed out or left the platform");
        var d=read();
        int current=d.getInt("UTPhase");
        age=d.getInt("UTAge");
        if(current!=lastPhase) {
            require(current==lastPhase+1 && current<=2,"Missing phase "+current);
            float fraction=foe.getHealth()/foe.getMaxHealth();
            require(current==(fraction<.28f?2:fraction<.65f?1:0),"Phase threshold not applied");
            if(current>0) require(foe.hasEffect(MobEffects.DAMAGE_RESISTANCE) && foe.hasEffect(MobEffects.MOVEMENT_SPEED),
                    "No transition effects");
            phaseMask|=1<<current;
            lastPhase=current;
            phase=current+1;
            LOG.info("UAT phase boss={} repeat={} phase={} age={} hp={}",city+1,repeat,phase,age,foe.getHealth());
        }
        if(age>20 && !environmentalChecked) {
            float hp=foe.getHealth();
            require(!foe.hurt(player.damageSources().fall(),9) && hp==foe.getHealth(),"Unexpected fall damage");
            environmentalChecked=true;
        }
        if(!repeat && !duplicateChecked && !player.getCooldowns().isOnCooldown(key.getItem())) {
            // The key ticks on the player. A newly generated chunk can start ticking its mobs later.
            int playerTicks=player.tickCount-keyStart;
            require(playerTicks==200,"Unexpected key cooldown "+playerTicks);
            LOG.info("UAT cooldown playerTicks={} serverTicks={} mobAI={}",playerTicks,elapsed,age);
            player.setItemInHand(MAIN_HAND,key);
            denied("near live guardian","已有裂隙");
            player.setItemInHand(MAIN_HAND,blade);
            duplicateChecked=true;
        }
        if(!repeat) {
            int left=warning.getInt(foe);
            if(left>0) {
                if(cue<0) beginCue(left,current);
                if(age-cueStart>=9 && left>=10) shot=(city+1)*10+cue+1;
                else shot=0;
                if(left<=7 && !aimed) respond();
                return;
            }
            if(cue>=0) {cueEnded();return;}
        }
        if(player.position().subtract(middle()).horizontalDistance()>4.8) {
            move(middle(),foe.position().add(0,1,0));
            return;
        }
        if(age<22 || age-lastHit<13 || !player.onGround() || !foe.onGround() ||
                player.getAttackStrengthScale(.5f)<.995f || player.distanceToSqr(foe)>8.95 || !player.hasLineOfSight(foe)) return;
        if(!repeat) {
            // Leave headroom for the 18% hit cap. Every phase must resolve a full attack before the next one.
            float hp=foe.getHealth()/foe.getMaxHealth();
            if((seenAttacks & 1<<current)==0 && hp<new float[]{.85f,.48f,1.1f}[current]) return;
            if(current==2 && (patternMask!=(city==0?3:7) || !duplicateChecked)) return;
        }
        swing();
    }

    private int count(String id) { return player.getInventory().countItem(item(id)); }
    private int worldLoot() {
        Item prize=item(DROP[city]);
        int n=count(DROP[city]);
        for(var found:level().getEntitiesOfClass(ItemEntity.class,new AABB(centre).inflate(21)))
            if(found.isAlive() && found.getItem().is(prize)) n+=found.getItem().getCount();
        return n;
    }
    private void swing() {
        require(player.getMainHandItem().is(Items.NETHERITE_SWORD),"Lost test blade");
        long before=balance(player);
        int oldPrize=count(LOOT[city]), oldPay=count("time_fragment"), oldDrop=worldLoot();
        float hp=foe.getHealth();
        player.attack(foe);
        player.swing(InteractionHand.MAIN_HAND,true);
        lastHit=age;swings++;
        float delta=hp-foe.getHealth();
        require(delta>=0 && delta<=HP[city]*.18f+.01f,"Damage cap exceeded "+delta);
        if(delta>0) {hits++;maxStrike=Math.max(maxStrike,delta);}
        if(foe.isAlive()) {
            require(balance(player)==before && Story.has(data(player),Eclipses.FLAGS[city])==repeat,"Premature payout");
            return;
        }
        require(foe.isDeadOrDying() && foe.distanceToSqr(player)<=48*48 && player.isAlive(),"Invalid death location");
        require(phaseMask==7 && hits>=6 && environmentalChecked,"Phase, cap or immunity checks incomplete");
        if(!repeat) require(seenAttacks==7 && patternMask==(city==0?3:7) && duplicateChecked,"Missing warning or duplicate check");
        int prize=count(LOOT[city])-oldPrize, fragments=count("time_fragment")-oldPay, drop=worldLoot()-oldDrop;
        long credit=balance(player)-before;
        LOG.info("UAT kill boss={} repeat={} age={} hits={}/{} maxDelta={} seconds={} {}={} fragments={} {}={} phases={} skills={}",
                city+1,repeat,age,hits,swings,maxStrike,credit,LOOT[city],prize,fragments,DROP[city],drop,phaseMask,patternMask);
        require(Story.has(data(player),Eclipses.FLAGS[city]) && credit==(repeat?0:PRIZE[city]),"Victory time/flag");
        require(prize==(repeat?0:city==0?2:1) && fragments==(repeat?(city+1)*4:0),"Wrong initial/repeat inventory payout");
        require(drop==1,"Wrong ground drop "+drop);
        if(city<2) require(Transit.lock(data(player),city+2).isBlank(),"Destination remained locked");
        kills++;
        shot=0;
        go(Step.CLEAR);
    }

    private void next() {
        if(elapsed<28 || !nearby().isEmpty()) {
            require(elapsed<180,"Uncleared guardian");return;
        }
        for(var entry:tiles.entrySet()) require(level().getBlockState(entry.getKey()).is(entry.getValue()),
                "Arena tile changed "+entry.getKey());
        foe=null;phase=boss=0;
        if(!repeat) {
            repeat=true;
            face(Vec3.atBottomCenterOf(start),Vec3.atBottomCenterOf(start.east(6)).add(0,1,0));
            go(Step.FIELD);
            return;
        }
        if(city==2) {
            long net=balance(player)-openingBalance;
            require(kills==6 && routes==2 && net==95400 && melee>0 && magic>=3 && damageEvents>0,
                    "Incomplete totals "+kills+"/"+routes+" net="+net+" melee="+melee+" magic="+magic+" damage="+damageEvents);
            finish(true,"All first clears and repeat fights validated");
            return;
        }
        int route=city+2;
        long before=balance(player), amount=Transit.price(player,route);
        var previous=level().dimension().location();
        require(amount==FARE[city] && before>amount,"Bad or unaffordable gate fare "+amount);
        require(Transit.travel(player,route) && Transit.which(player)==route,"Paid travel to "+route+" failed");
        require(before-balance(player)==amount && data(player).getString("lastDim").equals(previous.toString()),
                "Travel debit or return anchor mismatch");
        LOG.info("UAT travel {} -> {} paid={} balance={} return={}",city+1,route,amount,balance(player),previous);
        routes++;city++;repeat=false;
        go(Step.CITY);
    }
    private void finish(boolean passed,String message) {
        if(active!=this) return;
        active=null;
        shot=boss=phase=0;
        MinecraftForge.EVENT_BUS.unregister(this);
        try {
            if(onKit && safe(server,player) && player.isAlive()) {
                clearRoof();
                saved.forEach(player::setItemSlot);
                player.removeEffect(MobEffects.DAMAGE_RESISTANCE);
                player.removeEffect(MobEffects.DAMAGE_BOOST);
            }
        } catch(Throwable cleanup) {
            passed=false;
            LOG.error("UAT fixture cleanup failed",cleanup);
        }
        summary="UAT "+(passed?"PASS":"FAIL")+" kills="+kills+" routes="+routes+" ticks="+ticks+
                " melee="+melee+" magic="+magic+" damageEvents="+damageEvents+" assistedHeals="+heals+" "+message;
        if(passed) LOG.info(summary);else LOG.error(summary);
        success=passed;
        done=true;
    }
}
