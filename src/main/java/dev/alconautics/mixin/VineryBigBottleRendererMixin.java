package dev.alconautics.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.alconautics.MoonshineItem;
import dev.alconautics.TinctureItem;
import dev.alconautics.client.BottleRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.satisfy.foundation.storage.StorageBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="net.satisfy.vinery.client.render.block.storage.BigBottleRenderer", remap=false)
abstract class VineryBigBottleRendererMixin {
    @Inject(method="render",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V",shift=At.Shift.AFTER),require=0)
    private void alconautics$renderBottle(StorageBlockEntity storage,PoseStack pose,MultiBufferSource buffers,
                                         NonNullList<ItemStack> items,CallbackInfo info) {
        var item=items.getFirst().getItem();
        if (!(item instanceof MoonshineItem) && !(item instanceof TinctureItem)) return;
        var level=storage.getLevel();
        if (level==null) return;
        var minecraft=Minecraft.getInstance();
        var model=minecraft.getModelManager().getModel(BottleRenderer.displayModel(item));
        int light=LevelRenderer.getLightColor(level,storage.getBlockPos());
        minecraft.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffers.getBuffer(RenderType.cutout()),
            storage.getBlockState(),model,1,1,1,light,OverlayTexture.NO_OVERLAY);
    }
}
