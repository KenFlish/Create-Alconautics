package dev.alconautics.forge120;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

final class MoonshineBottle extends Item {
    MoonshineBottle(Properties properties) {
        super(properties);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity drinker) {
        ItemStack remaining = super.finishUsingItem(stack, level, drinker);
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
