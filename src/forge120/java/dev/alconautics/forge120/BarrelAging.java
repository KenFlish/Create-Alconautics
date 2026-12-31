package dev.alconautics.forge120;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

public final class BarrelAging {
    public static final long AGING_TICKS = 24000;
    private static final String KEY = "AlconauticsBarrelAging";

    private BarrelAging() {}

    static net.minecraft.world.item.Item maturedItem(ItemStack stack) {
        if (stack.is(Alconautics.MOONSHINE_BOTTLE.get())) return Alconautics.BARREL_MOONSHINE_BOTTLE.get();
        if (stack.is(Alconautics.HERBAL_MOONSHINE_BOTTLE.get())) return Alconautics.AGED_MOONSHINE_BOTTLE.get();
        return null;
    }

    /** Keep the clock in the barrel so the original bottle can still stack and travel normally. */
    public static ItemStack update(BarrelBlockEntity barrel, int slot, ItemStack stack, boolean inserted) {
        var level = barrel.getLevel();
        if (level == null || level.isClientSide) return stack;
        if (stack.getItem() instanceof TinctureBottle) TinctureBottle.updateAge(stack, level);
        var data = barrel.getPersistentData();
        var slots = data.getCompound(KEY);
        String key = Integer.toString(slot);
        int path = stack.is(Alconautics.MOONSHINE_BOTTLE.get()) ? 1
            : stack.is(Alconautics.HERBAL_MOONSHINE_BOTTLE.get()) ? 2 : 0;
        if (path == 0) {
            if (slots.contains(key)) {
                slots.remove(key);
                barrel.setChanged();
            }
            return stack;
        }

        long now = level.getGameTime();
        var entry = slots.getCompound(key);
        if (inserted || entry.getInt("Path") != path || entry.getInt("Count") < stack.getCount()) {
            entry = new CompoundTag();
            entry.putInt("Path", path);
            entry.putLong("Since", now);
            entry.putInt("Count", stack.getCount());
            slots.put(key, entry);
            data.put(KEY, slots);
            barrel.setChanged();
        } else if (now - entry.getLong("Since") >= AGING_TICKS) {
            var matured = new ItemStack(maturedItem(stack), stack.getCount());
            if (stack.hasTag()) matured.setTag(stack.getTag().copy());
            slots.remove(key);
            barrel.setChanged();
            return matured;
        } else if (entry.getInt("Count") != stack.getCount()) {
            entry.putInt("Count", stack.getCount());
            barrel.setChanged();
        }
        return stack;
    }
}
