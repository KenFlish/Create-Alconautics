package dev.alconautics.mixin;

import dev.alconautics.Content;
import dev.alconautics.DryChamberBlock;
import dev.alconautics.CoilBlock;
import dev.alconautics.TowerBE;
import dev.alconautics.TowerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(com.simibubi.create.content.fluids.pipes.FluidPipeBlock.class)
public abstract class DryConnectionMixin {
    @Inject(method="canConnectTo",at=@At("HEAD"),cancellable=true)
    private static void alconautics$dryTap(BlockAndTintGetter level,BlockPos neighbourPos,BlockState neighbour,Direction direction,CallbackInfoReturnable<Boolean> ci) {
        if (neighbour.is(Content.DRY.get())) {
            var axis=Content.DRY.get().getAxis(neighbour);
            ci.setReturnValue(axis==null?direction==Direction.DOWN:direction.getAxis()==axis);
        } else if (neighbour.is(Content.COIL.get())) {
            Direction port=direction.getOpposite();
            ci.setReturnValue(CoilBlock.isInlet(neighbour,port) || CoilBlock.isOutlet(neighbour,port));
        } else if (neighbour.is(Content.TOWER.get())) {
            Direction port=direction.getOpposite();
            ci.setReturnValue(level.getBlockEntity(neighbourPos) instanceof TowerBE part
                && (part.isMashPort(port) || part.isVapourPort(port)));
        }
    }
}
