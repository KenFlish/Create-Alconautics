package dev.alconautics.mixin;

import com.simibubi.create.content.fluids.transfer.GenericItemEmptying;
import dev.alconautics.Content;
import dev.alconautics.TinctureAge;
import dev.alconautics.TinctureItem;
import net.createmod.catnip.data.Pair;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GenericItemEmptying.class)
abstract class TinctureEmptyingMixin {
    @Inject(method="emptyItem",at=@At("HEAD"),cancellable=true)
    private static void alconautics$preserveQuality(Level level, ItemStack stack, boolean simulate,
            CallbackInfoReturnable<Pair<FluidStack,ItemStack>> cir) {
        if (!(stack.getItem() instanceof TinctureItem tincture)) return;
        int quality=TinctureAge.quality(stack);
        if (quality==1) return;
        var id=tincture.kind.id()+"_quality_"+quality;
        for (var fluid:Content.TINCTURE_FLUIDS.keySet()) {
            if (!fluid.id.equals(id)) continue;
            if (!simulate) stack.shrink(1);
            cir.setReturnValue(Pair.of(fluid.stack(250),new ItemStack(Items.GLASS_BOTTLE)));
            return;
        }
    }
}
