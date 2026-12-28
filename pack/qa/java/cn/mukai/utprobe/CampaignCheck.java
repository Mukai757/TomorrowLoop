package cn.mukai.utprobe;

import cn.mukai.underneathtime.Market;
import cn.mukai.underneathtime.Registry;
import cn.mukai.underneathtime.Story;
import cn.mukai.underneathtime.Transit;
import cn.mukai.underneathtime.gear.Gear;
import cn.mukai.underneathtime.heritage.Heritage;
import cn.mukai.underneathtime.industry.*;
import cn.mukai.underneathtime.magic.*;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.crafting.IShapedRecipe;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.items.IItemHandler;
import org.slf4j.Logger;

import java.util.*;

import static cn.mukai.underneathtime.TimeLedger.*;
import static cn.mukai.underneathtime.UnderneathTime.id;
import static cn.mukai.underneathtime.UnderneathTime.item;
import static cn.mukai.underneathtime.industry.Kind.*;
import static net.minecraft.world.InteractionHand.MAIN_HAND;
import static net.minecraft.world.InteractionHand.OFF_HAND;
import static net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;

/**
 * Non-shipping campaign QA. Invoke run once on the integrated server thread, before signing.
 * All 61 awards have to arrive via the ordinary one-second survival tick, in order.
 * The harness supplies workshop sites, grid inputs, FE, fluid, daylight and safe travel
 * to vanilla dimensions. It archives spare stacks between steps to keep the pack clear.
 * Real keys and seals summon the bosses. Repeated assisted damage uses a player source.
 * No direct story calls other than checking flags and selecting the ending. No grants,
 * ledger writes, advancement awards, machine ticks, progress setters or free time.
 */
public final class CampaignCheck {
    private static final Logger LOG=LogUtils.getLogger();
    private static final int[] CITY_X={13,-134,543}, CITY_Z={364,189,271};
    private static final int[] PRIZE={25200,48600,86400};
    private static final int LENGTH=61, BUDGET=7400;
    public static volatile boolean done,success;
    public static volatile String summary="";
    public static volatile int completed;
    private static CampaignCheck active;

    private final ServerPlayer p;
    private final MinecraftServer server;
    private final List<ItemStack> archive=new ArrayList<>();
    private final Set<String> reached=new LinkedHashSet<>();
    private final Map<Kind,BlockEntity> installed=new EnumMap<>(Kind.class);
    private BlockPos base;
    private int workshop, ticks, since, settle, index, itemBefore, crafted, calibrated, rites, routes;
    private int trips, kills, hits, batches, failedBatches, plants, summoned, equipped;
    private boolean signed, issued, banked, socketed;
    private long balanceBefore, rewards, fares, cost, winnings;
    private String action="startup";
    private LivingEntity foe;
    private Plans.Plan pending;

