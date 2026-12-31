package dev.alconautics.test.client;

import dev.alconautics.*;
import dev.alconautics.compat.jei.AlconauticsJei;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import java.util.List;

/** Exercise the real JEI runtime and category drawing, not a mock category UI. */
final class JeiClientCheck {
    private static boolean requested;private static int ticks;
    private static java.util.concurrent.CompletableFuture<?> depotSetup;
    static void tick() {
        var mc=Minecraft.getInstance();
        if(!requested && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            mc.options.pauseOnLostFocus = false;
            requested=true;String name="alconautics-jei-check";var flows=mc.createWorldOpenFlows();
            if(new java.io.File(mc.gameDirectory,"saves/"+name+"/level.dat").exists()) flows.openWorld(name,() -> {});
            else flows.createFreshLevel(name,new net.minecraft.world.level.LevelSettings(name,net.minecraft.world.level.GameType.CREATIVE,false,net.minecraft.world.Difficulty.PEACEFUL,true,new net.minecraft.world.level.GameRules(),net.minecraft.world.level.WorldDataConfiguration.DEFAULT),new net.minecraft.world.level.levelgen.WorldOptions(42,false,false),
                registries -> registries.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET).getOrThrow(net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT).createWorldDimensions(),new TitleScreen());
            return;
        }
        var runtime=AlconauticsJei.runtime;
        if(mc.level==null || mc.player==null || runtime==null || mc.getOverlay()!=null) return;
        ticks++;
        if(ticks==1) {
            mc.getWindow().setWindowed(1920,1080);mc.setScreen(null);
            var manager=runtime.getRecipeManager();
            require(manager.createRecipeCategoryLookup().get().filter(category -> category.getRecipeType().getUid().getNamespace().equals(Alconautics.ID)).count()==2,"Distillation and barrel aging categories should be present");
            require(manager.createRecipeLookup(AlconauticsJei.AGING).includeHidden().get().count()==2,"Only the two unified moonshine aging paths should be shown");
            require(manager.createRecipeLookup(AlconauticsJei.DISTILLING).includeHidden().get().count()==1,"Expected one base distillation recipe");
            require(mc.getMobEffectTextures().get(Content.COURAGE).contents().name().toString().equals("alconautics:courage"),"Courage icon missing");
            runtime.getRecipesGui().showTypes(List.of(AlconauticsJei.DISTILLING));
        }
        if(ticks==36) screenshot("connected-tower-rc10");
        if(ticks==40) {
            var ponder=net.createmod.ponder.foundation.ui.PonderUI.of(Content.CONTROLLER.get().getDefaultInstance());
            var scenes=ponderScenes(ponder);
            require(scenes.stream().map(scene -> scene.getId().getPath()).toList()
                .equals(List.of("first_moonshine","moonshine_quality","tincture_aging")),"Three ordered Ponder scenes expected");
            for (var item:List.of(Content.COIL_ITEM.get(),Content.DRY_ITEM.get())) {
                require(ponderScenes(net.createmod.ponder.foundation.ui.PonderUI.of(item.getDefaultInstance())).size()==3,
                    "All three components must offer the full tutorial");
            }
            require(mc.getMobEffectTextures().get(Content.VIGOUR).contents().name().toString().equals("alconautics:vigour"),"Vigour sprite missing");
            mc.setScreen(ponder);
        }
        if(ticks==85 || ticks==125) {
            var ui=(net.createmod.ponder.foundation.ui.PonderUI)mc.screen;
            try {
                var scroll=ui.getClass().getDeclaredMethod("scroll",boolean.class);
                scroll.setAccessible(true);
                require((boolean)scroll.invoke(ui,true),"Ponder next scene must be available");
            } catch(ReflectiveOperationException e) { throw new IllegalStateException(e); }
        }
        if(ticks==65 || ticks==105 || ticks==145) {
            var ui=(net.createmod.ponder.foundation.ui.PonderUI)mc.screen;
            var active=ui.getActiveScene();
            ui.seekToTime(active.getKeyframeTime(active.getKeyframeCount()-1)+35);
        }
        if(ticks==70 || ticks==110 || ticks==150) screenshot("ponder-rc12-"+(ticks-70)/40);
        if(ticks==165) {
            require(mc.getMobEffectTextures().get(Content.DRUNK).contents().name().toString().equals("alconautics:drunkenness"),"Drunkenness sprite missing");
            require(mc.getMobEffectTextures().get(Content.HANGOVER).contents().name().toString().equals("alconautics:hangover"),"Hangover sprite missing");
            mc.setScreen(null);
            mc.options.hideGui=true;
            var server=mc.getSingleplayerServer();
            depotSetup = server.submit(() -> {
                var level=server.overworld();
                var player=server.getPlayerList().getPlayers().getFirst();
                player.getAbilities().flying = true;
                player.onUpdateAbilities();
                var commands=server.getCommands();
                var source=player.createCommandSourceStack().withPermission(4);
                commands.performPrefixedCommand(source,"tp @s 1 -57.7 -2.7 0 38");
                var moonshine=Content.DRINKS.get(Drink.of(Drink.Kind.GRAIN,Drink.Variant.NORMAL)).get().getDefaultInstance();
                var bottle=net.minecraft.world.item.Items.GLASS_BOTTLE.getDefaultInstance();
                require(com.simibubi.create.content.kinetics.belt.BeltHelper.isItemUpright(moonshine)
                    && com.simibubi.create.content.kinetics.belt.BeltHelper.isItemUpright(bottle),"Both bottles should use Create's upright display");
                putOnDepot(level,new net.minecraft.core.BlockPos(0,-59,0),moonshine);
                putOnDepot(level,new net.minecraft.core.BlockPos(1,-59,0),bottle);
                var shotPos = new net.minecraft.core.BlockPos(0, -59, -1);
                level.setBlockAndUpdate(shotPos, Content.SHOT_GLASSES.get().defaultBlockState());
                var glasses = (dev.alconautics.ShotGlassBE) level.getBlockEntity(shotPos);
                glasses.setGlass(0, Content.SHOT_GLASS.get().getDefaultInstance());
                glasses.setGlass(1, dev.alconautics.PouredDrinks.filledGlass(moonshine));
                glasses.setGlass(2, dev.alconautics.PouredDrinks.filledGlass(Content.TINCTURE_ITEMS.get(Tincture.BERRY).get().getDefaultInstance()));
                glasses.setGlass(3, dev.alconautics.PouredDrinks.filledGlass(Content.TINCTURE_ITEMS.get(Tincture.HERBAL).get().getDefaultInstance()));
                var coaster = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                    .getOptional(net.minecraft.resources.ResourceLocation.parse("brewinandchewin:coaster"));
                if (coaster.isPresent()) {
                    var pos = new net.minecraft.core.BlockPos(2,-59,0);
                    level.setBlockAndUpdate(pos.below(), net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                    level.removeBlock(pos, false);
                    level.setBlockAndUpdate(pos, coaster.get().defaultBlockState());
                    for (var drink : List.of(moonshine, Content.TINCTURE_ITEMS.get(Tincture.BERRY).get().getDefaultInstance())) {
                        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),
                            net.minecraft.core.Direction.UP, pos, false);
                        var result = level.getBlockState(pos).useItemOn(drink, level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
                        require(result == net.minecraft.world.ItemInteractionResult.SUCCESS, "Coaster rejected " + drink);
                    }
                }
                return null;
            });
        }
        if(ticks==220) {
            require(depotSetup.isDone(),"Depot setup should complete before capturing the screenshot");
            depotSetup.join();
            var shotPos = new net.minecraft.core.BlockPos(0, -59, -1);
            require(mc.level.getBlockEntity(shotPos) instanceof dev.alconautics.ShotGlassBE glasses
                && dev.alconautics.PouredDrinks.source(glasses.glass(3)).is(Content.TINCTURE_ITEMS.get(Tincture.HERBAL).get()),
                "The client should receive every placed glass and its drink");
            screenshot("2.2.0-shot-glasses");
        }
        if(ticks==230) {
            var tab = AlconauticsTab.TAB.get();
            net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(mc.level.enabledFeatures(), true, mc.level.registryAccess());
            var items = List.copyOf(tab.getDisplayItems());
            checkCoasterModels();
            if (items.isEmpty()) {
                checkExternalTabs();
                mc.stop();
                return;
            }
            require(items.size()==17 && items.subList(0,9).stream().allMatch(net.minecraft.world.item.ItemStack::isEmpty)
                && items.get(9).getItem() instanceof MoonshineItem && items.get(13).is(Content.CONTROLLER.get()),"Wrong standalone tab layout");
            var sprite = mc.getGuiSprites().getSprite(net.minecraft.resources.ResourceLocation.parse("alconautics:creative_banner"));
            require(sprite.contents().width() == 162 && sprite.contents().height() == 18,"Creative banner sprite missing");
            mc.options.hideGui = false;
            var screen = new CreativeModeInventoryScreen(mc.player, mc.level.enabledFeatures(), true);
            mc.setScreen(screen);
            try {
                var select = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", net.minecraft.world.item.CreativeModeTab.class);
                select.setAccessible(true);
                select.invoke(screen, tab);
            } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        }
        if(ticks==240) screenshot("2.1.1-creative-tab");
        if(ticks==250) {
            System.out.println("ALCONAUTICS_COMPAT_CHECK: JEI, Ponder, effect sprites and upright depot bottles loaded");
            mc.stop();
        }
    }

    private static void checkExternalTabs() {
        var registry = net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB;
        var brewin = registry.get(net.minecraft.resources.ResourceLocation.parse("brewinandchewin:brewinandchewin"));
        var creative = net.neoforged.fml.ModList.get().isLoaded("brewery")
            ? net.satisfy.brewery.core.registry.TabRegistry.BREWERY_TAB.get() : brewin;
        var create = com.simibubi.create.AllCreativeModeTabs.BASE_CREATIVE_TAB.get();
        var spirit = Content.DRINKS.get(Drink.of(Drink.Kind.GRAIN, Drink.Variant.NORMAL)).get().getDefaultInstance();
        require(creative != null && creative.contains(spirit) && !create.contains(spirit), "Drinks must be in the external drinks tab");
        require(create.contains(Content.CONTROLLER.get().getDefaultInstance()), "Equipment must be in Create's tab");
        require(brewin == null || brewin == creative || !brewin.contains(spirit), "Drinks must only appear in Brewery when both mods are installed");
        System.out.println("ALCONAUTICS_COMPAT_CHECK: external drinks tab and Create equipment placement passed");
    }
    private static void checkCoasterModels() {
        if (!net.neoforged.fml.ModList.get().isLoaded("brewinandchewin")) return;
        try {
            var renderer = Class.forName("umpaz.brewinandchewin.client.renderer.CoasterBlockEntityRenderer");
            var getModels = renderer.getMethod("getModelEntries", net.minecraft.resources.ResourceLocation.class);
            var drinks = new java.util.ArrayList<net.minecraft.world.item.Item>();
            Content.DRINKS.values().forEach(item -> drinks.add(item.get()));
            Content.TINCTURE_ITEMS.values().forEach(item -> drinks.add(item.get()));
            for (var drink : drinks) {
                var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(drink);
                var entries = (List<?>) getModels.invoke(null, key);
                require(entries != null && !entries.isEmpty(), "Missing coaster model for " + key);
            }
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    @SuppressWarnings("unchecked")
    private static List<net.createmod.ponder.foundation.PonderScene> ponderScenes(net.createmod.ponder.foundation.ui.PonderUI ui) {
        try {
            var field=ui.getClass().getDeclaredField("scenes");
            field.setAccessible(true);
            return (List<net.createmod.ponder.foundation.PonderScene>)field.get(ui);
        } catch(ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    private static void require(boolean condition,String message) { if(!condition) throw new IllegalStateException(message); }
    private static void putOnDepot(net.minecraft.server.level.ServerLevel level,net.minecraft.core.BlockPos pos,
            net.minecraft.world.item.ItemStack item) {
        level.setBlockAndUpdate(pos,com.simibubi.create.AllBlocks.DEPOT.getDefaultState());
        var handler=level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,pos,net.minecraft.core.Direction.UP);
        require(handler != null,"Create's depot is missing its item handler");
        handler.extractItem(0,handler.getSlotLimit(0),false);
        require(handler.insertItem(0,item,false).isEmpty(),"Could not insert a bottle into Create's depot");
    }
    private static void screenshot(String suffix) {
        var mc=Minecraft.getInstance();Screenshot.grab(mc.gameDirectory,"alconautics-0.1.8-"+suffix+".png",mc.getMainRenderTarget(),message -> System.out.println("ALCONAUTICS_COMPAT_CHECK: "+message.getString()));
    }
}
