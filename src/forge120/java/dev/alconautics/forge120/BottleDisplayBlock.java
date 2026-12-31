package dev.alconautics.forge120;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

final class BottleDisplayBlock extends Block implements EntityBlock {
    BottleDisplayBlock(Properties properties) { super(properties); }

    static InteractionResult place(UseOnContext context) {
        var player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        var level = context.getLevel();
        var clicked = context.getClickedPos();
        var held = context.getItemInHand();
        var target = level.getBlockState(clicked).getBlock() instanceof BottleDisplayBlock
            ? clicked : clicked.relative(context.getClickedFace());
        boolean existing = level.getBlockState(target).getBlock() instanceof BottleDisplayBlock;
        if (!existing && !player.isShiftKeyDown()) return InteractionResult.PASS;
        if (!level.mayInteract(player, target) || !player.mayUseItemAt(target, context.getClickedFace(), held))
            return InteractionResult.FAIL;
        if (!existing && !level.getBlockState(target).canBeReplaced()) return InteractionResult.PASS;
        if (existing && level.getBlockEntity(target) instanceof ShotGlassBE pair && pair.freeSlot() < 0)
            return InteractionResult.FAIL;
        if (!level.isClientSide) {
            if (!existing && !level.setBlockAndUpdate(target, Alconautics.BOTTLE_DISPLAY.get().defaultBlockState()))
                return InteractionResult.FAIL;
            if (!(level.getBlockEntity(target) instanceof ShotGlassBE pair)) return InteractionResult.FAIL;
            int slot = pair.freeSlot();
            if (slot < 0) return InteractionResult.FAIL;
            pair.setGlass(slot, held);
            if (!player.isCreative()) held.shrink(1);
            level.playSound(null, target, net.minecraft.sounds.SoundEvents.GLASS_PLACE,
                net.minecraft.sounds.SoundSource.BLOCKS, .55f, 1.2f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ShotGlassBE(pos, state); }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return box(2, 0, 4, 14, 9, 12);
    }
    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!player.getItemInHand(hand).isEmpty() || !level.mayInteract(player, pos)) return InteractionResult.PASS;
        if (!(level.getBlockEntity(pos) instanceof ShotGlassBE pair)) return InteractionResult.PASS;
        int slot = ShotGlassBlock.selected(pair, pos, hit.getLocation());
        if (slot < 0) return InteractionResult.PASS;
        if (!level.isClientSide) {
            var stack = pair.takeGlass(slot);
            if (!player.addItem(stack)) player.drop(stack, false);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && !level.isClientSide && level.getBlockEntity(pos) instanceof ShotGlassBE pair) {
            for (int slot = 0; slot < 2; slot++) if (!pair.glass(slot).isEmpty()) popResource(level, pos, pair.glass(slot));
            level.removeBlockEntity(pos);
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
