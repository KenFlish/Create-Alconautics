package dev.alconautics.forge120;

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
    @Override public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(DrinkRenderers.itemExtension());
    }
    public OpenedDrinkItem(Properties properties) { super(properties); }

    @Override public Component getName(ItemStack stack) {
        var source = PouredDrinks.source(stack);
        return source.isEmpty() ? super.getName(stack) : source.getHoverName();
    }

    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        var source = PouredDrinks.source(stack);
        if (!source.isEmpty()) source.getItem().appendHoverText(source, level, lines, flag);
    }

    @Override public boolean isBarVisible(ItemStack stack) { return true; }
    @Override public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        var item = PouredDrinks.source(context.getItemInHand()).getItem();
        return item instanceof MoonshineBottle || item instanceof TinctureBottle
            ? BottleDisplayBlock.place(context) : net.minecraft.world.InteractionResult.PASS;
    }
    @Override public int getBarWidth(ItemStack stack) { return Math.round(13 * PouredDrinks.remaining(stack) / 4f); }
    @Override public int getBarColor(ItemStack stack) { return PouredDrinks.liquidColor(PouredDrinks.source(stack)); }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }
    @Override public int getUseDuration(ItemStack stack) { return 28; }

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
