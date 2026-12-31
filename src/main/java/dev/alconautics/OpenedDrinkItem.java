package dev.alconautics;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

public final class OpenedDrinkItem extends Item {
    public OpenedDrinkItem(Properties properties) { super(properties); }

    @Override public Component getName(ItemStack stack) {
        var source = PouredDrinks.source(stack);
        return source.isEmpty() ? super.getName(stack) : source.getHoverName();
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        var source = PouredDrinks.source(stack);
        if (!source.isEmpty()) source.getItem().appendHoverText(source, context, lines, flag);
    }

    @Override public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        var player = context.getPlayer();
        var stack = context.getItemInHand();
        var source = PouredDrinks.source(stack).getItem();
        if (player == null || !(source instanceof MoonshineItem || source instanceof TinctureItem))
            return net.minecraft.world.InteractionResult.PASS;
        var level = context.getLevel();
        var clicked = context.getClickedPos();
        if (level.getBlockEntity(clicked) instanceof BottleBE bottles) {
            if (!BottleBlock.mayUse(level, clicked, player, context.getClickedFace(), stack)
                || !bottles.canAddBottle(stack)) return net.minecraft.world.InteractionResult.FAIL;
            if (!level.isClientSide && bottles.addBottle(stack)) finishPlacement(level, clicked, player, stack);
            return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!player.isShiftKeyDown()) return net.minecraft.world.InteractionResult.PASS;
        var pos = clicked.relative(context.getClickedFace());
        if (!BottleBlock.mayUse(level, pos, player, context.getClickedFace(), stack)
            || !level.getBlockState(pos).canBeReplaced()) return net.minecraft.world.InteractionResult.FAIL;
        if (!level.isClientSide) {
            var block = source instanceof TinctureItem ? Content.TINCTURE_BOTTLES.get() : Content.BOTTLE.get();
            if (!level.setBlockAndUpdate(pos, block.defaultBlockState().setValue(BottleBlock.FACING, player.getDirection().getOpposite()))
                || !(level.getBlockEntity(pos) instanceof BottleBE bottles)) return net.minecraft.world.InteractionResult.FAIL;
            bottles.placeFirst(stack);
            finishPlacement(level, pos, player, stack);
        }
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void finishPlacement(Level level, net.minecraft.core.BlockPos pos, Player player, ItemStack stack) {
        if (!player.isCreative()) stack.shrink(1);
        BottleBlock.placedSound(level, pos);
    }

    @Override public boolean isBarVisible(ItemStack stack) { return true; }
    @Override public int getBarWidth(ItemStack stack) { return Math.round(13 * PouredDrinks.remaining(stack) / 4f); }
    @Override public int getBarColor(ItemStack stack) { return PouredDrinks.liquidColor(PouredDrinks.source(stack)); }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }
    @Override public int getUseDuration(ItemStack stack, LivingEntity drinker) { return 28; }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (PouredDrinks.source(stack).isEmpty()) return InteractionResultHolder.pass(stack);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity drinker) {
        var source = PouredDrinks.source(stack);
        if (source.isEmpty()) return stack;
        PouredDrinks.consume(source, level, drinker, PouredDrinks.remaining(stack), false);
        return PouredDrinks.consumeContainer(stack, PouredDrinks.emptySource(source), drinker);
    }
}
