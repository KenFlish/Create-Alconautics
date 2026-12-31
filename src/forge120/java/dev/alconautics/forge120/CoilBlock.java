package dev.alconautics.forge120;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

final class CoilBlock extends MachineBlock {
    static final BooleanProperty TOP = BooleanProperty.create("top");
    static final BooleanProperty BOTTOM = BooleanProperty.create("bottom");
    static final IntegerProperty QUADRANT = IntegerProperty.create("quadrant", 0, 4);

    CoilBlock() {
        super(false);
        registerDefaultState(defaultBlockState().setValue(TOP, true).setValue(BOTTOM, true).setValue(QUADRANT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TOP, BOTTOM, QUADRANT);
    }

    private BlockState connectedState(BlockState state, LevelAccessor level, BlockPos pos) {
        return state.setValue(TOP, !level.getBlockState(pos.above()).is(this))
            .setValue(BOTTOM, !level.getBlockState(pos.below()).is(this));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return connectedState(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (!level.isClientSide && from.getY() != pos.getY() && from.getX() == pos.getX() && from.getZ() == pos.getZ()) {
            if (level.getBlockEntity(pos) instanceof Distillery coil) coil.refreshCoilPorts();
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.hasChunksAt(pos.offset(-2, 0, -2), pos.offset(2, 0, 2))) {
            level.scheduleTick(pos, this, 20);
            return;
        }
        Layout layout = layout(level, pos);
        BlockState updated = state.setValue(TOP, pos.getY() == layout.top())
            .setValue(BOTTOM, pos.getY() == layout.bottom()).setValue(QUADRANT, layout.quadrant());
        if (updated != state) {
            level.setBlock(pos, updated, Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof Distillery coil) coil.refreshCoilPorts();
        }
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (!previous.is(this)) refreshNearby(level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        if (!next.is(this)) refreshNearby(level, pos);
    }

    private void refreshNearby(Level level, BlockPos changed) {
        if (level.isClientSide) return;
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            BlockPos column = changed.offset(x, 0, z);
            if (!level.hasChunkAt(column)) continue;
            for (int dy = -1; dy <= 1; dy++) {
                BlockPos part = column.above(dy);
                if (!isCoil(level, part)) continue;
                int bottom = columnEnd(level, part, -1);
                int top = columnEnd(level, part, 1);
                for (int y = bottom; y <= top; y++) level.scheduleTick(column.atY(y), this, 1);
                dy = Math.max(dy, top - changed.getY());
            }
        }
    }

    private record Layout(int bottom, int top, int quadrant) {}

    private Layout layout(Level level, BlockPos pos) {
        int bottom = columnEnd(level, pos, -1);
        int top = columnEnd(level, pos, 1);
        for (int z = 0; z < 2; z++) for (int x = 0; x < 2; x++) {
            BlockPos corner = pos.atY(bottom).offset(-x, 0, -z);
            int squareTop = squareTop(level, corner);
            if (squareTop < bottom) continue;
            if (pos.getY() <= squareTop) return new Layout(bottom, squareTop, 1 + x + 2 * z);
            return new Layout(squareTop + 1, top, 0);
        }
        return new Layout(bottom, top, 0);
    }

    private int squareTop(Level level, BlockPos corner) {
        int top = level.getMaxBuildHeight() - 1;
        for (int z = -1; z <= 2; z++) for (int x = -1; x <= 2; x++) {
            boolean inside = x >= 0 && x < 2 && z >= 0 && z < 2;
            boolean diagonal = (x < 0 || x > 1) && (z < 0 || z > 1);
            if (diagonal) continue;
            BlockPos pos = corner.offset(x, 0, z);
            boolean startsHere = isCoil(level, pos) && !isCoil(level, pos.below());
            if (inside != startsHere) return corner.getY() - 1;
            if (inside) top = Math.min(top, columnEnd(level, pos, 1));
        }
        return top;
    }

    private int columnEnd(Level level, BlockPos pos, int step) {
        while (isCoil(level, pos.above(step))) pos = pos.above(step);
        return pos.getY();
    }

    private boolean isCoil(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(this);
    }

    static BlockPos corner(BlockPos pos, BlockState state) {
        int quadrant = state.getValue(QUADRANT) - 1;
        return quadrant < 0 ? pos : pos.offset(-(quadrant % 2), 0, -(quadrant / 2));
    }

    static boolean exterior(BlockState state, Direction side) {
        int index = state.getValue(QUADRANT) - 1;
        return index < 0 || switch (side) {
            case NORTH -> index / 2 == 0;
            case SOUTH -> index / 2 == 1;
            case WEST -> index % 2 == 0;
            case EAST -> index % 2 == 1;
            default -> true;
        };
    }
}
