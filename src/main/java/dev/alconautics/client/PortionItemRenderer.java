package dev.alconautics.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.alconautics.Content;
import dev.alconautics.PouredDrinks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

final class PortionItemRenderer extends BlockEntityWithoutLevelRenderer {
    static final net.minecraft.client.resources.model.ModelResourceLocation EMPTY_SHOT_ICON = icon("shot_glass_empty");
    static final net.minecraft.client.resources.model.ModelResourceLocation FILLED_SHOT_ICON = icon("shot_glass_filled");

    private static net.minecraft.client.resources.model.ModelResourceLocation icon(String name) {
        return net.minecraft.client.resources.model.ModelResourceLocation.standalone(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("alconautics", "item/" + name));
    }

    PortionItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
            MultiBufferSource buffers, int light, int overlay) {
        var source = PouredDrinks.source(stack);
        if (stack.is(Content.SHOT_GLASS.get())) {
            if (context == ItemDisplayContext.GUI) {
                var minecraft = Minecraft.getInstance();
                var model = minecraft.getModelManager().getModel(source.isEmpty() ? EMPTY_SHOT_ICON : FILLED_SHOT_ICON);
                pose.pushPose();
                pose.translate(.5, .5, .5);
                minecraft.getItemRenderer().render(stack, context, false, pose, buffers, light, overlay, model);
                pose.popPose();
            } else {
                ShotGlassRenderer.renderGlass(stack, pose, buffers, light, overlay);
            }
            return;
        }
        if (source.isEmpty()) return;
        pose.pushPose();
        pose.translate(.5, .5, .5);
        var minecraft = Minecraft.getInstance();
        minecraft.getItemRenderer().renderStatic(source, context, light, overlay, pose, buffers, minecraft.level, 0);
        pose.popPose();
    }
}
