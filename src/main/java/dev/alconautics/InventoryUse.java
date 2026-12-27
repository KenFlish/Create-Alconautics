package dev.alconautics;

import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.ItemStackHandler;

final class InventoryUse {
    static boolean interact(MachineBE be,ItemStackHandler items,Player p,InteractionHand hand,boolean shiftRequired) {
        ItemStack held=p.getItemInHand(hand);
        if (held.isEmpty() && p.isShiftKeyDown()) {
            if (!be.getLevel().isClientSide) for (int slot=0;slot<items.getSlots();slot++) {
                var out=items.extractItem(slot,64,false);
                if (!out.isEmpty() && !p.addItem(out)) p.drop(out,false);
            }
            return true;
        }
        if (held.isEmpty() || (shiftRequired && !p.isShiftKeyDown())) return false;
        for (int slot=0;slot<items.getSlots();slot++) {
            if (!items.isItemValid(slot,held)) continue;
            if (!be.getLevel().isClientSide) {
                var left=items.insertItem(slot,held.copy(),false);
                if (!p.isCreative()) p.setItemInHand(hand,left);
            }
            return true;
        }
        return false;
    }
    static void drop(MachineBE be,ItemStackHandler items) {
        if (!be.getLevel().isClientSide) for (int slot=0;slot<items.getSlots();slot++)
            Block.popResource(be.getLevel(),be.getBlockPos(),items.getStackInSlot(slot).copy());
    }
}
