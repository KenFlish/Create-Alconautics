package dev.alconautics;

import java.util.List;
import java.util.EnumMap;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.minecraft.core.particles.DustParticleOptions;
import org.joml.Vector3f;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

public final class DryBE extends MachineBE {
    private static final DustParticleOptions HERB_DUST = new DustParticleOptions(new Vector3f(.16f,.34f,.13f),.48f);
    private final FluidTank treatedVapour=new FluidTank(1000);
    private final EnumMap<Direction,IFluidHandler> fluidPorts=new EnumMap<>(Direction.class);
    private Direction inletSide;
    private boolean drainedLegacyBuffer;

    void rotateContents(Direction.Axis around) {
        if (inletSide!=null) inletSide=inletSide.getClockWise(around);
    }

    public IFluidHandler port(Direction side) {
        if (side==null || treatedVapour.isEmpty() || side==inletSide
                || Content.DRY.get().getAxis(getBlockState())!=side.getAxis()) return null;
        return fluidPorts.computeIfAbsent(side,VapourPort::new);
    }

    private final class VapourPort implements IFluidHandler {
        private final Direction side;
        private VapourPort(Direction side) { this.side=side; }
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) { return inletSide==side ? FluidStack.EMPTY : treatedVapour.getFluid(); }
        @Override public int getTankCapacity(int tank) { return treatedVapour.getCapacity(); }
        @Override public boolean isFluidValid(int tank,FluidStack stack) { return Content.vapour(stack.getFluid())!=null; }

        @Override public int fill(FluidStack stack,FluidAction action) {
            return 0;
        }

        @Override public FluidStack drain(FluidStack stack,FluidAction action) {
            if (port(side)!=this || inletSide==side) return FluidStack.EMPTY;
            return onDrain(treatedVapour.drain(stack,action),action);
        }
        @Override public FluidStack drain(int amount,FluidAction action) {
            if (port(side)!=this || inletSide==side) return FluidStack.EMPTY;
            return onDrain(treatedVapour.drain(amount,action),action);
        }
        private FluidStack onDrain(FluidStack stack,FluidAction action) {
            if (action.execute() && !stack.isEmpty()) {
                if (treatedVapour.isEmpty()) { inletSide=null; drainedLegacyBuffer=true; }
                changed();
            }
            return stack;
        }
    }

    @Override public void tick() {
        super.tick();
        if (drainedLegacyBuffer) {
            drainedLegacyBuffer=false;
            invalidateCapabilities();
            com.simibubi.create.content.fluids.FluidPropagator.propagateChangedPipe(level,worldPosition,getBlockState());
        }
        if (!level.isClientSide || displayedHerb().isEmpty() || level.getGameTime()%7!=0) return;
        var random=level.random;
        for (int i=0;i<3;i++) {
            level.addParticle(HERB_DUST,worldPosition.getX()+.5+(random.nextDouble()-.5)*.36,
                worldPosition.getY()+.33+random.nextDouble()*.24,
                worldPosition.getZ()+.5+(random.nextDouble()-.5)*.36,0,.003,0);
        }
    }

    private Drink.Variant paidVariant = Drink.Variant.NORMAL;
    private int credit;
    public final ItemStackHandler items = new ItemStackHandler(2) {
        public boolean isItemValid(int slot,ItemStack s) { return s.is(slot==0 ? Herbs.ribwort() : Herbs.nettle()); }
        protected void onContentsChanged(int slot) { changed(); }
    };
    public DryBE(BlockPos p,BlockState s) { super(Content.DRY_BE.get(),p,s); }
    @Override public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(new FluidTransportBehaviour(this) {
            @Override public boolean canHaveFlowToward(BlockState state,Direction side) {
                var axis=Content.DRY.get().getAxis(state);
                return axis==side.getAxis() && treatedVapour.isEmpty();
            }
        });
    }
    private ItemStack activeHerb() {
        if (credit==0) return ItemStack.EMPTY;
        return new ItemStack(paidVariant==Drink.Variant.STRONG ? Herbs.nettle() : Herbs.ribwort());
    }
    public ItemStack displayedHerb() {
        var active=activeHerb();
        if (!active.isEmpty()) return active;
        var first=items.getStackInSlot(0);
        return first.isEmpty() ? items.getStackInSlot(1) : first;
    }

    public Drink.Variant variant() {
        if (credit > 0) return paidVariant;
        var s=displayedHerb();
        return s.is(Herbs.ribwort()) ? Drink.Variant.LONG : s.is(Herbs.nettle()) ? Drink.Variant.STRONG : Drink.Variant.NORMAL;
    }
    public void pay(int amount) {
        while (amount>0 && variant()!=Drink.Variant.NORMAL) {
            if (credit==0) {
                paidVariant=variant();
                items.extractItem(items.getStackInSlot(0).isEmpty() ? 1 : 0,1,false);
                credit=1000;
            }
            int used=Math.min(credit,amount);
            credit-=used;
            amount-=used;
        }
        changed();
    }
    public int treatmentCapacity() {
        return credit+1000*(items.getStackInSlot(0).getCount()+items.getStackInSlot(1).getCount());
    }
    @Override public boolean interact(Player p,InteractionHand hand) { return InventoryUse.interact(this,items,p,hand,false); }
    @Override public void dropContents() { InventoryUse.drop(this,items); }
    @Override public boolean addToGoggleTooltip(List<Component> t,boolean sneaking) {
        Goggles.title(t, "goggles.alconautics.dry");
        boolean hasHerbs = false;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            var herb = items.getStackInSlot(slot);
            if (herb.isEmpty()) continue;
            hasHerbs = true;
            Goggles.value(t, "herbs", herb.getHoverName().copy().append(" ×" + herb.getCount()));
        }
        if (!hasHerbs && credit <= 0) Goggles.status(t, "goggles.alconautics.passthrough", false);
        if (credit > 0) Goggles.value(t, "treatment_left", Component.literal(credit + " mB"));
        return true;
    }
    @Override protected void write(CompoundTag tag,HolderLookup.Provider r,boolean packet) { super.write(tag,r,packet); tag.put("Items",items.serializeNBT(r)); tag.put("TreatedVapour",treatedVapour.writeToNBT(r,new CompoundTag())); if (inletSide!=null) tag.putString("InletSide",inletSide.getName()); tag.putInt("Credit",credit); tag.putString("Variant",paidVariant.name()); }
    @Override protected void read(CompoundTag tag,HolderLookup.Provider r,boolean packet) {
        super.read(tag,r,packet);
        var inventory=tag.getCompound("Items").copy();
        inventory.putInt("Size",2);
        items.deserializeNBT(r,inventory);
        var formerSlot=items.getStackInSlot(0);
        if (formerSlot.is(Herbs.nettle()) && items.getStackInSlot(1).isEmpty()) {
            items.setStackInSlot(0,ItemStack.EMPTY);
            items.setStackInSlot(1,formerSlot);
        }
        treatedVapour.readFromNBT(r,tag.getCompound("TreatedVapour"));
        inletSide=Direction.byName(tag.getString("InletSide"));
        credit=Math.max(0,tag.getInt("Credit"));
        try { paidVariant=Drink.Variant.valueOf(tag.getString("Variant")); }
        catch (IllegalArgumentException e) { paidVariant=Drink.Variant.NORMAL; credit=0; }
    }
}
