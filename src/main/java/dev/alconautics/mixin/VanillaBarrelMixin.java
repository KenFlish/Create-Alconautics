package dev.alconautics.mixin;

import dev.alconautics.Content;
import dev.alconautics.Drink;
import dev.alconautics.MoonshineItem;
import dev.alconautics.TinctureAge;
import dev.alconautics.TinctureItem;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BaseContainerBlockEntity.class)
public abstract class VanillaBarrelMixin {
    @Unique private static final String ALCONAUTICS_STORED="alconautics.barrel_stored";
    @Shadow protected abstract NonNullList<ItemStack> getItems();

    @Inject(method="setItem",at=@At("TAIL"))
    private void alconautics$store(int slot,ItemStack stack,CallbackInfo ci) {
        alconautics$update(slot,true);
    }

    @Inject(method="getItem",at=@At("HEAD"))
    private void alconautics$inspect(int slot,CallbackInfoReturnable<ItemStack> ci) {
        alconautics$update(slot,false);
    }

    @Inject(method={"removeItem","removeItemNoUpdate"},at=@At("HEAD"))
    private void alconautics$beforeRemove(CallbackInfoReturnable<ItemStack> ci) {
        if ((Object)this instanceof BarrelBlockEntity) {
            for (int slot=0;slot<getItems().size();slot++) alconautics$update(slot,false);
        }
    }

    @Inject(method={"removeItem","removeItemNoUpdate"},at=@At("RETURN"))
    private void alconautics$afterRemove(CallbackInfoReturnable<ItemStack> ci) {
        var result=ci.getReturnValue();
        if ((Object)this instanceof BarrelBlockEntity
                && result.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).contains(ALCONAUTICS_STORED))
            CustomData.update(DataComponents.CUSTOM_DATA,result,tag -> tag.remove(ALCONAUTICS_STORED));
    }

    @Unique private void alconautics$update(int slot,boolean storing) {
        if (!((Object)this instanceof BarrelBlockEntity barrel) || barrel.getLevel()==null
                || barrel.getLevel().isClientSide || slot<0 || slot>=getItems().size()) return;
        var stack=getItems().get(slot);
        boolean tincture=stack.getItem() instanceof TinctureItem;
        Drink aged=null;
        if (stack.getItem() instanceof MoonshineItem moonshine) {
            aged=switch (moonshine.drink.variant()) {
                case NORMAL -> Drink.of(Drink.Kind.GRAIN,Drink.Variant.STRONG);
                case LONG -> Drink.of(Drink.Kind.GRAIN,Drink.Variant.AGED);
                default -> null;
            };
        }
        if (!tincture && aged==null) return;
        var world=barrel.getLevel();
        long now=TinctureAge.now(world);
        var data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        if (!data.contains(ALCONAUTICS_STORED) || storing) {
            data.putLong(ALCONAUTICS_STORED,now);
            stack.set(DataComponents.CUSTOM_DATA,CustomData.of(data));
            barrel.setChanged();
        } else if (aged!=null && now-data.getLong(ALCONAUTICS_STORED)>=24000) {
            var result=stack.transmuteCopy(Content.DRINKS.get(aged).get(),stack.getCount());
            CustomData.update(DataComponents.CUSTOM_DATA,result,tag -> tag.remove(ALCONAUTICS_STORED));
            getItems().set(slot,result);
            barrel.setChanged();
        }
        if (tincture && TinctureAge.update(stack,world)) barrel.setChanged();
    }
}
