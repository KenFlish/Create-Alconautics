package dev.alconautics;

import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

public final class CoilBlock extends MachineBlock {
    private static final net.minecraft.world.level.block.state.properties.IntegerProperty CAP =
        net.minecraft.world.level.block.state.properties.IntegerProperty.create("cap", 0, 4);

    private record Column(BlockPos bottom, BlockPos top) {}

    private static boolean layoutLoaded(Level level, BlockPos pos) {
        return level.hasChunksAt(pos.offset(-2,0,-2), pos.offset(2,0,2));
    }

    private Column column(Level level, BlockPos pos, BlockState state) {
        BlockPos bottom = pos;
        BlockPos top = pos;
        while (joins(state, level.getBlockState(bottom.below()))) bottom = bottom.below();
        while (joins(state, level.getBlockState(top.above()))) top = top.above();
        return new Column(bottom, top);
    }

    private record Layout(int quadrant, int bottom, int top) {}

    private Layout layout(Level level, BlockPos pos, BlockState state) {
        Column own = column(level, pos, state);
        for (int dz = 0; dz <= 1; dz++) for (int dx = 0; dx <= 1; dx++) {
            BlockPos corner = own.bottom().offset(-dx, 0, -dz);
            int top = squareTop(level, corner, state);
            if (top >= corner.getY()) {
                if (pos.getY() <= top) return new Layout(1 + dx + 2 * dz, corner.getY(), top);
                return new Layout(0, top + 1, own.top().getY());
            }
        }
        return new Layout(0, own.bottom().getY(), own.top().getY());
    }

    private int squareTop(Level level, BlockPos corner, BlockState state) {
        int top = level.getMaxBuildHeight() - 1;
        for (int z = -1; z <= 2; z++) for (int x = -1; x <= 2; x++) {
            boolean inside = x >= 0 && x <= 1 && z >= 0 && z <= 1;
            if (!inside && x != 0 && x != 1 && z != 0 && z != 1) continue;
            BlockPos part = corner.offset(x, 0, z);
            boolean sameBase = joins(state, level.getBlockState(part))
                && !joins(state, level.getBlockState(part.below()));
            if (inside != sameBase) return corner.getY() - 1;
            if (inside) top = Math.min(top, column(level, part, state).top().getY());
        }
        return top;
    }

