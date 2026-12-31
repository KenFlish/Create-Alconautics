package dev.alconautics.forge120;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

final class MoonshineBottle extends Item {
    final int quality;

    MoonshineBottle(Properties properties, int quality) {
        super(properties);
        this.quality = quality;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, java.util.List<net.minecraft.network.chat.Component> lines,
                                net.minecraft.world.item.TooltipFlag flag) {
        PouredDrinks.effectTooltip(stack, lines, false);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        return BottleDisplayBlock.place(context);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity drinker) {
        ItemStack remaining = super.finishUsingItem(stack, level, drinker);
        if (!level.isClientSide) {
            drinker.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                Alconautics.COURAGE.get(), Alcohol.moonshineDuration(quality)));
            Alcohol.addMoonshine(drinker);
        }
        if (drinker instanceof Player player && player.getAbilities().instabuild) {
            return remaining;
        }
        ItemStack glass = new ItemStack(Items.GLASS_BOTTLE);
        if (remaining.isEmpty()) {
            return glass;
        }
        if (!level.isClientSide && drinker instanceof Player player && !player.getInventory().add(glass)) {
            player.drop(glass, false);
        }
        return remaining;
    }
}
