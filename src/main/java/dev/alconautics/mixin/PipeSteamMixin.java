package dev.alconautics.mixin;

import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.fluids.pipes.GlassFluidPipeBlock;
import dev.alconautics.Content;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FluidTransportBehaviour.class)
public abstract class PipeSteamMixin {
    private static final Direction[] ALCONAUTICS_FACES=Direction.values();

    @Inject(method="tick",at=@At("TAIL"))
    private void alconautics$steam(CallbackInfo ci) {
        var transport=(FluidTransportBehaviour)(Object)this;
        var pipe=transport.blockEntity;
        var level=pipe.getLevel();
        if (level==null || !level.isClientSide) return;
        var pos=pipe.getBlockPos();
        if (((level.getGameTime()+pos.hashCode())&31)!=0 || level.random.nextInt(4)!=0) return;
        var block=pipe.getBlockState().getBlock();
        if (!(block instanceof FluidPipeBlock || block instanceof GlassFluidPipeBlock)) return;
        if (pos.distToCenterSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())>24*24) return;
        if (!level.getBlockState(pos.above()).isAir()) return;
        for (Direction face:ALCONAUTICS_FACES) {
            var flow=transport.getFlow(face);
            if (flow==null || !flow.complete || Content.spirit(flow.fluid.getFluid())==null) continue;
            level.addParticle(ParticleTypes.CLOUD,pos.getX()+.4+level.random.nextDouble()*.2,
                pos.getY()+.78,pos.getZ()+.4+level.random.nextDouble()*.2,0,.023,0);
            return;
        }
    }
}
