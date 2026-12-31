package dev.alconautics.forge120;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Create-style vertical bars with the requested fixed three-stage display. */
public final class Goggles {
    private Goggles() {}
    public static void title(java.util.List<Component> out, String key, Object... args) {
        row(out, Component.translatable(key, args).withStyle(ChatFormatting.WHITE));
    }

    private static void row(java.util.List<Component> out, Component content) {
        out.add(Component.literal("    ").append(content));
    }

    static void pressure(java.util.List<Component> out, int percent) {
        row(out, Component.translatable("goggles.alconautics.pressure", percent)
            .withStyle(percent >= 75 ? ChatFormatting.RED : ChatFormatting.GOLD));
    }

    static void condenser(java.util.List<Component> out, int amount, int capacity, boolean active) {
        title(out, "block.alconautics.coil_condenser");
        if (active) row(out, Component.translatable("goggles.alconautics.condensing").withStyle(ChatFormatting.GRAY));
        row(out, Component.translatable("goggles.alconautics.output").withStyle(ChatFormatting.GRAY)
            .append(Component.literal(": "))
            .append(Component.literal(amount + " / " + capacity + " mB").withStyle(ChatFormatting.AQUA)));
    }

    public static Component bars(int level) {
        return scale(level, 3);
    }

    private static Component scale(int filled, int length) {
        int active = Math.max(0, Math.min(length, filled));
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
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient())
            return net.minecraft.client.Minecraft.getInstance().font.width(text);
        return text.getString().length();
    }
}
