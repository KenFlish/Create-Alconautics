package dev.alconautics.mixin;

import dev.alconautics.Alcohol;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(net.satisfy.brewery.core.item.BreathalyzerItem.class)
public abstract class BreathalyzerMixin {
    @Redirect(method="addNbt",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;getEffect(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/effect/MobEffectInstance;"))
    private MobEffectInstance alconautics$readCombinedLevel(LivingEntity entity,Holder<MobEffect> key) {
        var nativeEffect=entity.getEffect(key);
        int combined=Alcohol.level(entity);
        if (combined==0 || nativeEffect!=null && nativeEffect.getAmplifier()+1>=combined) return nativeEffect;
        return new MobEffectInstance(key,1,Math.min(5,combined-1));
    }
}