    @Override protected void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos,
            net.minecraft.util.RandomSource random) {
        if (!layoutLoaded(level, pos)) {
            level.scheduleTick(pos, this, 20);
            return;
        }
        Layout layout = layout(level, pos, state);
        BlockState updated = state.setValue(CAP, layout.quadrant())
            .setValue(FluidTankBlock.TOP, pos.getY() == layout.top())
            .setValue(FluidTankBlock.BOTTOM, pos.getY() == layout.bottom());
        if (updated != state) {
            level.setBlock(pos, updated, Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof CoilBE coil) coil.invalidateCapabilities();
        }
    }

    private void refreshCaps(Level level, BlockPos pos) {
        if (level.isClientSide) return;
        var columns = new java.util.HashSet<BlockPos>();
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-2,-1,-2), pos.offset(2,1,2))) {
            if (!level.hasChunkAt(near)) continue;
            BlockState state = level.getBlockState(near);
            if (!state.is(this) || columns.contains(near)) continue;
            Column column = column(level, near.immutable(), state);
            for (BlockPos part = column.bottom(); part.getY() <= column.top().getY(); part = part.above()) {
                columns.add(part);
                level.scheduleTick(part, this, 1);
            }
        }
    }

    static BlockPos groupCorner(BlockPos pos, BlockState state) {
        int part = state.getValue(CAP) - 1;
        return part < 0 ? pos : pos.offset(-(part % 2), 0, -(part / 2));
    }

    private static boolean ownsPort(BlockState state, Direction face) {
        int quadrant = state.getValue(CAP);
        return quadrant == 0 || quadrant == switch (face) {
            case NORTH, WEST -> 1;
            case SOUTH -> 3;
            case EAST -> 2;
            default -> 0;
        };
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!old.is(this)) refreshCaps(level, pos);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        if (!next.is(this)) refreshCaps(level, pos);
    }

    public CoilBlock(Properties props) {
        super(props,Kind.COOLER);
        registerDefaultState(defaultBlockState().setValue(FluidTankBlock.TOP,true).setValue(FluidTankBlock.BOTTOM,true));
    }

    @Override protected net.minecraft.world.ItemInteractionResult useItemOn(
            net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand,
            net.minecraft.world.phys.BlockHitResult hit) {
        if (!stack.is(Content.COIL_ITEM.get()) || hit.getDirection()!=Direction.UP || player.isShiftKeyDown()
            || (!player.isCreative() && stack.getCount()<4) || !layoutLoaded(level, pos))
            return super.useItemOn(stack,state,level,pos,player,hand,hit);
        Layout layout = layout(level,pos,state);
        if (layout.quadrant()==0 || pos.getY()!=layout.top())
            return super.useItemOn(stack,state,level,pos,player,hand,hit);
        var corner = groupCorner(pos,state.setValue(CAP,layout.quadrant())).above();
        var placements = new java.util.ArrayList<BlockPlaceContext>(4);
        for (BlockPos cursor : BlockPos.betweenClosed(corner,corner.offset(1,0,1))) {
            BlockPos target = cursor.immutable();
            var location = net.minecraft.world.phys.Vec3.atCenterOf(target);
            var context = new BlockPlaceContext(player,hand,stack,
                new net.minecraft.world.phys.BlockHitResult(location,Direction.UP,target,false));
            if (!level.isEmptyBlock(target) || level.isOutsideBuildHeight(target) || !level.mayInteract(player,target)
                || !level.isUnobstructed(state,target,net.minecraft.world.phys.shapes.CollisionContext.of(player)))
                return super.useItemOn(stack,state,level,pos,player,hand,hit);
            placements.add(context);
        }
        if (!level.isClientSide) {
            for (BlockPlaceContext context : placements) {
                if (!Content.COIL_ITEM.get().place(context).consumesAction()) break;
            }
        }
        return net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CAP,FluidTankBlock.TOP,FluidTankBlock.BOTTOM);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) { return new CoilBE(pos,state); }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var level=context.getLevel();
        var pos=context.getClickedPos();
        var above=level.getBlockState(pos.above());
        var below=level.getBlockState(pos.below());
        var state=super.getStateForPlacement(context);
        if (below.is(this)) state=state.setValue(FACING,below.getValue(FACING));
        else if (above.is(this)) state=state.setValue(FACING,above.getValue(FACING));
        return state.setValue(FluidTankBlock.TOP,!joins(state,above)).setValue(FluidTankBlock.BOTTOM,!joins(state,below));
    }

    boolean joins(BlockState state,BlockState neighbour) {
        return neighbour.is(this) && state.getValue(FACING)==neighbour.getValue(FACING);
    }

    @Override protected BlockState updateShape(BlockState state,Direction side,BlockState neighbour,LevelAccessor level,
        BlockPos pos,BlockPos neighbourPos) {
        if (side.getAxis() == Direction.Axis.Y && !level.isClientSide())
            level.scheduleTick(pos, this, 1);
        return state;
    }

    @Override public InteractionResult onWrenched(BlockState state,UseOnContext context) {
        var level=context.getLevel();
        var pos=context.getClickedPos();
        if (!layoutLoaded(level, pos)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        var facing = state.getValue(FACING).getClockWise();
        Layout layout = layout(level, pos, state);
        BlockPos bottom = pos.atY(layout.bottom());
        var corner = groupCorner(bottom, state.setValue(CAP, layout.quadrant()));
        int width = layout.quadrant() == 0 ? 1 : 2;
        for (BlockPos part : BlockPos.betweenClosed(corner, corner.offset(width-1,
                layout.top()-layout.bottom(), width-1))) {
            BlockState old = level.getBlockState(part);
            if (!joins(state, old)) continue;
            level.setBlock(part, old.setValue(FACING, facing), Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
            if (level.getBlockEntity(part) instanceof CoilBE coil) coil.invalidateCapabilities();
        }
        for (BlockPos part : BlockPos.betweenClosed(corner, corner.offset(width-1,
                layout.top()-layout.bottom(), width-1)))
            level.updateNeighborsAt(part, this);
        refreshCaps(level, pos);
        playRotationSound(level,pos);
        return InteractionResult.CONSUME;
    }

    private static void playRotationSound(Level level,BlockPos pos) {
        com.simibubi.create.content.equipment.wrench.IWrenchable.playRotateSound(level,pos);
    }

    public static boolean isInlet(BlockState state,Direction side) {
        return state.is(Content.COIL.get()) && ownsPort(state, side) && state.getValue(FluidTankBlock.TOP) && !state.getValue(FluidTankBlock.BOTTOM)
            && side==state.getValue(FACING);
    }

    public static boolean isOutlet(BlockState state,Direction side) {
        return state.is(Content.COIL.get()) && ownsPort(state, side) && state.getValue(FluidTankBlock.BOTTOM) && !state.getValue(FluidTankBlock.TOP)
            && side==state.getValue(FACING).getOpposite();
    }
}
