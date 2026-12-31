package dev.alconautics;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Create-style vertical bars with the requested fixed three-stage display. */
public final class Goggles {
    private Goggles() {}
    public static void title(java.util.List<Component> out, String key, Object... args) {
        row(out, Component.translatable(key, args).withStyle(ChatFormatting.WHITE));
    }

    public static net.minecraft.network.chat.MutableComponent drinkName(net.neoforged.neoforge.fluids.FluidStack stack) {
        var name = stack.getHoverName().copy();
        var drink = Content.spirit(stack.getFluid());
        return drink == null ? name : name.append(" " + "I".repeat(drink.variant().quality()));
    }

    public static Component amount(int amount, int capacity) {
        return Component.translatable("goggles.alconautics.volume", amount, capacity);
    }

    public static void value(java.util.List<Component> out, String label, Component value) {
        row(out, Component.translatable("goggles.alconautics." + label).withStyle(ChatFormatting.GRAY)
            .append(Component.literal(": "))
            .append(value.copy().withStyle(ChatFormatting.AQUA)));
    }

    public static void status(java.util.List<Component> out, String key, boolean warning) {
        row(out, Component.translatable(key).withStyle(warning ? ChatFormatting.YELLOW : ChatFormatting.GRAY));
    }

    private static void row(java.util.List<Component> out, Component content) {
        out.add(Component.literal("    ").append(content));
    }

    public static Component bars(int level) {
        return scale(level, 3);
    }

    private static Component scale(int filled, int length) {
        int active = Math.clamp(filled, 0, length);
        return Component.literal("|".repeat(active)).withStyle(ChatFormatting.AQUA)
            .append(Component.literal("|".repeat(length - active)).withStyle(ChatFormatting.DARK_GRAY));
    }

    public static void tower(java.util.List<Component> out, int mash, int capacity, int heat, double fraction) {
        title(out, "goggles.alconautics.distillery");
        var labels = java.util.List.of(Component.translatable("tooltip.alconautics.mash"),
            Component.translatable("goggles.alconautics.progress"), Component.translatable("tooltip.alconautics.heat"));
        var values = java.util.List.of(Component.literal(mash + " / " + capacity + " mB").withStyle(ChatFormatting.AQUA),
            Component.literal((int) (Math.max(0, Math.min(1, fraction)) * 100) + "%")
                .withStyle(ChatFormatting.AQUA), bars(heat));
        int column = labels.stream().mapToInt(Goggles::width).max().orElse(0) + width(Component.literal("......"));
        int dot = width(Component.literal("."));
        for (int i = 0; i < labels.size(); i++) {
            var label = labels.get(i);
            int dots = Math.max(1, (column - width(label) + dot / 2) / dot);
            row(out, label.copy().withStyle(ChatFormatting.GRAY)
                .append(Component.literal(".".repeat(dots) + " ").withStyle(ChatFormatting.DARK_GRAY))
                .append(values.get(i)));
        }
    }

    private static int width(Component text) {
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient())
            return net.minecraft.client.Minecraft.getInstance().font.width(text);
        return text.getString().length();
    }
}
