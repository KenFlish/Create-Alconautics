package dev.alconautics.forge120.mixin;

import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Item.class, remap = false)
abstract class SeaPickleFoodMixin {
    @Unique private static final FoodProperties ALCONAUTICS_PICKLE = new FoodProperties.Builder()
        .nutrition(1).saturationMod(.1f).alwaysEat().build();

    @Inject(method = {"getFoodProperties()Lnet/minecraft/world/food/FoodProperties;",
        "m_41473_()Lnet/minecraft/world/food/FoodProperties;"}, at = @At("HEAD"), cancellable = true)
    private void alconautics$food(CallbackInfoReturnable<FoodProperties> callback) {
        if ((Object) this == Items.SEA_PICKLE) callback.setReturnValue(ALCONAUTICS_PICKLE);
    }

    @Inject(method = {"isEdible", "m_41472_"}, at = @At("HEAD"), cancellable = true)
    private void alconautics$edible(CallbackInfoReturnable<Boolean> callback) {
        if ((Object) this == Items.SEA_PICKLE) callback.setReturnValue(true);
    }
}
