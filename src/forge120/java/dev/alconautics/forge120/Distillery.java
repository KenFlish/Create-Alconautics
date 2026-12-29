package dev.alconautics.forge120;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.registries.ForgeRegistries;

final class Distillery extends BlockEntity {
    static final int BATCH = 100;
    static final int BOTTLE = 250;
    private static final ResourceLocation BURNER = new ResourceLocation("create", "blaze_burner");

    private final boolean tower;
    private final FluidTank input;
    private final FluidTank output;
    private BlockPos base;
    private int height;
    private int progress;
    private LazyOptional<IFluidHandler> inlet = LazyOptional.of(() -> new Port(true));
    private LazyOptional<IFluidHandler> outlet = LazyOptional.of(() -> new Port(false));
    private LazyOptional<IFluidHandler> coilBoth = LazyOptional.of(CoilPort::new);

    Distillery(BlockPos pos, BlockState state) {
        super(Alconautics.MACHINE.get(), pos, state);
        tower = state.is(Alconautics.TOWER.get());
        base = pos;
        input = new FluidTank(4000, stack -> stack.getFluid() == (tower ? Alconautics.MASH : Alconautics.VAPOUR).source.get()) {
            @Override protected void onContentsChanged() { changed(); }
        };
        output = new FluidTank(4000, stack -> stack.getFluid() == (tower ? Alconautics.VAPOUR : Alconautics.MOONSHINE).source.get()) {
            @Override protected void onContentsChanged() { changed(); }
        };
    }

    void link(BlockPos root, int stackHeight) {
        base = root.immutable();
        height = stackHeight;
        setChanged();
    }

    static void tick(Level level, BlockPos pos, BlockState state, Distillery machine) {
        int ticks = machine.tower ? (machine.height >= 2 ? heatingTime(level.getBlockState(pos.below())) : 0) : 10;
        if (ticks == 0 || machine.input.getFluidAmount() < BATCH || machine.output.getSpace() < BATCH) {
            if (machine.progress != 0) {
                machine.progress = 0;
                machine.setChanged();
            }
            return;
        }
        machine.progress++;
        if (machine.progress >= ticks) {
            machine.progress = 0;
            machine.input.drain(BATCH, IFluidHandler.FluidAction.EXECUTE);
            machine.output.fill(new FluidStack(
                (machine.tower ? Alconautics.VAPOUR : Alconautics.MOONSHINE).source.get(), BATCH),
                IFluidHandler.FluidAction.EXECUTE);
        }
        machine.setChanged();
    }

    private static int heatingTime(BlockState state) {
        if (!state.is(ForgeRegistries.BLOCKS.getValue(BURNER))) {
            return 0;
        }
        Property<?> heat = state.getBlock().getStateDefinition().getProperty("blaze");
        if (heat == null) {
            return 0;
        }
        return switch (((net.minecraft.util.StringRepresentable) state.getValue(heat)).getSerializedName()) {
            case "kindled" -> 400;
            case "seething" -> 260;
            default -> 0;
        };
    }

    boolean canBottle() {
        return output.getFluidAmount() >= BOTTLE;
    }

    boolean bottle() {
        if (!canBottle()) {
            return false;
        }
        output.drain(BOTTLE, IFluidHandler.FluidAction.EXECUTE);
        return true;
    }

    private Distillery root() {
        if (!tower || base.equals(worldPosition)) {
            return this;
        }
        if (level != null && level.getBlockEntity(base) instanceof Distillery machine && machine.tower) {
            return machine;
        }
        return null;
    }

    void dismantle(BlockPos removed) {
        Distillery root = root();
        if (root == null || root.height < 2 || level == null) {
            return;
        }
        int oldHeight = root.height;
        root.height = 0;
        Block tank = ControllerItem.createTank();
        if (tank != null) {
            for (int offset = 0; offset < oldHeight; offset++) {
                BlockPos pos = root.worldPosition.above(offset);
                if (!pos.equals(removed) && level.getBlockState(pos).is(Alconautics.TOWER.get())) {
                    level.setBlockAndUpdate(pos, tank.defaultBlockState());
                }
            }
        }
        Block.popResource(level, removed, new ItemStack(Alconautics.CONTROLLER.get()));
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        if (cap == ForgeCapabilities.FLUID_HANDLER && !isRemoved()) {
            if (!tower) {
                if (side == null) return coilBoth.cast();
                return (side == Direction.UP ? inlet : outlet).cast();
            }
            if (getBlockState().getValue(MachineBlock.SEGMENT) == MachineBlock.Segment.BASE) {
                return side == Direction.UP ? LazyOptional.empty() : inlet.cast();
            }
            return side == Direction.DOWN ? LazyOptional.empty() : outlet.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        inlet.invalidate();
        outlet.invalidate();
        coilBoth.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        inlet = LazyOptional.of(() -> new Port(true));
        outlet = LazyOptional.of(() -> new Port(false));
        coilBoth = LazyOptional.of(CoilPort::new);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("Base", base.asLong());
        tag.putInt("Height", height);
        tag.putInt("Progress", progress);
        tag.put("Input", input.writeToNBT(new CompoundTag()));
        tag.put("Output", output.writeToNBT(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        base = tag.contains("Base") ? BlockPos.of(tag.getLong("Base")) : worldPosition;
        height = tag.getInt("Height");
        progress = tag.getInt("Progress");
        input.readFromNBT(tag.getCompound("Input"));
        output.readFromNBT(tag.getCompound("Output"));
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide && !tower) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private final class Port implements IFluidHandler {
        private final boolean incoming;

        Port(boolean incoming) {
            this.incoming = incoming;
        }

        private FluidTank tank() {
            Distillery machine = root();
            if (machine == null || (machine.tower && machine.height < 2)) {
                return null;
            }
            return incoming ? machine.input : machine.output;
        }

        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int index) {
            FluidTank tank = tank();
            return tank == null ? FluidStack.EMPTY : tank.getFluid().copy();
        }
        @Override public int getTankCapacity(int index) {
            FluidTank tank = tank();
            return tank == null ? 0 : tank.getCapacity();
        }
        @Override public boolean isFluidValid(int index, FluidStack fluid) {
            FluidTank tank = tank();
            return incoming && tank != null && tank.isFluidValid(fluid);
        }
        @Override public int fill(FluidStack resource, FluidAction action) {
            FluidTank tank = tank();
            return incoming && tank != null ? tank.fill(resource, action) : 0;
        }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) {
            FluidTank tank = tank();
            return !incoming && tank != null ? tank.drain(resource, action) : FluidStack.EMPTY;
        }
        @Override public FluidStack drain(int amount, FluidAction action) {
            FluidTank tank = tank();
            return !incoming && tank != null ? tank.drain(amount, action) : FluidStack.EMPTY;
        }
    }

    private final class CoilPort implements IFluidHandler {
        @Override public int getTanks() { return 2; }
        @Override public FluidStack getFluidInTank(int index) {
            return (index == 0 ? input : output).getFluid().copy();
        }
        @Override public int getTankCapacity(int index) {
            return (index == 0 ? input : output).getCapacity();
        }
        @Override public boolean isFluidValid(int index, FluidStack stack) {
            return index == 0 && input.isFluidValid(stack);
        }
        @Override public int fill(FluidStack stack, FluidAction action) { return input.fill(stack, action); }
        @Override public FluidStack drain(FluidStack stack, FluidAction action) { return output.drain(stack, action); }
        @Override public FluidStack drain(int amount, FluidAction action) { return output.drain(amount, action); }
    }
}