    private CampaignCheck(ServerPlayer player) {
        p=player;
        server=p.serverLevel().getServer();
    }
    private static void require(boolean ok,String why) {
        if(!ok) throw new IllegalStateException("UAC "+why);
    }
    private static boolean isolated(ServerPlayer p,MinecraftServer s) {
        if(!Boolean.getBoolean("ua.enabled") || s==null || p==null || !s.isSameThread()
                || !s.isSingleplayer() || s.isPublished() || !s.isSingleplayerOwner(p.getGameProfile())
                || s.getPlayerList().getPlayerCount()!=1 || s.getPlayerList().getPlayer(p.getUUID())!=p
                || p.serverLevel().getServer()!=s) return false;
        var folder=s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
        return folder!=null && folder.toString().startsWith("Audit-") && s.getWorldData().getLevelName().startsWith("Audit-");
    }
    public static void run(ServerPlayer player) {
        if(active!=null) return;
        done=false;success=false;completed=0;
        if(player==null || !isolated(player,player.serverLevel().getServer()) || !playing(player)
                || player.serverLevel().dimension()!=Level.OVERWORLD || role(player)!=0) {
            summary="UAC skipped outside a fresh unsigned survival owner in a private Audit-* overworld";
            LOG.warn(summary);done=true;return;
        }
        var test=new CampaignCheck(player);
        try {
            test.preflight();
            MinecraftForge.EVENT_BUS.register(test);
            active=test;
            summary="UAC ready";
            LOG.info("UAC starting {} steps. Supplied ingredients, test platforms, FE/mB, vanilla dimension transfers, assisted boss damage. No bypassed awards.",
                    Story.STEPS.size());
        } catch(Throwable e) {test.finish(e);}
    }
    private void preflight() {
        require(level().getDifficulty()!=Difficulty.PEACEFUL,"Non-peaceful survival required");
        require(Story.STEPS.size()==LENGTH && step()==0 && data(p).getInt("ending")==0 && balance(p)==0,"Fresh chronicle required");
        var flags=new HashSet<String>();
        for(var node:Story.STEPS) {
            require(flags.add(node.flag()) && !flag(node.flag()) && !earned(node.flag()),"Pre-existing or duplicate "+node.flag());
            require(item(node.icon())!=Items.AIR && item(node.item())!=Items.AIR && node.count()>0,"Missing icon or reward "+node.flag());
        }
        require(!p.hasEffect(MobEffects.DAMAGE_RESISTANCE),"Unexpected initial effects");
    }
    private boolean earned(String key) {
        var adv=server.getAdvancements().getAdvancement(id("story/"+key));
        require(adv!=null && adv.getCriteria().containsKey("sealed"),"Missing story advancement "+key);
        return p.getAdvancements().getOrStartProgress(adv).isDone();
    }
    private ServerLevel level(){return p.serverLevel();}
    private int step(){return data(p).getInt("step");}
    private boolean flag(String key){return Story.has(data(p),key);}
    private String current(){return index<LENGTH?Story.STEPS.get(index).flag():"finished";}
    private int count(String key){return p.getInventory().countItem(item(key));}
    private void checkpoint() {
        balanceBefore=balance(p);
        itemBefore=count(Story.STEPS.get(index).item());
    }
    private void acknowledge() {
        var node=Story.STEPS.get(index);
        require(step()==index+1 && issued && pending==null && foe==null,"Unexpected step "+step()+" during "+action);
        require(flag(node.flag()) && earned(node.flag()) && reached.add(node.flag()),"Flag/advancement mismatch "+node.flag());
        long delta=balance(p)-balanceBefore;
        int gained=count(node.item())-itemBefore;
        require(delta==node.credit(),"Credit "+node.flag()+" actual="+delta+" expected="+node.credit());
        require(gained>=node.count(),"Reward "+node.item()+" actual="+gained+" expected="+node.count());
        if(node.flag().equals("first_drop")) require(mb(SECOND_PRODUCER)>0,"First collector was empty");
        if(node.flag().equals("first_flux")) require(fe(SPACE_PRODUCER_0)>0,"First engine was empty");
        rewards+=delta;
        LOG.info("UAC step {}/{} {} action={} seconds={} item={}x{} age={} t={} balance={}",
                index+1,LENGTH,node.flag(),action,delta,node.item(),gained,ticks-since,ticks,balance(p));
        completed=++index;
        issued=false;
        since=ticks;
        if(index<LENGTH) stow();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void tick(TickEvent.ServerTickEvent event) {
        if(active!=this || event.getServer()!=server || event.phase!=TickEvent.Phase.END) return;
        try {
            require(isolated(p,server) && playing(p),"Lost isolated survival owner");
            require(++ticks<BUDGET && ticks-since<2400,"Campaign timeout");
            if(!signed) {
                if(ticks<15 || p.isChangingDimension()) return;
                require(role(p)==0 && step()==0 && count("liber")>0,"Expected unsigned holder of the starting book");
                sign(p,1);
                require(role(p)==1 && isActive(p) && balance(p)==28800 && flag("sign") && Transit.which(p)==1,"Survivor registration");
                action="sign";signed=true;issued=true;since=ticks;settle=ticks+25;
                checkpoint();
                return;
            }
            require(role(p)==1 && isActive(p) && data(p).getInt("protection")>0 && data(p).getInt("pass")==0,
                    "Lost protected survivor or gained a pass");
            if(pending!=null) pollMachine();
            if(foe!=null) strike();
            if(step()!=index) acknowledge();
            if(index==LENGTH) {verifyEnding();finish(null);return;}
            if(!issued) issued=dispatch();
            checkpoint();
            if(ticks%200==0) {
                summary="UAC running step="+(index+1)+" "+current()+" action="+action+" t="+ticks;
                LOG.info(summary);
            }
        } catch(Throwable failure) {finish(failure);}
    }
    @SubscribeEvent public void stopping(ServerStoppingEvent e) {
        if(active==this && e.getServer()==server) finish(new IllegalStateException("Server stopped before ending"));
    }
    private void verifyEnding() {
        for(var node:Story.STEPS) require(flag(node.flag()) && earned(node.flag()),"Lost after travel "+node.flag());
        require(step()==LENGTH && reached.size()==LENGTH && data(p).getInt("ending")==2
                && count("eternal_watch")==1 && Transit.price(p,2)==0,"Ending, travel privilege or final watch");
        Story.choose(p,1);
        require(data(p).getInt("ending")==2 && !data(p).getBoolean("eternal"),"Ending overwritten");
        require(equipped==4 && banked && socketed && calibrated==3 && rites==5 && routes==2 && trips==2
                && kills==3 && plants==2 && batches==9 && crafted==27,"Incomplete coverage");
        long expected=28800L+480+300+rewards+winnings-fares-cost+(failedBatches==0?0:1800);
        require(balance(p)==expected && data(p).getLong("bank")==0,"Closing ledger "+balance(p)+" expected "+expected);
    }
    private void finish(Throwable failure) {
        if(active==this) {active=null;MinecraftForge.EVENT_BUS.unregister(this);}
        success=failure==null;
        summary="UAC "+(success?"PASS":"FAIL")+" story="+reached.size()+"/"+LENGTH+" crafted="+crafted+" stars="+calibrated
                +" rites="+rites+" generators="+plants+" batches="+batches+" paradoxRetries="+failedBatches+" gear="+socketed
                +" routes="+routes+" vanillaTrips="+trips+" assistedKills="+kills+" storyCredit="+rewards+" fares="+fares+" t="+ticks;
        if(success) LOG.info(summary+" ending=2 balance="+balance(p));
        else {
            summary+=" at="+current()+" via="+action+" error="+failure;
            LOG.error(summary+" pos="+p.blockPosition()+" level="+level().dimension().location()+" last="+data(p).getString("notice"),failure);
        }
        done=true;
    }

    private boolean dispatch() {
        String key=current();
        action="await "+key;
        // These flags are legitimately recorded before the previous page closes.
        if(key.equals("city1")) {
            require(flag(key) && data(p).getInt("highest")==1,"No arrival flag from survivor sign");
            action="arrival";return true;
        }
        if(key.equals("work_star_loom")) {
            require(flag(key),"Loom product without machine work");
            action="previous loom batch";return true;
        }
        if(ticks<settle || p.isChangingDimension()) return false;
        if(key.equals("city2") || key.equals("city3")) {
            travel(key.equals("city2")?2:3);return true;
        }
        if(key.equals("nether") || key.equals("end")) {
            visit(key.equals("nether"));return true;
        }
        if(workshop!=routes+1) {prepareSite(routes+1);return false;}
        if(!p.onGround() || !level().isPositionEntityTicking(base)) return false;
        require(Transit.which(p)==workshop,"Different workshop dimension");
        if(!p.blockPosition().equals(base)) {move(level(),base);return false;}
        // A guardian can push the owner off centre. While a return teleport settles,
        // the real loose drop can enter the hotbar after the previous page has closed.
        if(!main().isEmpty() || !p.getOffhandItem().isEmpty()) {
            LOG.info("UAC store delayed pickup before {} main={} off={}",key,main(),p.getOffhandItem());
            stow();
        }
        action=key;
        switch(key) {
            case "sell" -> {equip();sell();}
            case "extend" -> {
                long initial=balance(p);
                hand(take("time_fragment"));
                use(false);
                require(balance(p)==initial+300 && main().isEmpty() && flag(key),"Use first story fragment");
            }
            case "store" -> storeTime();
            case "dawn","dusk","quiet" -> observe(switch(key){case "dawn"->0;case "dusk"->1;default->2;});
            case "moon_lens","echo_seal","umbra_seal","abyss_seal","eternity" -> ritual(key);
            case "first_drop" -> {install(SECOND_PRODUCER);plants++;}
            case "first_flux" -> {
                install(SPACE_PRODUCER_0);
                input(SPACE_PRODUCER_0,0,take("minecraft:coal"));plants++;
            }
            case "work_time_pulverizer" -> process(TIME_PULVERIZER,"space_dust");
            case "space_alloy" -> process(ALLOY_PRESS,key);
            case "socket" -> socket();
            case "echo","umbra","abyss" -> {
                if(p.getCooldowns().isOnCooldown(item("rift_key"))) return false;
                summon();
            }
            case "light_spool" -> process(STAR_LOOM,key);
            case "void_pearl" -> process(PARADOX_FURNACE,key);
            case "horizon_plate" -> process(ALLOY_PRESS,key);
            case "spacetime_alloy","midnight" -> process(SPINDLE,key);
            case "work_rift_miner" -> process(RIFT_MINER,"minecraft:diamond");
            case "tomorrow" -> process(DISTILLER,key);
            case "ending" -> {
                require(data(p).getInt("ending")==0 && flag("abyss") && flag("eternity") && Transit.price(p,2)>0,"Premature ending");
                Story.choose(p,2);
                require(flag("ending") && data(p).getInt("ending")==2 && Transit.price(p,2)==0,"Ending not committed");
            }
            default -> craft(key);
        }
        return true;
    }

    // A small lab at a chunk centre. Never replace terrain or heritage blocks.
    private void put(ServerLevel world,BlockPos at,Block block) {
        require(world.isInWorldBounds(at) && world.getBlockState(at).isAir() && !Heritage.protectedAt(world,at),"Occupied test cell "+at);
        require(world.setBlock(at,block.defaultBlockState(),Block.UPDATE_ALL),"Cannot place "+block+" at "+at);
    }
    private BlockPos pad(ServerLevel world,int x,int z,int radius) {
        int y=168;
        for(int dx=-radius;dx<=radius;dx++) for(int dz=-radius;dz<=radius;dz++)
            y=Math.max(y,world.getHeight(Heightmap.Types.WORLD_SURFACE,x+dx,z+dz)+8);
        require(y+10<world.getMaxBuildHeight(),"No free sky at "+x+"/"+z);
        BlockPos feet=new BlockPos(x,y+1,z);
        for(int dx=-radius;dx<=radius;dx++) for(int dz=-radius;dz<=radius;dz++)
            put(world,feet.offset(dx,-1,dz),Blocks.SEA_LANTERN);
        return feet;
    }
    private void move(ServerLevel target,BlockPos feet) {
        require(Transit.move(p,target,feet,0) && level()==target && feet.equals(p.blockPosition()),"Failed fixture transport to "+feet);
        settle=ticks+20;
    }
    private BlockPos table(){return base.offset(-2,0,-2);}
    private BlockPos altar(){return base.offset(-1,0,1);}
    private void prepareSite(int city) {
        action="prepare station "+city;
        ServerLevel dest=Objects.requireNonNull(server.getLevel(Transit.WORLDS.get(city)));
        int x=Math.floorDiv(CITY_X[city-1]-176,16)*16+8,z=Math.floorDiv(CITY_Z[city-1],16)*16+8;
        base=pad(dest,x,z,7);
        put(dest,table(),Blocks.CRAFTING_TABLE);
        put(dest,altar(),Celestial.ALTAR.get());
        for(Direction dir:Direction.Plane.HORIZONTAL) put(dest,altar().relative(dir,2),Celestial.PEDESTAL.get());
        installed.clear();
        move(dest,base);
        daylight(true);workshop=city;
        LOG.info("UAC workshop {} pos={} actualWorld={}",city,base.toShortString(),level().dimension().location());
    }
    private void travel(int city) {
        long fare=city==2?21600:43200, prior=balance(p);
        var from=level().dimension().location().toString();
        require(Transit.which(p)==city-1 && flag(Eclipses.FLAGS[city-2]) && !flag("city"+city),"Travel sequence");
        require(Transit.lock(data(p),city).isBlank() && Transit.price(p,city)==fare && prior>fare,"Paid gate unavailable");
        require(Transit.travel(p,city) && Transit.which(p)==city && data(p).getInt("highest")==city && flag("city"+city),"City arrival");
        require(prior-balance(p)==fare && data(p).getString("lastDim").equals(from),"Fare/anchor");
        routes++;fares+=fare;settle=ticks+28;action="paid travel "+fare;
    }
    private void visit(boolean nether) {
        require(Transit.which(p)==(nether?2:3) && !flag(current()),"Unexpected vanilla trip origin");
        var target=Objects.requireNonNull(server.getLevel(nether?Level.NETHER:Level.END));
        move(target,pad(target,nether?40:264,40,2));
        require(flag(current()),"Missing dimension event "+current());
        action="assisted vanilla transfer";trips++;
    }
    private void daylight(boolean day) {
        long time=server.overworld().getDayTime()/24000*24000+(day?6000:18000);
        server.overworld().setDayTime(time);
        server.overworld().setWeatherParameters(12000,0,false,false);
        level().setDayTime(time);level().updateSkyBrightness();
        require(level().isDay()==day,"Unexpected daylight");
    }

    private ItemStack main(){return p.getMainHandItem();}
    private void hand(ItemStack stack){p.setItemInHand(MAIN_HAND,stack);}
    private void stow() {
        var bag=p.getInventory();
        for(int i=0;i<36;i++) if(!bag.getItem(i).isEmpty()) archive.add(bag.removeItemNoUpdate(i));
        if(!p.getOffhandItem().isEmpty()) {archive.add(p.getOffhandItem());p.setItemInHand(OFF_HAND,ItemStack.EMPTY);}
        bag.setChanged();
    }
    private ItemStack take(String name) {
        Item wanted=item(name);
        for(var stack:archive) if(!stack.isEmpty() && stack.is(wanted)) return stack.split(1);
        throw new IllegalStateException("No previous reward or product "+name);
    }
    private void use(boolean shift) {
        p.setShiftKeyDown(shift);
        try {require(p.gameMode.useItem(p,level(),main(),MAIN_HAND).consumesAction(),"Item use refused "+main());}
        finally {p.setShiftKeyDown(false);}
    }
    private void click(BlockPos pos) {
        var hit=new BlockHitResult(Vec3.atCenterOf(pos).add(0,.375,0),Direction.UP,pos,false);
        require(p.gameMode.useItemOn(p,level(),main(),MAIN_HAND,hit).consumesAction(),"Block use refused at "+pos);
    }
    private void equip() {
        for(EquipmentSlot slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET)) {
            String key="minecraft:iron_"+switch(slot){case HEAD->"helmet";case CHEST->"chestplate";case LEGS->"leggings";default->"boots";};
            hand(take(key));use(false);
            require(p.getItemBySlot(slot).is(item(key)) && main().isEmpty(),"Starter armour "+slot);
            equipped++;
        }
    }
    private void sell() {
        hand(new ItemStack(Items.OAK_LOG,8));
        long start=balance(p);
        int quota=Market.quota(data(p));
        require(Market.sell(p,0) && main().isEmpty() && balance(p)==start+480
                && Market.quota(data(p))==quota-480 && flag("sell"),"Log order");
        require(!Market.sell(p,0) && balance(p)==start+480,"Empty sale replayed");
    }
    private void storeTime() {
        long before=balance(p);
        hand(take("hourglass_1"));use(true);
        require(flag("store") && main().getTag()!=null && main().getTag().getInt("Seconds")==60 && balance(p)==before-60,"Hourglass deposit");
        use(false);
        require(main().getTag().getInt("Seconds")==0 && balance(p)==before,"Hourglass withdrawal");
        Market.bank(p,0);
        require(data(p).getLong("bank")==600 && balance(p)==before-600,"Bank deposit");
        Market.bank(p,4);
        require(data(p).getLong("bank")==0 && balance(p)==before && flag("bank"),"Bank withdrawal");
        banked=true;
    }
    private void socket() {
        require(!flag("socket"),"Premature insertion");
        int slot=(p.getInventory().selected+1)%9;
        hand(take("gear_sword"));p.getInventory().setItem(slot,take("module_greed"));
        use(true);
        AbstractContainerMenu menu=p.containerMenu;
        require(menu!=p.inventoryMenu && menu.stillValid(p),"No dial menu");
        try {
            require(menu.clickMenuButton(p,slot) && p.getInventory().getItem(slot).isEmpty() && flag("socket"),"Greed module insert");
            long before=balance(p);
            require(menu.clickMenuButton(p,61) && Gear.charge(main())==60 && balance(p)==before-60,"Dial charge");
            require(menu.clickMenuButton(p,64) && Gear.charge(main())==0 && balance(p)==before,"Dial return");
            socketed=true;
        } finally {p.closeContainer();}
    }

