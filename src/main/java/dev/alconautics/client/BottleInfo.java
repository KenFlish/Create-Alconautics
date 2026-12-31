package dev.alconautics.client;

import java.util.*;
import dev.alconautics.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.satisfy.foundation.overlay.*;

public final class BottleInfo implements BlockInfoProvider {
    public static void register() { BlockInfoOverlay.registerProvider(new BottleInfo()); }
    @Override public List<InfoSection> describe(net.minecraft.world.level.Level level,net.minecraft.core.BlockPos pos,net.minecraft.world.level.block.state.BlockState state,net.minecraft.world.phys.BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof ShotGlassBE glasses) {
            int slot = ShotGlassBlock.selected(glasses, pos, hit.getLocation());
            if (slot < 0) return List.of();
            var glass = glasses.glass(slot);
            return List.of(InfoSection.icons(glass.getHoverName(), List.of(glass), InfoSection.GRID_COLUMNS));
        }
        if (!(level.getBlockEntity(pos) instanceof BottleBE bottles)) return List.of();
        var sections = new ArrayList<InfoSection>();
        var moonshine = new ArrayList<ItemStack>();
        for (var stack : bottles.getInventory()) {
            var source = PouredDrinks.bottleSource(stack);
            if (source.getItem() instanceof MoonshineItem) moonshine.add(stack);
            else if (source.getItem() instanceof TinctureItem) {
                sections.add(InfoSection.icons(stack.getHoverName(), List.of(stack), InfoSection.GRID_COLUMNS)
                    .withLines(List.of(Component.translatable("tooltip.alconautics.tincture_age", TinctureAge.years(source))
                        .withStyle(net.minecraft.ChatFormatting.GRAY))));
            }
        }
        if (!moonshine.isEmpty()) {
            sections.addFirst(InfoSection.icons(Component.translatable("block.alconautics.moonshine_bottle"),
                moonshine, InfoSection.GRID_COLUMNS));
        }
        return sections;
    }
}
