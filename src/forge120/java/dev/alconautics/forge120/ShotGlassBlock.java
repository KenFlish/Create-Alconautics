package dev.alconautics.forge120;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

public final class ShotGlassBlock extends Block implements EntityBlock {
    public ShotGlassBlock(Properties properties) { super(properties); }

    private static final double[][][] LAYOUTS = {
        {{.5, .5}},
        {{.32, .5}, {.68, .5}},
        {{.5, .29}, {.3, .65}, {.7, .65}},
        {{.31, .31}, {.69, .31}, {.31, .69}, {.69, .69}}
    };

    public static double[] center(ShotGlassBE glasses, int slot) {
        int count = 0;
        int index = 0;
        for (int i = 0; i < 4; i++) {
            if (glasses.glass(i).isEmpty()) continue;
            if (i < slot) index++;
            count++;
        }
        return LAYOUTS[Math.max(1, count) - 1][index];
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ShotGlassBE(pos, state); }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return canSupportCenter(level, pos.below(), Direction.UP);
    }

    @Override public BlockState updateShape(BlockState state, Direction face, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return face == Direction.DOWN && !state.canSurvive(level, pos)
            ? Blocks.AIR.defaultBlockState() : super.updateShape(state, face, neighbor, level, pos, neighborPos);
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ShotGlassBE glasses)
            glasses.setGlass(0, stack);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = Shapes.empty();
        if (level.getBlockEntity(pos) instanceof ShotGlassBE glasses) for (int slot = 0; slot < 4; slot++) {
            if (glasses.glass(slot).isEmpty()) continue;
            var center = center(glasses, slot);
            double x = center[0] * 16, z = center[1] * 16;
            shape = Shapes.or(shape, box(x - 1.5, 0, z - 1.5, x + 1.5, 4, z + 1.5));
        }
        return shape.isEmpty() ? box(6.5, 0, 6.5, 9.5, 4, 9.5) : shape;
    }

    public static int selected(ShotGlassBE glasses, BlockPos pos, Vec3 hit) {
        int closest = -1;
        double minDistance = Double.POSITIVE_INFINITY;
        for (int slot = 0; slot < 4; slot++) {
            if (glasses.glass(slot).isEmpty()) continue;
            var center = center(glasses, slot);
            double dx = pos.getX() + center[0] - hit.x, dz = pos.getZ() + center[1] - hit.z;
            double distance = dx * dx + dz * dz;
            if (distance < minDistance) { closest = slot; minDistance = distance; }
        }
        return closest;
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty()) return takeGlass(state, level, pos, player, hit);
        if (!(level.getBlockEntity(pos) instanceof ShotGlassBE glasses)) return InteractionResult.PASS;
        if (!level.mayInteract(player, pos)) return InteractionResult.FAIL;
        if (stack.is(Alconautics.SHOT_GLASS.get())) return addGlass(glasses, stack, level, pos, player);
        boolean opened = stack.is(Alconautics.OPENED_DRINK.get());
        var source = opened ? PouredDrinks.source(stack) : PouredDrinks.isDrink(stack) ? stack : ItemStack.EMPTY;
        if (source.isEmpty()) return InteractionResult.PASS;
        int slot = selected(glasses, pos, hit.getLocation());
        if (slot < 0 || !PouredDrinks.source(glasses.glass(slot)).isEmpty()) return InteractionResult.FAIL;
        if (level instanceof ServerLevel server) {
            int count = opened ? PouredDrinks.remaining(stack) : PouredDrinks.CAPACITY;
            var drink = source.copyWithCount(1);
            TinctureBottle.updateAge(drink, level);
            glasses.setGlass(slot, PouredDrinks.filledGlass(drink));
            if (!player.isCreative()) {
                var remainder = count > 1 ? PouredDrinks.openedBottle(drink, count - 1) : PouredDrinks.emptySource(drink);
                stack.shrink(1);
                if (stack.isEmpty()) player.setItemInHand(hand, remainder);
                else if (!player.addItem(remainder)) player.drop(remainder, false);
            }
            var center = center(glasses, slot);
            var color = Vec3.fromRGB24(PouredDrinks.liquidColor(drink));
            server.sendParticles(new DustParticleOptions(new Vector3f((float) color.x, (float) color.y, (float) color.z), .45f),
                pos.getX() + center[0], pos.getY() + .25, pos.getZ() + center[1], 5, .04, .04, .04, .012);
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, .45f, 1.3f);
        } else if (level.isClientSide) {
            ShotPourAnimation.start(player, hand);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static InteractionResult addGlass(ShotGlassBE glasses, ItemStack stack, Level level, BlockPos pos, Player player) {
        int slot = glasses.freeSlot();
        if (slot < 0) return InteractionResult.FAIL;
        if (!level.isClientSide) {
            glasses.setGlass(slot, stack);
            if (!player.isCreative()) stack.shrink(1);
            level.playSound(null, pos, SoundEvents.GLASS_PLACE, SoundSource.BLOCKS, .55f, 1.2f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private InteractionResult takeGlass(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !level.mayInteract(player, pos))
            return InteractionResult.PASS;
        if (!(level.getBlockEntity(pos) instanceof ShotGlassBE glasses)) return InteractionResult.PASS;
        int slot = selected(glasses, pos, hit.getLocation());
        if (slot < 0) return InteractionResult.PASS;
        if (!level.isClientSide) {
            var glass = glasses.takeGlass(slot);
            if (!player.addItem(glass)) player.drop(glass, false);
            level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, .6f, 1.3f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void onRemove(BlockState old, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!old.is(next.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof ShotGlassBE glasses)
            for (int slot = 0; slot < 4; slot++) if (!glasses.glass(slot).isEmpty()) popResource(level, pos, glasses.glass(slot));
        super.onRemove(old, level, pos, next, moving);
    }
}
