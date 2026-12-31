package dev.alconautics;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

public final class ShotGlassItem extends BlockItem {
    public ShotGlassItem(Block block, Properties properties) { super(block, properties); }

    @Override public Component getName(ItemStack stack) {
        var drink = PouredDrinks.source(stack);
        if (drink.getItem() instanceof MoonshineItem)
            return Component.translatable("item.alconautics.shot_moonshine");
        if (drink.getItem() instanceof TinctureItem tincture)
            return Component.translatable("item.alconautics.shot_" + tincture.kind.id());
        return drink.isEmpty() ? super.getName(stack) : Component.translatable("item.alconautics.filled_shot", drink.getHoverName());
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context,
            java.util.List<Component> lines, net.minecraft.world.item.TooltipFlag flag) {
        DrinkTooltip.appendShot(PouredDrinks.source(stack), lines, context.tickRate());
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (context.getClickedFace() == net.minecraft.core.Direction.UP
            && level.getBlockEntity(pos.above()) instanceof ShotGlassBE) pos = pos.above();
        if (player != null && level.getBlockEntity(pos) instanceof ShotGlassBE glasses) {
            if (!BottleBlock.mayUse(level, pos, player, context.getClickedFace(), context.getItemInHand())) return InteractionResult.FAIL;
            return ShotGlassBlock.addGlass(glasses, context.getItemInHand(), level, pos, player).result();
        }
        if (!PouredDrinks.source(context.getItemInHand()).isEmpty() && player != null && !player.isShiftKeyDown())
            return InteractionResult.PASS;
        return super.useOn(context);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (PouredDrinks.source(stack).isEmpty()) return InteractionResultHolder.pass(stack);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }
    @Override public int getUseDuration(ItemStack stack, LivingEntity drinker) { return 20; }

    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity drinker) {
        var drink = PouredDrinks.source(stack);
        if (drink.isEmpty()) return stack;
        var progress = drinker instanceof net.minecraft.server.level.ServerPlayer player ? player : null;
        if (progress != null) net.minecraft.advancements.CriteriaTriggers.CONSUME_ITEM.trigger(progress, stack);
        PouredDrinks.consume(drink, level, drinker, 1, true);
        return PouredDrinks.consumeContainer(stack, Content.SHOT_GLASS.get().getDefaultInstance(), drinker);
    }
}
