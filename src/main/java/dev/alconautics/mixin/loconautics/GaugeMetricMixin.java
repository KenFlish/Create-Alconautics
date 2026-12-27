package dev.alconautics.mixin.loconautics;

import dev.alconautics.TowerBE;
import dev.alconautics.compat.LoconauticsVersion;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.lycoris.loconautics.content.controls.panelgauge.GaugeMetric", remap = false)
public abstract class GaugeMetricMixin {
    @Unique private String alconautics$metric() {
        return ((Enum<?>)(Object)this).name();
    }

    @Inject(method = "accepts", at = @At("HEAD"), cancellable = true)
    private void alconautics$acceptTower(BlockEntity source, CallbackInfoReturnable<Boolean> result) {
        if (!(source instanceof TowerBE tower) || tower.controller()==null || !LoconauticsVersion.supported()) return;
        result.setReturnValue(switch (alconautics$metric()) {
            case "PRESSURE", "WATER_LEVEL", "STEAM_OUTPUT" -> true;
            default -> false;
        });
    }

    @Inject(method = "read", at = @At("HEAD"), cancellable = true)
    private void alconautics$towerReading(BlockEntity source, CallbackInfoReturnable<String> result) {
        if (!(source instanceof TowerBE tower) || !LoconauticsVersion.supported()) return;
        var controller=tower.controller();
        if (controller==null) return;
        int remaining=controller.ticksToRupture();
        result.setReturnValue(switch (alconautics$metric()) {
            case "PRESSURE" -> remaining<0 ? "0%" : Math.round(tower.pressure()*100)+"% · "+(remaining+19)/20+" s";
            case "WATER_LEVEL" -> tower.fill()+" / "+tower.capacity()+" mB";
            case "STEAM_OUTPUT" -> Math.round(controller.batchFraction()*100)+"%";
            default -> "—";
        });
    }

    @Inject(method = "normalized", at = @At("HEAD"), cancellable = true)
    private void alconautics$towerNeedle(BlockEntity source, CallbackInfoReturnable<Float> result) {
        if (!(source instanceof TowerBE tower) || !LoconauticsVersion.supported()) return;
        var controller=tower.controller();
        if (controller==null) return;
        result.setReturnValue(switch (alconautics$metric()) {
            case "PRESSURE" -> tower.pressure();
            case "WATER_LEVEL" -> tower.fill()/(float)Math.max(1,tower.capacity());
            case "STEAM_OUTPUT" -> controller.batchFraction();
            default -> 0f;
        });
    }
}
