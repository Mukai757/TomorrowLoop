package cn.mukai.utprobe;

import cn.mukai.underneathtime.Registry;
import cn.mukai.underneathtime.TimeLedger;
import cn.mukai.underneathtime.industry.*;
import cn.mukai.underneathtime.industry.Plans.Plan;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import org.slf4j.Logger;
import java.util.*;
import static cn.mukai.underneathtime.UnderneathTime.item;
import static cn.mukai.underneathtime.industry.Kind.*;
import static net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.*;

/**
 * Non-shipping physical production test. Call run(p) once from the integrated server thread
 * in a fresh unsigned survival Audit-* overworld with -Dua.enabled=true, daylight, non-peaceful.
 * Poll done / success / summary. The test signs role 3 and occupies a temporary sky site.
 * Inputs enter capability ports. Actual BE ticks do all processing. Menu data is observed
 * through an ordinary server-side listener. No direct ticks, progress, output or ledger edits.
 * The isolated fixtures receive metered FE and fluid. The final line receives just ingredients
 * and one piece of coal. Its only power and fluid sources are a tier VI engine and year collector.
 */
public final class ProductionCheck {
    private static final Logger LOG=LogUtils.getLogger();
    private static final int BUDGET=2600, SAMPLES=16, HEART_PAIRS=3;
    public static volatile boolean done,success;
    public static volatile String summary="";
    public static volatile BlockPos centre;
    public static volatile int completed,hearts;
    private static ProductionCheck active;
    private final ServerPlayer player;
    private final ServerLevel world;
    private final MinecraftServer server;
    private final Set<Kind> installed=EnumSet.noneOf(Kind.class);
    private final Set<Plan> products=new HashSet<>();
    private final List<Batch> queue=new ArrayList<>(), live=new ArrayList<>();
    private final List<Fracture> breaks=new ArrayList<>();
    private final Map<Kind,Integer> counts=new EnumMap<>(Kind.class);
    private final Set<BlockPos> placed=new HashSet<>();
    private int ticks,start,issued,small,big,dials,passedBatches,losses,wins,fractures;
    private boolean started,blockSucceeded,blockFailed;
    private long lastTime;
    private final Generators sources=new Generators();
    private final Controls controls=new Controls();
    private final EndLine line=new EndLine();

