package dev.alconautics.forge120.mixin;

import dev.alconautics.forge120.Alconautics;
import dev.alconautics.forge120.DryChamber;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.fluids.FluidNetwork;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import net.createmod.catnip.data.Pair;
import net.createmod.catnip.math.BlockFace;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FluidNetwork.class, remap = false)
abstract class DryNetworkMixin {
    @Shadow Level world;
    @Shadow BlockFace start;
    @Unique private final Map<BlockPos, BlockPos> alconautics$parents = new HashMap<>();

    @Inject(method = "reset", at = @At("TAIL"))
    private void alconautics$resetRoute(CallbackInfo ci) {
        if (alconautics$parents != null) alconautics$parents.clear();
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
        target = "Lnet/createmod/catnip/math/BlockFace;getOpposite()Lnet/createmod/catnip/math/BlockFace;"))
    private BlockFace alconautics$recordPipe(BlockFace outward, Operation<BlockFace> original) {
        var inward = original.call(outward);
        alconautics$parents.put(inward.getPos(), outward.getPos());
        return inward;
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
        target = "Lnet/minecraftforge/fluids/capability/IFluidHandler;fill(Lnet/minecraftforge/fluids/FluidStack;Lnet/minecraftforge/fluids/capability/IFluidHandler$FluidAction;)I"))
    private int alconautics$treatVapour(IFluidHandler target, FluidStack stack, IFluidHandler.FluidAction action,
                                        Operation<Integer> original, @Local(index = 14) Pair<?, ?> destination) {
        if (stack.isEmpty() || stack.getFluid() != Alconautics.VAPOUR.source.get()) return original.call(target, stack, action);
        var face = (BlockFace) destination.getFirst();
        var visited = new HashSet<BlockPos>();
        for (BlockPos pos = face.getPos(); pos != null && world.hasChunkAt(pos) && visited.add(pos);
             pos = alconautics$parents.get(pos)) {
            if (world.getBlockEntity(pos) instanceof DryChamber chamber && chamber.treatmentCapacity() > 0) {
                int usable = Math.min(stack.getAmount(), chamber.treatmentCapacity());
                int accepted = original.call(target, new FluidStack(Alconautics.HERBAL_VAPOUR.source.get(), usable), action);
                if (action.execute() && accepted > 0) chamber.pay(accepted);
                // Type changes occur between transfers, so both qualities keep their own volume.
                return accepted;
            }
            if (pos.equals(start.getPos())) break;
        }
        return original.call(target, stack, action);
    }
}
