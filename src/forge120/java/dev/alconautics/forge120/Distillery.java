package dev.alconautics.forge120;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;

import java.util.ArrayList;
import java.util.List;

public final class Distillery extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation {
    static final int BATCH = 100;
    static final int BOTTLE = 250;

    private final boolean tower;
    private final FluidTank input;
    private final FluidTank output;
    private final FluidTank herbalInput;
    private final FluidTank herbalOutput;
    private BlockPos base;
    private int width = 1;
    private int height;
    private int progress;
    private int pressure;
    private boolean venting;
    private boolean hasWhistle;
    private long nextWhistleScan;
    private long lastCondensed = -1;
    private LazyOptional<IFluidHandler> inlet = LazyOptional.of(() -> new Port(true));
    private LazyOptional<IFluidHandler> outlet = LazyOptional.of(() -> new Port(false));
    private LazyOptional<IFluidHandler> coilIn = LazyOptional.of(() -> new CoilPort(true, false));
    private LazyOptional<IFluidHandler> coilOut = LazyOptional.of(() -> new CoilPort(false, true));
    private LazyOptional<IFluidHandler> coilBoth = LazyOptional.of(() -> new CoilPort(true, true));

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
        herbalInput = new FluidTank(4000, stack -> stack.getFluid() == Alconautics.HERBAL_VAPOUR.source.get()) {
            @Override protected void onContentsChanged() { changed(); }
        };
        herbalOutput = new FluidTank(4000, stack -> stack.getFluid() == Alconautics.HERBAL_MOONSHINE.source.get()) {
            @Override protected void onContentsChanged() { changed(); }
        };
    }

    BlockPos origin() { return base; }
    int size() { return width; }
    float pressure() { return pressure / (float) TowerPressure.LIMIT; }

    Distillery controller() {
        if (!tower || level == null || !level.hasChunkAt(base)) return null;
        return level.getBlockEntity(base) instanceof Distillery root && sameTower(root) ? root : null;
    }

    boolean sameTower(Distillery other) {
        return tower && other.tower && width == other.width && height == other.height && base.equals(other.base);
    }

    void link(BlockPos root, int stackWidth, int stackHeight, int capacity, FluidStack mash) {
        base = root.immutable();
        width = stackWidth;
        height = stackHeight;
        if (base.equals(worldPosition)) {
            input.setCapacity(capacity);
            input.setFluid(mash.copy());
        }
        changed();
    }

    static void tick(Level level, BlockPos pos, BlockState state, Distillery machine) {
        if (machine.tower && !machine.base.equals(pos)) return;
        int ticks = machine.tower ? machine.heatingTime() : 10;
        if (machine.tower && machine.tickPressure(ticks)) return;
        if (!machine.tower) {
            machine.tickCondenser();
            return;
        }
        if (ticks == 0 || machine.input.getFluidAmount() < BATCH || machine.output.getSpace() < BATCH) {
            if (machine.progress != 0) {
                machine.progress = 0;
                machine.setChanged();
                if (machine.tower) machine.sync();
            }
            return;
        }
        machine.progress++;
        if (machine.progress >= ticks) {
            machine.progress = 0;
            machine.input.drain(BATCH, IFluidHandler.FluidAction.EXECUTE);
            machine.output.fill(new FluidStack(
                Alconautics.VAPOUR.source.get(), BATCH),
                IFluidHandler.FluidAction.EXECUTE);
        }
        machine.setChanged();
        if (machine.tower && machine.progress % 10 == 0) machine.sync();
    }

    private void tickCondenser() {
        int space = output.getCapacity() - output.getFluidAmount() - herbalOutput.getFluidAmount();
        if (space <= 0 || input.isEmpty() && herbalInput.isEmpty()) {
            if (progress != 0) { progress = 0; setChanged(); }
            return;
        }
        if (++progress < 10) { setChanged(); return; }
        progress = 0;
        int converted = condense(herbalInput, herbalOutput, Alconautics.HERBAL_MOONSHINE, Math.min(space, BATCH));
        condense(input, output, Alconautics.MOONSHINE, Math.min(space, BATCH) - converted);
        lastCondensed = level.getGameTime();
        changed();
        if (getBlockState().getValue(CoilBlock.BOTTOM) && level instanceof net.minecraft.server.level.ServerLevel server) {
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.FALLING_WATER,
                worldPosition.getX() + .5, worldPosition.getY() + .18, worldPosition.getZ() + 1.03, 2, .09, .05, .02, .01);
        }
    }

    private static int condense(FluidTank vapour, FluidTank drink, Alconautics.Liquid result, int limit) {
        int amount = Math.min(vapour.getFluidAmount(), limit);
        if (amount > 0) {
            drink.fill(new FluidStack(result.source.get(), amount), IFluidHandler.FluidAction.EXECUTE);
            vapour.drain(amount, IFluidHandler.FluidAction.EXECUTE);
        }
        return amount;
    }

    private boolean tickPressure(int ticks) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel server)) return false;
        long now = server.getGameTime();
        if (now >= nextWhistleScan) {
            nextWhistleScan = now + 10;
            hasWhistle = TowerPressure.hasWhistle(server, worldPosition, width, height);
        }
        boolean boiling = ticks > 0 && (!input.isEmpty() || !output.isEmpty());
        boolean oldVenting = venting;
        int oldPressure = pressure;
        venting = boiling && hasWhistle && now % 640 < 28;
        pressure = boiling && !hasWhistle ? Math.min(TowerPressure.LIMIT, pressure + (ticks == 260 ? 2 : 1)) : 0;
        if (pressure >= TowerPressure.LIMIT) {
            int oldHeight = height;
            height = 0;
            TowerPressure.rupture(server, worldPosition, width, oldHeight);
            return true;
        }
        if (pressure >= TowerPressure.LIMIT * 3 / 4 && now % 12 == 0) {
            server.sendParticles(new com.simibubi.create.content.kinetics.steamEngine.SteamJetParticleData(.25f),
                worldPosition.getX() + .5, worldPosition.getY() + height, worldPosition.getZ() + .5,
                2, .1, .04, .1, .04);
        }
        if (pressure != oldPressure) setChanged();
        if (oldVenting != venting || (pressure != oldPressure && (now % 10 == 0 || pressure == 0))) sync();
        return false;
    }

    public boolean isVenting() {
        var controller = root();
        return tower && controller != null && controller.venting;
    }

    private int heatingTime() {
        if (level == null || height < 2) return 0;
        int ticks = 0;
        for (BlockPos burner : BlockPos.betweenClosed(worldPosition.below(),
                 worldPosition.offset(width - 1, -1, width - 1))) {
            int candidate = heatingTime(level.getBlockState(burner));
            if (candidate != 0 && (ticks == 0 || candidate < ticks)) ticks = candidate;
        }
        return ticks;
    }

    private static int heatingTime(BlockState state) {
        // Power Grid's Basin Heater exposes the same property as Create's Blaze Burner.
        if (!state.hasProperty(BlazeBurnerBlock.HEAT_LEVEL)) {
            return 0;
        }
        return switch (state.getValue(BlazeBurnerBlock.HEAT_LEVEL)) {
            case KINDLED -> 400;
            case SEETHING -> 260;
            default -> 0;
        };
    }

    boolean canBottle() {
        if (tower || !getBlockState().getValue(CoilBlock.BOTTOM)) return false;
        var port = new CoilPort(false, true);
        return port.getFluidInTank(0).getAmount() >= BOTTLE || port.getFluidInTank(1).getAmount() >= BOTTLE;
    }

    ItemStack bottle() {
        if (!canBottle()) return ItemStack.EMPTY;
        var port = new CoilPort(false, true);
        if (port.getFluidInTank(0).getAmount() >= BOTTLE) {
            port.drain(new FluidStack(Alconautics.MOONSHINE.source.get(), BOTTLE), IFluidHandler.FluidAction.EXECUTE);
            return new ItemStack(Alconautics.MOONSHINE_BOTTLE.get());
        }
        port.drain(new FluidStack(Alconautics.HERBAL_MOONSHINE.source.get(), BOTTLE), IFluidHandler.FluidAction.EXECUTE);
        return new ItemStack(Alconautics.HERBAL_MOONSHINE_BOTTLE.get());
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
            FluidStack mash = root.input.getFluid().copy();
            List<BlockPos> remaining = new ArrayList<>();
            var tankState = tank.defaultBlockState().setValue(
                com.simibubi.create.content.fluids.tank.FluidTankBlock.SHAPE,
                com.simibubi.create.content.fluids.tank.FluidTankBlock.Shape.PLAIN);
            for (BlockPos pos : BlockPos.betweenClosed(root.worldPosition,
                     root.worldPosition.offset(root.width - 1, oldHeight - 1, root.width - 1))) {
                if (pos.equals(removed) || !level.hasChunkAt(pos)
                    || !(level.getBlockEntity(pos) instanceof Distillery part) || !part.base.equals(root.worldPosition)) continue;
                remaining.add(pos.immutable());
                level.setBlock(pos, tankState, Block.UPDATE_CLIENTS);
                if (!mash.isEmpty() && level.getBlockEntity(pos) instanceof
                        com.simibubi.create.content.fluids.tank.FluidTankBlockEntity restored)
                    mash.shrink(restored.getTankInventory().fill(mash, IFluidHandler.FluidAction.EXECUTE));
            }
            for (BlockPos pos : remaining) level.updateNeighborsAt(pos, tank);
        }
        Block.popResource(level, removed, new ItemStack(Alconautics.CONTROLLER.get()));
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        if (cap == ForgeCapabilities.FLUID_HANDLER && !isRemoved()) {
            if (!tower) {
                if (side == null) return coilBoth.cast();
                var state = getBlockState();
                boolean top = state.getValue(CoilBlock.TOP);
                boolean bottom = state.getValue(CoilBlock.BOTTOM);
                if (!CoilBlock.exterior(state, side)) return LazyOptional.empty();
                if (top && (side == Direction.UP || !bottom && side.getAxis().isHorizontal())) {
                    return coilIn.cast();
                }
                return bottom && side != Direction.UP ? coilOut.cast() : LazyOptional.empty();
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
        coilIn.invalidate();
        coilOut.invalidate();
        coilBoth.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        inlet = LazyOptional.of(() -> new Port(true));
        outlet = LazyOptional.of(() -> new Port(false));
        resetCoilPorts();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!tower && level != null && !level.isClientSide) {
            level.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        }
    }

    void refreshCoilPorts() {
        var oldIn = coilIn;
        var oldOut = coilOut;
        var oldBoth = coilBoth;
        resetCoilPorts();
        oldIn.invalidate();
        oldOut.invalidate();
        oldBoth.invalidate();
    }

    private void resetCoilPorts() {
        coilIn = LazyOptional.of(() -> new CoilPort(true, false));
        coilOut = LazyOptional.of(() -> new CoilPort(false, true));
        coilBoth = LazyOptional.of(() -> new CoilPort(true, true));
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("Base", base.asLong());
        tag.putInt("Height", height);
        if (tower) {
            tag.putInt("Width", width);
            tag.putInt("MashCapacity", input.getCapacity());
            tag.putInt("Pressure", pressure);
            tag.putBoolean("Venting", venting);
        } else {
            tag.put("HerbalInput", herbalInput.writeToNBT(new CompoundTag()));
            tag.put("HerbalOutput", herbalOutput.writeToNBT(new CompoundTag()));
        }
        tag.putInt("Progress", progress);
        if (!tower) tag.putLong("LastCondensed", lastCondensed);
        tag.put("Input", input.writeToNBT(new CompoundTag()));
        tag.put("Output", output.writeToNBT(new CompoundTag()));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        BlockPos previousBase = base;
        int previousWidth = width;
        int previousHeight = height;
        base = tag.contains("Base") ? BlockPos.of(tag.getLong("Base")) : worldPosition;
        height = tag.getInt("Height");
        width = Math.max(1, Math.min(3, tag.getInt("Width")));
        if (tower && tag.contains("MashCapacity")) input.setCapacity(tag.getInt("MashCapacity"));
        pressure = Math.max(0, Math.min(TowerPressure.LIMIT, tag.getInt("Pressure")));
        venting = tag.getBoolean("Venting");
        if (!tower) {
            herbalInput.readFromNBT(tag.getCompound("HerbalInput"));
            herbalOutput.readFromNBT(tag.getCompound("HerbalOutput"));
        }
        progress = tag.getInt("Progress");
        lastCondensed = tag.contains("LastCondensed") ? tag.getLong("LastCondensed") : -1;
        input.readFromNBT(tag.getCompound("Input"));
        output.readFromNBT(tag.getCompound("Output"));
        if (tower && level != null && level.isClientSide
                && (!base.equals(previousBase) || width != previousWidth || height != previousHeight)) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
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
        sync();
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public boolean addToGoggleTooltip(java.util.List<net.minecraft.network.chat.Component> tooltip, boolean sneaking) {
        if (level == null) return false;
        if (!tower) {
            var sections = coilSections();
            boolean active = sections.stream().anyMatch(coil ->
                coil.lastCondensed >= 0 && level.getGameTime() - coil.lastCondensed < 20);
            int amount = sections.stream().mapToInt(coil -> coil.output.getFluidAmount() + coil.herbalOutput.getFluidAmount()).sum();
            int capacity = sections.stream().mapToInt(coil -> coil.output.getCapacity()).sum();
            Goggles.condenser(tooltip, amount, capacity, active);
            return true;
        }
        var controller = root();
        if (controller == null) return false;
        int ticks = controller.heatingTime();
        int heat = ticks == 260 ? 3 : ticks == 400 ? 2 : 0;
        Goggles.tower(tooltip, controller.input.getFluidAmount(), controller.input.getCapacity(), heat, ticks == 0 ? 0 : (double) controller.progress / ticks);
        if (controller.pressure > 0) Goggles.pressure(tooltip, controller.pressure * 100 / TowerPressure.LIMIT);
        return true;
    }

    private Distillery coilAt(BlockPos pos) {
        return level != null && level.getBlockEntity(pos) instanceof Distillery coil && !coil.tower
            && !coil.isRemoved() ? coil : null;
    }

    private List<Distillery> coilSections() {
        if (level == null || isRemoved()) return List.of();
        var state = getBlockState();
        int quadrant = state.getValue(CoilBlock.QUADRANT);
        BlockPos bottom = worldPosition;
        for (Distillery part = this; !part.getBlockState().getValue(CoilBlock.BOTTOM); ) {
            var below = coilAt(bottom.below());
            if (below == null || below.getBlockState().getValue(CoilBlock.QUADRANT) != quadrant) break;
            part = below;
            bottom = below.worldPosition;
        }
        List<Distillery> sections = new ArrayList<>();
        int size = quadrant == 0 ? 1 : 2;
        for (Distillery coil = coilAt(bottom); coil != null; coil = coilAt(coil.worldPosition.above())) {
            var layer = coil.getBlockState();
            if (layer.getValue(CoilBlock.QUADRANT) != quadrant) break;
            BlockPos corner = CoilBlock.corner(coil.worldPosition, layer);
            for (int z = 0; z < size; z++) for (int x = 0; x < size; x++) {
                var part = coilAt(corner.offset(x, 0, z));
                if (part != null && part.getBlockState().getValue(CoilBlock.QUADRANT) == (size == 1 ? 0 : 1 + x + 2 * z)) {
                    sections.add(part);
                }
            }
            if (layer.getValue(CoilBlock.TOP)) break;
        }
        return sections;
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
        private final boolean acceptsVapour;
        private final boolean dispensesMoonshine;

        CoilPort(boolean acceptsVapour, boolean dispensesMoonshine) {
            this.acceptsVapour = acceptsVapour;
            this.dispensesMoonshine = dispensesMoonshine;
        }

        private boolean isInput(int index) {
            return acceptsVapour && index < 2;
        }

        private FluidTank tank(Distillery coil, boolean incoming, boolean herbal) {
            if (incoming) return herbal ? coil.herbalInput : coil.input;
            return herbal ? coil.herbalOutput : coil.output;
        }

        @Override public int getTanks() { return acceptsVapour && dispensesMoonshine ? 4 : 2; }
        @Override public FluidStack getFluidInTank(int index) {
            boolean incoming = isInput(index);
            boolean herbal = index % 2 != 0;
            int amount = coilSections().stream()
                .mapToInt(coil -> tank(coil, incoming, herbal).getFluidAmount()).sum();
            var liquid = incoming ? (herbal ? Alconautics.HERBAL_VAPOUR : Alconautics.VAPOUR)
                : (herbal ? Alconautics.HERBAL_MOONSHINE : Alconautics.MOONSHINE);
            return amount == 0 ? FluidStack.EMPTY : new FluidStack(liquid.source.get(), amount);
        }
        @Override public int getTankCapacity(int index) {
            boolean incoming = isInput(index);
            boolean herbal = index % 2 != 0;
            return coilSections().stream().mapToInt(coil -> tank(coil, incoming, herbal).getCapacity()
                - tank(coil, incoming, !herbal).getFluidAmount()).sum();
        }
        @Override public boolean isFluidValid(int index, FluidStack stack) {
            return isInput(index) && tank(Distillery.this, true, index % 2 != 0).isFluidValid(stack);
        }
        @Override public int fill(FluidStack stack, FluidAction action) {
            if (!acceptsVapour || stack.isEmpty()) return 0;
            boolean herbal = herbalInput.isFluidValid(stack);
            if (!herbal && !input.isFluidValid(stack)) return 0;
            FluidStack remaining = stack.copy();
            for (Distillery coil : coilSections()) {
                var destination = tank(coil, true, herbal);
                int limit = destination.getSpace() - tank(coil, true, !herbal).getFluidAmount();
                if (limit <= 0) continue;
                var portion = remaining.copy();
                portion.setAmount(Math.min(limit, remaining.getAmount()));
                remaining.shrink(destination.fill(portion, action));
                if (remaining.isEmpty()) break;
            }
            return stack.getAmount() - remaining.getAmount();
        }
        @Override public FluidStack drain(FluidStack stack, FluidAction action) {
            return stack.isEmpty() ? FluidStack.EMPTY : drainFromSections(stack, action);
        }
        @Override public FluidStack drain(int amount, FluidAction action) {
            if (amount <= 0 || !dispensesMoonshine) return FluidStack.EMPTY;
            var plain = drainFromSections(new FluidStack(Alconautics.MOONSHINE.source.get(), amount), action);
            return !plain.isEmpty() ? plain :
                drainFromSections(new FluidStack(Alconautics.HERBAL_MOONSHINE.source.get(), amount), action);
        }
        private FluidStack drainFromSections(FluidStack stack, FluidAction action) {
            boolean herbal = herbalOutput.isFluidValid(stack);
            if (!dispensesMoonshine || !herbal && !output.isFluidValid(stack)) return FluidStack.EMPTY;
            FluidStack remaining = stack.copy();
            for (Distillery coil : coilSections()) {
                remaining.shrink(tank(coil, false, herbal).drain(remaining, action).getAmount());
                if (remaining.isEmpty()) break;
            }
            int drained = stack.getAmount() - remaining.getAmount();
            if (drained == 0) return FluidStack.EMPTY;
            var result = stack.copy();
            result.setAmount(drained);
            return result;
        }
    }
}
