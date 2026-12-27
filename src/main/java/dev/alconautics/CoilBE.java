package dev.alconautics;

import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.List;

public final class CoilBE extends CoolerBE {
    private static final int SYNC_INTERVAL = 4;
    private boolean pendingUpdate;
    private long nextUpdate;

    public CoilBE(BlockPos pos,BlockState state) { super(Content.COIL_BE.get(),pos,state); }
    @Override protected boolean passive() { return true; }

    @Override public void changed() {
        if (level != null && level.isClientSide) return;
        setChanged();
        pendingUpdate = true;
    }

    private void flushCoilUpdate() {
        if (level.isClientSide || !pendingUpdate || level.getGameTime() < nextUpdate) return;
        pendingUpdate = false;
        nextUpdate = level.getGameTime() + SYNC_INTERVAL;
        notifyUpdate();
    }

    @Override public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide)
            level.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
    }

    CoilBE bottom() {
        if (level==null) return null;
        var pos=worldPosition;
        var state=getBlockState();
        if (!state.is(Content.COIL.get())) return null;
        while (pos.getY() > level.getMinBuildHeight()
                && !level.getBlockState(pos).getValue(FluidTankBlock.BOTTOM)
                && Content.COIL.get().joins(state, level.getBlockState(pos.below()))) pos = pos.below();
        var root = CoilBlock.groupCorner(pos, state);
        if (!level.hasChunkAt(root)) return null;
        return level.getBlockEntity(root) instanceof CoilBE base
            && Content.COIL.get().joins(state, base.getBlockState()) ? base : null;
    }

    private boolean formed() {
        var state=getBlockState();
        return state.is(Content.COIL.get()) && state.getValue(FluidTankBlock.BOTTOM) && !state.getValue(FluidTankBlock.TOP);
    }

    private IFluidHandler baseOutlet() {
        var base = bottom();
        return base == null ? null : base.outlet;
    }

    public IFluidHandler port(Direction side) {
        if (CoilBlock.isOutlet(getBlockState(),side)) return baseOutlet();
        if (!CoilBlock.isInlet(getBlockState(),side)) return null;
        var base=bottom();
        return base==null?null:base.inlet;
    }

    @Override public void tick() {
        if (level == null || !getBlockState().is(Content.COIL.get())) return;
        if (level.isClientSide && level.getGameTime()%10==0) {
            var facing=getBlockState().getValue(MachineBlock.FACING).getOpposite();
            if (CoilBlock.isOutlet(getBlockState(),facing)) {
                var base=bottom();
                if (base!=null && base.isWorking()) {
                    var center=net.minecraft.world.phys.Vec3.atCenterOf(worldPosition).relative(facing,.64);
                    level.addParticle(net.minecraft.core.particles.ParticleTypes.DRIPPING_WATER,
                        center.x,center.y-.13,center.z,0,0,0);
                    level.addParticle(net.minecraft.core.particles.ParticleTypes.FALLING_WATER,
                        center.x+(level.random.nextDouble()-.5)*.14,center.y-.17,
                        center.z+(level.random.nextDouble()-.5)*.14,0,-.04,0);
                }
            }
        }
        if (formed() && CoilBlock.groupCorner(worldPosition, getBlockState()).equals(worldPosition)) super.tick();
        else if (!level.isClientSide && (!input.isEmpty() || !output.isEmpty())) {
            // If a section was added below, forward stored fluid without dropping any overflow.
            var base=bottom();
            if (base!=null && base!=this) {
                transfer(input,base.input);
                transfer(output,base.output);
            }
        }
        flushCoilUpdate();
    }

    private static void transfer(net.neoforged.neoforge.fluids.capability.templates.FluidTank from,
        net.neoforged.neoforge.fluids.capability.templates.FluidTank to) {
        if (!from.isEmpty()) from.drain(to.fill(from.getFluid(),IFluidHandler.FluidAction.EXECUTE),IFluidHandler.FluidAction.EXECUTE);
    }

    @Override public boolean interact(Player player,InteractionHand hand) {
        var base=bottom();
        return base!=null && base.fillBottles(player,hand);
    }

    private boolean fillBottles(Player player,InteractionHand hand) { return super.interact(player,hand); }

    @Override public boolean addToGoggleTooltip(List<Component> tooltip,boolean sneaking) {
        var base=bottom();
        return base!=null && base.statusTooltip(tooltip,sneaking);
    }

    private boolean statusTooltip(List<Component> tooltip,boolean sneaking) { return super.addToGoggleTooltip(tooltip,sneaking); }
}
