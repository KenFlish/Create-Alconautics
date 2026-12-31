package dev.alconautics.forge120;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.level.Level;

public final class PouredDrinks {
    static final int CAPACITY = 4;
    private record Serving(LivingEntity drinker, int portions, boolean shot) {}
    private static final ThreadLocal<Serving> ACTIVE = new ThreadLocal<>();
    private PouredDrinks() {}

    static boolean isDrink(ItemStack stack) {
        return !stack.isEmpty() && !stack.is(Alconautics.SHOT_GLASS.get()) && !stack.is(Alconautics.OPENED_DRINK.get())
            && stack.getUseAnimation() == UseAnim.DRINK;
    }

    static ItemStack source(ItemStack glass) {
        var tag = glass.getTag();
        if (tag == null || !tag.contains("Drink", Tag.TAG_COMPOUND)) return ItemStack.EMPTY;
        var source = ItemStack.of(tag.getCompound("Drink"));
        return isDrink(source) ? source : ItemStack.EMPTY;
    }

    private static ItemStack single(ItemStack stack) { return stack.copyWithCount(1); }

    static ItemStack filledGlass(ItemStack bottle) {
        var glass = Alconautics.SHOT_GLASS.get().getDefaultInstance();
        var contents = single(bottle);
        // Shots with the same effective age can stack even if poured at different times.
        if (contents.getItem() instanceof TinctureBottle) TinctureBottle.freezeAge(contents);
        glass.getOrCreateTag().put("Drink", contents.save(new net.minecraft.nbt.CompoundTag()));
        return glass;
    }

    static ItemStack openedBottle(ItemStack bottle, int portions) {
        var result = Alconautics.OPENED_DRINK.get().getDefaultInstance();
        result.getOrCreateTag().put("Drink", single(bottle).save(new net.minecraft.nbt.CompoundTag()));
        result.getOrCreateTag().putInt("ShotsRemaining", portions);
        return result;
    }

    static int remaining(ItemStack bottle) {
        return Math.max(1, Math.min(3, bottle.getTag() == null ? 0 : bottle.getTag().getInt("ShotsRemaining")));
    }

    static int liquidColor(ItemStack drink) {
        if (drink.getItem() instanceof TinctureBottle tincture) return tincture.kind.tint;
        if (drink.is(Items.POTION)) return PotionUtils.getColor(drink);
        if (drink.is(Items.HONEY_BOTTLE)) return 0xd49334;
        return drink.getItem() instanceof MoonshineBottle || drink.is(Items.MILK_BUCKET) ? 0xe7f6fa : 0xba7032;
    }

    static ItemStack emptySource(ItemStack drink) {
        var remainder = drink.getCraftingRemainingItem();
        if (!remainder.isEmpty()) return remainder;
        if (drink.is(Items.MILK_BUCKET)) return Items.BUCKET.getDefaultInstance();
        var id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(drink.getItem());
        if (id != null && id.getNamespace().equals("brewinandchewin")) {
            var tankard = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("brewinandchewin", "tankard"));
            if (tankard != null && tankard != Items.AIR) return tankard.getDefaultInstance();
        }
        return Items.GLASS_BOTTLE.getDefaultInstance();
    }

    static void consume(ItemStack drink, Level level, LivingEntity entity, int portions, boolean shot) {
        var previous = ACTIVE.get();
        ACTIVE.set(new Serving(entity, portions, shot));
        try {
            single(drink).finishUsingItem(level, entity);
            Alcohol.drinkFinished(entity, drink);
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
        }
    }

    static int pointsPerDose(LivingEntity entity) {
        var serving = ACTIVE.get();
        return serving != null && serving.drinker() == entity ? serving.portions() : CAPACITY;
    }

    public static MobEffectInstance adjustEffect(LivingEntity entity, MobEffectInstance effect) {
        var serving = ACTIVE.get();
        if (serving == null || serving.drinker() != entity || effect.getDuration() < 0
            || effect.getEffect() == Alconautics.DRUNK.get() || effect.getEffect() == Alconautics.HANGOVER.get()) return effect;
        int factor = serving.shot() ? 2 : serving.portions();
        int duration = Math.max(1, effect.getDuration() * factor / CAPACITY);
        var previous = entity.getEffect(effect.getEffect());
        if (Alcohol.TIPSY.equals(net.minecraftforge.registries.ForgeRegistries.MOB_EFFECTS.getKey(effect.getEffect()))
                && previous != null && previous.getDuration() >= 0 && effect.getDuration() >= previous.getDuration()) {
            int added = effect.getDuration() - previous.getDuration();
            duration = previous.getDuration() + Math.max(1, added * factor / CAPACITY);
        }
        return new MobEffectInstance(effect.getEffect(), duration, effect.getAmplifier(),
            effect.isAmbient(), effect.isVisible(), effect.showIcon());
    }

    private static Component quality(String key, int level) {
        var text = Component.translatable(key).withStyle(ChatFormatting.GOLD).append(" ");
        for (int slot = 0; slot < 3; slot++) {
            text.append(Component.literal(slot < level ? "\uE000" : "\uE001")
                .withStyle(style -> style.withFont(Alconautics.id("moonshine_quality")).withColor(0xffffff)));
        }
        return text;
    }

    static void effectTooltip(ItemStack source, List<Component> lines, boolean shot) {
        MobEffectInstance effect;
        if (source.getItem() instanceof TinctureBottle tincture) {
            lines.add(quality("tooltip.alconautics.tincture_quality", tincture.quality));
            effect = tincture.kind.effect(tincture.quality, tincture.duration(source));
        } else if (source.getItem() instanceof MoonshineBottle moonshine) {
            lines.add(quality("tooltip.alconautics.moonshine_quality", moonshine.quality));
            effect = new MobEffectInstance(Alconautics.COURAGE.get(), Alcohol.moonshineDuration(moonshine.quality));
        } else return;
        int seconds = effect.getDuration() / (shot ? 40 : 20);
        var line = Component.translatable(effect.getDescriptionId());
        if (effect.getAmplifier() > 0) line.append(" ").append(Component.translatable("potion.potency." + effect.getAmplifier()));
        lines.add(line.append(String.format(java.util.Locale.ROOT, " (%d:%02d)", seconds / 60, seconds % 60)).withStyle(ChatFormatting.BLUE));
    }

    static ItemStack consumeContainer(ItemStack stack, ItemStack empty, LivingEntity entity) {
        if (entity instanceof Player player && player.isCreative()) return stack;
        stack.shrink(1);
        if (stack.isEmpty()) return empty;
        if (!entity.level().isClientSide && entity instanceof Player player && !player.addItem(empty)) player.drop(empty, false);
        return stack;
    }
}
