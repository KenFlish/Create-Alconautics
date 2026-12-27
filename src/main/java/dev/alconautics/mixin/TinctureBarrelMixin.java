package dev.alconautics.mixin;

import dev.alconautics.*;
import net.minecraft.core.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.satisfy.brewery.core.block.entity.BigBarrelBlockEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Reuses Brewery's storage, interactions, packets and overlay for tinctures. */
@Mixin(BigBarrelBlockEntity.class)
public abstract class TinctureBarrelMixin extends BlockEntity {
    @Shadow @Final private NonNullList<ItemStack> drinks;
    @Shadow @Final private long[] storedAt;
    protected TinctureBarrelMixin(BlockEntityType<?> type,BlockPos pos,BlockState state) { super(type,pos,state); }

    private static final long ALCONAUTICS_MOONSHINE_TICKS=24000;

    private static Drink alconautics$agedDrink(ItemStack stack) {
        if (!(stack.getItem() instanceof MoonshineItem moonshine)) return null;
        var drink=moonshine.drink;
        return switch (drink.variant()) {
            case NORMAL -> Drink.of(Drink.Kind.GRAIN,Drink.Variant.STRONG);
            case LONG -> Drink.of(Drink.Kind.GRAIN,Drink.Variant.AGED);
            default -> null;
        };
    }

    @Inject(method="canAge",at=@At("HEAD"),cancellable=true)
    private static void alconautics$accept(ItemStack stack,CallbackInfoReturnable<Boolean> cir) {
        if(stack.getItem() instanceof TinctureItem || alconautics$agedDrink(stack)!=null) cir.setReturnValue(true);
    }
    @Inject(method="insert",at=@At("HEAD"))
    private void alconautics$stamp(ItemStack stack,CallbackInfoReturnable<Boolean> cir) {
        if(level!=null) TinctureAge.update(stack,level);
    }
    @Inject(method="getQuality",at=@At("HEAD"),cancellable=true)
    private void alconautics$quality(int slot,CallbackInfoReturnable<Integer> cir) {
        if(level!=null && alconautics$agedDrink(drinks.get(slot))!=null) {
            cir.setReturnValue(level.getGameTime()-storedAt[slot]>=ALCONAUTICS_MOONSHINE_TICKS?4:3);
            return;
        }
        if(level!=null && drinks.get(slot).getItem() instanceof TinctureItem)
            cir.setReturnValue(TinctureAge.years(TinctureAge.inBarrel(drinks.get(slot),level,storedAt[slot]))>=5?4:3);
    }
    @Inject(method="getAgingPercent",at=@At("HEAD"),cancellable=true)
    private void alconautics$percent(int slot,CallbackInfoReturnable<Integer> cir) {
        if(level!=null && alconautics$agedDrink(drinks.get(slot))!=null) {
            cir.setReturnValue((int)(Math.clamp(level.getGameTime()-storedAt[slot],0,ALCONAUTICS_MOONSHINE_TICKS)*100/ALCONAUTICS_MOONSHINE_TICKS));
            return;
        }
        if(level!=null && drinks.get(slot).getItem() instanceof TinctureItem)
            cir.setReturnValue(TinctureAge.maturityPercent(TinctureAge.inBarrel(drinks.get(slot),level,storedAt[slot]),TinctureAge.now(level)));
    }
    @Inject(method="aged",at=@At("HEAD"),cancellable=true)
    private void alconautics$take(int slot,CallbackInfoReturnable<ItemStack> cir) {
        var stored=drinks.get(slot);
        var aged=alconautics$agedDrink(stored);
        if (level!=null && aged!=null) {
            var result=level.getGameTime()-storedAt[slot]>=ALCONAUTICS_MOONSHINE_TICKS
                ?stored.transmuteCopy(Content.DRINKS.get(aged).get(),stored.getCount()):stored.copy();
            cir.setReturnValue(result);
            return;
        }
        if(level!=null && stored.getItem() instanceof TinctureItem)
            cir.setReturnValue(TinctureAge.inBarrel(drinks.get(slot),level,storedAt[slot]));
    }
}
