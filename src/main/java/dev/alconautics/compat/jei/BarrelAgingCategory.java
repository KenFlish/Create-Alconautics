package dev.alconautics.compat.jei;

import com.simibubi.create.foundation.gui.AllGuiTextures;
import dev.alconautics.Alconautics;
import dev.alconautics.Content;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Bottle aging in a vanilla barrel. */
public final class BarrelAgingCategory implements IRecipeCategory<AlconauticsJei.Aging> {
    private final IDrawable icon;

    public BarrelAgingCategory(IGuiHelper gui) { icon=gui.createDrawableItemLike(Items.BARREL); }

    public RecipeType<AlconauticsJei.Aging> getRecipeType() { return AlconauticsJei.AGING; }
    public Component getTitle() { return Component.translatable("jei.alconautics.aging"); }
    public IDrawable getIcon() { return icon; }
    public int getWidth() { return 150; }
    public int getHeight() { return 48; }

    @Override
    public ResourceLocation getRegistryName(AlconauticsJei.Aging recipe) {
        return ResourceLocation.fromNamespaceAndPath(Alconautics.ID,"barrel_aging/"+recipe.input().id());
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder,AlconauticsJei.Aging recipe,IFocusGroup focus) {
        builder.addSlot(RecipeIngredientRole.INPUT,21,8).addItemStack(new ItemStack(Content.DRINKS.get(recipe.input()).get()));
        builder.addSlot(RecipeIngredientRole.RENDER_ONLY,67,4).addItemStack(new ItemStack(Items.BARREL));
        builder.addSlot(RecipeIngredientRole.OUTPUT,113,8).addItemStack(new ItemStack(Content.DRINKS.get(recipe.output()).get()));
    }

    @Override
    public void draw(AlconauticsJei.Aging recipe,IRecipeSlotsView slots,GuiGraphics g,double mouseX,double mouseY) {
        AllGuiTextures.JEI_SLOT.render(g,20,7);
        AllGuiTextures.JEI_SLOT.render(g,112,7);
        AllGuiTextures.JEI_ARROW.render(g,54,23);
        var font=Minecraft.getInstance().font;
        var text=Component.translatable("jei.alconautics.aging_time");
        g.drawString(font,text,(getWidth()-font.width(text))/2,36,0x555555,false);
    }
}
