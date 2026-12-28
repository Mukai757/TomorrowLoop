package cn.mukai.utprobe;

import cn.mukai.underneathtime.UnderneathTime;
import mezz.jei.api.*;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/** Isolated regression for Ars Nouveau items animated by GeckoLib in a real client. */
@JeiPlugin
public final class GeoViewCheck implements IModPlugin {
    private static IJeiRuntime runtime;
    static final String APP="ars_nouveau:enchanting_apparatus";
    @Override public ResourceLocation getPluginUid(){return UnderneathTime.id("geo_audit");}
    @Override public void onRuntimeAvailable(IJeiRuntime rt){runtime=rt;}
    @Override public void onRuntimeUnavailable(){runtime=null;}
    static ItemStack stack(String id){
        var item=ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(id));
        if(item==null||item.getDefaultInstance().isEmpty())throw new IllegalArgumentException(id);
        return new ItemStack(item);
    }
    static void toast(){
        var mc=Minecraft.getInstance();
        var recipe=mc.level.getRecipeManager().byKey(ResourceLocation.tryParse(APP)).orElseThrow();
        if(!recipe.getResultItem(mc.level.registryAccess()).is(stack(APP).getItem()))throw new IllegalStateException("test recipe mismatch");
        mc.getToasts().clear();
        RecipeToast.addOrUpdate(mc.getToasts(),recipe);
    }
    static void inventory(){
        var mc=Minecraft.getInstance();
        mc.setScreen(new InventoryScreen(mc.player));
        runtime.getIngredientFilter().setFilterText("@ars_nouveau");
    }
    static void display(){
        var focus=runtime.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.OUTPUT,VanillaTypes.ITEM_STACK,stack(APP));
        runtime.getRecipesGui().show(focus);
    }
}
