package dev.alconautics.client;

import dev.alconautics.*;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;
import net.neoforged.neoforge.client.extensions.common.*;

@EventBusSubscriber(modid=Alconautics.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class ClientSetup {
    public static final dev.engine_room.flywheel.lib.model.baked.PartialModel JEI_TOWER_BOTTOM =
        dev.engine_room.flywheel.lib.model.baked.PartialModel.of(ResourceLocation.fromNamespaceAndPath(Alconautics.ID,"block/jei_tower_bottom"));
    public static final dev.engine_room.flywheel.lib.model.baked.PartialModel JEI_TOWER_TOP =
        dev.engine_room.flywheel.lib.model.baked.PartialModel.of(ResourceLocation.fromNamespaceAndPath(Alconautics.ID,"block/jei_tower_top"));

    @SubscribeEvent public static void renderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Content.DRY_BE.get(),DryRenderer::new);
        event.registerBlockEntityRenderer(Content.BOTTLE_BE.get(),BottleRenderer::new);
        event.registerBlockEntityRenderer(Content.TOWER_BE.get(),TowerRenderer::new);
        event.registerBlockEntityRenderer(Content.SHOT_GLASS_BE.get(),ShotGlassRenderer::new);
    }
    @SubscribeEvent public static void towerModels(net.neoforged.neoforge.client.event.ModelEvent.ModifyBakingResult event) {
        connectTankModels(event, Content.TOWER.getId(), Content.TOWER.get(), new TowerConnectedTextures());
    }

    private static void connectTankModels(net.neoforged.neoforge.client.event.ModelEvent.ModifyBakingResult event,
                                         ResourceLocation id, net.minecraft.world.level.block.Block block,
                                         com.simibubi.create.foundation.block.connected.ConnectedTextureBehaviour textures) {
        for (var state : block.getStateDefinition().getPossibleStates()) {
            var key = net.minecraft.client.renderer.block.BlockModelShaper.stateToModelLocation(id, state);
            event.getModels().computeIfPresent(key, (location, model) ->
                new com.simibubi.create.foundation.block.connected.CTModel(model, textures));
        }
    }
    @SubscribeEvent public static void models(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event) {
        BottleRenderer.registerBottleLevels(event);
        event.register(BottleRenderer.SINGLE);
        TinctureRenderer.registerModels(event);
        ShotGlassRenderer.registerModels(event);
        event.register(PortionItemRenderer.EMPTY_SHOT_ICON);
        event.register(PortionItemRenderer.FILLED_SHOT_ICON);
    }
    @SubscribeEvent public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            net.minecraft.client.renderer.item.ItemProperties.register(Content.OPENED_DRINK.get(),
                ResourceLocation.fromNamespaceAndPath(Alconautics.ID, "bottle_fill"),
                (stack, level, entity, seed) -> BottleRenderer.inventoryFill(stack));
            net.createmod.ponder.foundation.PonderIndex.addPlugin(new AlconauticsPonder());
            if (net.neoforged.fml.ModList.get().isLoaded("foundation")) BottleInfo.register();
            for (var fluid:Content.ALL_FLUIDS) {
                if (fluid.bucket==null) continue;
                net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(fluid.source.get(),net.minecraft.client.renderer.RenderType.translucent());
                net.minecraft.client.renderer.ItemBlockRenderTypes.setRenderLayer(fluid.flowing.get(),net.minecraft.client.renderer.RenderType.translucent());
            }
        });
    }
    @SubscribeEvent public static void sprites(RegisterSpriteSourceTypesEvent event) {
        event.register(MoonshineSpriteSource.ID,MoonshineSpriteSource.TYPE);
    }
    @SubscribeEvent public static void colors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> layer == 1 ? PouredDrinks.liquidColor(PouredDrinks.source(stack)) : -1,
            Content.SHOT_GLASS.get());
    }

    @SubscribeEvent public static void fluids(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private PortionItemRenderer renderer;
            @Override public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new PortionItemRenderer();
                return renderer;
            }
        }, Content.SHOT_GLASS.get(), Content.OPENED_DRINK.get());
        for(var f:Content.ALL_FLUIDS) {
            boolean vapour=f.id.endsWith("vapour");
            boolean moonshine=Content.SPIRITS.containsValue(f);
            var tincture=Content.TINCTURE_FLUIDS.get(f);
            boolean usesSpiritTexture=moonshine || tincture!=null;
            int tinctureTint=tincture==null?0:tincture.tint();
            int color=tinctureTint!=0?tinctureTint:vapour?0x99f4f3ef:moonshine?0xffffffff:f.id.endsWith("_mash")?0xffa8825c:0xffefeee8;
            event.registerFluidType(new IClientFluidTypeExtensions() {
                public ResourceLocation getStillTexture() { return usesSpiritTexture?ResourceLocation.fromNamespaceAndPath(Alconautics.ID,"block/moonshine_still"):ResourceLocation.withDefaultNamespace("block/water_still"); }
                public ResourceLocation getFlowingTexture() { return usesSpiritTexture?ResourceLocation.fromNamespaceAndPath(Alconautics.ID,"block/moonshine_flow"):ResourceLocation.withDefaultNamespace("block/water_flow"); }
                public int getTintColor() { return color; }
            },f.type.get());
        }
    }
}
