package dev.alconautics.forge120.mixin;

import dev.alconautics.forge120.BarrelAging;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RandomizableContainerBlockEntity.class, remap = false)
abstract class BarrelAgingMixin {
    @Inject(method = {"getItem", "m_8020_"}, at = @At("RETURN"), cancellable = true)
    private void alconautics$ageBeforeRead(int slot, CallbackInfoReturnable<ItemStack> ci) {
        if (!((Object)this instanceof BarrelBlockEntity barrel)) return;
        var original = ci.getReturnValue();
        var aged = BarrelAging.update(barrel, slot, original, false);
        if (aged != original) {
            barrel.setItem(slot, aged);
            ci.setReturnValue(aged);
        }
    }

    @Inject(method = {"setItem", "m_6836_"}, at = @At("TAIL"))
    private void alconautics$stamp(int slot, ItemStack stack, CallbackInfo ci) {
        if ((Object)this instanceof BarrelBlockEntity barrel) BarrelAging.update(barrel, slot, stack, true);
    }

    @Inject(method = {"removeItem", "m_7407_"}, at = @At("HEAD"))
    private void alconautics$ageBeforeSplit(int slot, int amount, CallbackInfoReturnable<ItemStack> ci) {
        if ((Object)this instanceof BarrelBlockEntity barrel) barrel.getItem(slot);
    }

    @Inject(method = {"removeItem", "m_7407_"}, at = @At("RETURN"))
    private void alconautics$trackSplit(int slot, int amount, CallbackInfoReturnable<ItemStack> ci) {
        if ((Object)this instanceof BarrelBlockEntity barrel) barrel.getItem(slot);
    }

    @Inject(method = {"removeItemNoUpdate", "m_8016_"}, at = @At("HEAD"))
    private void alconautics$ageBeforeRemove(int slot, CallbackInfoReturnable<ItemStack> ci) {
        if ((Object)this instanceof BarrelBlockEntity barrel) barrel.getItem(slot);
    }

    @Inject(method = {"removeItemNoUpdate", "m_8016_"}, at = @At("RETURN"))
    private void alconautics$clearSlot(int slot, CallbackInfoReturnable<ItemStack> ci) {
        if ((Object)this instanceof BarrelBlockEntity barrel) BarrelAging.update(barrel, slot, ItemStack.EMPTY, false);
    }
}
