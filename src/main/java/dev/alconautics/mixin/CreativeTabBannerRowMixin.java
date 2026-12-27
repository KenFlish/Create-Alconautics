package dev.alconautics.mixin;

import dev.alconautics.AlconauticsTab;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeModeTab.class)
abstract class CreativeTabBannerRowMixin {
    @Shadow private Collection<ItemStack> displayItems;

    @Inject(method = "buildContents", at = @At("RETURN"))
    private void alconautics$reserveBannerRow(CreativeModeTab.ItemDisplayParameters parameters, CallbackInfo ci) {
        if ((Object) this != AlconauticsTab.TAB.get() || displayItems.isEmpty()) return;
        var items = new ArrayList<>(Collections.nCopies(AlconauticsTab.BANNER_SLOTS, ItemStack.EMPTY));
        items.addAll(displayItems);
        displayItems = items;
    }
}
