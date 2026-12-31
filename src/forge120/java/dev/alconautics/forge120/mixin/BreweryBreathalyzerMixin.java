package dev.alconautics.forge120.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.alconautics.forge120.BreweryAlcohol;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "net.satisfy.brewery.core.item.Breathalyzer", remap = false)
abstract class BreweryBreathalyzerMixin {
    @WrapMethod(method = "addNbt", require = 0)
    private void alconautics$readCombinedAlcohol(LivingEntity entity, Operation<Void> read) {
        BreweryAlcohol.withCombinedReading(entity, () -> read.call(entity));
    }
}
