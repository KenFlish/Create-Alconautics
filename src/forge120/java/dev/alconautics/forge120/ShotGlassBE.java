package dev.alconautics.forge120;

import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class ShotGlassBE extends BlockEntity {
    private final NonNullList<ItemStack> glasses = NonNullList.withSize(4, ItemStack.EMPTY);
    private final long[] wobbleStarts = new long[4];

    public ShotGlassBE(BlockPos pos, BlockState state) {
        super(Alconautics.SHOT_GLASS_BE.get(), pos, state);
        Arrays.fill(wobbleStarts, Long.MIN_VALUE);
    }

    public ItemStack glass(int slot) { return glasses.get(slot); }
    public long wobbleStart(int slot) { return wobbleStarts[slot]; }

    public int freeSlot() {
        int limit = getBlockState().getBlock() instanceof BottleDisplayBlock ? 2 : glasses.size();
        for (int slot = 0; slot < limit; slot++) if (glass(slot).isEmpty()) return slot;
        return -1;
    }

    public void setGlass(int slot, ItemStack glass) {
        glasses.set(slot, glass.copyWithCount(1));
        sync();
    }

    public ItemStack takeGlass(int slot) {
        ItemStack removed = glass(slot);
        glasses.set(slot, ItemStack.EMPTY);
        if (glasses.stream().allMatch(ItemStack::isEmpty)) level.removeBlock(worldPosition, false);
        else sync();
        return removed;
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide)
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        var previous = List.copyOf(glasses);
        glasses.clear();
        ContainerHelper.loadAllItems(tag, glasses);
        if (level != null && level.isClientSide) for (int slot = 0; slot < glasses.size(); slot++) {
            if (previous.get(slot).isEmpty() && !glass(slot).isEmpty()) wobbleStarts[slot] = level.getGameTime();
        }
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, glasses);
    }

    @Override public void handleUpdateTag(CompoundTag tag) {
        load(tag);
        // A chunk snapshot restores already placed glasses. Only live additions should wobble.
        Arrays.fill(wobbleStarts, Long.MIN_VALUE);
    }

    @Override public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
