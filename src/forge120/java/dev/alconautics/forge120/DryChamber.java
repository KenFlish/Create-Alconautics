package dev.alconautics.forge120;

import java.util.List;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.ItemStackHandler;
import org.joml.Vector3f;

public final class DryChamber extends SmartBlockEntity implements IHaveGoggleInformation {
    static final int HERB_CAPACITY = 1000;
    private static final TagKey<Item> HERBS = TagKey.create(Registries.ITEM, Alconautics.id("dry_chamber_herbs"));
    private static final DustParticleOptions DUST = new DustParticleOptions(new Vector3f(.16f, .34f, .13f), .48f);
    private final ItemStackHandler herbs = new ItemStackHandler(1) {
        @Override public boolean isItemValid(int slot, ItemStack stack) { return stack.is(HERBS); }
        @Override protected void onContentsChanged(int slot) { updated(); }
    };
    private LazyOptional<ItemStackHandler> inventory = LazyOptional.of(() -> herbs);
    private int credit;

    DryChamber(BlockPos pos, BlockState state) { super(Alconautics.DRY_ENTITY.get(), pos, state); }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(new FluidTransportBehaviour(this) {
            @Override public boolean canHaveFlowToward(BlockState state, Direction side) {
                return state.getValue(BlockStateProperties.AXIS) == side.getAxis();
            }
        });
    }

    public int treatmentCapacity() { return credit + herbs.getStackInSlot(0).getCount() * HERB_CAPACITY; }

    public void pay(int volume) {
        while (volume > 0) {
            if (credit == 0) {
                if (herbs.extractItem(0, 1, false).isEmpty()) break;
                credit = HERB_CAPACITY;
            }
            int used = Math.min(volume, credit);
            credit -= used;
            volume -= used;
        }
        updated();
    }

    private void updated() {
        setChanged();
        if (level != null && !level.isClientSide) sendData();
    }

    InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty() && player.isShiftKeyDown() && !herbs.getStackInSlot(0).isEmpty()) {
            if (!level.isClientSide) player.getInventory().placeItemBackInInventory(herbs.extractItem(0, 64, false));
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!herbs.isItemValid(0, held)) return InteractionResult.PASS;
        if (!level.isClientSide) {
            ItemStack left = herbs.insertItem(0, held.copy(), false);
            if (left.getCount() == held.getCount()) return InteractionResult.PASS;
            if (!player.getAbilities().instabuild) player.setItemInHand(hand, left);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    void dropHerbs() {
        var stack = herbs.extractItem(0, 64, false);
        if (!stack.isEmpty()) Block.popResource(level, worldPosition, stack);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || !level.isClientSide || treatmentCapacity() == 0 || level.getGameTime() % 8 != 0) return;
        var random = level.random;
        for (int i = 0; i < 2; i++) {
            level.addParticle(DUST, worldPosition.getX() + .5 + (random.nextDouble() - .5) * .35,
                worldPosition.getY() + .36 + random.nextDouble() * .2,
                worldPosition.getZ() + .5 + (random.nextDouble() - .5) * .35, 0, .003, 0);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> out, boolean sneaking) {
        Goggles.title(out, "block.alconautics.dry_chamber");
        Goggles.title(out, treatmentCapacity() > 0 ? "goggles.alconautics.herbs_remaining" : "goggles.alconautics.herbs_empty",
            treatmentCapacity());
        return true;
    }

    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        return cap == ForgeCapabilities.ITEM_HANDLER && !isRemoved() ? inventory.cast() : super.getCapability(cap, side);
    }
    @Override public void invalidateCaps() { super.invalidateCaps(); inventory.invalidate(); }
    @Override public void reviveCaps() { super.reviveCaps(); inventory = LazyOptional.of(() -> herbs); }

    @Override protected void write(CompoundTag tag, boolean packet) {
        super.write(tag, packet);
        tag.put("Herbs", herbs.serializeNBT());
        tag.putInt("Credit", credit);
    }
    @Override protected void read(CompoundTag tag, boolean packet) {
        super.read(tag, packet);
        if (tag.contains("Herbs")) herbs.deserializeNBT(tag.getCompound("Herbs"));
        credit = Math.max(0, Math.min(HERB_CAPACITY, tag.getInt("Credit")));
    }
}
