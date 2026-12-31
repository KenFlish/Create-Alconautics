package dev.alconautics.compat.jei;

import dev.alconautics.*;
import com.simibubi.create.AllBlocks;
import mezz.jei.api.*;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.*;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

/** JEI discovers this plugin only when installed; common code never loads it. */
@JeiPlugin
public final class AlconauticsJei implements IModPlugin {
    public static mezz.jei.api.runtime.IJeiRuntime runtime;
    @Override public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime value) {
        runtime=value;
        List<net.minecraft.world.item.ItemStack> legacy=new ArrayList<>();
        legacy.add(Content.HEAD_ITEM.get().getDefaultInstance());
        legacy.add(Content.COOLER_ITEM.get().getDefaultInstance());
        Content.DRINKS.forEach((drink,item) -> {
            if (drink.kind()!=Drink.Kind.GRAIN) {
                legacy.add(item.get().getDefaultInstance());
                legacy.add(Content.SPIRITS.get(drink).bucket.get().getDefaultInstance());
            }
        });
        Content.MASH.forEach((kind,fluid) -> {
            if (kind!=Drink.Kind.GRAIN) legacy.add(fluid.bucket.get().getDefaultInstance());
        });
        value.getIngredientManager().removeIngredientsAtRuntime(mezz.jei.api.constants.VanillaTypes.ITEM_STACK,legacy);
        var hidden=new ArrayList<net.neoforged.neoforge.fluids.FluidStack>();
        for (var kind:Drink.Kind.values()) {
            if (kind!=Drink.Kind.GRAIN) hidden.add(Content.MASH.get(kind).stack(1000));
        }
        Content.VAPOUR.values().forEach(fluid -> hidden.add(fluid.stack(1000)));
        Content.SPIRITS.forEach((drink,fluid) -> {
            if (drink.kind()!=Drink.Kind.GRAIN || drink.variant()!=Drink.Variant.NORMAL) hidden.add(fluid.stack(1000));
        });
        value.getIngredientManager().removeIngredientsAtRuntime(mezz.jei.api.neoforge.NeoForgeTypes.FLUID_STACK,hidden);
    }
    @Override public void onRuntimeUnavailable() { runtime=null; }
    public record Distilling(Drink drink) {}
    public record Aging(Drink input, Drink output) {}
    public static final RecipeType<Aging> AGING=RecipeType.create(Alconautics.ID,"barrel_aging",Aging.class);
    public static final RecipeType<Distilling> DISTILLING=RecipeType.create(Alconautics.ID,"distilling",Distilling.class);
    @Override public ResourceLocation getPluginUid() { return ResourceLocation.fromNamespaceAndPath(Alconautics.ID,"jei"); }
    @Override public void registerCategories(IRecipeCategoryRegistration registration) {
        var gui=registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new DistillingCategory(gui),new BarrelAgingCategory(gui));
    }
    @Override public void registerRecipes(IRecipeRegistration registration) {
        var distilling=new ArrayList<Distilling>();
        distilling.add(new Distilling(Drink.of(Drink.Kind.GRAIN,Drink.Variant.NORMAL)));
        registration.addRecipes(DISTILLING,distilling);
        registration.addRecipes(AGING, List.of(Drink.Variant.NORMAL, Drink.Variant.LONG).stream()
            .map(variant -> Drink.of(Drink.Kind.GRAIN, variant))
            .map(drink -> new Aging(drink, drink.matured()))
            .toList());
    }
    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalysts(DISTILLING,Content.CONTROLLER.get(),AllBlocks.FLUID_TANK.get());
        registration.addRecipeCatalysts(AGING,net.minecraft.world.level.block.Blocks.BARREL);
    }
}

