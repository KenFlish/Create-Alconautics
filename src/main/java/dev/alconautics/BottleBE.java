package dev.alconautics;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;

/** Keeps the vanilla Items NBT format used by existing bottles. */
public final class BottleBE extends BlockEntity {
    private boolean initialized;
    private final NonNullList<ItemStack> inventory=NonNullList.withSize(3,ItemStack.EMPTY);
    private final long[] wobble={Long.MIN_VALUE,Long.MIN_VALUE,Long.MIN_VALUE};
    public BottleBE(BlockPos pos,BlockState state) { super(Content.BOTTLE_BE.get(),pos,state); }
    @Override public void onLoad() { super.onLoad();ensureLegacy(); }
    private void ensureLegacy() {
        if(initialized || level==null || level.isClientSide) return;
        initialized=true;
        inventory.set(0,getBlockState().getBlock() instanceof TinctureBlock?Content.TINCTURE_ITEMS.get(Tincture.DANDELION).get().getDefaultInstance():Content.DRINKS.get(Drink.ALL.get(getBlockState().getValue(BottleBlock.DRINK))).get().getDefaultInstance());
        refresh();
    }
    public NonNullList<ItemStack> getInventory() { ensureLegacy();return inventory; }
    public void clearContent() { initialized=true;inventory.clear();setChanged(); }
    public long getWobbleStart(int slot) { return wobble[slot]; }
    public long getWobbleStart() { return Math.max(wobble[0],Math.max(wobble[1],wobble[2])); }
    public void placeFirst(ItemStack stack) {
        initialized=true;java.util.Collections.fill(inventory,ItemStack.EMPTY);var copy=stack.copyWithCount(1);if(level!=null) TinctureAge.update(copy,level);inventory.set(0,copy);refresh();
    }
    public boolean addBottle(ItemStack stack) {
        ensureLegacy();
        if (!canAddBottle(stack)) return false;
        for (int slot = 0; slot < inventory.size(); slot++) {
            if (!inventory.get(slot).isEmpty()) continue;
            var copy = stack.copyWithCount(1);
            if (level != null) TinctureAge.update(copy, level);
            initialized = true;
            inventory.set(slot, copy);
            refresh();
            return true;
        }
        return false;
    }

    public boolean canAddBottle(ItemStack stack) {
        ensureLegacy();
        int units = bottleSize(stack);
        if (units == 0) return false;
        if (!(getBlockState().getBlock() instanceof TinctureBlock)) return inventory.get(1).isEmpty();
        for (var existing : inventory) units += bottleSize(existing);
        return units <= 6;
    }

    private static int bottleSize(ItemStack stack) {
        var item = PouredDrinks.bottleSource(stack).getItem();
        if (item instanceof TinctureItem tincture) return tincture.kind == Tincture.DANDELION ? 2 : 3;
        return item instanceof MoonshineItem ? 3 : 0;
    }

    public void ageBottles() {
        if(level==null || level.isClientSide) return;
        boolean changed=false;for(var stack:getInventory()) changed|=TinctureAge.update(stack,level);
        if(changed) super.setChanged();
    }

    public ItemStack takeBottle(int slot) {
        ensureLegacy();var items=inventory;
        if(items.get(slot).isEmpty()) return ItemStack.EMPTY;
        if(level!=null) TinctureAge.update(items.get(slot),level);
        ItemStack result=items.get(slot).copy();items.set(slot,ItemStack.EMPTY);
        int target=0;for(int i=0;i<items.size();i++) if(!items.get(i).isEmpty()) { if(i!=target) { items.set(target,items.get(i));items.set(i,ItemStack.EMPTY); }target++; }
        refresh();return result;
    }
    private void refresh() {
        if(level!=null && !level.isClientSide) {
            var items=inventory;
            if(items.get(0).isEmpty()) { level.removeBlock(worldPosition,false);return; }
            int count=(int)items.stream().filter(item -> !item.isEmpty()).count();
            var state=getBlockState().setValue(BottleBlock.COUNT,count);
            if(state.getBlock() instanceof TinctureBlock) state=state.setValue(BottleBlock.DRINK,TinctureGeometry.layout(items));
            else if(PouredDrinks.bottleSource(items.get(0)).getItem() instanceof MoonshineItem first) state=state.setValue(BottleBlock.DRINK,Drink.ALL.indexOf(first.drink));
            if(!state.equals(getBlockState())) level.setBlockAndUpdate(worldPosition,state);
            level.sendBlockUpdated(worldPosition,state,state,3);
        }
        super.setChanged();
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider registries) {
        super.loadAdditional(tag,registries);
        var old=java.util.List.copyOf(inventory);
        java.util.Collections.fill(inventory,ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag,inventory,registries);
        if (level!=null && level.isClientSide) for (int i=0;i<inventory.size();i++)
            if (!inventory.get(i).isEmpty() && !ItemStack.isSameItemSameComponents(old.get(i),inventory.get(i)))
                wobble[i]=level.getGameTime();
        initialized=tag.getBoolean("AlconauticsBottleData") || tag.contains("Items");
    }
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider registries) {
        ensureLegacy();super.saveAdditional(tag,registries);
        ContainerHelper.saveAllItems(tag,inventory,registries);
        tag.putInt("size",3);
        tag.putBoolean("AlconauticsBottleData",true);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
