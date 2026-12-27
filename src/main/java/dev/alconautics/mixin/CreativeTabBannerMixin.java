package dev.alconautics.mixin;

import dev.alconautics.Alconautics;
import dev.alconautics.AlconauticsTab;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeModeInventoryScreen.class)
abstract class CreativeTabBannerMixin {
    @Shadow private static CreativeModeTab selectedTab;
    @Unique private static final ResourceLocation ALCONAUTICS_BANNER =
        ResourceLocation.fromNamespaceAndPath(Alconautics.ID, "creative_banner");

    @Inject(method = "render", at = @At("TAIL"))
    private void alconautics$renderBanner(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (selectedTab != AlconauticsTab.TAB.get()) return;
        var screen = (CreativeModeInventoryScreen) (Object) this;
        graphics.blitSprite(ALCONAUTICS_BANNER, screen.getGuiLeft() + 8, screen.getGuiTop() + 17, 162, 18);
    }
}
