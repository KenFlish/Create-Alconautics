package dev.alconautics.forge120;

import java.util.ArrayList;
import java.util.List;
import com.mojang.math.Axis;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import com.simibubi.create.compat.jei.category.animations.AnimatedBlazeBurner;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

/** Discovered by JEI when it is installed. */
@JeiPlugin
public final class AlconauticsJei implements IModPlugin {
    private record Distilling() {}
    private record Aging(ItemStack first, ItemStack aged) {}
    private static final RecipeType<Distilling> DISTILLING = RecipeType.create(Alconautics.ID, "distilling", Distilling.class);
    private static final RecipeType<Aging> AGING = RecipeType.create(Alconautics.ID, "barrel_aging", Aging.class);

    @Override public ResourceLocation getPluginUid() { return Alconautics.id("jei"); }

    @Override public void registerCategories(IRecipeCategoryRegistration registration) {
        var gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new DistillingCategory(gui.createDrawableItemLike(Alconautics.CONTROLLER.get())),
            new AgingCategory(gui.createDrawableItemLike(Items.BARREL)));
    }

    @Override public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(DISTILLING, List.of(new Distilling()));
        registration.addRecipes(AGING, List.of(Alconautics.MOONSHINE_BOTTLE.get(), Alconautics.HERBAL_MOONSHINE_BOTTLE.get())
            .stream().map(item -> new Aging(new ItemStack(item), new ItemStack(BarrelAging.maturedItem(new ItemStack(item))))).toList());
    }

    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(Alconautics.CONTROLLER.get()), DISTILLING);
        registration.addRecipeCatalyst(new ItemStack(Alconautics.CONDENSER.get()), DISTILLING);
        registration.addRecipeCatalyst(new ItemStack(Alconautics.DRY_CHAMBER_ITEM.get()), DISTILLING);
        registration.addRecipeCatalyst(new ItemStack(Items.BARREL), AGING);
        var brewery = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("brewery", "barrel_main"));
        if (brewery != null && brewery != Blocks.AIR) registration.addRecipeCatalyst(new ItemStack(brewery), AGING);
    }

    @Override public void onRuntimeAvailable(IJeiRuntime runtime) {
        List<FluidStack> hidden = new ArrayList<>();
        for (var liquid : List.of(Alconautics.VAPOUR, Alconautics.HERBAL_VAPOUR, Alconautics.HERBAL_MOONSHINE,
            Alconautics.BARREL_MOONSHINE, Alconautics.AGED_MOONSHINE)) hidden.add(new FluidStack(liquid.source.get(), 1000));
        hidden.addAll(Tincture.internalFluids());
        runtime.getIngredientManager().removeIngredientsAtRuntime(ForgeTypes.FLUID_STACK, hidden);
    }

    private record AgingCategory(IDrawable icon) implements IRecipeCategory<Aging> {
        @Override public IDrawable getIcon() { return icon; }
        @Override public RecipeType<Aging> getRecipeType() { return AGING; }
        @Override public Component getTitle() { return Component.translatable("jei.alconautics.aging"); }
        @Override public int getWidth() { return 150; }
        @Override public int getHeight() { return 48; }

        @Override public void setRecipe(IRecipeLayoutBuilder builder, Aging recipe, IFocusGroup focus) {
            builder.addSlot(RecipeIngredientRole.INPUT, 21, 8).addItemStack(recipe.first());
            builder.addSlot(RecipeIngredientRole.RENDER_ONLY, 67, 4).addItemStack(new ItemStack(Items.BARREL));
            builder.addSlot(RecipeIngredientRole.OUTPUT, 113, 8).addItemStack(recipe.aged());
        }

        @Override public void draw(Aging recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
            AllGuiTextures.JEI_SLOT.render(graphics, 20, 7);
            AllGuiTextures.JEI_SLOT.render(graphics, 112, 7);
            AllGuiTextures.JEI_ARROW.render(graphics, 54, 23);
            var font = Minecraft.getInstance().font;
            var time = Component.translatable("jei.alconautics.aging_time");
            graphics.drawString(font, time, (getWidth() - font.width(time)) / 2, 36, 0x555555, false);
        }
    }

    private record DistillingCategory(IDrawable icon) implements IRecipeCategory<Distilling> {
        @Override public IDrawable getIcon() { return icon; }
        @Override public RecipeType<Distilling> getRecipeType() { return DISTILLING; }
        @Override public Component getTitle() { return Component.translatable("jei.alconautics.distilling"); }
        @Override public int getWidth() { return 177; }
        @Override public int getHeight() { return 103; }

        @Override public void setRecipe(IRecipeLayoutBuilder builder, Distilling recipe, IFocusGroup focus) {
            CreateRecipeCategory.addFluidSlot(builder, 23, 51, RecipeIngredientRole.INPUT)
                .addIngredient(ForgeTypes.FLUID_STACK, new FluidStack(Alconautics.MASH.source.get(), 1000));
            CreateRecipeCategory.addFluidSlot(builder, 140, 51,
                new FluidStack(Alconautics.MOONSHINE.source.get(), 1000));
            builder.addSlot(RecipeIngredientRole.RENDER_ONLY, 134, 81).addItemStack(AllBlocks.BLAZE_BURNER.asStack());
            builder.addInvisibleIngredients(RecipeIngredientRole.OUTPUT).addItemStack(new ItemStack(Alconautics.MOONSHINE_BOTTLE.get()));
        }

        @Override public void draw(Distilling recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
            AllGuiTextures.JEI_SLOT.render(graphics, 22, 50);
            AllGuiTextures.JEI_SLOT.render(graphics, 139, 50);
            AllGuiTextures.JEI_DOWN_ARROW.render(graphics, 136, 32);
            AllGuiTextures.JEI_LIGHT.render(graphics, 81, 88);
            AllGuiTextures.JEI_HEAT_BAR.render(graphics, 4, 80);
            graphics.drawString(Minecraft.getInstance().font, Component.translatable("jei.alconautics.heat"),
                9, 86, 0xe58a2b, false);
            APPARATUS.draw(graphics, 91, 55);
        }
    }

    private static final AnimatedBlazeBurner APPARATUS = new AnimatedBlazeBurner() {
        { withHeat(BlazeBurnerBlock.HeatLevel.KINDLED); }

        @Override public void draw(GuiGraphics graphics, int x, int y) {
            var pose = graphics.pose();
            pose.pushPose();
            pose.translate(x, y, 0);
            super.draw(graphics, 0, 0);
            pose.translate(0, 0, 200);
            pose.mulPose(Axis.XP.rotationDegrees(-15.5f));
            pose.mulPose(Axis.YP.rotationDegrees(22.5f));
            var base = Alconautics.TOWER.get().defaultBlockState();
            blockElement(base).atLocal(0, .775, 0).scale(23).render(graphics);
            blockElement(base.setValue(MachineBlock.SEGMENT, MachineBlock.Segment.TOP))
                .atLocal(0, -.225, 0).scale(23).render(graphics);
            graphics.flush();
            pose.popPose();
        }
    };
}
