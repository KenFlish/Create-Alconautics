package dev.alconautics.forge120.mixin;

import dev.alconautics.forge120.PouredDrinks;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = LivingEntity.class, remap = false)
abstract class PortionEffectMixin {
    @ModifyVariable(method = {
        "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
        "m_147207_(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"
    }, at = @At("HEAD"), argsOnly = true)
    private MobEffectInstance alconautics$adjustPortion(MobEffectInstance effect) {
        return PouredDrinks.adjustEffect((LivingEntity)(Object)this, effect);
    }
}
