package dev.alconautics.mixin.loconautics;

import dev.alconautics.compat.LoconauticsVersion;
import java.util.ArrayList;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="com.lycoris.loconautics.content.controls.panelgauge.GaugeCompat",remap=false)
public abstract class GaugeCompatMixin {
    @Inject(method="sorted",at=@At("RETURN"),cancellable=true)
    private static void alconautics$showCompatibility(CallbackInfoReturnable<List<Object>> result) {
        if (!LoconauticsVersion.supported()) return;
        try {
            var entry=Class.forName("com.lycoris.loconautics.content.controls.panelgauge.GaugeCompat$Entry");
            var entries=new ArrayList<>(result.getReturnValue());
            entries.add(entry.getConstructor(String.class,String.class,List.class).newInstance(
                "alconautics","Create: Alconautics",List.of("Distillation Tower")));
            result.setReturnValue(List.copyOf(entries));
        } catch (ReflectiveOperationException ignored) {
            // Other Loconautics builds can retain their original list.
        }
    }
}
