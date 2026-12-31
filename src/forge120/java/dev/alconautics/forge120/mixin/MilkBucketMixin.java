package dev.alconautics.forge120.mixin;

import dev.alconautics.forge120.BreweryAlcohol;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MilkBucketItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MilkBucketItem.class, remap = false)
abstract class MilkBucketMixin {
    @Inject(method = {"finishUsingItem", "m_5922_"}, at = @At("HEAD"))
    private void alconautics$soberBeforeRemovingEffects(ItemStack stack, Level level, LivingEntity entity,
                                                        CallbackInfoReturnable<ItemStack> callback) {
        if (!level.isClientSide) BreweryAlcohol.clear(entity);
    }
}
