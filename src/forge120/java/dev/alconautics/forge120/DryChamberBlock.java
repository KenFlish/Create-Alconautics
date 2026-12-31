package dev.alconautics.forge120;

import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.content.fluids.pipes.IAxisPipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class DryChamberBlock extends BaseEntityBlock implements IAxisPipe {
    private static final VoxelShape BODY = Block.box(2, 2, 2, 14, 14, 14);
    private static final VoxelShape EAST_WEST = Shapes.or(BODY, Block.box(0, 3, 3, 16, 13, 13));
    private static final VoxelShape NORTH_SOUTH = Shapes.or(BODY, Block.box(3, 3, 0, 13, 13, 16));
    private static final VoxelShape UP_DOWN = Shapes.or(BODY, Block.box(3, 0, 3, 13, 16, 13));

    DryChamberBlock() {
        super(BlockBehaviour.Properties.copy(Blocks.COPPER_BLOCK).noOcclusion());
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> states) {
        states.add(BlockStateProperties.AXIS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction.Axis axis = context.getClickedFace().getAxis();
        for (Direction side : Direction.values()) {
            BlockState neighbor = context.getLevel().getBlockState(context.getClickedPos().relative(side));
            if (neighbor.getBlock() instanceof IAxisPipe pipe && pipe.getAxis(neighbor) == side.getAxis()) {
                axis = side.getAxis();
                if (axis == context.getClickedFace().getAxis()) break;
            }
        }
        return defaultBlockState().setValue(BlockStateProperties.AXIS, axis);
    }

    @Override public Direction.Axis getAxis(BlockState state) { return state.getValue(BlockStateProperties.AXIS); }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new DryChamber(pos, state); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, Alconautics.DRY_ENTITY.get(), (world, pos, block, chamber) -> chamber.tick());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (getAxis(state)) {
            case X -> EAST_WEST;
            case Y -> UP_DOWN;
            case Z -> NORTH_SOUTH;
        };
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof DryChamber chamber)) return InteractionResult.PASS;
        return chamber.interact(player, hand);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!level.isClientSide && !old.is(this)) FluidPropagator.propagateChangedPipe(level, pos, state);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!level.isClientSide && !next.is(this)) {
            if (level.getBlockEntity(pos) instanceof DryChamber chamber) chamber.dropHerbs();
            FluidPropagator.propagateChangedPipe(level, pos, state);
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