    /** Use the live server recipe after KubeJS overrides, not a second list of ingredient IDs.
     * Supplies are staged directly in the real vanilla menu grid. Its result slot performs
     * recipe matching, consumption, onCraftedBy, and Forge's ordinary ItemCraftedEvent. */
    private void craft(String key) {
        var recipeId=id((key.startsWith("gear_")?"gear/":"chronicle/")+key);
        var recipe=server.getRecipeManager().byKey(recipeId).orElseThrow(()->new IllegalStateException("Missing "+recipeId));
        require(recipe instanceof CraftingRecipe && !recipe.isIncomplete(),"Unusable recipe "+recipeId);
        int width=recipe instanceof IShapedRecipe<?> shaped?shaped.getRecipeWidth():3;
        var ingredients=recipe.getIngredients();
        var expected=recipe.getResultItem(level().registryAccess());
        require(expected.is(item(key)) && width>=1 && width<=3 && !ingredients.isEmpty() && ingredients.size()<=width*3,
                "Invalid grid/result "+recipeId);
        require(main().isEmpty(),"Unexpected held item before "+recipeId+" "+main());
        require(p.containerMenu==p.inventoryMenu,"Unexpected menu before "+recipeId+" "+p.containerMenu.getClass().getName());
        click(table());
        AbstractContainerMenu menu=p.containerMenu;
        require(menu!=p.inventoryMenu && menu.stillValid(p) && menu.slots.size()>=10,"No crafting grid for "+recipeId);
        try {
            for(int i=0;i<ingredients.size();i++) {
                var part=ingredients.get(i);
                if(part.isEmpty()) continue;
                var options=part.getItems();
                require(options.length>0,"Unresolved ingredient "+recipeId+" at "+i);
                var stack=options[0].copy();
                stack.setCount(1);
                require(part.test(stack),"Bad ingredient representative "+recipeId+" at "+i);
                menu.getSlot(1+i%width+3*(i/width)).set(stack);
            }
            var result=menu.getSlot(0);
            require(result.getItem().is(item(key)) && result.getItem().getCount()==expected.getCount(),
                    "Shadowed or unusable "+recipeId+" result="+result.getItem());
            ItemStack actual=result.remove(expected.getCount());
            result.onTake(p,actual);
            require(actual.is(item(key)) && actual.getCount()==expected.getCount() && !result.hasItem(),"Bad pickup "+recipeId);
            require(p.addItem(actual) && actual.isEmpty() && count(key)>=expected.getCount(),"Could not keep crafted "+key);
            action="workbench "+recipeId;
            crafted++;
        } finally {p.closeContainer();}
    }
    private void observe(int sky) {
        daylight(sky!=1);
        require(!flag(current()) && Celestial.visible(p,sky),"Unobservable sky "+sky);
        hand(take("astrolabe"));use(false);
        require(data(p).contains("dial0"),"No astrolabe initialized");
        Celestial.tune(p,sky);
        for(int ring=0;ring<3;ring++) {
            String name="dial"+ring;
            int target=Celestial.target(sky,ring);
            int turns=Math.floorMod(target-data(p).getInt(name),12);
            for(int i=0;i<turns;i++) Celestial.tune(p,3+2*ring);
            require(data(p).getInt(name)==target,"Dial mismatch "+sky+"/"+ring);
        }
        int fragments=count("time_fragment");
        Celestial.tune(p,9);
        require(flag(current()) && count("time_fragment")==fragments+2 && data(p).getInt("aspect")==sky+1,"Observation "+sky);
        if(sky==1) daylight(true);
        calibrated++;
    }
    private void ritual(String key) {
        var recipe=Rites.ALL.stream().filter(r->key.equals(r.product())).findFirst().orElseThrow();
        hand(take("astrolabe"));
        Celestial.tune(p,recipe.aspect());Celestial.tune(p,10);
        require(data(p).getInt("aspect")==recipe.aspect()+1,"Ritual attunement");
        stow();
        var ring=Celestial.ring(level(),altar());
        require(ring.size()==4 && !flag(key),"Altar or prior product "+key);
        int i=0;
        for(Direction dir:Direction.Plane.HORIZONTAL) {
            Item offering=item(recipe.ring()[i]);
            hand(new ItemStack(offering));click(altar().relative(dir,2));
            require(main().isEmpty() && ring.get(i).owns(p) && ring.get(i).stack().is(offering),"Pedestal "+i);
            i++;
        }
        long before=balance(p);
        int paid=recipe.cost()*3/4;
        hand(new ItemStack(item(recipe.focus())));click(altar());
        require(before-balance(p)==paid && count(key)==recipe.count() && flag(key) && flag("rite"),"Ritual "+key);
        for(var pedestal:ring) require(pedestal.stack().isEmpty(),"Unspent offering "+key);
        action="altar "+key;rites++;cost+=paid;
    }

