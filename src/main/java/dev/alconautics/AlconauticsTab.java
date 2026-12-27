package dev.alconautics;

import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class AlconauticsTab {
    private static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Alconautics.ID);
    private static final Drink MOONSHINE = Drink.of(Drink.Kind.GRAIN, Drink.Variant.NORMAL);
    public static final int BANNER_SLOTS = 9;

    public static final net.neoforged.neoforge.registries.DeferredHolder<CreativeModeTab, CreativeModeTab> TAB =
        TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.literal("Create: Alconautics"))
            .icon(() -> Content.DRINKS.get(MOONSHINE).get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                if (externalDrinksTab() != null) return;
                addDrinks(output);
                addEquipment(output);
            }).build());

    static void register(IEventBus bus) {
        TABS.register(bus);
        bus.addListener(AlconauticsTab::addExternalContents);
    }

    private static CreativeModeTab externalDrinksTab() {
        if (ModList.get().isLoaded("brewery"))
            return net.satisfy.brewery.core.registry.TabRegistry.BREWERY_TAB.get();
        return BuiltInRegistries.CREATIVE_MODE_TAB.get(ResourceLocation.parse("brewinandchewin:brewinandchewin"));
    }

    private static void addExternalContents(BuildCreativeModeTabContentsEvent event) {
        var drinksTab = externalDrinksTab();
        if (drinksTab == null) return;
        if (event.getTab() == drinksTab) addDrinks(event);
        if (event.getTab() == com.simibubi.create.AllCreativeModeTabs.BASE_CREATIVE_TAB.get()) addEquipment(event);
    }

    private static void addDrinks(CreativeModeTab.Output output) {
        output.accept(Content.DRINKS.get(MOONSHINE).get());
        Content.TINCTURE_ITEMS.values().forEach(item -> output.accept(item.get()));
    }

    private static void addEquipment(CreativeModeTab.Output output) {
        output.accept(Content.CONTROLLER.get());
        output.accept(Content.DRY_ITEM.get());
        output.accept(Content.COIL_ITEM.get());
        var searchOnly = CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY;
        output.accept(Content.MASH.get(Drink.Kind.GRAIN).bucket.get(), searchOnly);
        Content.SPIRITS.forEach((drink, fluid) -> {
            if (drink.kind() == Drink.Kind.GRAIN) output.accept(fluid.bucket.get(), searchOnly);
        });
    }
}
