package cn.mukai.utprobe;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import static cn.mukai.underneathtime.UnderneathTime.*;

/** Only the optional audit jar in a temporary single-player world uses these fixtures.
 * Vanilla menu providers keep layout, mixins, cursor targets and recipe book controls live. */
final class FolioCheck {
    private static final String[] stock={"time_sand","space_dust","time_crystal","moon_lens","brass_plate","space_coil",
        "astrolabe","liber","time_diamond","star_core","void_pearl","spacetime_alloy","horizon_plate",
        "orbital_gear","zenith_prism","chrono_ingot","stasis_pearl","time_fragment"};
    static final String[] pages={"inventory","gear","bench","box","double","furnace","blast","smoker","anvil","brew","single","compact","wide","storage","hopper","dispenser","grindstone","anvil_sword","anvil_error","brew_active"};
    static void activate(Minecraft mc) {
        for(String id:new String[]{"inventory","crafting_table","generic_54","furnace","blast_furnace","smoker","anvil","brewing_stand","shulker_box","hopper","dispenser","grindstone"}) {
            var res=mc.getResourceManager().getResource(new ResourceLocation("minecraft","textures/gui/container/"+id+".png"));
            LOG.info("UAF {} provider={}",id,res.map(x->x.sourcePackId()).orElse("-"));
        }
    }
    static void prepare(ServerPlayer p) {
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,2400,1));
        p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,1800,0));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,2200,0));
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION,1800,0));
        for(int i=0;i<stock.length;i++){
            var stack=new ItemStack(item(stock[i]));
            stack.setCount(Math.min(stack.getMaxStackSize(),1+(3*i+8)%30));
            p.getInventory().setItem(i+((i%2==0 || i<9)?0:17),stack);
        }
        p.getInventory().setItem(0,new ItemStack(item("astrolabe")));
        p.getInventory().setItem(6,new ItemStack(Items.BOOK));
        p.getInventory().setItem(7,new ItemStack(Items.EMERALD,19));
        p.getInventory().setItem(8,new ItemStack(Items.AMETHYST_SHARD,38));
        p.getInventory().setItem(18,new ItemStack(Items.STONE_PICKAXE));
        p.getInventory().setItem(26,new ItemStack(Items.COMPASS));
        p.getInventory().setItem(35,new ItemStack(Items.IRON_SWORD));
        p.getInventory().setItem(24,new ItemStack(Items.COAL,64));
        p.getInventory().setItem(36,new ItemStack(Items.IRON_BOOTS));
        p.getInventory().setItem(38,new ItemStack(Items.GOLDEN_CHESTPLATE));
        p.getInventory().setItem(40,new ItemStack(item("liber")));
        p.getInventory().setChanged();
    }
    private static SimpleContainer fill(int rows){
        var contents=new SimpleContainer(rows*9);
        for(int i=0;i<contents.getContainerSize();i++){
            int row=i/9,col=i%9;
            if(row>=1 && (row%2==0?col%2==1:col%2==0))continue;
            var stack=new ItemStack(item(stock[(i*5+row)%stock.length]));
            stack.setCount(Math.min(stack.getMaxStackSize(),1+(i*7)%64));
            contents.setItem(i,stack);
        }
        return contents;
    }
    private static AbstractContainerMenu machine(int type,int id,net.minecraft.world.entity.player.Inventory inv){
        var data=new SimpleContainerData(4);
        data.set(0,84);data.set(1,160);data.set(2,127);data.set(3,200);
        var input=new ItemStack(type==7?Items.BEEF:Items.RAW_IRON,4);
        var result=new ItemStack(type==7?Items.COOKED_BEEF:Items.IRON_INGOT,2);
        var ingredients=new SimpleContainer(input,new ItemStack(Items.COAL,12),result);
        return switch(type) {
            case 6->new BlastFurnaceMenu(id,inv,ingredients,data);
            case 7->new SmokerMenu(id,inv,ingredients,data);
            default->new FurnaceMenu(id,inv,ingredients,data);
        };
    }
    static void show(ServerPlayer p,int i){
        String name=switch(i){
            case 2->"container.crafting";
            case 4->"container.chestDouble";
            case 5->"container.furnace";
            case 6->"container.blast_furnace";
            case 7->"container.smoker";
            case 8,17,18->"container.repair";
            case 9,19->"container.brewing";
            case 13->"container.shulkerBox";
            case 14->"container.hopper";
            case 15->"container.dispenser";
            case 16->"container.grindstone_title";
            default->"container.chest";
        };
        LOG.info("UAF open {}",pages[i]);
        p.openMenu(new SimpleMenuProvider((id,inv,owner)->switch(i){
            case 2->new CraftingMenu(id,inv);
            case 4->ChestMenu.sixRows(id,inv,fill(6));
            case 5,6,7->machine(i,id,inv);
            case 8,17,18->new AnvilMenu(id,inv);
            case 9->new BrewingStandMenu(id,inv);
            case 13->new ShulkerBoxMenu(id,inv,fill(3));
            case 14->new HopperMenu(id,inv);
            case 15->new DispenserMenu(id,inv,fill(1));
            case 16->new GrindstoneMenu(id,inv);
            case 19->{
                var data=new SimpleContainerData(2);data.set(0,191);data.set(1,13);
                yield new BrewingStandMenu(id,inv,new SimpleContainer(new ItemStack(Items.POTION),new ItemStack(Items.POTION),
                   new ItemStack(Items.POTION),new ItemStack(Items.NETHER_WART),new ItemStack(Items.BLAZE_POWDER,5)),data);
            }
            case 10->new ChestMenu(MenuType.GENERIC_9x1,id,inv,fill(1),1);
            default->ChestMenu.threeRows(id,inv,fill(3));
        },Component.translatable(name)));
        if(i==17 || i==18){
            var menu=p.containerMenu;
            var sword=new ItemStack(Items.DIAMOND_SWORD);sword.setDamageValue(788);
            menu.getSlot(0).set(sword);
            menu.getSlot(1).set(i==17?new ItemStack(Items.DIAMOND):new ItemStack(Items.APPLE));
            menu.broadcastChanges();
        }
        if(i==2) {
            var menu=p.containerMenu;
            for(int slot:new int[]{1,2,3,4,6,7,8,9})menu.getSlot(slot).set(new ItemStack(Items.OAK_PLANKS));
            menu.getSlot(0).set(new ItemStack(Items.CHEST));
            menu.broadcastChanges();
        }
    }
}
