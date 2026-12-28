package cn.mukai.utprobe;

import com.google.gson.*;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.items.*;
import net.minecraftforge.items.wrapper.RecipeWrapper;
import net.minecraftforge.registries.ForgeRegistries;
import org.apache.commons.lang3.tuple.Pair;
import org.slf4j.Logger;
import java.io.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Production-only integration fixture. Not for distribution. In a fresh local Audit-* save,
 * with -Dua.enabled=true -Dua.foundry=<absolute catalog.json>, call run(p) on the server thread.
 * Poll done / success / summary for up to 3,200 server ticks. The catalogue is read as data.
 * No files are written here. A test-only motor, FE feed and preselected input stacks supply
 * live machines. acceptedFE includes energy left in their storage. Never distribute the probe.
 *
 * foundry1 passed in 1,183 ticks. Of 150 recipes, 66 workstation and two mechanical grids
 * used matches + assemble, ten Create recipes used RecipeApplier, and 72 batches completed
 * in-world (two furnaces, seven Create, 13 IE, 19 Mekanism, nine AE2, 22 Thermal).
 * Thermal's generic result is AIR. Both its native result lists and live outputs are checked.
 * This tests recipe execution. Material acquisition and long-term factory throughput are separate.
 */
public final class FoundryCheck {
    private static final Logger LOG=LogUtils.getLogger();
    private static final int BUDGET=3200;
    private static final String CREATE="com.simibubi.create.";
    private static final String IE="blusunrize.immersiveengineering.";
    private static final String MEK="mekanism.api.";
    private static FoundryCheck active;
    public static volatile boolean done,success;
    public static volatile String summary="";
    public static volatile BlockPos centre;
    public static volatile int live,completed;
    private final ServerPlayer player;
    private final ServerLevel world;
    private final MinecraftServer server;
    private final List<Station> queue=new ArrayList<>(), running=new ArrayList<>();
    private final Map<String,Integer> checked=new TreeMap<>(), processed=new TreeMap<>();
    private final List<String> faults=new ArrayList<>();
    private int ticks,loaded,verified,air,substitutions,completedBatches,scans,expected,issued,ieCount;
    private boolean siteReady;

