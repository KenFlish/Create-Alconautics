package dev.alconautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.fluids.FlowSource;
import com.simibubi.create.content.fluids.FluidNetwork;
import dev.alconautics.Content;
import dev.alconautics.Drink;
import dev.alconautics.DryBE;
import java.util.HashMap;
import java.util.Map;
import net.createmod.catnip.data.Pair;
import net.createmod.catnip.math.BlockFace;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=FluidNetwork.class, remap=false)
abstract class DryVapourNetworkMixin {
    @Shadow Level world;
    @Shadow BlockFace start;
    @Shadow FluidStack fluid;
    @Unique private Map<BlockPos,BlockPos> alconautics$parents;
    @Unique private Boolean alconautics$baseVapour;

    @Inject(method="reset",at=@At("TAIL"))
    private void alconautics$reset(CallbackInfo ci) {
        alconautics$parents=null;
        alconautics$baseVapour=null;
    }

    @WrapOperation(method="tick",at=@At(value="INVOKE",
        target="Lnet/createmod/catnip/math/BlockFace;getOpposite()Lnet/createmod/catnip/math/BlockFace;"))
    private BlockFace alconautics$recordPipe(BlockFace outward, Operation<BlockFace> original) {
        var inward=original.call(outward);
        if (alconautics$carriesBaseVapour()) {
            if (alconautics$parents==null) alconautics$parents=new HashMap<>();
            alconautics$parents.put(inward.getPos(),outward.getPos());
        }
        return inward;
    }

    @Unique private boolean alconautics$carriesBaseVapour() {
        if (alconautics$baseVapour==null) {
            var vapour=Content.vapour(fluid.getFluid());
            alconautics$baseVapour=vapour!=null && vapour.variant()==Drink.Variant.NORMAL;
        }
        return alconautics$baseVapour;
    }

    @WrapOperation(method="tick",at=@At(value="INVOKE",
        target="Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;fill(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)I"))
    private int alconautics$treatDeliveredVapour(IFluidHandler target, FluidStack stack,
            IFluidHandler.FluidAction action, Operation<Integer> original,
            @Local Pair<BlockFace,FlowSource> destination) {
        if (!alconautics$carriesBaseVapour())
            return original.call(target,stack,action);

        // Follow the actual Create route to this outlet, excluding chambers on neighboring branches.
        DryBE chamber=null;
        for (BlockPos pos=destination.getFirst().getPos(); pos!=null;) {
            if (!world.hasChunkAt(pos)) break;
            if (world.getBlockEntity(pos) instanceof DryBE dry && dry.treatmentCapacity()>0) chamber=dry;
            if (pos.equals(start.getPos()) || alconautics$parents==null) break;
            pos=alconautics$parents.get(pos);
        }
        if (chamber==null) return original.call(target,stack,action);

        var treated=Content.VAPOUR.get(Drink.of(Drink.Kind.GRAIN,Drink.Variant.LONG))
            .stack(Math.min(stack.getAmount(),chamber.treatmentCapacity()));
        int accepted=original.call(target,treated,action);
        if (action.execute() && accepted>0) chamber.pay(accepted);
        return accepted;
    }
}
