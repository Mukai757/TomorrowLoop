package cn.mukai.utprobe;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;
import java.util.*;

/** Disposable integrated audit only. No production world, real player inventory or clock is modified. */
public final class AstralCheck {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String PREFIX = "kubejs:astral_";
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static class Reader extends FakePlayer {
        String bar;
        Reader(ServerLevel level) {
            super(level, new GameProfile(UUID.fromString("6429ae42-90f0-4e0d-976b-4005655f50a9"), "[AstralCheck]"));
        }
        @Override public void displayClientMessage(Component msg, boolean overlay) {
            if (overlay) bar = msg.getString().replaceAll("§.", "");
        }
    }
    private static final class FirstRoll extends LegacyRandomSource {
        int bound;
        FirstRoll() { super(915L); }
        @Override public int nextInt(int n) {
            if (bound == 0) bound = n;
            return 0;
        }
    }
    private static void require(boolean ok,String text) {
        if (!ok) throw new IllegalStateException("ASTRAL "+text);
    }
    private static Item item(String name) {
        Item it=ForgeRegistries.ITEMS.getValue(Objects.requireNonNull(ResourceLocation.tryParse(PREFIX + name)));
        require(it!=null && it!=Items.AIR, "item "+name);
        return it;
    }
    private static Block block(String id) {
        Block b=ForgeRegistries.BLOCKS.getValue(Objects.requireNonNull(ResourceLocation.tryParse(id)));
        require(b!=null && b!=Blocks.AIR,"block "+id);
        return b;
    }
    private static void soil(ServerLevel l, BlockPos at, boolean rich) {
        Block b=rich?block("farmersdelight:rich_soil_farmland"):Blocks.FARMLAND;
        l.setBlock(at.below(),b.defaultBlockState().setValue(FarmBlock.MOISTURE,7),FLAGS);
        require(l.getBlockState(at.below()).is(b),"soil "+at);
    }
    private static void sow(ServerLevel l,Reader farmer, BlockPos at,String name) {
        ItemStack seed=new ItemStack(item(name+"_seed"));
        require(seed.getItem() instanceof BlockItem,"seed type "+name);
        farmer.setItemInHand(InteractionHand.MAIN_HAND,seed);
        BlockHitResult hit=new BlockHitResult(Vec3.atCenterOf(at.below()),Direction.UP,at.below(),false);
        BlockPlaceContext ctx=new BlockPlaceContext(l,farmer,InteractionHand.MAIN_HAND,seed,hit);
        var result=((BlockItem)seed.getItem()).place(ctx);
        BlockState b=l.getBlockState(at);
        require(result.consumesAction() && b.is(block(PREFIX+name)) && b.canSurvive(l,at) && age(l,at)==0,
            "plant "+name+" on "+l.getBlockState(at.below())+" yielded "+result+" / "+b);
    }
    private static int age(ServerLevel l, BlockPos at) {
        BlockState b=l.getBlockState(at);
        require(b.hasProperty(BlockStateProperties.AGE_7),"age property "+b);
        return b.getValue(BlockStateProperties.AGE_7);
    }
    private static void grow(ServerLevel l,BlockPos at,int bound) {
        int before=age(l,at);
        FirstRoll roll=new FirstRoll();
        l.getBlockState(at).randomTick(l,at,roll);
        require(roll.bound==bound && age(l,at)==before+1,"growth "+at+" expected 1/"+bound+
                ", saw 1/"+roll.bound+" age "+before+" -> "+age(l,at)+" light "+l.getMaxLocalRawBrightness(at));
    }
    private static void harvest(ServerLevel l,BlockPos at,String seed,String produce) {
        var drops=Block.getDrops(l.getBlockState(at),l,at,null);
        require(drops.stream().anyMatch(s->s.is(item(seed))) && drops.stream().anyMatch(s->s.is(item(produce))),
            "mature drops "+at+" "+drops);
        LOG.info("ASTRAL harvest {} {}",at,drops);
    }
    private static void inspect(List<String> failures,ServerLevel l,Reader farmer,BlockPos at,String held,String... expected) {
        ItemStack instrument=new ItemStack(item(held));
        farmer.setItemInHand(InteractionHand.MAIN_HAND,instrument);
        farmer.bar=null;
        BlockState old=l.getBlockState(at);
        var hit=new BlockHitResult(Vec3.atCenterOf(at),Direction.UP,at,false);
        var interaction=ForgeHooks.onRightClickBlock(farmer,InteractionHand.MAIN_HAND,at,hit);
        LOG.info("ASTRAL inspect {} at {} -> {}, canceled={}, state={} -> {}, held={}",
            held,at,farmer.bar,interaction.isCanceled(),old,l.getBlockState(at),instrument);
        if (old!=l.getBlockState(at) || instrument.getCount()!=1 || instrument.hasTag())
            failures.add(held+" inspection mutated state");
        for(String word:expected) if (farmer.bar==null || !farmer.bar.contains(word))
            failures.add("missing '"+word+"' on "+held+" readout "+farmer.bar);
    }
    private static void food(Reader farmer,String id,int hunger,int... durations) {
        var stack=new ItemStack(item(id));
        var f=stack.getFoodProperties(farmer);
        require(f!=null && f.getNutrition()==hunger && f.getEffects().size()==durations.length &&
            (id.equals("field_roll") ? f.isFastFood() : f.canAlwaysEat()),"food "+id);
        int i=0;
        for(var e:f.getEffects()) require(e.getFirst()!=null && e.getFirst().getDuration()==durations[i++] &&
            e.getFirst().getAmplifier()==0 && e.getSecond()==1f,"effect "+id);
    }