    private FoundryCheck(ServerPlayer p) {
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
        done=false;success=false;live=completed=0;centre=null;
        if(!isolated(p) || p.serverLevel().dimension()!=Level.OVERWORLD) {
            summary="UAF skipped outside disposable private Audit-* overworld";
            LOG.warn(summary);done=true;return;
        }
        var test=new FoundryCheck(p);
        try {
            test.examine(readCatalog());
            MinecraftForge.EVENT_BUS.register(test);
            active=test;
            LOG.info("UAF loaded={} verified={} vanillaResultAir={} substitutions={} stations={} byType={}",
                    test.loaded,test.verified,test.air,test.substitutions,test.queue.size(),test.checked);
        } catch(Throwable error) {
            test.fail("setup",error);
            test.finish();
        }
    }
    private static JsonObject readCatalog() throws Exception {
        String src=System.getProperty("ua.foundry","");
        Path path=src.isBlank()?FMLPaths.GAMEDIR.get().resolve("foundry-catalog.json"):Path.of(src);
        if(Files.isRegularFile(path)) {
            require(Set.of("catalog.json","foundry-catalog.json").contains(path.getFileName().toString())
                    && Files.size(path)<2_000_000,"Expected the foundry catalogue");
            return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
        }
        try(var stream=FoundryCheck.class.getResourceAsStream("/foundry-catalog.json")) {
            require(stream!=null,"Supply -Dua.foundry=<catalog.json> or /foundry-catalog.json");
            return JsonParser.parseReader(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
    private static void require(boolean valid,String why) {
        if(!valid) throw new IllegalStateException(why);
    }
    private void fail(String id,Throwable error) {
        String why=id+" "+error;
        faults.add(why);LOG.error("UAF FAIL "+why,error);
    }

    // Third-party machine interfaces are reached through their release API names only.
    private static Class<?> type(String path) {
        try {return Class.forName(path);}
        catch(Exception e) {throw new IllegalStateException("Class "+path,e);}
    }
    private static Class<?> boxed(Class<?> cls) {
        if(cls==int.class) return Integer.class;
        if(cls==boolean.class) return Boolean.class;
        if(cls==double.class) return Double.class;
        if(cls==float.class) return Float.class;
        if(cls==long.class) return Long.class;
        return cls;
    }
    private static final Map<String,Method> API=new HashMap<>();
    private static Object invoke(Object obj,String method,Object... params) {
        var c=obj instanceof Class<?> k?k:obj.getClass();
        StringBuilder key=new StringBuilder(c.getName()).append('#').append(method);
        for(var p:params) key.append('/').append(p==null?"null":p.getClass().getName());
        Method hit=API.get(key.toString());
        if(hit==null) {
            outer:for(Class<?> owner=c;owner!=null;owner=owner.getSuperclass()) {
                for(Method m:owner.getDeclaredMethods()) if(accepts(m,method,params)) {hit=m;break outer;}
            }
            if(hit==null) for(Method m:c.getMethods()) if(accepts(m,method,params)) {hit=m;break;}
            require(hit!=null,"Missing method "+key);
            hit.trySetAccessible();API.put(key.toString(),hit);
        }
        try {return hit.invoke(obj instanceof Class<?>?null:obj,params);}
        catch(ReflectiveOperationException e) {throw new IllegalStateException("Cannot invoke "+key,e.getCause()==null?e:e.getCause());}
    }
    private static boolean accepts(Method m,String name,Object[] args) {
        if(!m.getName().equals(name) || m.getParameterCount()!=args.length || m.isBridge()) return false;
        var p=m.getParameterTypes();
        for(int k=0;k<p.length;k++) if(args[k]!=null?!boxed(p[k]).isInstance(args[k]):p[k].isPrimitive()) return false;
        return true;
    }
    private static Object value(Object obj,String name) {
        var cls=obj instanceof Class<?> k?k:obj.getClass();
        try {
            Field f=cls.getDeclaredField(name);
            f.trySetAccessible();
            return f.get(obj instanceof Class<?>?null:obj);
        } catch(ReflectiveOperationException e) {throw new IllegalStateException(cls+"."+name,e);}
    }
    private static List<?> list(Object obj,String name) {return (List<?>)invoke(obj,name);}
    private static Object construct(String path) throws ReflectiveOperationException {
        return type(path).getConstructor().newInstance();
    }
    private static ResourceLocation id(String text) {
        return Objects.requireNonNull(ResourceLocation.tryParse(text),text);
    }
    private static ItemStack stack(String name,int count) {
        Item it=ForgeRegistries.ITEMS.getValue(id(name));
        require(it!=null && it!=Items.AIR && count>0,"Unknown item "+name);
        return new ItemStack(it,count);
    }
    private static ItemStack stack(String name) {return stack(name,1);}
    private static FluidStack fluid(JsonObject input) {
        FluidStack fluid=new FluidStack(Objects.requireNonNull(ForgeRegistries.FLUIDS.getValue(id(input.get("fluid").getAsString()))),
                input.get("amount").getAsInt());
        require(!fluid.isEmpty(),"Empty fluid "+input);
        return fluid;
    }
    private static ItemStack ingredient(JsonElement raw) {
        if(raw.isJsonPrimitive()) return stack(raw.getAsString());
        JsonObject spec=raw.getAsJsonObject();
        int amount=spec.has("count")?spec.get("count").getAsInt():1;
        if(spec.has("ingredient")) return ingredient(spec.get("ingredient")).copyWithCount(amount);
        if(spec.has("item")) return stack(spec.get("item").getAsString(),amount);
        ItemStack[] candidates=Ingredient.fromJson(raw).getItems();
        require(candidates.length>0,"Empty ingredient "+raw);
        return candidates[0].copyWithCount(amount);
    }
    private static BlockState block(String name) {
        Block b=ForgeRegistries.BLOCKS.getValue(id(name));
        require(b!=null && b!=Blocks.AIR,"Missing block "+name);
        return b.defaultBlockState();
    }
    private static <T extends Comparable<T>> BlockState set(BlockState state,Property<T> key,String name) {
        return state.setValue(key,key.getValue(name).orElseThrow());
    }
    private static BlockState with(BlockState state,String key,String name) {
        return set(state,Objects.requireNonNull(state.getBlock().getStateDefinition().getProperty(key),key),name);
    }
    private static boolean same(ItemStack a,ItemStack b) {
        return !a.isEmpty() && a.is(b.getItem()) && a.getCount()==b.getCount();
    }
    private static boolean sameFluid(FluidStack a,FluidStack b) {
        return !a.isEmpty() && a.isFluidEqual(b) && a.getAmount()==b.getAmount();
    }
    private static String what(ItemStack item) {return ForgeRegistries.ITEMS.getKey(item.getItem())+" x"+item.getCount();}

    private final class Entry {
        final String key,kind,domain,name;
        final JsonObject data;
        final Recipe<?> actual;
        final List<ItemStack> inputs=new ArrayList<>();
        ItemStack item=ItemStack.EMPTY;
        FluidStack inputFluid=FluidStack.EMPTY,outputFluid=FluidStack.EMPTY;
        Entry(String key,JsonObject data,Recipe<?> recipe) {
            this.key=key;this.data=data;this.actual=recipe;
            kind=data.get("type").getAsString();
            domain=id(kind).getNamespace();name=id(kind).getPath();
            JsonElement result=data.get(data.has("output")?"output":data.has("results")?"results":"result");
            if(result.isJsonArray()) {
                require(result.getAsJsonArray().size()==1,"Expected one output");
                result=result.getAsJsonArray().get(0);
            }
            if(result.isJsonObject() && result.getAsJsonObject().has("fluid")) outputFluid=fluid(result.getAsJsonObject());
            else item=ingredient(result);
            if(data.has("pattern")) return;
            if(data.has("ingredients")) {
                var raw=data.get("ingredients");
                if(raw.isJsonObject()) for(String where:List.of("top","middle","bottom")) input(raw.getAsJsonObject().get(where));
                else for(var a:raw.getAsJsonArray()) input(a);
            } else {
                for(String field:List.of("input","input0","input1","mainInput","extraInput","ingredient"))
                    if(data.has(field)) input(data.get(field));
            }
            require(!inputFluid.isEmpty() || !inputs.isEmpty(),"Recipe without inputs");
        }
        void input(JsonElement a) {
            if(a.isJsonObject() && a.getAsJsonObject().has("fluid")) inputFluid=fluid(a.getAsJsonObject());
            else inputs.add(ingredient(a));
        }
        void result(ItemStack got) {require(same(got,item),"Expected "+what(item)+" got "+what(got));}
        void fluidResult(FluidStack got) {require(sameFluid(got,outputFluid),"Fluid output expected "+outputFluid+" got "+got);}
        void lookup(Object found) {
            require(found instanceof Recipe<?> r && r.getId().equals(actual.getId()),
                    "Wrong runtime selection "+(found instanceof Recipe<?> r?r.getId():found));
        }
        String output() {return item.isEmpty()?ForgeRegistries.FLUIDS.getKey(outputFluid.getFluid())+" "+outputFluid.getAmount()+" mB":what(item);}
    }

    private void examine(JsonObject catalog) throws Exception {
        Set<String> keys=new HashSet<>(), replaced=new HashSet<>();
        catalog.getAsJsonArray("removed").forEach(e->replaced.add(e.getAsString()));
        var book=catalog.getAsJsonArray("book");
        require(book.size()==150 && replaced.size()==21,"Unexpected catalogue size");
        for(var spec:book) {
            JsonObject page=spec.getAsJsonObject();
            String key=page.get("id").getAsString();
            try {
                require(keys.add(key),"Duplicate key");
                Recipe<?> recipe=world.getRecipeManager().byKey(id(key)).orElseThrow(()->new IllegalStateException("Missing recipe"));
                loaded++;
                Entry e=new Entry(key,page.getAsJsonObject("recipe"),recipe);
                ResourceLocation rt=ForgeRegistries.RECIPE_SERIALIZERS.getKey(recipe.getSerializer());
                require(id(e.kind).equals(rt),"Unexpected serializer "+rt+" for "+e.kind);
                ItemStack visible=recipe.getResultItem(world.registryAccess());
                if(visible.isEmpty()) {
                    require(e.domain.equals("thermal"),"Empty output on "+e.kind);
                    air++;
                } else e.result(visible);
                switch(e.domain) {
                    case "minecraft" -> {
                        if(e.name.startsWith("crafting")) crafting(e);
                        else {
                            exercise(e,new SimpleContainer(e.inputs.get(0).copy()),true);
                            require(((AbstractCookingRecipe)recipe).getCookingTime()==e.data.get("cookingtime").getAsInt(),
                                    "Unexpected cook time");
                        }
                    }
                    case "create" -> create(e);
                    case "thermal" -> thermal(e);
                    case "immersiveengineering" -> immersive(e);
                    case "mekanism" -> mekanism(e);
                    case "ae2" -> ae(e);
                    default -> throw new IllegalArgumentException("Unknown type "+e.kind);
                }
                if(replaced.contains(key)) substitutions++;
                verified++; checked.merge(e.domain,1,Integer::sum);
                if(physical(e)) queue.add(new Station(e));
                LOG.info("UAF check {} via={} display={} output={}",key,e.kind,visible.isEmpty()?"AIR/native API":"item",e.output());
            } catch(Throwable error) {fail(key,error);}
        }
        expected=queue.size();
        require(!queue.isEmpty(),"No live fixtures");
    }

    @SuppressWarnings({"unchecked","rawtypes"})
    private void exercise(Entry e,Container grid,boolean assemble) {
        Recipe r=e.actual;
        require(r.matches(grid,world),"Runtime predicate refused catalogue input");
        if(assemble) e.result(r.assemble(grid,world.registryAccess()));
        Optional<?> first=world.getRecipeManager().getRecipeFor(r.getType(),grid,world);
        e.lookup(first.orElse(null));
        scans++;
    }
    private void crafting(Entry e) throws Exception {
        var menu=new AbstractContainerMenu(null,-1) {
            public ItemStack quickMoveStack(Player p,int index) {return ItemStack.EMPTY;}
            public boolean stillValid(Player p) {return true;}
        };
        CraftingContainer grid=new TransientCraftingContainer(menu,3,3);
        if(e.name.equals("crafting_shapeless")) {
            for(int i=0;i<e.inputs.size();i++) grid.setItem(i,e.inputs.get(i).copy());
        } else {
            var rows=e.data.getAsJsonArray("pattern");
            var keys=e.data.getAsJsonObject("key");
            boolean mechanical=e.domain.equals("create");
            String root=CREATE+"content.kinetics.crafter.";
            Object group=mechanical?construct(root+"RecipeGridHandler$GroupedItems"):null;
            @SuppressWarnings("unchecked") Map<Pair<Integer,Integer>,ItemStack> cells=mechanical?
                    (Map<Pair<Integer,Integer>,ItemStack>)value(group,"grid"):null;
            for(int y=0;y<rows.size();y++) {
                String row=rows.get(y).getAsString();
                for(int x=0;x<row.length();x++) {
                    char c=row.charAt(x);
                    ItemStack s=c==' '?ItemStack.EMPTY:ingredient(keys.get(""+c));
                    if(mechanical) cells.put(Pair.of(x,rows.size()-1-y),s);
                    else grid.setItem(y*3+x,s);
                }
            }
            if(mechanical) {
                invoke(group,"calcStats");
                grid=(CraftingContainer)type(root+"MechanicalCraftingInventory").getConstructor(group.getClass()).newInstance(group);
            }
        }
        exercise(e,grid,true);
        grid.clearContent();
        @SuppressWarnings("unchecked") Recipe<Container> test=(Recipe<Container>)e.actual;
        require(!test.matches(grid,world),"Crafts on an empty grid");
    }
    private void create(Entry e) throws Exception {
        if(e.name.equals("mechanical_crafting")) {crafting(e);return;}
        if(e.name.equals("mixing")) {
            // Consumption, fluid handling and heat are checked in an actual motor-driven basin.
            var out=list(e.actual,"rollResults");
            require(out.size()==1,"Wrong mixer outputs");e.result((ItemStack)out.get(0));return;
        }
        Container wrapper=e.name.equals("splashing")
                ?(Container)construct(CREATE+"content.kinetics.fan.processing.SplashingRecipe$SplashingWrapper")
                :new RecipeWrapper(new ItemStackHandler(e.inputs.size()));
        for(int i=0;i<e.inputs.size();i++) wrapper.setItem(i,e.inputs.get(i).copy());
        exercise(e,wrapper,false);
        var out=(List<?>)invoke(type(CREATE+"foundation.recipe.RecipeApplier"),"applyRecipeOn",world,e.inputs.get(0).copy(),e.actual);
        require(out.size()==1,"Create API output size "+out);e.result((ItemStack)out.get(0));
        if(e.data.has("processingTime")) require(e.data.get("processingTime").getAsInt()==(Integer)invoke(e.actual,"getProcessingDuration"),
                "Wrong Create duration");
    }
    private void thermal(Entry e) {
        var items=list(e.actual,"getOutputItems");
        var fluids=list(e.actual,"getOutputFluids");
        require(items.size()+fluids.size()==1,"Thermal output arity "+items+"/"+fluids);
        if(!e.item.isEmpty()) e.result((ItemStack)items.get(0));else e.fluidResult((FluidStack)fluids.get(0));
        require(((Integer)invoke(e.actual,"getEnergy"))==e.data.get("energy").getAsInt(),"Thermal energy");
    }
    private void immersive(Entry e) {
        String base=IE+"api.crafting.";
        ItemStack a=e.inputs.get(0);
        switch(e.name) {
            case "alloy" -> {
                ItemStack b=e.inputs.get(1);
                e.lookup(invoke(type(base+"AlloyRecipe"),"findRecipe",world,a,b,null));
                require((Boolean)invoke(e.actual,"matches",b,a),"Alloy reverse order");
            }
            case "metal_press" -> {
                ItemStack mold=ingredient(e.data.get("mold"));
                e.lookup(invoke(type(base+"MetalPressRecipe"),"findRecipe",mold,a,world));
                require(invoke(type(base+"MetalPressRecipe"),"findRecipe",ItemStack.EMPTY,a,world)==null,"Press accepted no mold");
            }
            case "crusher" -> {
                e.lookup(invoke(type(base+"CrusherRecipe"),"findRecipe",world,a));
                var outputs=list(e.actual,"getActualItemOutputs");
                require(outputs.size()==1,"Unexpected byproduct");e.result((ItemStack)outputs.get(0));
            }
            default -> throw new IllegalArgumentException(e.kind);
        }
    }
    private void mekanism(Entry e) {
        Object[] inputs=e.inputs.toArray();
        require((Boolean)invoke(e.actual,"test",inputs),"Mekanism input rejected");
        e.result((ItemStack)invoke(e.actual,"getOutput",inputs));
        inputs[0]=ItemStack.EMPTY;
        require(!(Boolean)invoke(e.actual,"test",inputs),"Mekanism accepted empty feed");
    }
    private void ae(Entry e) {
        String[] fields=e.name.equals("charger")?new String[]{"getIngredient"}:
                new String[]{"getTopOptional","getMiddleInput","getBottomOptional"};
        for(int i=0;i<fields.length;i++) require(((Ingredient)invoke(e.actual,fields[i])).test(e.inputs.get(i)),
                "Wrong AE2 input position "+fields[i]);
        if(e.name.equals("inscriber")) require(((Enum<?>)invoke(e.actual,"getProcessType")).name()
                .equalsIgnoreCase(e.data.get("mode").getAsString()),"Wrong press consumption mode");
        e.result((ItemStack)invoke(e.actual,"getResultItem"));
    }
    private static boolean physical(Entry e) {
        return switch(e.domain) {
            case "create" -> Set.of("pressing","milling","mixing").contains(e.name);
            case "minecraft" -> !e.name.startsWith("crafting");
            default -> true;
        };
    }

    // The isolated bench is above the tallest block in its footprint. No existing blocks are removed.
    private void site() {
        int x=(player.getBlockX()>>4)*16+8,z=(player.getBlockZ()>>4)*16+8,y=180;
        for(int i=-27;i<=27;i++) for(int j=-27;j<=27;j++)
            y=Math.max(y,world.getHeight(Heightmap.Types.WORLD_SURFACE,x+i,z+j)+4);
        require(y<world.getMaxBuildHeight()-26,"Insufficient overhead space");
        centre=new BlockPos(x,y,z);
        LOG.info("UAF building at {} in {}",centre,world.dimension().location());
        siteReady=true;
    }
    private void put(BlockPos pos,BlockState state) {
        require(world.getBlockState(pos).isAir(),"Occupied test block "+pos);
        require(world.setBlock(pos,state,3),"Placement failed "+pos+" "+state);
    }
    private BlockEntity entity(BlockPos pos) {
        return Objects.requireNonNull(world.getBlockEntity(pos),"No block entity at "+pos+" "+world.getBlockState(pos));
    }
    private static IItemHandler itemBus(BlockEntity be) {
        for(Direction d:new Direction[]{Direction.UP,null,Direction.NORTH,Direction.SOUTH,Direction.WEST,Direction.EAST,Direction.DOWN}) {
            var cap=be.getCapability(ForgeCapabilities.ITEM_HANDLER,d);
            if(cap.isPresent()) return cap.orElseThrow(IllegalStateException::new);
        }
        throw new IllegalStateException("No item capability "+be.getClass());
    }
    private static void insert(IItemHandler handler,int n,ItemStack in) {
        var remainder=handler.insertItem(n,in.copy(),false);
        require(remainder.isEmpty(),"Input refused slot="+n+" stack="+what(in)+" leftover="+what(remainder));
    }
    private static void fill(IFluidHandler handler,FluidStack in) {
        int put=handler.fill(in.copy(),IFluidHandler.FluidAction.EXECUTE);
        require(put==in.getAmount(),"Fluid input accepted "+put+" of "+in.getAmount());
    }
    private static IEnergyStorage energy(BlockEntity be) {
        for(Direction d:Direction.values()) {
            var cap=be.getCapability(ForgeCapabilities.ENERGY,d);
            var storage=cap.resolve().orElse(null);
            if(storage!=null && storage.canReceive()) return storage;
        }
        var none=be.getCapability(ForgeCapabilities.ENERGY).resolve().orElse(null);
        require(none!=null && none.canReceive(),"No FE input "+be.getBlockState());
        return none;
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void tick(TickEvent.ServerTickEvent event) {
        if(active!=this || event.phase!=TickEvent.Phase.END || event.getServer()!=server) return;
        try {
            require(isolated(player) && player.serverLevel()==world,"Left private single-player overworld");
            require(++ticks<BUDGET,"Exceeded "+BUDGET+" ticks");
            if(!siteReady) site();
            if(ticks<18) return;
            for(int j=0;j<2 && issued<queue.size();j++) {
                var s=queue.get(issued++);
                try {
                    s.place();
                    running.add(s);
                } catch(Throwable error) {fail("place "+s.e.key,error);}
            }
            for(var it=running.iterator();it.hasNext();) {
                Station s=it.next();
                try {
                    if(!s.advance()) continue;
                    processed.merge(s.e.domain,1,Integer::sum);
                    completed=++completedBatches;
                    LOG.info("UAF batch {} ticks={} acceptedFE={} result={} at={}",s.e.key,s.time,s.energyIn,s.e.output(),s.pos.toShortString());
                } catch(Throwable error) {fail("batch "+s.e.key+" "+s.diagnosis(),error);}
                it.remove();
            }
            live=running.size();
            if(ticks%300==0) LOG.info("UAF ticks={} completed={} live={}",ticks,completed,live);
            if(issued==queue.size() && running.isEmpty()) finish();
        } catch(Throwable t) {
            fail("tick",t);finish();
        }
    }
    @SubscribeEvent
    public void stopping(ServerStoppingEvent event) {
        if(active==this && event.getServer()==server) {
            fail("stopping",new IllegalStateException("Test interrupted"));finish();
        }
    }
    private void finish() {
        if(active==this) {
            active=null;
            MinecraftForge.EVENT_BUS.unregister(this);
        }
        success=faults.isEmpty() && verified==150 && loaded==150 && substitutions==21 && expected==72 && completedBatches==expected;
        summary="UAF "+(success?"PASS":"FAIL")+" loaded="+loaded+" tested="+verified+" AIR="+air+" substitutions="+substitutions+
                " selected="+scans+" physical="+completedBatches+"/"+expected+" byType="+processed+" errors="+faults.size()+" ticks="+ticks;
        if(success) LOG.info(summary);else LOG.error("{} failures={}",summary,faults);
        done=true;
    }

    private final class Station {
        final Entry e;
        BlockPos pos;
        BlockEntity machine,motor,operator;
        Object inventory,ieState;
        List<?> slots;
        IEnergyStorage supply;
        int time, feedTick;
        long energyIn;
        boolean started;
        final List<BlockPos> parts=new ArrayList<>();

        Station(Entry e) {this.e=e;}
        private BlockEntity install(BlockPos position,BlockState state) {
            put(position,state);
            return entity(position);
        }
        void place() throws Exception {
            if(e.domain.equals("immersiveengineering")) {
                int n=ieCount++;
                pos=centre.offset(n%4*12-18,12,n/4*12-18);
                installMultiblock();
                return;
            }
            int n=issued-1-ieCount;
            pos=centre.offset(n%8*5-18,0,n/8*5-18);
            for(int x=-1;x<=1;x++) for(int z=-1;z<=1;z++)
                put(pos.offset(x,-2,z),(x==0&&z==0?Blocks.SEA_LANTERN:Blocks.POLISHED_DEEPSLATE).defaultBlockState());
            switch(e.domain) {
                case "minecraft" -> machine=install(pos,block(e.name.equals("blasting")?"minecraft:blast_furnace":"minecraft:furnace"));
                case "thermal" -> machine=install(pos,block("thermal:machine_"+e.name));
                case "mekanism" -> machine=install(pos,block("mekanism:"+switch(e.name) {
                    case "crushing" -> "crusher";
                    case "combining" -> "combiner";
                    case "enriching" -> "enrichment_chamber";
                    default -> throw new IllegalArgumentException(e.kind);
                }));
                case "ae2" -> machine=install(pos,block(e.kind));
                case "create" -> installKinetics();
                default -> throw new IllegalArgumentException(e.kind);
            }
        }
        private BlockEntity creativeMotor(BlockPos at,Direction towards) {
            return install(at,with(block("create:creative_motor"),"facing",towards.getName()));
        }
        private void installKinetics() {
            switch(e.name) {
                case "mixing" -> {
                    if(e.data.has("heatRequirement")) {
                        var burner=install(pos.below(),with(block("create:blaze_burner"),"blaze","smouldering"));
                        require((Boolean)invoke(burner,"tryUpdateFuel",new ItemStack(Items.COAL),false,false),"Burner ignition failed");
                    }
                    machine=install(pos,block("create:basin"));
                    operator=install(pos.above(2),block("create:mechanical_mixer"));
                    install(pos.above(2).east(),with(block("create:cogwheel"),"axis","y"));
                    motor=creativeMotor(pos.above(3).east(),Direction.DOWN);
                }
                case "pressing" -> {
                    machine=install(pos,block("create:depot"));
                    operator=install(pos.above(2),with(block("create:mechanical_press"),"facing","north"));
                    motor=creativeMotor(pos.above(2).south(),Direction.NORTH);
                }
                case "milling" -> {
                    machine=operator=install(pos,block("create:millstone"));
                    motor=creativeMotor(pos.below(),Direction.UP);
                }
                default -> throw new IllegalArgumentException(e.kind);
            }
        }
        private void installMultiblock() throws Exception {
            String layout=switch(e.name) {
                case "metal_press" -> "MetalPressMultiblock";
                case "crusher" -> "CrusherMultiblock";
                case "alloy" -> "AlloySmelterMultiblock";
                default -> throw new IllegalArgumentException(e.kind);
            };
            var layouts=list(type(IE+"api.multiblocks.MultiblockHandler"),"getMultiblocks");
            Object template=layouts.stream().filter(x->x.getClass().getSimpleName().equals(layout)).findFirst()
                    .orElseThrow(()->new IllegalStateException("Missing IE template "+layout));
            for(int x=-5;x<=5;x++) for(int z=-5;z<=5;z++) {
                boolean rim=Math.max(Math.abs(x),Math.abs(z))==5;
                put(pos.offset(x,-1,z),(rim?Blocks.WAXED_CUT_COPPER:Blocks.POLISHED_DEEPSLATE).defaultBlockState());
            }
            var size=(net.minecraft.core.Vec3i)invoke(template,"getSize",world);
            var base=pos.offset(-size.getX()/2,0,-size.getZ()/2);
            for(var row:(List<?>)invoke(template,"getStructure",world)) {
                var info=(StructureTemplate.StructureBlockInfo)row;
                if(info.state().isAir()) continue;
                var at=base.offset(info.pos());
                put(at,info.state());
                if(info.nbt()!=null && world.getBlockEntity(at)!=null) entity(at).load(info.nbt().copy());
                parts.add(at);
            }
            var trigger=base.offset((BlockPos)invoke(template,"getTriggerOffset"));
            require((Boolean)invoke(template,"createStructure",world,trigger,Direction.SOUTH,player),"IE structure rejected "+layout);
            machine=entity(base.offset((BlockPos)invoke(template,"getMasterFromOriginOffset")));
            ieState=invoke(invoke(machine,"getHelper"),"getState");
            require(ieState!=null,"IE master has no state");
            LOG.info("UAF formed {} blocks={} master={} at={}",layout,parts.size(),ieState.getClass().getName(),pos.toShortString());
        }
        private void insertIE(ItemStack source) {
            for(BlockPos at:parts) {
                var part=world.getBlockEntity(at);
                if(part==null) continue;
                for(Direction side:Direction.values()) {
                    var input=part.getCapability(ForgeCapabilities.ITEM_HANDLER,side).resolve().orElse(null);
                    if(input==null) continue;
                    for(int i=0;i<input.getSlots();i++) if(input.insertItem(i,source.copy(),true).isEmpty()) {
                        insert(input,i,source);return;
                    }
                }
            }
            throw new IllegalStateException("No IE input accepted "+what(source));
        }
        private void feedThermal() {
            supply=(IEnergyStorage)invoke(machine,"getEnergyStorage");
            slots=list(machine,"inputSlots");
            for(int i=0;i<e.inputs.size();i++) insert((IItemHandler)slots.get(i),0,e.inputs.get(i));
            if(!e.inputFluid.isEmpty()) fill((IFluidHandler)list(machine,"inputTanks").get(0),e.inputFluid);
        }
        private void feedMek() {
            supply=energy(machine);
            slots=(List<?>)invoke(machine,"getInventorySlots",(Object)null);
            Object execute=value(type(MEK+"Action"),"EXECUTE"),external=value(type(MEK+"AutomationType"),"EXTERNAL");
            for(int i=0;i<e.inputs.size();i++) {
                var left=(ItemStack)invoke(slots.get(i),"insertItem",e.inputs.get(i).copy(),execute,external);
                require(left.isEmpty(),"Mekanism rejected input "+i+" "+what(left));
            }
            e.lookup(invoke(machine,"getRecipe",0));
        }
        private void feedAE() {
            supply=energy(machine);
            inventory=invoke(machine,"getInternalInventory");
            // CombinedInternalInventory stores top, bottom, side input, side output in that order.
            int[] idx=e.name.equals("charger")?new int[]{0}:new int[]{0,2,1};
            for(int i=0;i<idx.length;i++) {
                var left=(ItemStack)invoke(inventory,"insertItem",idx[i],e.inputs.get(i).copy(),false);
                require(left.isEmpty(),"AE input "+idx[i]+" rejected "+what(left));
            }
            if(e.name.equals("inscriber")) e.lookup(invoke(machine,"getTask"));
        }
        private void feedIE() throws Exception {
            if(e.name.equals("alloy")) {
                var inv=(IItemHandler)invoke(ieState,"getInventory");
                inventory=inv;
                insert(inv,0,e.inputs.get(0));insert(inv,1,e.inputs.get(1));insert(inv,2,new ItemStack(Items.COAL));
                e.lookup(invoke(ieState,"getRecipeForInput"));
            } else {
                supply=(IEnergyStorage)invoke(ieState,"getEnergy");
                if(e.name.equals("metal_press")) {
                    // Install only the tooling. Workpieces enter through the formed machine's Forge port.
                    ieState.getClass().getField("mold").set(ieState,ingredient(e.data.get("mold")));
                    machine.setChanged();
                }
                insertIE(e.inputs.get(0));
            }
        }
        private void feedCreate() {
            invoke(value(motor,"generatedSpeed"),"setValue",128);
            switch(e.name) {
                case "mixing" -> {
                    var inv=(IItemHandler)invoke(machine,"getInputInventory");
                    for(var s:e.inputs) require(ItemHandlerHelper.insertItemStacked(inv,s.copy(),false).isEmpty(),"Basin rejected "+what(s));
                    if(!e.inputFluid.isEmpty()) fill(machine.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.UP)
                            .orElseThrow(()->new IllegalStateException("No basin fluid capability")),e.inputFluid);
                    require((Boolean)invoke(type(CREATE+"content.processing.basin.BasinRecipe"),"match",machine,e.actual),
                            "Basin does not match "+e.key);
                }
                case "pressing" -> insert(itemBus(machine),0,e.inputs.get(0));
                case "milling" -> insert((IItemHandler)value(machine,"inputInv"),0,e.inputs.get(0));
                default -> throw new IllegalArgumentException(e.kind);
            }
        }
        private void start() throws Exception {
            switch(e.domain) {
                case "minecraft" -> {
                    var kiln=(Container)machine;
                    kiln.setItem(0,e.inputs.get(0).copy());kiln.setItem(1,new ItemStack(Items.COAL));
                }
                case "thermal" -> feedThermal();
                case "mekanism" -> feedMek();
                case "ae2" -> feedAE();
                case "create" -> feedCreate();
                case "immersiveengineering" -> feedIE();
            }
            started=true;feedTick=time;
        }

        private ItemStack first(IItemHandler handler) {
            for(int i=0;i<handler.getSlots();i++) {
                var found=handler.getStackInSlot(i);
                if(!found.isEmpty()) return found;
            }
            return ItemStack.EMPTY;
        }
        private ItemStack itemOut() {
            return switch(e.domain) {
                case "minecraft" -> ((Container)machine).getItem(2);
                case "thermal" -> first((IItemHandler)list(machine,"outputSlots").get(0));
                case "mekanism" -> (ItemStack)invoke(slots.get(e.inputs.size()),"getStack");
                case "ae2" -> {
                    int target=e.name.equals("charger")?0:3;
                    var out=(ItemStack)invoke(inventory,"getStackInSlot",target);
                    yield target==0 && out.is(e.inputs.get(0).getItem())?ItemStack.EMPTY:out;
                }
                case "create" -> switch(e.name) {
                    case "mixing" -> first((IItemHandler)invoke(machine,"getOutputInventory"));
                    case "milling" -> first((IItemHandler)value(machine,"outputInv"));
                    default -> {
                        var held=(ItemStack)invoke(machine,"getHeldItem");
                        yield held.is(e.inputs.get(0).getItem())?ItemStack.EMPTY:held;
                    }
                };
                case "immersiveengineering" -> {
                    if(inventory!=null) yield ((IItemHandler)inventory).getStackInSlot(3);
                    int count=0;
                    for(var it:world.getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(5.5,4,5.5)))
                        if(it.isAlive() && it.getItem().is(e.item.getItem())) count+=it.getItem().getCount();
                    yield count==0?ItemStack.EMPTY:new ItemStack(e.item.getItem(),count);
                }
                default -> throw new IllegalArgumentException(e.kind);
            };
        }
        private void checkSpent() {
            if(supply!=null) require(energyIn>0,"No FE received");
            if(e.domain.equals("thermal")) {
                for(int i=0;i<e.inputs.size();i++) {
                    var leftover=first((IItemHandler)slots.get(i));
                    boolean die=e.name.equals("press") && i==1;
                    require(die?same(leftover,e.inputs.get(i)):leftover.isEmpty(),"Thermal leftover "+i+" "+what(leftover));
                }
                if(!e.inputFluid.isEmpty()) require(((IFluidHandler)list(machine,"inputTanks").get(0))
                        .getFluidInTank(0).isEmpty(),"Thermal fluid not debited");
            }
            if(e.domain.equals("mekanism")) for(int i=0;i<e.inputs.size();i++)
                require(((ItemStack)invoke(slots.get(i),"getStack")).isEmpty(),"Mekanism unused slot "+i);
            if(e.domain.equals("ae2") && e.name.equals("inscriber")) for(int i=0;i<3;i++)
                require(((ItemStack)invoke(inventory,"getStackInSlot",i)).isEmpty(),"AE2 press mode unused slot "+i);
            if(e.domain.equals("minecraft")) require(((Container)machine).getItem(0).isEmpty(),"Unspent furnace input");
            if(e.domain.equals("immersiveengineering") && inventory!=null) {
                var in=(IItemHandler)inventory;
                require(in.getStackInSlot(0).isEmpty() && in.getStackInSlot(1).isEmpty(),"Alloy smelter input not consumed");
            }
        }
        boolean advance() throws Exception {
            ++time;
            require(time<2650,"Station timeout");
            if(time<15 || !world.isPositionEntityTicking(pos)) return false;
            if(!started) start();
            if(supply!=null) energyIn+=supply.receiveEnergy(50000,false);
            if((time-feedTick)%4!=0) return false;
            if(!e.outputFluid.isEmpty()) {
                FluidStack out=((IFluidHandler)list(machine,"outputTanks").get(0)).getFluidInTank(0);
                if(out.isEmpty()) return false;
                e.fluidResult(out);
            } else {
                ItemStack product=itemOut();
                if(product.isEmpty()) return false;
                e.result(product);
            }
            checkSpent();
            return true;
        }
        String diagnosis() {
            StringBuilder msg=new StringBuilder("time="+time+" pos="+pos+" fed="+started+" FE="+energyIn);
            try {
                if(operator!=null) msg.append(" rpm=").append(invoke(operator,"getSpeed"));
                if(supply!=null) msg.append(" stored=").append(supply.getEnergyStored());
                if(machine!=null) {
                    CompoundTag data=machine.saveWithoutMetadata();
                    String s=data.toString();
                    msg.append(" nbt=").append(s,0,Math.min(1100,s.length()));
                }
            } catch(Throwable ignored) {}
            return msg.toString();
        }
    }
}
