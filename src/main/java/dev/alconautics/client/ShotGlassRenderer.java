package dev.alconautics.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.alconautics.Alconautics;
import dev.alconautics.Content;
import dev.alconautics.MoonshineItem;
import dev.alconautics.PouredDrinks;
import dev.alconautics.ShotGlassBE;
import dev.alconautics.ShotGlassBlock;
import dev.alconautics.TinctureItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ModelEvent;

public final class ShotGlassRenderer implements BlockEntityRenderer<ShotGlassBE> {
    private static final ModelResourceLocation GLASS = model("shot_glass");
    private static final ModelResourceLocation MOONSHINE = model("shot_moonshine");
    private static final ModelResourceLocation BERRY = model("shot_berry_tincture");
    private static final ModelResourceLocation DANDELION = model("shot_dandelion_tincture");
    private static final ModelResourceLocation ABSINTHE = model("shot_herbal_tincture");

    public ShotGlassRenderer(BlockEntityRendererProvider.Context context) {}

    private static ModelResourceLocation model(String id) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Alconautics.ID, "block/" + id));
    }

    static void registerModels(ModelEvent.RegisterAdditional event) {
        for (var model : java.util.List.of(GLASS, MOONSHINE, BERRY, DANDELION, ABSINTHE)) event.register(model);
    }

    @Override public void render(ShotGlassBE glasses, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        for (int slot = 0; slot < 4; slot++) {
            if (glasses.glass(slot).isEmpty()) continue;
            pose.pushPose();
            var center = ShotGlassBlock.center(glasses, slot);
            pose.translate(center[0], .003, center[1]);
            if (glasses.wobbleStart(slot) != Long.MIN_VALUE && glasses.getLevel() != null) {
                float age = glasses.getLevel().getGameTime() - glasses.wobbleStart(slot) + partialTick;
                if (age >= 0 && age < 12)
                    pose.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(age * 1.1) * (1 - age / 12) * 11));
            }
            pose.translate(-.5, 0, -.5);
            renderGlass(glasses.glass(slot), pose, buffers, light, overlay);
            pose.popPose();
        }
    }

    static void renderGlass(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var drink = PouredDrinks.source(stack);
        if (!drink.isEmpty()) {
            var liquid = drink.getItem() instanceof TinctureItem tincture ? switch (tincture.kind) {
                case BERRY -> BERRY;
                case DANDELION -> DANDELION;
                case HERBAL -> ABSINTHE;
            } : MOONSHINE;
            int tint = drink.getItem() instanceof MoonshineItem || drink.getItem() instanceof TinctureItem
                ? 0xffffff : PouredDrinks.liquidColor(drink);
            renderModel(liquid, RenderType.cutout(), tint, pose, buffers, light, overlay);
        }
        renderModel(GLASS, RenderType.translucent(), 0xffffff, pose, buffers, light, overlay);
    }

    private static void renderModel(ModelResourceLocation location, RenderType layer, int rgb,
            PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var minecraft = Minecraft.getInstance();
        var model = minecraft.getModelManager().getModel(location);
        minecraft.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(layer),
            Content.SHOT_GLASSES.get().defaultBlockState(), model,
            (rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, light, overlay);
    }
}
