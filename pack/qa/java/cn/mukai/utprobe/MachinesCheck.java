package cn.mukai.utprobe;

import com.google.gson.*;
import com.mojang.logging.LogUtils;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;
import java.nio.file.*;
import java.util.*;

/**
 * Temporary, isolated client audit. No MMC jar needed to compile. Blocks, recipes, NBT and
 * Forge capabilities exercise the production controller tick without mocks or special commands.
 * Runs only in the integrated probe's disposable Audit-* overworld. Never ship this class.
 */
public final class MachinesCheck {
    private static final Logger LOG=LogUtils.getLogger();
    private static final String[] KEYS={"rain","tide","loom","archive","binary","horizon","meridian"};
    private static final String[] LIQUID={"small","small","small","normal","reinforced","big","huge"};
    private static final String[] POWER={"tiny","tiny","small","small","normal","reinforced","reinforced"};
    private static final String[] INPUT={"small","small","small","normal","normal","normal","reinforced"};
    private static final String[] MAIN={"hourglass","anchor_ring","phase_fiber","memory_matrix","parallax_lens","horizon_core","meridian_heart"};
    private static final Path ROOT=FMLPaths.CONFIGDIR.get().resolve("modularmachinery");
    private static final ArrayDeque<Batch> QUEUE=new ArrayDeque<>();
    private static final List<Batch> LIVE=new ArrayList<>();
    private static ServerLevel level;
    private static ServerPlayer owner;
    private static int passed,failed,age,checks;
    public static volatile boolean done;
    public static volatile String summary="";
    public static volatile BlockPos firstStation;

