package dev.alconautics;

import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.List;

public final class TowerBE extends HeadBE {
    private BlockPos controllerPos;
    private BlockPos origin;
    private int width,height;
    private boolean formed;
    private boolean dismantling;
    private long nextCheck=Long.MIN_VALUE;
    private final FluidTank mash=new FluidTank(0,s -> Content.mashKind(s.getFluid())!=null) {
        @Override protected void onContentsChanged() { changed(); }
    };
    private final Ports inlet=new Ports(mash,true);

    public TowerBE(BlockPos pos,BlockState state) { super(Content.TOWER_BE.get(),pos,state); }

    public void assemble(BlockPos controller,BlockPos base,int size,int levels,int capacity,FluidStack initialMash) {
        controllerPos=controller.immutable();
        origin=base.immutable();
        width=size;
        height=levels;
        if (isController()) {
            mash.setCapacity(capacity);
            mash.setFluid(initialMash);
        }
        changed();
        invalidateCapabilities();
    }

    public int size() { return width; }

    public BlockPos origin() { return origin; }

    public boolean sameTower(TowerBE other) {
        return controllerPos != null && controllerPos.equals(other.controllerPos);
    }

    private boolean isController() { return worldPosition.equals(controllerPos); }

    public float pressure() {
        var root = controller();
        return root == null || !Config.SPEC.isLoaded() ? 0
            : Math.clamp(root.danger / (2f * Config.BURST_TICKS.get()), 0, 1);
    }

    public int capacity() {
        var root = controller();
        return root == null ? 0 : root.mash.getCapacity();
    }

    public int fill() {
        var root = controller();
        return root == null ? 0 : root.mash.getFluidAmount();
    }

    public boolean isDistilling() {
        var root = controller();
        return root != null && root.operating;
    }

    public int heatLevel() {
        var root = controller();
        return root == null ? 0 : root.heat;
    }

    void dismantle(BlockPos removed) {
        if (dismantling || origin == null) return;
        dismantling = true;
        invalidateStructure();
        var fluid = mash.getFluid().copy();
        var tanks = new java.util.ArrayList<BlockPos>();
        boolean dropController = false;
        for (BlockPos cursor : BlockPos.betweenClosed(origin,origin.offset(width-1,height-1,width-1))) {
            if (cursor.equals(removed) || !level.hasChunkAt(cursor)
                || !(level.getBlockEntity(cursor) instanceof TowerBE part) || !sameTower(part)) continue;
            dropController |= part.isController();
            part.dismantling = true;
            tanks.add(cursor.immutable());
        }
        var tankBlock = com.simibubi.create.AllBlocks.FLUID_TANK.get();
        var closed = tankBlock.defaultBlockState().setValue(FluidTankBlock.SHAPE,FluidTankBlock.Shape.PLAIN);
        for (BlockPos pos : tanks) {
            level.setBlock(pos,closed,net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            if (level.getBlockEntity(pos) instanceof com.simibubi.create.content.fluids.tank.FluidTankBlockEntity tank
                && !fluid.isEmpty()) {
                var inventory = tank.getTankInventory();
                var action = IFluidHandler.FluidAction.EXECUTE;
                fluid.shrink(inventory.fill(fluid,action));
            }
        }
        for (BlockPos pos : tanks) level.updateNeighborsAt(pos,tankBlock);
        if (dropController)
            net.minecraft.world.level.block.Block.popResource(level,worldPosition,
                new net.minecraft.world.item.ItemStack(Content.CONTROLLER.get()));
    }

    @Override protected void beforeRupture() { dismantling = true; }

    void broken(BlockPos removed) {
        if (dismantling) return;
        var root = controller();
        if (root != null) root.dismantle(removed);
    }

    public TowerBE controller() {
        if (isController()) return this;
        if (level==null || controllerPos==null || !level.hasChunkAt(controllerPos)) return null;
        return level.getBlockEntity(controllerPos) instanceof TowerBE root && root.isController()?root:null;
    }

    void invalidateStructure() {
        nextCheck=Long.MIN_VALUE;
        formed=false;
        clearRoute();
    }

    private boolean isFormed() {
        if (level==null || origin==null) return false;
        long now=level.getGameTime();
        if (now<nextCheck) return formed;
        nextCheck=now+10;
        for (int y=0;y<height;y++) for (int x=0;x<width;x++) for (int z=0;z<width;z++) {
            var pos=origin.offset(x,y,z);
            if (!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof TowerBE part)
                || !controllerPos.equals(part.controllerPos)) return formed=false;
        }
        return formed=height>=2;
    }

