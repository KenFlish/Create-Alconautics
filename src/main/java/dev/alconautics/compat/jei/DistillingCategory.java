package dev.alconautics.compat.jei;

import dev.alconautics.Alconautics;
import dev.alconautics.Content;
import dev.alconautics.Drink;
import dev.alconautics.Herbs;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.utility.CreateLang;
import net.minecraft.client.Minecraft;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class DistillingCategory implements IRecipeCategory<AlconauticsJei.Distilling> {
    private static final int VOLUME=1000;
    private final IDrawable controller;
    private final ApparatusDisplay apparatus=new ApparatusDisplay();

    public DistillingCategory(IGuiHelper gui) {
        controller=gui.createDrawableItemLike(Content.CONTROLLER.get());
    }

    public RecipeType<AlconauticsJei.Distilling> getRecipeType() { return AlconauticsJei.DISTILLING; }
    public Component getTitle() { return text("distilling"); }
    public IDrawable getIcon() { return controller; }
    public int getWidth() { return 177; }
    public int getHeight() { return 103; }

    @Override
    public ResourceLocation getRegistryName(AlconauticsJei.Distilling recipe) {
        return ResourceLocation.fromNamespaceAndPath(Alconautics.ID,"distilling/"+recipe.drink().id());
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder,AlconauticsJei.Distilling recipe,IFocusGroup focus) {
        var drink=recipe.drink();
        CreateRecipeCategory.addFluidSlot(builder,23,51,SizedFluidIngredient.of(Content.MASH.get(drink.kind()).source.get(),VOLUME));
        CreateRecipeCategory.addFluidSlot(builder,140,51,Content.SPIRITS.get(drink).stack(VOLUME));
        builder.addSlot(RecipeIngredientRole.RENDER_ONLY,134,81).addItemStack(AllBlocks.BLAZE_BURNER.asStack());
        builder.addInvisibleIngredients(RecipeIngredientRole.CATALYST).addItemLike(Content.COIL_ITEM.get());
        builder.addInvisibleIngredients(RecipeIngredientRole.CATALYST).addItemLike(AllBlocks.BLAZE_BURNER.get());
        builder.addInvisibleIngredients(RecipeIngredientRole.OUTPUT).addItemLike(Content.DRINKS.get(drink).get());
        builder.addInvisibleIngredients(RecipeIngredientRole.INPUT).addItemStack(new ItemStack(Items.GLASS_BOTTLE));
        if (drink.variant()!=Drink.Variant.NORMAL) {
            var herb=drink.variant()==Drink.Variant.LONG?Herbs.ribwort():Herbs.nettle();
            builder.addInvisibleIngredients(RecipeIngredientRole.INPUT).addItemLike(herb);
            builder.addInvisibleIngredients(RecipeIngredientRole.CATALYST).addItemLike(Content.DRY_ITEM.get());
        }
    }

    @Override
    public void draw(AlconauticsJei.Distilling recipe,IRecipeSlotsView slots,GuiGraphics g,double mouseX,double mouseY) {
        AllGuiTextures.JEI_DOWN_ARROW.render(g,136,32);
        AllGuiTextures.JEI_LIGHT.render(g,81,88);
        AllGuiTextures.JEI_HEAT_BAR.render(g,4,80);
        var heat=HeatCondition.HEATED;
        g.drawString(Minecraft.getInstance().font,CreateLang.translateDirect(heat.getTranslationKey()),9,86,heat.getColor(),false);
        apparatus.draw(g,91,55);
    }

    private static Component text(String key,Object... args) {
        return Component.translatable("jei.alconautics."+key,args);
    }
}

