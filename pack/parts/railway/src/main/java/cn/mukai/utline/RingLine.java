package cn.mukai.utline;

import cn.mukai.underneathtime.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;
import java.util.*;
import static cn.mukai.underneathtime.TimeLedger.*;
import static net.minecraft.commands.Commands.*;

@Mod(RingLine.ID)
public class RingLine {
    public static final String ID="utline";
    public static ResourceLocation id(String s){return new ResourceLocation(ID,s);}
    static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,ID);
    static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,ID);
    static final DeferredRegister<BlockEntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES,ID);
    static final RegistryObject<Block> SIGNAL=BLOCKS.register("signal",Signal::new);
    static final RegistryObject<BlockEntityType<Platform>> PLATFORM=TYPES.register("signal",()->BlockEntityType.Builder.of(Platform::new,SIGNAL.get()).build(null));
    static final RegistryObject<Item> BLOCK=ITEMS.register("signal",()->new BlockItem(SIGNAL.get(),new Item.Properties().rarity(Rarity.EPIC)));
    static final RegistryObject<Item> PASS=ITEMS.register("commuter",()->new Ticket(true));
    static final RegistryObject<Item> BOOK=ITEMS.register("timetable",()->new Ticket(false));
    static final RegistryObject<Item> PUNCH=ITEMS.register("punch",()->new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public RingLine(){
        var bus=FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);BLOCKS.register(bus);TYPES.register(bus);
        bus.addListener(this::creative);
        MinecraftForge.EVENT_BUS.register(RingLine.class);
        DeskWire.register();
    }
    private void creative(BuildCreativeModeTabContentsEvent e){
        if(e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES) {e.accept(BOOK.get());e.accept(SIGNAL.get());e.accept(PUNCH.get());e.accept(PASS.get());}
    }
    static CompoundTag ledger(ServerPlayer p){
        var d=data(p);if(!d.contains("rail",10))d.put("rail",new CompoundTag());
        return d.getCompound("rail");
    }
    static void award(ServerPlayer p,String id){
        var adv=p.serverLevel().getServer().getAdvancements().getAdvancement(id("line/"+id));
        if(adv!=null&&!p.getAdvancements().getOrStartProgress(adv).isDone())p.getAdvancements().award(adv,"sealed");
    }
    static void sound(ServerPlayer p,float pitch){
        p.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(),SoundSource.PLAYERS,.65f,pitch);
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||p instanceof net.minecraftforge.common.util.FakePlayer)return;
        var d=ledger(p);
        if(!d.getBoolean("kit")){
            d.putBoolean("kit",true);
            give(p,UnderneathTime.item("ftbquests:book"),1);
            give(p,BOOK.get(),1);
            p.sendSystemMessage(Component.literal("§6✦ 明日环线  §f先在时之书 §b/ut §f里签约。任务书查路线，调度手册 §b/ring §f接货单。"));
        }
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent e){
        var r=literal("ring").executes(c->{DeskWire.open(c.getSource().getPlayerOrException(),-1);return 1;});
        r.then(literal("order").then(argument("station",IntegerArgumentType.integer(1,3)).executes(c->{
            DeskWire.open(c.getSource().getPlayerOrException(),IntegerArgumentType.getInteger(c,"station"));return 1;
        })));
        r.then(literal("signal").executes(c->{DeskWire.open(c.getSource().getPlayerOrException(),4);return 1;}));
        e.getDispatcher().register(r);
    }
    public static final class Ticket extends Item {
        private final boolean pass;
        Ticket(boolean pass){super(new Item.Properties().stacksTo(1).rarity(pass?Rarity.EPIC:Rarity.UNCOMMON).fireResistant());this.pass=pass;}
        @Override public InteractionResultHolder<ItemStack> use(Level l,Player who,InteractionHand hand){
            if(who instanceof ServerPlayer p){
                if(!pass)DeskWire.open(p,-1);
                else if(!ledger(p).getBoolean("departed"))tell(p,"请先以自己的身份发出首班车。");
                else if(!p.getCooldowns().isOnCooldown(this) && isActive(p) && playing(p)){
                    int count=0;
                    for(ServerPlayer n:p.serverLevel().players())if(isActive(n)&&playing(n)&&n.distanceToSqr(p)<=18*18){
                        n.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DIG_SPEED,3600,2));
                        n.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED,3600,1));
                        n.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION,400,1));
                        data(n).putInt("still",Math.max(180,data(n).getInt("still")));
                        tell(n,"§b首班车 · 三分钟旅途祝福。");sound(n,1.6f);count++;
                    }
                    p.getCooldowns().addCooldown(this,6000);
                    tell(p,"本次环线接到 "+count+" 位旅客。五分钟后再次发车。");
                }
            }
            return InteractionResultHolder.sidedSuccess(who.getItemInHand(hand),l.isClientSide);
        }
        @Override public void appendHoverText(ItemStack s,Level l,List<Component> text,TooltipFlag f){
            text.add(Component.literal(pass?"§b右击给 18 格内旅客 3 分钟急迫、速度与暂停倒数":"§b右击打开三城交货簿和首班车手册"));
            text.add(Component.literal(pass?"§7需本人发过首班车，冷却 5 分钟":"§7不用拿在手里也可输入 /ring"));
        }
    }
}
