package dev.alconautics.forge120.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.alconautics.forge120.DrinkRenderers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.satisfy.vinery.client.render.block.storage.BigBottleRenderer", remap = false)
abstract class VineryBigBottleMixin {
    @Inject(method = "render", at = @At("TAIL"), require = 0)
    private void alconautics$renderBottle(@Coerce BlockEntity storage, PoseStack pose, MultiBufferSource buffers,
                                         NonNullList<ItemStack> stacks, CallbackInfo callback) {
        if (stacks.isEmpty()) return;
        DrinkRenderers.renderShelfBottle(storage, stacks.get(0), pose, buffers);
    }
}