    public static void run(ServerPlayer p){
        if(level!=null || done) throw new IllegalStateException("UAM probe already installed");
        if(!Boolean.getBoolean("ua.enabled") || !p.serverLevel().getServer().isSingleplayer()
            || !p.serverLevel().getServer().getWorldData().getLevelName().startsWith("Audit-")){
            throw new IllegalStateException("UAM requires disposable integrated Audit-* world");
        }
        level=p.serverLevel(); owner=p;
        try{
            BlockPos base=new BlockPos((p.getBlockX()>>4)*16+8,200,(p.getBlockZ()>>4)*16+1);
            firstStation=base.offset(-48,0,0);
            LOG.info("UAM start server tick {} at {} in {}",level.getGameTime(),base,level.dimension().location());
            checkCrafts();
            for(int index=0;index<KEYS.length;index++){
                String machine="ut_"+KEYS[index];
                String head=machine+"_"+MAIN[index];
                var shape=parse(ROOT.resolve("machinery").resolve(machine+".json")).getAsJsonArray("parts");
                List<Path> files;
                try(var walk=Files.list(ROOT.resolve("recipes"))){
                    files=walk.filter(path->path.getFileName().toString().startsWith(machine+"_"))
                        .sorted(Comparator.comparing(path->path.getFileName().toString().equals(head+".json")?"":path.toString())).toList();
                }
                require(files.size()==7,"expected seven recipes for "+machine+" but got "+files.size());
                for(int row=0;row<files.size();row++){
                    BlockPos pos=base.offset((index-3)*16,16*row,0);
                    var recipe=parse(files.get(row));
                    QUEUE.add(new Batch(index,pos,shape,recipe,""));
                    if(index==0 && row==0){
                        QUEUE.add(new Batch(index,pos.offset(0,0,16),shape,recipe,"reclaimer"));
                        QUEUE.add(new Batch(index,pos.offset(16,0,16),shape,recipe,"accelerator"));
                    }
                }
            }
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,TickEvent.ServerTickEvent.class,MachinesCheck::tick);
        }catch(Throwable t){
            LOG.error("UAM FAIL preparation",t); failed++; finish();
        }
    }
    private static void require(boolean b,String reason){
        if(!b)throw new IllegalStateException(reason);
    }
    private static JsonObject parse(Path file)throws Exception{
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }
    private static Item item(String id){
        Item it=ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        require(it!=null && it!=Items.AIR,"missing "+id); return it;
    }
    private static BlockState state(String id){
        Block b=ForgeRegistries.BLOCKS.getValue(new ResourceLocation(id));
        require(b!=null && b!=Blocks.AIR,"unknown block "+id);
        return b.defaultBlockState();
    }
    private static <T extends Comparable<T>> BlockState set(BlockState b, Property<T> key,String value){
        require(key!=null,"missing property on "+b);
        return b.setValue(key,key.getValue(value).orElseThrow());
    }
    private static BlockState sized(BlockState b,String size){
        return set(b,b.getBlock().getStateDefinition().getProperty("size"),size);
    }
    private static String grade(ItemStack b){
        return b.getTagElement("BlockStateTag")==null?"":b.getTagElement("BlockStateTag").getString("size");
    }
    private static void checkCrafts(){
        int total=0,count=0;
        for(Recipe<?> r:level.getRecipeManager().getRecipes()){
            if(!r.getId().toString().startsWith("underneathtime:mm/")) continue;
            total++;
            var result=r.getResultItem(level.registryAccess());
            boolean tier=r.getId().getPath().matches("mm/(item|fluid|energy)_(input|output)_.*");
            if(!tier)continue;
            count++;
            var path=r.getId().getPath();
            String expected=path.substring(path.lastIndexOf('_')+1);
            boolean good=grade(result).equals(expected),checked=false;
            for(var in:r.getIngredients()){
                if(in.isEmpty()) continue;
                for(var st:in.getItems()){
                    if(!st.is(result.getItem()))continue;
                    var wrong=st.copy();
                    wrong.getOrCreateTagElement("BlockStateTag").putString("size","tiny");
                    checked=!in.test(wrong)&&in.test(st)&&!grade(st).isEmpty();
                }
            }
            if(!good || !checked){
                LOG.error("UAM FAIL tier crafting {} actual={} prev checked={}",r.getId(),grade(result),checked); failed++;
            }else checks++;
        }
        if(total<50 || count!=34){ LOG.error("UAM FAIL recipe count {} tiers={}",total,count); failed++; }
        LOG.info("UAM loaded {} workbench recipes, {} tier recipes with exact NBT on input and output",total,checks);
    }
    private static void tick(TickEvent.ServerTickEvent event){
        if(done || event.phase!=TickEvent.Phase.END || event.getServer()!=level.getServer()) return;
        age++;
        if(!QUEUE.isEmpty()){
            var batch=QUEUE.removeFirst();
            try{ batch.place(); LIVE.add(batch); }
            catch(Throwable t){LOG.error("UAM FAIL placement "+batch.label+" "+batch.pos,t);failed++;}
        }
        for(var iterator=LIVE.iterator();iterator.hasNext();){
            Batch b=iterator.next();
            try{
                if(!b.advance())continue;
                passed++; iterator.remove();
            }catch(Throwable t){
                LOG.error("UAM FAIL operation "+b.label+" "+b.pos,t);
                iterator.remove(); failed++;
            }
        }
        if(QUEUE.isEmpty()&&LIVE.isEmpty())finish();
    }
    private static void finish(){
        summary="batches="+passed+" failures="+failed+" tiers="+checks+" ticks="+age;
        if(failed==0 && passed==51 && checks==34) LOG.info("UAM ALL PASS {}",summary);
        else LOG.error("UAM FAIL {}",summary);
        done=true;
    }

    // Exhibition stands in a disposable world. Keep the actual production code path,
    // including real recipe inputs, capabilities, completion and power metering.
    static volatile int presented=-1;
    static volatile BlockPos dais;
    static Batch display;
    static boolean finishedRecipe;
    static void display(ServerPlayer p,int id){
        require(Boolean.getBoolean("ua.enabled") && p.serverLevel().getServer().isSingleplayer()
                    && p.serverLevel().getServer().getWorldData().getLevelName().startsWith("Audit-"),"world");
        if(id==0){
            level=p.serverLevel();owner=p;
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,TickEvent.ServerTickEvent.class,MachinesCheck::showTick);
        }
        level.setDayTime(11980);level.setWeatherParameters(5000,0,false,false);
        p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(item("underneathtime:astrolabe")));
        int deep=new int[]{2,2,4,3,3,5,7}[id];
        int height=new int[]{7,8,6,8,9,10,15}[id];
        int radius=new int[]{9,10,11,12,13,14,17}[id];
        double dist=new double[]{10.7,12.5,11.4,13.55,16.5,16.6,22.4}[id];
        var base=new BlockPos(30+id*52,181,21+id*68);
        double phi=Math.toRadians(id%2==0?25:-24);
        p.teleportTo(level,base.getX()+.5+Math.sin(phi)*dist,base.getY()+height*.75+2.3,base.getZ()+.5+deep-Math.cos(phi)*dist,
                     (float)Math.toDegrees(phi),id==6?11:15);
        for(int i=-radius;i<=radius;i++)for(int j=-radius;j<=radius;j++){
            double r=Math.sqrt(i*i+j*j);
            if(r>radius+.34)continue;
            var ground=base.offset(i,-1,deep+j);
            Block mat=switch((int)(r+.5)){
                case 0->Blocks.SEA_LANTERN;
                default->r>radius-1?Blocks.QUARTZ_BRICKS:r>radius-1.65?state("underneathtime:star_inlay").getBlock()
                    :r>radius-2.34?Blocks.SMOOTH_QUARTZ:
                    (Math.abs(i)==Math.abs(j)&&Math.abs(j)%3==2||i%4==0&&j%4==0)?Blocks.SEA_LANTERN
                    :(i==0||j==0||Math.abs(i)==Math.abs(j))?Blocks.POLISHED_DIORITE:Blocks.DEEPSLATE_TILES;
            };
            level.setBlock(ground,mat.defaultBlockState(),Block.UPDATE_CLIENTS);
            if(r>radius-1.65)level.setBlock(ground.below(),Blocks.DEEPSLATE_BRICKS.defaultBlockState(),Block.UPDATE_CLIENTS);
        }
        for(int i=0;i<12;i++){
            double angle=i*Math.PI/6;
            int x=(int)Math.round(Math.cos(angle)*(radius-.4)),z=(int)Math.round(Math.sin(angle)*(radius-.4));
            var foot=base.offset(x,0,deep+z);
            int h=z>radius/3?height-1:z>=0?3:0;
            if(h==0)continue;
            for(int y=0;y<=h+1;y++){
                Block mat=y==0?Blocks.CHISELED_QUARTZ_BLOCK:y==h-1?Blocks.CUT_COPPER:y==h?Blocks.SEA_LANTERN:
                    y>h?Blocks.END_ROD:Blocks.QUARTZ_PILLAR;
                level.setBlock(foot.above(y),mat.defaultBlockState(),Block.UPDATE_CLIENTS);
            }
        }
        try{
            String key="ut_"+KEYS[id];
            var shape=parse(ROOT.resolve("machinery").resolve(key+".json")).getAsJsonArray("parts");
            var recipe=parse(ROOT.resolve("recipes").resolve(key+"_"+MAIN[id]+".json"));
            var b=new Batch(id,base,shape,recipe,"");
            b.place();
            display=b;finishedRecipe=false;dais=base;presented=id;
            LOG.info("UAH {} stand {} placed at {} looking {}",id,key,base,level.getBlockState(base));
        }catch(Exception ex){throw new IllegalStateException(ex);}
    }
    private static void showTick(TickEvent.ServerTickEvent event){
        if(event.phase!=TickEvent.Phase.END || level==null || level.getServer()!=event.getServer())return;
        if(display==null)return;
        age++;
        try{
            if(finishedRecipe)return;
            int t=age-display.spawned;
            if(t==54)LOG.info("UAH {} real controller {}",presented,level.getBlockState(dais));
            if(display.advance()){finishedRecipe=true;LOG.info("UAH {} complete",presented);}
        }catch(Exception ex){LOG.error("UAH FAIL preview recipe",ex);display=null;}
    }

    private static final class Batch{
        final int index;
        final BlockPos pos;
        final JsonArray parts;
        final JsonObject recipe;
        final String label,upgrade;
        IItemHandler input,output;
        IFluidHandler tank;
        IEnergyStorage energy;
        int spawned,watts,duration,cost,supplied;
        String goal;
        int target;
        Batch(int n,BlockPos p,JsonArray parts,JsonObject data,String upgrade){
            this.index=n; this.pos=p; this.parts=parts; this.recipe=data; this.upgrade=upgrade;
            this.label=data.get("registryName").getAsString()+(upgrade.isEmpty()?"":"+"+upgrade);
        }
        void place(){
            for(JsonElement elt:parts){
                var part=elt.getAsJsonObject();
                BlockPos at=pos.offset(part.get("x").getAsInt(),part.get("y").getAsInt(),part.get("z").getAsInt());
                JsonElement options=part.get("elements");
                String id=(options.isJsonArray()?options.getAsJsonArray().get(0):options).getAsString();
                if(!upgrade.isEmpty() && at.equals(pos.above()))id="kubejs:mm_"+upgrade;
                BlockState s=state(id);
                BlockState placed=switch(id){
                    case "modularmachinery:blockinputbus" -> sized(s,INPUT[index]);
                    case "modularmachinery:blockoutputbus" -> sized(s,"tiny");
                    case "modularmachinery:blockfluidinputhatch" -> sized(s,LIQUID[index]);
                    case "modularmachinery:blockenergyinputhatch" -> sized(s,POWER[index]);
                    default -> s;
                };
                require(level.isEmptyBlock(at) && level.setBlock(at,placed,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE),"occupied "+at+" by "+level.getBlockState(at));
            }
            String id="modularmachinery:ut_"+KEYS[index]+"_controller";
            BlockState controller=state(id);
            require(level.isEmptyBlock(pos)&&level.setBlock(pos,controller,Block.UPDATE_CLIENTS),"controller "+pos);
            controller.getBlock().setPlacedBy(level,pos,controller,owner,new ItemStack(item(id)));
            input=level.getBlockEntity(pos.east()).getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.NORTH).resolve().orElseThrow();
            output=level.getBlockEntity(pos.west()).getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.NORTH).resolve().orElseThrow();
            tank=level.getBlockEntity(pos.east(2)).getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.NORTH).resolve().orElseThrow();
            energy=level.getBlockEntity(pos.west(2)).getCapability(ForgeCapabilities.ENERGY,Direction.NORTH).resolve().orElseThrow();
            int slot=0;
            for(JsonElement elt:recipe.getAsJsonArray("requirements")){
                JsonObject req=elt.getAsJsonObject();
                switch(req.get("type").getAsString()){
                    case "modularmachinery:energy" -> watts=req.get("energyPerTick").getAsInt();
                    case "modularmachinery:item" -> {
                        int amount=req.get("amount").getAsInt();
                        String iid=req.get("item").getAsString();
                        if(req.get("io-type").getAsString().equals("input")){
                            require(input.insertItem(slot++,new ItemStack(item(iid),amount),false).isEmpty(),"input "+iid+" slots="+input.getSlots());
                        }else {goal=iid; target=amount;}
                    }
                    case "modularmachinery:fluid" -> {
                        int amount=req.get("amount").getAsInt();
                        var fluid=ForgeRegistries.FLUIDS.getValue(new ResourceLocation(req.get("fluid").getAsString()));
                        int filled=tank.fill(new FluidStack(fluid,amount),IFluidHandler.FluidAction.EXECUTE);
                        require(filled==amount,"fluid accepted="+filled+" called="+amount+" capacity="+tank.getTankCapacity(0));
                    }
                    default -> throw new IllegalStateException(req.toString());
                }
            }
            duration=recipe.get("recipeTime").getAsInt();
            if(upgrade.equals("accelerator")){duration/=2;watts*=3;}
            if(upgrade.equals("reclaimer")){duration=duration*5/4;watts/=2;}
            cost=watts*duration;
            spawned=age;
        }
        boolean advance(){
            int ticks=age-spawned;
            var st=output.getStackInSlot(0);
            var b=level.getBlockState(pos);
            boolean formed=Boolean.TRUE.equals(b.getValue((net.minecraft.world.level.block.state.properties.BooleanProperty)
                    b.getBlock().getStateDefinition().getProperty("formed")));
            if(!st.isEmpty()){
                require(formed && st.is(item(goal))&&st.getCount()==target,"output "+st+" expected "+goal+" x"+target+" formed="+formed);
                int used=supplied-energy.getEnergyStored();
                require(used==cost,"energy used "+used+" expected "+cost);
                require(tank.getFluidInTank(0).isEmpty(),"excess fluid");
                for(int i=0;i<input.getSlots();i++)require(input.getStackInSlot(i).isEmpty(),"excess materials");
                LOG.info("UAM PASS {} -> {} x{} ticks={} consumed={} FE {}",label,goal,target,ticks,used,pos);
                return true;
            }
            if(ticks>duration+210 || (!formed && ticks>150)){
                var tag=level.getBlockEntity(pos).saveWithoutMetadata();
                throw new IllegalStateException("tick="+ticks+" state="+b+" bound="+tag.getString("machineName")
                    +" active="+tag.getString("recipeName")+" status="+tag.getString("statusMessage")
                    +" progress="+tag.getInt("recipeTicks")+"/"+tag.getInt("recipeDuration")+" energy="+energy.getEnergyStored());
            }
            if(ticks==100 && formed)
                LOG.info("UAM formed {} slot count={} fluid cap={} FE cap={}",label,input.getSlots(),tank.getTankCapacity(0),energy.getMaxEnergyStored());
            supplied+=energy.receiveEnergy(watts,false);
            return false;
        }
    }
}