    // Ars Nouveau's ordinary Recipe#getResultItem is empty. Check its public recipe fields at runtime.
    private static void ars(ServerLevel level,List<String> failures,String key,String expected,
                            int outputCount,int energy,int stands) {
        try {
            var id=Objects.requireNonNull(ResourceLocation.tryParse("kubejs:astral/"+key));
            var recipe=level.getRecipeManager().byKey(id).orElseThrow();
            Class<?> type=recipe.getClass();
            boolean center=key.startsWith("apparatus/");
            var result=(ItemStack)type.getField(center?"result":"output").get(recipe);
            int cost=type.getField(center?"sourceCost":"source").getInt(recipe);
            var pedestal=(List<?>)type.getField("pedestalItems").get(recipe);
            var input=(Ingredient)type.getField(center?"reagent":"input").get(recipe);
            LOG.info("ASTRAL recipe {} -> {} source={} stands={}",key,result,cost,pedestal.size());
            if (!result.is(item(expected)) || result.getCount()!=outputCount || cost!=energy ||
                pedestal.size()!=stands || input.getItems().length==0 ||
                pedestal.stream().anyMatch(o->!(o instanceof Ingredient i) || i.getItems().length==0))
                failures.add("malformed Ars recipe "+id);
        } catch(ReflectiveOperationException | RuntimeException ex) {
            failures.add("recipe probe "+key+": "+ex);
        }
    }

    /** Invoke on the server thread in daylight from WorldAudit.run(AstralCheck::run). */
    public static void run(ServerPlayer p) {
        var s=p.serverLevel().getServer();
        require(Boolean.getBoolean("ua.enabled") && s.isSingleplayer() && s.isSameThread() &&
            s.getWorldData().getLevelName().startsWith("Audit-"),"disposable Audit-* world required");
        ServerLevel l=s.overworld();
        BlockPos spawn=l.getSharedSpawnPos();
        BlockPos a=new BlockPos((spawn.getX()&~15)+8,l.getMaxBuildHeight()-17,(spawn.getZ()&~15)+8);
        BlockPos b=a.east(), c=a.offset(-2,0,2);
        List<BlockPos> cells=List.of(a,b,c);
        Map<BlockPos,BlockState> initial=new LinkedHashMap<>();
        for(BlockPos pos:cells) for(BlockPos layer:List.of(pos.below(),pos)) {
            require(l.getBlockState(layer).isAir(),"occupied "+layer);
            initial.put(layer,l.getBlockState(layer));
        }
        require(l.getMaxLocalRawBrightness(a)>=9,"run at daytime "+l.getDayTime());
        LOG.info("ASTRAL start {} daylight={}",a,l.getMaxLocalRawBrightness(a));
        try {
            Reader gardener=new Reader(l);
            gardener.setPos(a.getX()+2.5,a.getY(),a.getZ()+2.5);
            long count=l.getRecipeManager().getRecipes().stream()
                .filter(r->r.getId().toString().startsWith("kubejs:astral/")).count();
            require(count==63, "expected 63 recipes, got "+count);
            for(String name:List.of("ephemeris","verdant_core","orbit_weave"))
                require(new ItemStack(item(name)).getMaxStackSize()==64,"stack cap "+name);
            food(gardener,"field_roll",6,1800);
            food(gardener,"surveyor_pie",5,2400);
            food(gardener,"diver_ration",7,3600);
            food(gardener,"watch_supper",8,3600,1800);
            LOG.info("ASTRAL recipes, stack limits and four meals passed");
            soil(l,a,false);
            sow(l,gardener,a,"moonrice");
            grow(l,a,6);
            soil(l,b,true);
            sow(l,gardener,b,"dawnflower");
            grow(l,a,3);
            grow(l,b,2);
            soil(l,c,true);
            sow(l,gardener,c,"moonrice");
            grow(l,c,3);
            while(age(l,a)<7)grow(l,a,3);
            while(age(l,b)<7)grow(l,b,2);
            harvest(l,a,"moonrice_seed","moonrice_head");
            harvest(l,b,"dawnflower_seed","dew_blossom");
            List<String> failures=new ArrayList<>();
            inspect(failures,l,gardener,a,"ephemeris","月晷稻","成熟","已间作","常土");
            inspect(failures,l,gardener,c,"ephemeris","1/7","未间作","沃土");
            inspect(failures,l,gardener,b,"verdant_core","3×3","成熟 2/2","间作 2");
            inspect(failures,l,gardener,a,"orbit_weave","5×5","成熟 2/3","间作 2","沃土 2","缺光 0");
            ars(l,failures,"chamber/dewdrop","dewdrop",2,1400,3);
            ars(l,failures,"chamber/dawn_thread","dawn_thread",2,1800,3);
            ars(l,failures,"apparatus/verdant_core","verdant_core",1,4200,8);
            ars(l,failures,"apparatus/orbit_weave","orbit_weave",1,7500,8);
            require(failures.isEmpty(),"inspection failures "+failures);
            LOG.info("ASTRAL PASS recipes={} meals=4 sow=3 crops=2 denominators=6/3/2 harvest=2 survey=4 ars=4",count);
        } catch(RuntimeException ex) {
            LOG.error("ASTRAL FAIL",ex);
            throw ex;
        } finally {
            for(BlockPos pos:cells) l.setBlock(pos,initial.get(pos),FLAGS);
            for(BlockPos pos:cells) l.setBlock(pos.below(),initial.get(pos.below()),FLAGS);
            LOG.info("ASTRAL cleanup {}",a);
        }
    }
}