    private ProductionCheck(ServerPlayer p) {
        player=p;world=p.serverLevel();server=world.getServer();
    }
    private static boolean isolated(ServerPlayer p) {
        if(p==null || !Boolean.getBoolean("ua.enabled")) return false;
        var s=p.serverLevel().getServer();
        return s.isSameThread() && s.isSingleplayer() && !s.isPublished() && s.isSingleplayerOwner(p.getGameProfile())
                && s.getPlayerList().getPlayerCount()==1 && s.getPlayerList().getPlayer(p.getUUID())==p
                && s.getWorldData().getLevelName().startsWith("Audit-")
                && s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString().startsWith("Audit-");
    }
    public static void run(ServerPlayer p) {
        if(active!=null) return;
        done=false;success=false;summary="";centre=null;completed=hearts=0;
        if(!isolated(p) || p.serverLevel().dimension()!=Level.OVERWORLD || !TimeLedger.playing(p) || TimeLedger.role(p)!=0) {
            summary="UAP skipped outside unsigned private Audit-* survival overworld";
            LOG.warn(summary);done=true;return;
        }
        var test=new ProductionCheck(p);
        try {
            test.catalog();
            MinecraftForge.EVENT_BUS.register(test);
            active=test;
            LOG.info("UAP loaded plans={} counts={} batches={} role=3",Plans.all().size(),test.counts,test.queue.size());
        } catch(Throwable error) {test.finish(error);}
    }
    private static void check(boolean ok,String message) {
        if(!ok) throw new IllegalStateException(message);
    }
    private void catalog() {
        check(world.getDifficulty()!=Difficulty.PEACEFUL,"Non-peaceful world needed for clock tests");
        check(Kind.values().length==26 && Plans.all().size()==73,"Unexpected machine catalogue");
        check(new HashSet<>(Plans.all()).size()==73,"Duplicate plans");
        for(Plan p:Plans.all()) {
            counts.merge(p.kind(),1,Integer::sum);
            check(p.ac()>0 && p.bc()>=0 && p.count()>0 && p.mb()>=0 && p.fe()>0 && p.ticks()>0
                    && p.fe()<=p.kind().energyMax() && p.mb()<=p.kind().timeMax(),"Impossible cost "+p);
            stack(p.a(),p.ac());stack(p.b(),p.bc());stack(p.output(),p.count());
            for(int i=0;i<(p.kind()==PARADOX_FURNACE?SAMPLES:1);i++) queue.add(new Batch(p));
        }
        check(counts.equals(Map.of(TIME_PULVERIZER,16,ALLOY_PRESS,9,PARADOX_FURNACE,6,REVERSE_FURNACE,14,
                STAR_LOOM,8,SPINDLE,7,RIFT_MINER,8,DISTILLER,5)),"Expected 73 distinct plans "+counts);
        queue.sort(Comparator.<Batch>comparingInt(b->b.p.kind().large()?0:1)
                .thenComparingInt(b->-b.p.ticks()));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void tick(TickEvent.ServerTickEvent e) {
        if(active!=this || e.getServer()!=server || e.phase!=TickEvent.Phase.END) return;
        try {
            check(isolated(player) && player.serverLevel()==world && TimeLedger.playing(player),"Left private survival test");
            check(++ticks<BUDGET,"Timeout "+snapshot());
            if(!started) {
                if(ticks<15 || !site()) return;
                start=ticks;started=true;lastTime=world.getGameTime();
                controls.build();sources.build();line.build();
                for(Kind k:List.of(SPINDLE,RIFT_MINER,DISTILLER)) breaks.add(new Fracture(k));
                LOG.info("UAP site={} structures=17/38/26/34 sunlight={} gameTime={}",centre,world.isDay(),lastTime);
            } else {
                check(world.getGameTime()==lastTime+1,"Non-contiguous server ticks");
                lastTime++;
                int age=ticks-start;
                controls.poll(age);sources.poll(age);line.poll(age);
                for(Fracture f:breaks) f.poll(age);
            }
            for(Iterator<Batch> it=live.iterator();it.hasNext();) {
                Batch b=it.next();
                if(b.poll()) {passedBatches++;it.remove();}
            }
            for(int i=0;i<5 && issued<queue.size();i++) {
                Batch b=queue.get(issued++);b.launch();live.add(b);
                if(b.p.kind().large()) break;
            }
            if((ticks-start)%400==0 && ticks>start) LOG.info("UAP running {}",snapshot());
            if(issued==queue.size() && live.isEmpty() && sources.ok && controls.ok && line.ok && fractures==3) {
                check(products.size()==73 && installed.size()==26 && passedBatches==queue.size(),"Missing coverage");
                check(losses>0 && wins>0 && losses+wins==SAMPLES*6 && blockSucceeded && blockFailed,
                        "Incomplete probabilistic or blocked-slot coverage");
                finish(null);
            }
        } catch(Throwable error) {finish(error);}
    }
    @SubscribeEvent public void stopping(ServerStoppingEvent e) {
        if(active==this && e.getServer()==server) finish(new IllegalStateException("Interrupted"));
    }
    private String snapshot() {
        return "machines="+installed.size()+"/26 plans="+products.size()+"/73 batches="+passedBatches+"/"+queue.size()
                +" paradox="+wins+"+"+losses+" blocked="+blockSucceeded+"/"+blockFailed+" frameBreaks="+fractures
                +" controls="+controls.ok+" generators="+sources.ok+" hearts="+hearts+" ticks="+ticks;
    }
    private void finish(Throwable error) {
        if(active==this) {active=null;MinecraftForge.EVENT_BUS.unregister(this);}
        success=error==null;
        summary="UAP "+(success?"PASS ":"FAIL ")+snapshot()+(success?"":" "+error.getMessage());
        if(success) LOG.info(summary); else LOG.error(summary,error);
        done=true;
    }
    private boolean site() {
        int x=player.getBlockX(),z=player.getBlockZ(),y=168;
        for(int dx:new int[]{-16,0,16}) for(int dz:new int[]{-16,0,16})
            if(world.getChunkSource().getChunkNow((x+dx)>>4,(z+dz)>>4)==null) return false;
        for(int dx=-16;dx<=16;dx++) for(int dz=-16;dz<=16;dz++)
            y=Math.max(y,world.getHeight(Heightmap.Types.WORLD_SURFACE,x+dx,z+dz)+20);
        check(y+12<world.getMaxBuildHeight(),"No room for isolated sky fixtures");
        centre=new BlockPos(x,y,z);
        check(TimeLedger.role(player)==0 && world.isDay() && !world.isRaining(),"Expected daylight and unsigned player");
        TimeLedger.sign(player,3);
        check(TimeLedger.isActive(player) && player.serverLevel()==world,"Failed local sign");
        for(int dx=-1;dx<=1;dx++) for(int dz=-1;dz<=1;dz++)
            put(at(dx,0,dz),dx==0 && dz==0?Blocks.SEA_LANTERN:Blocks.GLASS);
        player.teleportTo(world,x+.5,y+1,z+.5,0,18);
        return true;
    }
    private BlockPos at(int x,int y,int z) {return centre.offset(x,y,z);}
    private void put(BlockPos pos,Block b) {
        check(world.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)!=null
                && world.getBlockState(pos).isAir() && placed.add(pos),"Occupied "+pos+" for "+b);
        BlockState state=Block.updateFromNeighbourShapes(b.defaultBlockState(),world,pos);
        check(world.setBlock(pos,state,3) && world.getBlockState(pos).is(b),"Placement "+b+" at "+pos);
    }
    private void lift(BlockPos pos,Block b) {
        check(placed.remove(pos) && world.getBlockState(pos).is(b) && world.removeBlock(pos,false),"Fixture removal "+pos);
    }
    private static ItemStack stack(String id,int n) {
        if(n==0) return ItemStack.EMPTY;
        ItemStack s=new ItemStack(item(id),n);
        check(!s.isEmpty() && n<=s.getMaxStackSize(),"Invalid stack "+id+" x"+n);
        return s;
    }
    private static boolean equal(ItemStack a,ItemStack b) {
        return a.isEmpty()?b.isEmpty():a.getCount()==b.getCount() && ItemStack.isSameItemSameTags(a,b);
    }
    private static FluidStack plasma(int amount) {return new FluidStack(Registry.PLASMA.get(),amount);}
    private static Plan one(Kind k,String product) {
        return Plans.of(k).stream().filter(p->p.output().equals(product)).findFirst().orElseThrow();
    }
    private static int frameSize(Kind k) {
        return switch(k) {case SPINDLE->17;case RIFT_MINER->38;case DISTILLER->26;case CLOCK_TOWER->34;default->0;};
    }
    private BlockPos grid() {int n=big++;return at(n%5*6-12,-14,n/5*6-12);}