    private BlockPos machinePos(Kind kind) {
        return switch(kind) {
            case SECOND_PRODUCER -> base.offset(3,0,-5);
            case SPACE_PRODUCER_0 -> base.offset(5,0,-5);
            case TIME_PULVERIZER, STAR_LOOM -> base.offset(3,0,-3);
            case ALLOY_PRESS, PARADOX_FURNACE -> base.offset(5,0,-3);
            case SPINDLE -> base.offset(4,1,-5);
            case RIFT_MINER -> base.offset(4,1,4);
            case DISTILLER -> base.offset(-4,1,5);
            default -> throw new IllegalStateException("Unexpected fixture "+kind);
        };
    }
    private void install(Kind kind) {
        if(installed.containsKey(kind)) return;
        BlockPos at=machinePos(kind);
        Block block=Workshop.ENGINES.get(kind).get();
        for(var c:Frames.pattern(kind)) put(level(),c.pos(at),c.block().get());
        put(level(),at,block);
        block.setPlacedBy(level(),at,level().getBlockState(at),p,new ItemStack(block));
        BlockEntity be=level().getBlockEntity(at);
        require(be instanceof Engine && ((Engine)be).kind==kind && be.saveWithoutMetadata().getUUID("owner").equals(p.getUUID()),
                "Bad workshop owner "+kind);
        require(Frames.missing(level(),at,kind,false)==-1,"Incomplete "+kind);
        installed.put(kind,be);
    }
    private IItemHandler io(Kind k) {
        return Objects.requireNonNull(installed.get(k).getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.NORTH).orElse(null));
    }
    private int mb(Kind k) {
        var tank=installed.get(k).getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.SOUTH).orElse(null);
        return Objects.requireNonNull(tank).getFluidInTank(0).getAmount();
    }
    private int fe(Kind k) {
        var power=installed.get(k).getCapability(ForgeCapabilities.ENERGY,Direction.WEST).orElse(null);
        return Objects.requireNonNull(power).getEnergyStored();
    }
    private void input(Kind kind,int slot,ItemStack stack) {
        require(io(kind).insertItem(slot,stack,false).isEmpty(),"Machine refused input "+kind+" slot "+slot);
    }
    private void process(Kind kind,String product) {
        install(kind);
        require(pending==null,"Another machine job running");
        var plan=Plans.of(kind).stream().filter(r->r.output().equals(product)).findFirst().orElseThrow();
        require(plan.mode()==0 && io(kind).getStackInSlot(2).isEmpty() && mb(kind)==0 && fe(kind)==0,"Machine not clear "+kind);
        var block=installed.get(kind);
        var fluid=Objects.requireNonNull(block.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.SOUTH).orElse(null));
        var power=Objects.requireNonNull(block.getCapability(ForgeCapabilities.ENERGY,Direction.WEST).orElse(null));
        if(plan.mb()>0) require(fluid.fill(new FluidStack(Registry.PLASMA.get(),plan.mb()),EXECUTE)==plan.mb(),"Short mB "+kind);
        require(power.receiveEnergy(plan.fe(),false)==plan.fe(),"Short FE "+kind);
        input(kind,0,plan.first());
        if(plan.bc()>0) input(kind,1,plan.second());
        pending=plan;action="processing "+kind+" -> "+product;
    }
    private void pollMachine() {
        var job=pending;
        var kind=job.kind();
        IItemHandler port=io(kind);
        if(port.getStackInSlot(2).isEmpty()) return;
        var out=port.extractItem(2,64,false);
        require(port.getStackInSlot(0).isEmpty() && port.getStackInSlot(1).isEmpty() && port.getStackInSlot(2).isEmpty()
                && fe(kind)==0 && mb(kind)==0 && flag("work_"+kind.id),"Uncommitted machine job "+kind);
        pending=null;
        if(kind==PARADOX_FURNACE && out.is(Items.IRON_NUGGET)) {
            require(out.getCount()==3 && flag("paradox_loss") && !flag(job.output()),"Bad paradox failure");
            failedBatches++;
            process(kind,job.output());
            return;
        }
        require(out.is(item(job.output())) && out.getCount()==job.count() && flag(current()),"Wrong job result "+job+" actual="+out);
        require(p.addItem(out) && out.isEmpty(),"No room for job output");
        batches++;
    }

    private void summon() {
        int stage=workshop-1;
        require(index<LENGTH && current().equals(Eclipses.FLAGS[stage]) && !flag(current()),"Wrong boss order");
        if(stage<2) {
            int target=workshop+1;
            long before=balance(p);
            require(!Transit.lock(data(p),target).isBlank() && !Transit.travel(p,target) && balance(p)==before,"Gate opened before victory");
        }
        require(level().getEntitiesOfClass(Chronarch.class,p.getBoundingBox().inflate(96)).isEmpty(),"Pre-existing guardian");
        hand(take("rift_key"));p.setItemInHand(OFF_HAND,take(Eclipses.SEALS[stage]));
        use(false);
        var nearby=level().getEntitiesOfClass(Chronarch.class,p.getBoundingBox().inflate(96));
        require(nearby.size()==1 && nearby.get(0).form()==stage && p.getOffhandItem().isEmpty()
                && main().is(item("rift_key")) && p.getCooldowns().isOnCooldown(item("rift_key")),"Guardian or seal mismatch");
        foe=nearby.get(0);hits=0;summoned=ticks;
        require(foe.getHealth()==new int[]{96,190,360}[stage],"Boss starting HP");
        archive.add(main());hand(take("minecraft:iron_sword"));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,450,3,false,false,false));
        action="guardian "+workshop+" assisted player damage";
    }
    private void strike() {
        int age=ticks-summoned,stage=workshop-1;
        require(age<420 && foe.isAlive() && !flag(current()) && foe.distanceToSqr(p)<=48*48,"Lost guardian or premature kill");
        if(p.getHealth()<p.getMaxHealth()*.65f) p.heal(p.getMaxHealth());
        if(age<25 || (age-25)%12!=0) return;
        long before=balance(p);
        float health=foe.getHealth();
        foe.hurt(p.damageSources().playerAttack(p),256f);
        float dealt=health-foe.getHealth();
        require(dealt>=0 && dealt<=foe.getMaxHealth()*.18f+.01f,"Guardian cap "+dealt);
        if(dealt>0) hits++;
        if(foe.isAlive()) {
            require(balance(p)==before && !flag(current()),"Premature boss payment");
            return;
        }
        int prize=PRIZE[stage];
        require(foe.isDeadOrDying() && hits>=6 && flag(current()) && balance(p)-before==prize,"Missing boss payment");
        if(stage<2) require(Transit.lock(data(p),workshop+1).isBlank(),"Victory did not unlock route");
        LOG.info("UAC boss world={} hits={} seconds={} age={}",workshop,hits,prize,age);
        p.removeEffect(MobEffects.DAMAGE_RESISTANCE);
        winnings+=prize;kills++;foe=null;
    }
}
