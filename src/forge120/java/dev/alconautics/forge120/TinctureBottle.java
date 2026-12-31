package dev.alconautics.forge120;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

final class TinctureBottle extends Item {
    private static final String BORN = "AlconauticsTinctureBorn";
    private static final String AGE = "AlconauticsTinctureAge";
    private static final String DAYS = "AlconauticsTinctureDays";
    private static final String FROZEN = "AlconauticsPoured";
    private static final long YEAR = 8 * 24000L;
    final Tincture kind;
    final int quality;

    TinctureBottle(Properties properties, Tincture kind, int quality) {
        super(properties);
        this.kind = kind;
        this.quality = quality;
    }

    static void updateAge(ItemStack stack, Level level) {
        if (!(stack.getItem() instanceof TinctureBottle) || level == null || level.isClientSide) return;
        var tag = stack.getOrCreateTag();
        if (tag.getBoolean(FROZEN)) return;
        long now = level.getServer() == null ? level.getGameTime() : level.getServer().overworld().getGameTime();
        if (!tag.contains(BORN)) tag.putLong(BORN, now);
        long elapsed = Math.max(0L, now - tag.getLong(BORN));
        int age = (int) Math.min(30, elapsed / YEAR);
        int days = (int) Math.min(30 * YEAR / 24000, elapsed / 24000);
        if (tag.getInt(DAYS) != days) tag.putInt(DAYS, days);
        if (tag.getInt(AGE) != age) tag.putInt(AGE, age);
    }

    static void ageInBrewery(ItemStack stack, Level level, long storedTicks) {
        updateAge(stack, level);
        var tag = stack.getOrCreateTag();
        if (!tag.contains(BORN)) return;
        long now = level.getServer().overworld().getGameTime();
        long target = 5 * YEAR;
        long elapsed = Math.min(BarrelAging.AGING_TICKS, storedTicks);
        long bonus = elapsed * (target - BarrelAging.AGING_TICKS) / BarrelAging.AGING_TICKS;
        tag.putLong(BORN, tag.getLong(BORN) - Math.min(bonus, Math.max(0L, target - (now - tag.getLong(BORN)))));
        updateAge(stack, level);
    }

    static void freezeAge(ItemStack stack) {
        var tag = stack.getOrCreateTag();
        tag.remove(BORN);
        tag.remove(DAYS);
        tag.putBoolean(FROZEN, true);
    }

    static int age(ItemStack stack) { return stack.getTag() == null ? 0 : Math.max(0, Math.min(30, stack.getTag().getInt(AGE))); }

    int duration(ItemStack stack) { return kind.duration * (10 + age(stack)) / 10; }

    @Override public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (stack.getTag() == null || level.getGameTime() % 20 == Math.floorMod(entity.getId() + slot, 20)) updateAge(stack, level);
    }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }
    @Override public int getUseDuration(ItemStack stack) { return 32; }
    @Override public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        return BottleDisplayBlock.place(context);
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }
    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide) {
            updateAge(stack, level);
            if (entity instanceof net.minecraft.server.level.ServerPlayer player)
                net.minecraft.advancements.CriteriaTriggers.CONSUME_ITEM.trigger(player, stack);
            kind.apply(entity, quality, duration(stack));
        }
        return PouredDrinks.consumeContainer(stack, new ItemStack(Items.GLASS_BOTTLE), entity);
    }
    @Override public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.alconautics." + kind.id + "_description")
            .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        PouredDrinks.effectTooltip(stack, lines, false);
        lines.add(Component.empty());
        lines.add(Component.translatable("tooltip.alconautics.tincture_age", age(stack)));
        if (age(stack) < 30) {
            int days = stack.hasTag() && stack.getTag().contains(DAYS)
                ? stack.getTag().getInt(DAYS) : age(stack) * (int) (YEAR / 24000);
            int remaining = Math.max(1, (age(stack) + 1) * (int) (YEAR / 24000) - days);
            lines.add(Component.empty());
            lines.add(Component.translatable("tooltip.alconautics.tincture_next_age", remaining)
                .withStyle(ChatFormatting.GREEN));
        }
    }
}
