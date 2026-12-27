package dev.alconautics;

import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public final class TowerBlock extends MachineBlock {
    public static final IntegerProperty WIDTH = IntegerProperty.create("width", 1, 3);
    public static final BooleanProperty CONTROLLER=BooleanProperty.create("controller");
    public static final BooleanProperty SHAKING=BooleanProperty.create("shaking");

    public TowerBlock(Properties props) {
        super(props,Kind.HEAD);
        registerDefaultState(defaultBlockState().setValue(FluidTankBlock.TOP,false)
            .setValue(FluidTankBlock.BOTTOM,false).setValue(FluidTankBlock.SHAPE,FluidTankBlock.Shape.PLAIN)
            .setValue(WIDTH,1).setValue(CONTROLLER,false).setValue(SHAKING,false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FluidTankBlock.TOP,FluidTankBlock.BOTTOM,FluidTankBlock.SHAPE,WIDTH,CONTROLLER,SHAKING);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) { return new TowerBE(pos,state); }

    @Override protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        return state.getValue(SHAKING) ? net.minecraft.world.level.block.RenderShape.INVISIBLE
            : net.minecraft.world.level.block.RenderShape.MODEL;
    }

    @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state,
        net.minecraft.world.level.BlockGetter level,BlockPos pos,net.minecraft.world.phys.shapes.CollisionContext context) {
        return net.minecraft.world.phys.shapes.Shapes.block();
    }

    @Override public net.minecraft.world.InteractionResult onWrenched(BlockState state,net.minecraft.world.item.context.UseOnContext context) {
        return net.minecraft.world.InteractionResult.PASS;
    }

    @Override protected void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moving) {
        if (!level.isClientSide && !next.is(this) && level.getBlockEntity(pos) instanceof TowerBE part) {
            part.broken(pos);
        }
        super.onRemove(state,level,pos,next,moving);
    }

    @Override public net.minecraft.world.InteractionResult onSneakWrenched(BlockState state,
            net.minecraft.world.item.context.UseOnContext context) {
        var level = context.getLevel();
        if (!(level.getBlockEntity(context.getClickedPos()) instanceof TowerBE part) || part.controller() == null)
            return net.minecraft.world.InteractionResult.PASS;
        if (!level.isClientSide) part.controller().dismantle(null);
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack,
        BlockState state,Level level,BlockPos pos,net.minecraft.world.entity.player.Player player,
        net.minecraft.world.InteractionHand hand,net.minecraft.world.phys.BlockHitResult hit) {
        if (stack.getItem() instanceof net.minecraft.world.item.BucketItem
            && level.getBlockEntity(pos) instanceof TowerBE part && part.isMashPort(hit.getDirection())
            && net.neoforged.neoforge.fluids.FluidUtil.interactWithFluidHandler(player,hand,level,pos,hit.getDirection()))
            return net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide);
        return super.useItemOn(stack,state,level,pos,player,hand,hit);
    }

    public static boolean isSteamPort(BlockState state,Direction side) {
        return state.is(Content.TOWER.get()) && state.getValue(CONTROLLER) && state.getValue(FACING)==side;
    }
}