    public boolean isMashPort(Direction side) {
        if (origin==null || worldPosition.getY()!=origin.getY()) return false;
        if (side==null) return true;
        return isOuterWall(side);
    }

    public boolean isVapourPort(Direction side) {
        if (origin==null || side==null || worldPosition.getY()<=origin.getY()) return false;
        if (side==Direction.UP) return worldPosition.getY()==origin.getY()+height-1;
        return isOuterWall(side);
    }

    private boolean isOuterWall(Direction side) {
        int x=worldPosition.getX()-origin.getX(), z=worldPosition.getZ()-origin.getZ();
        return switch (side) {
            case NORTH -> z==0;
            case SOUTH -> z==width-1;
            case WEST -> x==0;
            case EAST -> x==width-1;
            case UP,DOWN -> false;
        };
    }

    public IFluidHandler port(Direction side) {
        var root=controller();
        if (root==null || !root.isFormed()) return null;
        if (isMashPort(side)) return root.inlet;
        return isVapourPort(side)?root.outlet:null;
    }

    @Override public void tick() {
        if (level != null && !level.isClientSide && width > 0) {
            boolean missingController = controllerPos != null && level.hasChunkAt(controllerPos) && controller() == null;
            boolean missingParts = isController() && level.getGameTime() >= nextCheck
                && level.hasChunksAt(origin,origin.offset(width-1,height-1,width-1)) && !isFormed();
            if (!dismantling && (missingController || missingParts)) {
                dismantle(null);
                return;
            }
            var state = getBlockState();
            var updated = state.setValue(TowerBlock.WIDTH,width).setValue(FluidTankBlock.SHAPE,FluidTankBlock.Shape.PLAIN);
            var root = controller();
            boolean shaking = root != null && root.isFormed() && root.pressure() >= .35f;
            updated = updated.setValue(TowerBlock.SHAKING,shaking);
            if (state != updated) level.setBlock(worldPosition,updated,net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
        if (isController()) super.tick();
    }
    @Override protected Vessel vessel() { return isFormed()?new Vessel(origin,width,height,mash,null):null; }
    @Override protected boolean isPrimary(Vessel vessel) { return true; }
    @Override protected Vec3 steamOutlet() {
        var facing=getBlockState().getValue(MachineBlock.FACING);
        return Vec3.atCenterOf(worldPosition).add(facing.getStepX()*.62,0,facing.getStepZ()*.62);
    }

    @Override public boolean addToGoggleTooltip(List<Component> out,boolean sneaking) {
        var root=controller();
        return root!=null && root.addTowerTooltip(out,sneaking);
    }

    private boolean addTowerTooltip(List<Component> out,boolean sneaking) {
        return super.addToGoggleTooltip(out,sneaking);
    }

    @Override protected void write(CompoundTag tag,HolderLookup.Provider registries,boolean packet) {
        super.write(tag,registries,packet);
        if (controllerPos==null) return;
        tag.put("TowerController",NbtUtils.writeBlockPos(controllerPos));
        tag.put("TowerOrigin",NbtUtils.writeBlockPos(origin));
        tag.putInt("TowerWidth",width);
        tag.putInt("TowerHeight",height);
        if (isController()) {
            tag.putInt("MashCapacity",mash.getCapacity());
            tag.put("Mash",mash.writeToNBT(registries,new CompoundTag()));
        }
    }

    @Override protected void read(CompoundTag tag,HolderLookup.Provider registries,boolean packet) {
        super.read(tag,registries,packet);
        controllerPos=NbtUtils.readBlockPos(tag,"TowerController").orElse(null);
        origin=NbtUtils.readBlockPos(tag,"TowerOrigin").orElse(null);
        width=Math.clamp(tag.getInt("TowerWidth"),1,3);
        height=Math.max(0,tag.getInt("TowerHeight"));
        nextCheck=Long.MIN_VALUE;
        if (isController()) {
            mash.setCapacity(Math.max(0,tag.getInt("MashCapacity")));
            mash.readFromNBT(registries,tag.getCompound("Mash"));
        }
    }
}
