package dev.alconautics;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;

public final class Herbs {
    public static Item ribwort() { return item("wild_ribwort",Items.FERN); }
    public static Item nettle() { return item("wild_nettle",Items.SHORT_GRASS); }
    private static Item item(String id,Item fallback) { return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("farm_and_charm",id)).orElse(fallback); }
}
