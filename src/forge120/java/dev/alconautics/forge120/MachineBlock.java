package dev.alconautics.forge120;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.fluids.FluidUtil;

class MachineBlock extends BaseEntityBlock {
    static final EnumProperty<Segment> SEGMENT = EnumProperty.create("segment", Segment.class);
    static final BooleanProperty WIDE = BooleanProperty.create("wide");
    private final boolean tower;

    MachineBlock(boolean tower) {
        super(BlockBehaviour.Properties.copy(Blocks.COPPER_BLOCK));
        this.tower = tower;
        registerDefaultState(stateDefinition.any().setValue(SEGMENT, Segment.BASE).setValue(WIDE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> states) {
        states.add(SEGMENT, WIDE);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Distillery(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                 BlockEntityType<T> type) {
        if (level.isClientSide || (tower && state.getValue(SEGMENT) != Segment.BASE)) {
            return null;
        }
        return createTickerHelper(type, Alconautics.MACHINE.get(), Distillery::tick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof Distillery machine)) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (!tower && held.is(Items.GLASS_BOTTLE)) {
            if (!machine.canBottle()) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide) {
                var result = machine.bottle();
                if (result.isEmpty()) return InteractionResult.PASS;
                player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, result));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection())) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (tower && !level.isClientSide && !replacement.is(this)
                && level.getBlockEntity(pos) instanceof Distillery machine) {
            machine.dismantle(pos);
        }
        super.onRemove(state, level, pos, replacement, moving);
    }

    enum Segment implements StringRepresentable {
        BASE, MIDDLE, TOP;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }
}
