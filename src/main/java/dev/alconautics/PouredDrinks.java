package dev.alconautics;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import com.mojang.serialization.Codec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

public final class PouredDrinks {
    public static final int CAPACITY = 4;
    private static final String REMAINING = "ShotsRemaining";
    private record Serving(LivingEntity drinker, int portions, boolean glass) {}
    private static final ThreadLocal<Serving> SERVING = new ThreadLocal<>();

    public static final class Drink {
        static final Codec<Drink> CODEC = ItemStack.SINGLE_ITEM_CODEC.xmap(Drink::new, Drink::stack);
        static final StreamCodec<RegistryFriendlyByteBuf, Drink> STREAM_CODEC =
            ItemStack.STREAM_CODEC.map(Drink::new, Drink::stack);
        private final ItemStack drink;

        private Drink(ItemStack drink) {
            this.drink = drink.copyWithCount(1);
        }

        private ItemStack stack() {
            return drink.copy();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Drink saved && ItemStack.isSameItemSameComponents(drink, saved.drink);
        }

        @Override
        public int hashCode() {
            return ItemStack.hashItemAndComponents(drink);
        }
    }

    public static ItemStack source(ItemStack container) {
        var saved = container.get(Content.POURED_DRINK.get());
        if (saved == null) return ItemStack.EMPTY;
        var source = saved.stack();
        return isDrink(source) ? source : ItemStack.EMPTY;
    }

    public static ItemStack bottleSource(ItemStack stack) {
        return stack.is(Content.OPENED_DRINK.get()) ? source(stack) : stack;
    }

    public static boolean isDrink(ItemStack stack) {
        return !stack.isEmpty() && !stack.is(Content.SHOT_GLASS.get()) && !stack.is(Content.OPENED_DRINK.get())
            && stack.getUseAnimation() == UseAnim.DRINK;
    }

    public static ItemStack filledGlass(ItemStack drink) {
        var glass = Content.SHOT_GLASS.get().getDefaultInstance();
        glass.set(Content.POURED_DRINK.get(), new Drink(drink));
        return glass;
    }

    public static ItemStack openedBottle(ItemStack drink, int portions) {
        var bottle = Content.OPENED_DRINK.get().getDefaultInstance();
        bottle.set(Content.POURED_DRINK.get(), new Drink(drink));
        var data = new CompoundTag();
        data.putInt(REMAINING, portions);
        bottle.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return bottle;
    }

    public static int remaining(ItemStack bottle) {
        return Math.clamp(bottle.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
            .copyTag().getInt(REMAINING), 1, CAPACITY - 1);
    }

    public static int liquidColor(ItemStack drink) {
        if (drink.getItem() instanceof TinctureItem tincture) return tincture.kind.tint() & 0xffffff;
        var potion = drink.get(DataComponents.POTION_CONTENTS);
        if (potion != null) return potion.getColor();
        if (drink.is(Items.HONEY_BOTTLE)) return 0xd49334;
        return drink.getItem() instanceof MoonshineItem || drink.is(Items.MILK_BUCKET) ? 0xe7f6fa : 0xba7032;
    }

    public static ItemStack emptySource(ItemStack drink) {
        var remainder = drink.getCraftingRemainingItem();
        if (!remainder.isEmpty()) return remainder;
        if (drink.is(Items.MILK_BUCKET)) return Items.BUCKET.getDefaultInstance();
        if (drink.is(Alcohol.TAVERN_DRINKS) || drink.getItem() instanceof MoonshineItem
                || drink.getItem() instanceof TinctureItem || drink.is(Items.POTION) || drink.is(Items.HONEY_BOTTLE))
            return Items.GLASS_BOTTLE.getDefaultInstance();
        var key = BuiltInRegistries.ITEM.getKey(drink.getItem());
        if (key.getNamespace().equals("brewinandchewin")) {
            var tankard = BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("brewinandchewin:tankard"));
            if (tankard != Items.AIR) return tankard.getDefaultInstance();
        }
        return Items.GLASS_BOTTLE.getDefaultInstance();
    }

    public static void consume(ItemStack original, Level level, LivingEntity drinker, int portions, boolean glass) {
        var previous = SERVING.get();
        SERVING.set(new Serving(drinker, portions, glass));
        try {
            original.copyWithCount(1).finishUsingItem(level, drinker);
            if (!level.isClientSide && original.is(Alcohol.TAVERN_DRINKS)) Alcohol.add(drinker, 1);
            if (!level.isClientSide && original.is(Items.MILK_BUCKET)) Alcohol.clear(drinker);
        } finally {
            if (previous == null) SERVING.remove();
            else SERVING.set(previous);
        }
    }

    static int pointsPerDose(LivingEntity drinker) {
        var serving = SERVING.get();
        return serving != null && serving.drinker() == drinker ? serving.portions() : CAPACITY;
    }

    public static MobEffectInstance adjustEffect(LivingEntity drinker, MobEffectInstance effect) {
        var serving = SERVING.get();
        if (serving == null || serving.drinker() != drinker || effect.isInfiniteDuration()
                || effect.is(Content.DRUNK) || effect.is(Content.HANGOVER)) return effect;
        int duration = Math.max(1, effect.getDuration() * (serving.glass() ? 2 : serving.portions()) / CAPACITY);
        return new MobEffectInstance(effect.getEffect(), duration, effect.getAmplifier(),
            effect.isAmbient(), effect.isVisible(), effect.showIcon());
    }

    static ItemStack consumeContainer(ItemStack stack, ItemStack empty, LivingEntity drinker) {
        if (drinker instanceof Player player && player.isCreative()) return stack;
        stack.shrink(1);
        if (stack.isEmpty()) return empty;
        if (drinker instanceof Player player && !player.addItem(empty)) player.drop(empty, false);
        return stack;
    }
}
