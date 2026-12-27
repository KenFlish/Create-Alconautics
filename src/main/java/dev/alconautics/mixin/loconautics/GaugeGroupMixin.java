package dev.alconautics.mixin.loconautics;

import dev.alconautics.TowerBE;
import dev.alconautics.compat.LoconauticsVersion;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.lycoris.loconautics.content.controls.panelgauge.GaugeMetric$Group", remap = false)
public abstract class GaugeGroupMixin {
    @Inject(method = "of", at = @At("HEAD"), cancellable = true)
    private static void alconautics$towerGroup(BlockEntity source, CallbackInfoReturnable<Object> result) {
        if (!(source instanceof TowerBE tower) || tower.controller() == null || !LoconauticsVersion.supported()) return;
        try {
            var group = Class.forName("com.lycoris.loconautics.content.controls.panelgauge.GaugeMetric$Group");
            result.setReturnValue(group.getField("FIREBOX").get(null));
        } catch (ReflectiveOperationException ignored) {
            // Leave Loconautics' normal classification in place if its enum changes.
        }
    }
}
