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
        if (event.getTab() == drinksTab) {
            var anchor = BuiltInRegistries.ITEM.get(ResourceLocation.parse("brewery:whiskey_smokey_reverie")).getDefaultInstance();
            if (event.getParentEntries().contains(anchor)) {
                for (var item : drinkItems()) {
                    var entry = item.getDefaultInstance();
                    event.insertAfter(anchor, entry, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
                    anchor = entry;
                }
            } else {
                addDrinks(event);
            }
        }
        if (event.getTab() == com.simibubi.create.AllCreativeModeTabs.BASE_CREATIVE_TAB.get()) addEquipment(event);
    }

    private static void addDrinks(CreativeModeTab.Output output) {
        for (var item : drinkItems()) output.accept(item);
    }

    private static java.util.List<net.minecraft.world.item.Item> drinkItems() {
        var items = new java.util.ArrayList<net.minecraft.world.item.Item>();
        items.add(Content.DRINKS.get(MOONSHINE).get());
        Content.TINCTURE_ITEMS.values().forEach(item -> items.add(item.get()));
        items.add(Content.SHOT_GLASS.get());
        return items;
    }

    private static void addEquipment(BuildCreativeModeTabContentsEvent output) {
        var anchor = com.simibubi.create.AllBlocks.FLUID_TANK.asStack();
        for (var item : java.util.List.of(Content.CONTROLLER.get(),
                Content.DRY_ITEM.get(), Content.COIL_ITEM.get())) {
            var stack = item.asItem().getDefaultInstance();
            if (output.getParentEntries().contains(anchor))
                output.insertAfter(anchor, stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            else output.accept(stack);
            anchor = stack;
        }
        var searchOnly = CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY;
        output.accept(Content.MASH.get(Drink.Kind.GRAIN).bucket.get(), searchOnly);
        Content.SPIRITS.forEach((drink, fluid) -> {
            if (drink.kind() == Drink.Kind.GRAIN) output.accept(fluid.bucket.get(), searchOnly);
        });
    }
}
