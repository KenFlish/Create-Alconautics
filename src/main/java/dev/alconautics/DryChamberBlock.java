package dev.alconautics;

import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.content.fluids.pipes.IAxisPipe;
import com.simibubi.create.content.fluids.pipes.valve.FluidValveBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class DryChamberBlock extends MachineBlock implements IAxisPipe {
    public static final BooleanProperty INLINE=BooleanProperty.create("inline");
    public static final BooleanProperty VERTICAL=BooleanProperty.create("vertical");
    private static final VoxelShape BODY=Block.box(2,2,2,14,14,14);
    private static final VoxelShape EAST_WEST=Shapes.or(BODY,Block.box(0,3,3,16,13,13));
    private static final VoxelShape NORTH_SOUTH=Shapes.or(BODY,Block.box(3,3,0,13,13,16));
    private static final VoxelShape UP_DOWN=Shapes.or(BODY,Block.box(3,0,3,13,16,13));

    public DryChamberBlock(Properties props) {
        super(props,Kind.DRY);
        // Legacy saves have no inline property and must load as their original under-pipe tap.
        registerDefaultState(defaultBlockState().setValue(INLINE,false).setValue(VERTICAL,false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(INLINE,VERTICAL);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var state=defaultBlockState().setValue(INLINE,true);
        var valve=com.simibubi.create.AllBlocks.FLUID_VALVE.get().getStateForPlacement(context);
        var axis=FluidValveBlock.getPipeAxis(valve);
        for (Direction side:Direction.values()) {
            var other=context.getLevel().getBlockState(context.getClickedPos().relative(side));
            if (PipeRoute.isStraightConnection(other,side.getAxis())) {
                axis=side.getAxis();
                if (side.getAxis()==context.getClickedFace().getAxis()) break;
            }
        }
        return withAxis(state,axis);
    }

    private static BlockState withAxis(BlockState state,Direction.Axis axis) {
        return state.setValue(VERTICAL,axis==Direction.Axis.Y).setValue(FACING,axis==Direction.Axis.Z?Direction.NORTH:Direction.EAST);
    }

    @Override public Direction.Axis getAxis(BlockState state) {
        if (!state.getValue(INLINE)) return null;
        return state.getValue(VERTICAL)?Direction.Axis.Y:state.getValue(FACING).getAxis();
    }

    @Override protected VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context) {
        if (!state.getValue(INLINE)) return super.getShape(state,level,pos,context);
        return switch (getAxis(state)) {
            case X -> EAST_WEST;
            case Y -> UP_DOWN;
            case Z -> NORTH_SOUTH;
        };
    }

    @Override public BlockState getRotatedBlockState(BlockState state,Direction face) {
        if (!state.getValue(INLINE)) return super.getRotatedBlockState(state,face);
        var axis=getAxis(state);
        var around=face.getAxis();
        return axis==around ? state
            : withAxis(state,Direction.get(Direction.AxisDirection.POSITIVE,axis).getClockWise(around).getAxis());
    }

    @Override public InteractionResult onWrenched(BlockState state,UseOnContext context) {
        if (!state.getValue(INLINE)) return super.onWrenched(state,context);
        var rotated=getRotatedBlockState(state,context.getClickedFace());
        if (rotated==state) return InteractionResult.PASS;
        var level=context.getLevel();
        var pos=context.getClickedPos();
        if (!level.isClientSide) {
            FluidPropagator.propagateChangedPipe(level,pos,state);
            level.setBlockAndUpdate(pos,rotated);
            if (level.getBlockEntity(pos) instanceof DryBE chamber) {
                chamber.rotateContents(context.getClickedFace().getAxis());
                chamber.invalidateCapabilities();
                chamber.changed();
            }
            level.updateNeighborsAt(pos,this);
            com.simibubi.create.content.equipment.wrench.IWrenchable.playRotateSound(level,pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void onPlace(BlockState state,Level level,BlockPos pos,BlockState old,boolean moving) {
        super.onPlace(state,level,pos,old,moving);
        if (!level.isClientSide && state.getValue(INLINE) && (!old.is(this) || getAxis(old)!=getAxis(state))) {
            FluidPropagator.propagateChangedPipe(level,pos,state);
        }
    }

    @Override protected void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moving) {
        if (!level.isClientSide && state.getValue(INLINE) && !next.is(this)) {
            FluidPropagator.propagateChangedPipe(level,pos,state);
        }
        super.onRemove(state,level,pos,next,moving);
    }
}