    /** Forge capabilities and the same split-word counters a client menu receives. */
    private final class Unit implements ContainerListener {
        final Kind kind;
        final BlockPos pos;
        final BlockEntity tile;
        final AbstractContainerMenu panel;
        final int[] display=new int[11];
        final IItemHandler io;
        final IEnergyStorage power;
        final IFluidHandler fluid;
        final Frames.Cell gap;
        Unit(Kind k,BlockPos where) {this(k,where,false);}
        Unit(Kind k,BlockPos where,boolean leaveGap) {
            kind=k;pos=where;
            List<Frames.Cell> cells=Frames.pattern(k);
            check(cells.size()==frameSize(k),"Unexpected frame for "+kind);
            gap=cells.isEmpty()?null:cells.get(cells.size()-1);
            for(var c:cells) if(!leaveGap || c!=gap) put(c.pos(pos),c.block().get());
            Block block=Workshop.ENGINES.get(k).get();
            put(pos,block);
            boolean first=installed.add(k);
            if(first || k==TIME_SHOP || k==RELAY_STATION)
                block.setPlacedBy(world,pos,world.getBlockState(pos),player,new ItemStack(block));
            tile=Objects.requireNonNull(world.getBlockEntity(pos));
            check(tile instanceof Engine && ((Engine)tile).kind==k,"No engine at "+where);
            if(first || k==TIME_SHOP || k==RELAY_STATION)
                check(tile.saveWithoutMetadata().getUUID("owner").equals(player.getUUID()),"Missing placement owner "+k);
            check(Frames.missing(world,pos,k,false)==(leaveGap?cells.size()-1:-1),"Bad frame "+k);
            panel=new EngineMenu(93,player.getInventory(),(Engine)tile);
            panel.addSlotListener(this);
            io=tile.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.NORTH).orElse(null);
            power=tile.getCapability(ForgeCapabilities.ENERGY,Direction.WEST).orElse(null);
            fluid=tile.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.SOUTH).orElse(null);
            check((power!=null)==!k.emitsTime() && (fluid!=null)==(k!=METRONOME)
                    && (io!=null)==((!k.producer() || k.power()) && k!=CLOCK_TOWER),"Unexpected ports "+k);
            if(power!=null) check(power.canReceive()!=k.producer() && power.canExtract()==k.emitsFE()
                    && power.getMaxEnergyStored()==k.energyMax() && fe()==0,"FE port "+k);
            if(fluid!=null) check(fluid.getTanks()==1 && fluid.getTankCapacity(0)==k.timeMax() && mb()==0
                    && fluid.fill(new FluidStack(Fluids.WATER,1),EXECUTE)==0,"Fluid port "+k);
            if(k.emitsTime()) check(fluid.fill(plasma(1),EXECUTE)==0,"Collector accepts fluid");
            if(k.emitsFE()) check(power.receiveEnergy(1,false)==0,"Generator accepts FE");
        }
        public void slotChanged(AbstractContainerMenu menu,int slot,ItemStack stack) {}
        public void dataChanged(AbstractContainerMenu menu,int index,int value) {
            int shift=(index&1)*16;
            display[index>>>1]=(display[index>>>1]&~(65535<<shift))|((value&65535)<<shift);
        }
        int read(int index) {panel.broadcastChanges();return display[index];}
        int progress() {return read(2);}
        int status() {return read(6);}
        void state(int want) {
            int have=status();check(have==want,kind+" at "+pos+" status="+have+" expected="+want+" values="+Arrays.toString(display));
        }
        void press(int button) {
            check(panel.stillValid(player) && panel.clickMenuButton(player,button),"Menu rejected "+kind+" at "+pos+" button "+button);
        }
        void mode(int want) {
            int m=read(7);
            for(int i=0;i<kind.modeCount() && m!=want;i++) {press(1);m=read(7);}
            check(m==want && progress()==0,"Wrong mode or stale progress "+kind);
        }
        void fix() {
            put(gap.pos(pos),gap.block().get());
            check(Frames.missing(world,pos,kind,false)<0,"Frame not repaired "+kind);
        }
        void breakPart() {
            lift(gap.pos(pos),gap.block().get());
            check(Frames.missing(world,pos,kind,false)==frameSize(kind)-1,"Missing cell not found "+kind);
        }
        int fe() {return power==null?0:power.getEnergyStored();}
        int mb() {return fluid==null?0:fluid.getFluidInTank(0).getAmount();}
        void budget(int liquid,int charge) {
            check(mb()==liquid && fe()==charge,kind+" at "+pos+" mB/FE expected "+liquid+"/"+charge+" found "+mb()+"/"+fe());
            check(read(0)==charge && display[1]==liquid,"Counter truncation "+kind+" "+Arrays.toString(display));
        }
        void supply(int liquid,int charge) {
            int before=mb(),stored=fe();
            if(liquid>0) {
                check(fluid.fill(plasma(liquid),SIMULATE)==liquid && mb()==before
                        && fluid.fill(plasma(liquid),EXECUTE)==liquid && fluid.drain(1,EXECUTE).isEmpty(),"Supply mB "+kind);
            }
            if(charge>0) check(power.receiveEnergy(charge,true)==charge && fe()==stored
                    && power.receiveEnergy(charge,false)==charge && power.extractEnergy(1,false)==0,"Supply FE "+kind);
            budget(before+liquid,stored+charge);
        }
        ItemStack slot(int i) {return io.getStackInSlot(i);}
        void expect(int i,ItemStack s) {
            check(equal(slot(i),s),kind+" at "+pos+" slot="+i+" expected "+s+" found "+slot(i));
        }
        void feed(int i,ItemStack in) {
            if(in.isEmpty()) return;
            expect(i,ItemStack.EMPTY);
            check(io.isItemValid(i,in) && io.insertItem(i,in.copy(),true).isEmpty()
                    && slot(i).isEmpty() && io.insertItem(i,in.copy(),false).isEmpty(),"Rejected "+in+" at "+kind+" slot="+i);
            expect(i,in);
            check(io.extractItem(i,64,false).isEmpty() && equal(in,io.insertItem(2,in.copy(),false)),"Port direction "+kind);
        }
        void feed(Plan p) {feed(0,stack(p.a(),p.ac()));feed(1,stack(p.b(),p.bc()));}
        void intact(Plan p) {expect(0,stack(p.a(),p.ac()));expect(1,stack(p.b(),p.bc()));}
        void spent() {expect(0,ItemStack.EMPTY);expect(1,ItemStack.EMPTY);}
        ItemStack take(ItemStack expected) {
            expect(2,expected);
            check(!expected.isEmpty() && equal(expected,io.extractItem(2,64,true)) && read(10)==15,"Output simulation "+kind);
            expect(2,expected);
            var s=io.extractItem(2,64,false);
            check(equal(expected,s) && io.extractItem(2,64,false).isEmpty() && read(10)==0,"Output replay "+kind);
            return s;
        }
    }

    /** Every variant is stalled one mB or FE short, then run for its exact advertised length. */
    private final class Batch {
        final Plan p;
        Unit unit;
        int birth;
        ItemStack held;
        boolean retried;
        Batch(Plan p) {this.p=p;}
        void launch() {
            BlockPos pos;
            if(p.kind().large()) pos=grid();
            else if(p.kind()==REVERSE_FURNACE) {int n=dials++;pos=at(n%5*2-4,-3,n/5*2-2);}
            else {int n=small++;pos=at(n%13*2-12,-7,n/13*2-12);}
            unit=new Unit(p.kind(),pos);
            if(p.mode()>0) unit.mode(p.mode());
            unit.feed(p);
            unit.supply(Math.max(0,p.mb()-1),p.fe()-1);
            birth=ticks;
        }
        boolean poll() {
            int age=ticks-birth;
            if(held!=null) return unblock(age);
            if(age==2 || age==5) {
                unit.state(age==2 && p.mb()>0?Engine.NO_FLUID:Engine.NO_POWER);
                check(unit.progress()==0,"Unfunded progress "+p);
                unit.budget(age==2?Math.max(0,p.mb()-1):p.mb(),p.fe()-1);
                unit.intact(p);unit.expect(2,ItemStack.EMPTY);
                unit.supply(age==2 && p.mb()>0?1:0,age==5?1:0);
            }
            if(age==6 || age==p.ticks()+4) {
                unit.state(Engine.ACTIVE);
                check(unit.progress()==age-5 && unit.read(3)==p.ticks(),"Wrong duration "+p+" at "+age+" got "+unit.progress());
                unit.budget(p.mb(),p.fe());unit.intact(p);unit.expect(2,ItemStack.EMPTY);
            }
            if(age!=p.ticks()+5) return false;
            return output();
        }
        boolean output() {
            unit.budget(0,0);unit.spent();
            check(unit.progress()==0,"Unfinished "+p);
            boolean chance=p.kind()==PARADOX_FURNACE;
            boolean failed=chance && unit.slot(2).is(Items.IRON_NUGGET);
            ItemStack expected=failed?new ItemStack(Items.IRON_NUGGET,3):stack(p.output(),p.count());
            unit.expect(2,expected);
            if(!failed && products.add(p)) completed++;
            if(chance && !retried) {
                if(failed) losses++;else wins++;
                // Keep one actual success (same output stack) and one actual failure in place.
                // A second prepaid batch must remain entirely idle even past its completion time.
                if(failed?!blockFailed:!blockSucceeded) {
                    if(failed) blockFailed=true;else blockSucceeded=true;
                    held=expected;birth=ticks;
                    unit.feed(p);unit.supply(p.mb(),p.fe());
                    return false;
                }
            }
            unit.take(expected);return true;
        }
        boolean unblock(int age) {
            if(age==1 || age==p.ticks()+11) {
                unit.state(Engine.FULL);
                check(unit.progress()==0,"Rerolled occupied paradox slot "+held);
                unit.intact(p);unit.budget(p.mb(),p.fe());unit.expect(2,held);
                if(age>1) {
                    unit.take(held);held=null;retried=true;birth=ticks-5;
                    LOG.info("UAP paradox guard={} input={} frozenTicks={} mB={} FE={}",unit.kind,p.a(),age,p.mb(),p.fe());
                }
            }
            return false;
        }
    }

    /** Remove one cell precisely between the penultimate tick and commit, then restore it. */
    private final class Fracture {
        final Unit u;
        final Plan p;
        int began;
        boolean finished;
        Fracture(Kind k) {
            p=Plans.of(k).get(0);u=new Unit(k,grid(),true);
            u.feed(p);u.supply(p.mb(),p.fe());
        }
        void poll(int age) {
            if(finished) return;
            if(age==22) {
                u.state(Engine.MISSING);u.intact(p);u.budget(p.mb(),p.fe());
                check(u.progress()==0 && u.read(8)==frameSize(u.kind)-1,"Wrong missing cell "+u.kind);
                u.fix();
            }
            if(age<=22) return;
            if(began==0) {
                if(u.progress()==1) began=age;
                check(began>0 || age<=44,"Incomplete frame recovery "+u.kind);
                return;
            }
            int step=age-began+1;
            if(step==p.ticks()-1) {
                check(u.progress()==step,"Unexpected frame test progress "+u.kind);
                u.breakPart();
            } else if(step==p.ticks() || step==p.ticks()+22) {
                u.state(Engine.MISSING);u.intact(p);u.budget(p.mb(),p.fe());u.expect(2,ItemStack.EMPTY);
                if(step>p.ticks()) u.fix();
            } else if(step>p.ticks()+22) {
                if(!u.slot(2).isEmpty()) {
                    u.take(stack(p.output(),p.count()));u.spent();u.budget(0,0);finished=true;fractures++;
                    LOG.info("UAP frame {} missing-at-commit retained both inputs, recovered after {} ticks",u.kind,step-p.ticks()-22);
                } else check(step<=p.ticks()+44,"Stalled after repair "+u.kind);
            }
        }
    }

    /** Isolated generators check absolute rates, directionality, acceleration and full buffers. */
    private final class Generators {
        final List<Unit> collectors=new ArrayList<>(), engines=new ArrayList<>();
        final int[] rates={1,60,3600,86400,2592000,31104000}, flux={8,80,800,8000,80000,800000};
        Unit sun,beat,turbo,boost,lava;
        int coalTicks,lavaTicks,shadeAt,openAt;
        boolean solarVerified;
        boolean ok;
        void build() {
            coalTicks=ForgeHooks.getBurnTime(new ItemStack(Items.COAL),RecipeType.SMELTING);
            lavaTicks=ForgeHooks.getBurnTime(new ItemStack(Items.LAVA_BUCKET),RecipeType.SMELTING);
            check(coalTicks==1600 && lavaTicks>=2501,"Unexpected pack fuels coal="+coalTicks+" lava="+lavaTicks);
            for(Kind k:Kind.values()) {
                if(k.time()) collectors.add(new Unit(k,at(k.tier*4-10,7,-6)));
                if(k.power()) {
                    var g=new Unit(k,at(k.tier*4-10,7,6));engines.add(g);g.feed(0,new ItemStack(Items.COAL));
                }
            }
            check(collectors.size()==6 && engines.size()==6,"Generator tiers");
            sun=new Unit(SUNDIAL,at(0,7,-11));put(sun.pos.above(2),Blocks.STONE);
            beat=new Unit(METRONOME,at(-2,0,0));
            turbo=new Unit(SPACE_PRODUCER_0,at(-5,0,-4));turbo.mode(1);
            boost=new Unit(SPACE_PRODUCER_0,at(-3,0,-4));boost.mode(2);
            lava=new Unit(SPACE_PRODUCER_0,at(-5,0,-2));lava.mode(2);
            for(Unit u:List.of(turbo,boost,lava)) {
                u.supply(200,0);
                u.feed(0,new ItemStack(u==lava?Items.LAVA_BUCKET:Items.COAL));
            }
        }
        void drain(Unit u,int amount) {
            check(u.fluid.drain(amount,SIMULATE).getAmount()==amount && u.mb()==amount,"Drain simulation "+u.kind);
            FluidStack f=u.fluid.drain(plasma(amount),EXECUTE);
            check(f.getFluid()==Registry.PLASMA.get() && f.getAmount()==amount && u.mb()==0,"Drain "+u.kind);
        }
        void tap(int age) {
            var h=new BlockHitResult(Vec3.atCenterOf(beat.pos),Direction.UP,beat.pos,false);
            int chain=(age-1)/20+1;
            for(int i=0;i<2;i++) {
                check(world.getBlockState(beat.pos).use(world,player,InteractionHand.MAIN_HAND,h).consumesAction(),"Rhythm interaction");
                // The second hit is deliberately too early. It must add no FE.
                beat.budget(0,125*chain*(chain+1));
            }
        }
        void poll(int age) {
            if(ok) return;
            if(age<=101 && age%20==1) tap(age);
            if(age==1) {
                turbo.budget(199,21*8);boost.budget(121,1581*8);lava.budget(100,2001*8);
                lava.expect(2,new ItemStack(Items.BUCKET));
            }
            if(age==25) {
                lava.budget(76,20000);lava.state(Engine.FULL);
                check(lava.read(4)==lavaTicks-2500 && lava.power.extractEnergy(9,true)==9 && lava.fe()==20000
                        && lava.power.extractEnergy(9,false)==9,"Overflow fuel refund");
                check(equal(lava.io.extractItem(2,1,false),new ItemStack(Items.BUCKET))
                        && lava.io.extractItem(2,1,false).isEmpty(),"Lava bucket return");
            }
            if(age==30) {
                lava.budget(76,19999);lava.state(Engine.FULL);
                check(lava.read(4)==lavaTicks-2501,"Fuel consumed without space");
            }
            // Light updates are asynchronous. Start a measured interval only once the server
            // agrees the stone roof is opaque, then do the same after the roof is removed.
            if(age>=40 && shadeAt==0 && !world.canSeeSky(sun.pos.above())) {
                shadeAt=age;
                if(sun.mb()>0) drain(sun,sun.mb());
            }
            if(shadeAt>0 && age==shadeAt+40) {
                sun.state(Engine.WAIT);sun.budget(0,0);lift(sun.pos.above(2),Blocks.STONE);
            }
            if(shadeAt>0 && age>shadeAt+40 && openAt==0 && world.canSeeSky(sun.pos.above())) {
                openAt=age;
                if(sun.mb()>0) drain(sun,sun.mb());
            }
            if(openAt>0 && age==openAt+40) {
                sun.budget(24,0);drain(sun,24);solarVerified=true;
                LOG.info("UAP measured solar shade=0 sunny=12/s, light settled at ticks {}/{}",shadeAt,openAt);
            }
            if(age==60) {
                for(Unit u:collectors) {
                    int amount=3*rates[u.kind.tier];
                    u.budget(amount,0);drain(u,amount);
                }
            }
            check(age<=300 || solarVerified,"Sunlight did not settle");
            if(age==90) {
                turbo.budget(124,12800);boost.budget(121,12800);
                check(turbo.read(4)==0 && boost.read(4)==0,"Turbo remaining fuel");
            }
            if(age==120) {
                beat.budget(0,5250);
                LOG.info("UAP clocks 6 rates={} rhythm=5250 FE turbo=76/79mB lava FULL+remainder",
                        Arrays.toString(rates));
            }
            if(age==40 || age==coalTicks-1 || age==coalTicks+2) {
                for(Unit g:engines) {
                    int consumed=Math.min(coalTicks,age);
                    g.spent();g.budget(0,consumed*flux[g.kind.tier]);
                    check(g.read(4)==coalTicks-consumed,"Fuel meter tier "+g.kind.tier);
                }
            }
            if(age==coalTicks+2) {
                var year=collectors.get(5);
                year.budget(1_000_000_000,0);year.state(Engine.FULL);drain(year,1_000_000_000);
                for(Unit g:engines) {
                    int total=flux[g.kind.tier]*coalTicks;
                    check(g.power.extractEnergy(total,true)==total && g.fe()==total
                            && g.power.extractEnergy(Integer.MAX_VALUE,false)==total && g.fe()==0,"FE output "+g.kind);
                }
                ok=true;LOG.info("UAP six engines FE/t={} per coal=12800..1280000000 no extra fuel at capacity",Arrays.toString(flux));
            }
        }
    }

    /** Owner-only services and ordinary player controls. The mailbox is genuinely back-pressured. */
    private final class Controls {
        Unit binder,shop,send,receive,other,tower,grind,reverse;
        ItemStack tool,glass,first,second;
        Mob target,protectedTarget;
        long cash;
        boolean ok;
        Mob mob(int z,boolean trial) {
            Mob m=Objects.requireNonNull(EntityType.HUSK.create(world));
            BlockPos pos=at(3,0,z);
            m.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
            m.setNoAi(true);m.setPersistenceRequired();
            if(trial) m.getPersistentData().putBoolean("utTrial",true);
            check(world.addFreshEntity(m),"Missing field target");
            return m;
        }
        void build() {
            binder=new Unit(TIME_BINDER,at(-3,0,2));
            tool=new ItemStack(Items.DIAMOND_PICKAXE);tool.setDamageValue(310);tool.setHoverName(Component.literal("Shift 42"));
            glass=stack("hourglass_1",1);glass.getOrCreateTag().putInt("Seconds",42);
            binder.feed(0,tool);binder.feed(1,glass);binder.supply(180,3600);
            shop=new Unit(TIME_SHOP,at(-4,0,0));
            check(!shop.io.isItemValid(0,new ItemStack(Items.OAK_LOG,8).setHoverName(Component.literal("Not for sale"))),
                    "Shop accepts named lot");
            shop.feed(0,new ItemStack(Items.COBBLESTONE,31));shop.supply(120,4000);
            send=new Unit(RELAY_STATION,at(-2,0,4));receive=new Unit(RELAY_STATION,at(0,0,4));
            other=new Unit(RELAY_STATION,at(2,0,4));receive.mode(8);other.mode(9);
            first=new ItemStack(Items.COPPER_INGOT,17).setHoverName(Component.literal("Freight A"));
            second=new ItemStack(Items.AMETHYST_SHARD,13).setHoverName(Component.literal("Freight B"));
            check(!receive.io.isItemValid(0,first) && !send.io.isItemValid(0,new ItemStack(Items.SHULKER_BOX)),"Relay direction/nesting");
            send.feed(0,first);send.supply(720,9600);other.supply(360,4800);
            tower=new Unit(CLOCK_TOWER,at(4,0,0),true);tower.mode(1);tower.press(2);tower.supply(720,2400);
            target=mob(1,false);protectedTarget=mob(-1,true);
            grind=new Unit(TIME_PULVERIZER,at(0,0,-4));
            grind.feed(0,new ItemStack(Items.COBBLESTONE));grind.supply(0,400);grind.press(0);
            reverse=new Unit(REVERSE_FURNACE,at(4,0,-4));
            reverse.feed(0,new ItemStack(Items.IRON_INGOT));reverse.supply(2400,8000);
        }
        void poll(int age) {
            if(ok) return;
            if(age==22) {
                ItemStack linked=tool.copy();
                var t=linked.getOrCreateTag();t.putString("UTCrystal","underneathtime:hourglass_1");t.putInt("UTLimit",60);t.putInt("UTCharge",42);
                binder.spent();binder.budget(120,2400);
                ItemStack actual=binder.take(linked);binder.mode(1);binder.feed(0,actual);
                shop.state(Engine.WAIT);shop.expect(0,new ItemStack(Items.COBBLESTONE,31));shop.budget(120,4000);
                cash=TimeLedger.balance(player);
                check(shop.io.insertItem(0,new ItemStack(Items.COBBLESTONE),false).isEmpty(),"31+1 sale");
                send.spent();send.budget(360,4800);send.feed(0,second);
                tower.state(Engine.MISSING);tower.budget(720,2400);tower.fix();
                check(!target.hasEffect(MobEffects.WEAKNESS),"Incomplete field");
                grind.state(Engine.PAUSED);grind.budget(0,400);grind.press(0);put(grind.pos.above(),Blocks.REDSTONE_BLOCK);
                check(reverse.progress()==22,"Initial reverse progress");reverse.mode(1);
            }
            if(age==44) {
                binder.budget(60,1200);binder.expect(1,glass);
                check(equal(binder.panel.getSlot(1).remove(1),glass),"Hourglass did not retain 42 seconds");
                ItemStack unbound=binder.take(tool);binder.mode(2);binder.feed(0,unbound);binder.feed(1,stack("time_sand",1));
                shop.budget(60,2000);shop.spent();
                int quota=TimeLedger.data(player).getInt("quotaUsed");
                check(quota>=220 && quota<=240 && TimeLedger.balance(player)>=cash+237,"Sale credit "+quota);
                shop.feed(0,new ItemStack(Items.OAK_LOG,8));
                send.state(Engine.WAIT);send.expect(0,second);send.budget(360,4800);
                receive.state(Engine.NO_FLUID);receive.expect(2,ItemStack.EMPTY);receive.supply(720,9600);
                tower.budget(0,0);
                check(target.isAlive() && protectedTarget.isAlive() && target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                        && target.hasEffect(MobEffects.WEAKNESS) && !protectedTarget.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                        && !protectedTarget.hasEffect(MobEffects.WEAKNESS),"Clock hostile / marked trial exclusion");
                target.discard();protectedTarget.discard();tower.mode(2);tower.supply(720,2400);
                grind.state(Engine.PAUSED);grind.budget(0,400);grind.expect(0,new ItemStack(Items.COBBLESTONE));
                check(grind.progress()==0,"Redstone bypass");lift(grind.pos.above(),Blocks.REDSTONE_BLOCK);
            }
            if(age==66) {
                ItemStack repaired=tool.copy();repaired.setDamageValue(54);
                binder.take(repaired);binder.spent();binder.budget(0,0);
                shop.state(Engine.WAIT);shop.budget(60,2000);shop.expect(0,new ItemStack(Items.OAK_LOG,8));
                cash=TimeLedger.balance(player);shop.mode(1);
                receive.budget(360,4800);receive.expect(2,first);
                tower.budget(0,0);
                check(player.hasEffect(MobEffects.DAMAGE_RESISTANCE) && player.hasEffect(MobEffects.REGENERATION)
                        && TimeLedger.data(player).getInt("still")>=1,"Clock protection");
            }
            if(age==84) {
                check(grind.progress()==40,"Pre-pause progress");grind.press(0);
            }
            if(age==88) {
                shop.budget(0,0);shop.spent();
                check(TimeLedger.balance(player)>=cash+477,"480-second log sale");
                send.spent();send.budget(0,0);receive.state(Engine.FULL);receive.budget(360,4800);receive.take(first);
            }
            if(age==106) {
                grind.state(Engine.PAUSED);check(grind.progress()==40,"Pause lost work");grind.press(0);
            }
            if(age==110) {receive.take(second);receive.budget(0,0);}
            if(age==132) {
                receive.state(Engine.WAIT);receive.expect(2,ItemStack.EMPTY);other.state(Engine.WAIT);
                other.expect(2,ItemStack.EMPTY);other.budget(360,4800);
                LOG.info("UAP binder 42s round-trip and repair=256, shop +240/+480, relay 2 named deliveries, wrong channel untouched, clock 1/2 OK");
            }
            if(age==142) {reverse.take(new ItemStack(Items.IRON_ORE));reverse.spent();reverse.budget(0,0);}
            if(age==146) {
                grind.expect(2,new ItemStack(Items.GRAVEL));grind.budget(0,200);
                grind.feed(0,new ItemStack(Items.GRAVEL));
            }
            if(age==232) {
                grind.state(Engine.FULL);grind.budget(0,200);grind.expect(0,new ItemStack(Items.GRAVEL));
                check(grind.progress()==0,"Occupied pulverizer progress");grind.take(new ItemStack(Items.GRAVEL));
            }
            if(age==312) {
                grind.take(new ItemStack(Items.SAND,2));grind.spent();grind.budget(0,0);ok=true;
                LOG.info("UAP menu pause, redstone stop, occupied output, mode switch reset, side ports OK");
            }
        }
    }

    /** A cold, self-starting installation, including the clock as a sink on the common bus. */
    private final class EndLine {
        Unit year,engine,clock;
        Lane spindle,still;
        int pulses,boosted,fieldTicks,doubledTicks;
        long fluidTotal,energyTotal;
        boolean ok;
        final class Lane {
            final Unit u;
            final Plan p;
            final List<Integer> times=new ArrayList<>();
            int progress,worked;
            Lane(Kind k,int x) {
                u=new Unit(k,at(x,0,9));p=one(k,"eternity");
                u.feed(0,stack(p.a(),p.ac()*HEART_PAIRS));u.feed(1,stack(p.b(),p.bc()*HEART_PAIRS));
            }
            void poll(int age) {
                int n=times.size();
                if(n==HEART_PAIRS) return;
                int now=u.progress();
                if(!u.slot(2).isEmpty()) {
                    u.take(stack("eternity",1));times.add(age);hearts++;
                    check(now==0 && progress<p.ticks() && progress+3>=p.ticks(),"Premature heart "+u.kind);
                    int remaining=HEART_PAIRS-n-1;
                    u.expect(0,stack(p.a(),remaining*p.ac()));u.expect(1,stack(p.b(),remaining*p.bc()));
                    check(worked+1==(p.ticks()+2)/3,"Unexpected active cycle "+u.kind+" "+(worked+1));
                    LOG.info("UAP {} heart={} tick={} active={} reserve={}mB/{}FE",u.kind,n+1,age,worked+1,u.mb(),u.fe());
                    worked=0;
                } else if(now!=progress) {
                    check(now==progress+3,"Missing triple speed "+u.kind+" "+progress+" -> "+now);
                    worked++;
                }
                progress=now;
            }
            long liquid() {return u.mb()+(long)times.size()*p.mb();}
            long charge() {return u.fe()+(long)times.size()*p.fe();}
        }
        void build() {
            spindle=new Lane(SPINDLE,-3);still=new Lane(DISTILLER,3);
            year=new Unit(YEAR_PRODUCER,at(0,0,8));
            engine=new Unit(SPACE_PRODUCER_5,at(0,0,10));
            clock=new Unit(CLOCK_TOWER,at(0,0,14));
            for(int x=-2;x<=2;x++) put(at(x,0,9),Workshop.CONDUIT.get());
            for(int z=10;z<=14;z++) put(at(1,0,z),Workshop.CONDUIT.get());
            engine.feed(0,new ItemStack(Items.COAL));
            check(spindle.p.ticks()==1000 && spindle.p.mb()==311040000 && spindle.p.fe()==72000000
                    && still.p.ticks()==960 && still.p.mb()==373248000 && still.p.fe()==86000000,"Heart costs changed");
        }
        void poll(int age) {
            if(ok) return;
            spindle.poll(age);still.poll(age);
            // Every controller on this bus shares a Y coordinate, hence a 20-tick pulse phase.
            boolean phase=(world.getGameTime()+(clock.pos.asLong()&255))%20==0;
            if(phase && clock.status()==Engine.ACTIVE) fieldTicks++;
            long mB=(long)year.mb()+engine.mb()+clock.mb()+spindle.liquid()+still.liquid()+720L*fieldTicks;
            long increment=mB-fluidTotal;
            if(phase) {
                pulses++;
                if(increment==62208000L) boosted++;
                else check(increment==31104000L && pulses<=3,"Time bus delta "+increment+" at "+age);
            } else check(increment==0,"Off-cycle time delta "+increment+" at "+age);
            fluidTotal=mB;
            long fe=(long)engine.fe()+clock.fe()+spindle.charge()+still.charge()+2400L*fieldTicks;
            long generated=fe-energyTotal;
            if(generated==1600000) doubledTicks++;
            check(generated==1600000L || generated==800000L || generated==0,"Fuel delta "+generated+" at "+age);
            check(fe==(1600L-engine.read(4))*800000L,"FE conservation "+fe+" at "+age);
            energyTotal=fe;
            if(hearts==2*HEART_PAIRS) {
                check(fieldTicks>=40 && boosted>=40 && doubledTicks>=600 && fe==1280000000L,
                        "Unverified clock or coal throughput "+fieldTicks+"/"+boosted+"/"+doubledTicks+"/"+fe);
                check(fluidTotal==31104000L*(pulses+boosted),"Time conservation");
                engine.spent();spindle.u.spent();still.u.spent();
                long usedTime=HEART_PAIRS*684288000L,usedPower=HEART_PAIRS*158000000L;
                LOG.info("UAP line PASS 1 coal, 1 year, 1 engine VI, 10 conduits, 1 clock. Spindle={} distiller={} consumed={}mB/{}FE clock={} pulses totals={}mB/{}FE",
                        spindle.times,still.times,usedTime,usedPower,fieldTicks,fluidTotal,energyTotal);
                ok=true;
            }
        }
    }
}
