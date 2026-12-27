package dev.alconautics.client;

import dev.alconautics.*;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.*;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;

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
    }
    @SubscribeEvent public static void towerModels(net.neoforged.neoforge.client.event.ModelEvent.ModifyBakingResult event) {
        var textures = new TowerConnectedTextures();
        for (var state : Content.TOWER.get().getStateDefinition().getPossibleStates()) {
            var key = net.minecraft.client.renderer.block.BlockModelShaper.stateToModelLocation(
                Content.TOWER.getId(), state);
            event.getModels().computeIfPresent(key, (location, model) ->
                new com.simibubi.create.foundation.block.connected.CTModel(model, textures));
        }
    }
    @SubscribeEvent public static void models(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event) {
        event.register(BottleRenderer.SINGLE);
        TinctureRenderer.registerModels(event);
    }
    @SubscribeEvent public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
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
    @SubscribeEvent public static void fluids(RegisterClientExtensionsEvent event) {
        for(var f:Content.ALL_FLUIDS) {
            boolean vapour=f.id.endsWith("vapour");
            boolean moonshine=Content.SPIRITS.containsValue(f);
            var tincture=Content.TINCTURE_FLUIDS.get(f);
            boolean levitite=moonshine || tincture!=null;
            int tinctureTint=tincture==null?0:tincture.tint();
            int color=tinctureTint!=0?tinctureTint:vapour?0x99f4f3ef:moonshine?0xffffffff:f.id.endsWith("_mash")?0xffa8825c:0xffefeee8;
            event.registerFluidType(new IClientFluidTypeExtensions() {
                public ResourceLocation getStillTexture() { return levitite?ResourceLocation.fromNamespaceAndPath(Alconautics.ID,"block/moonshine_still"):ResourceLocation.withDefaultNamespace("block/water_still"); }
                public ResourceLocation getFlowingTexture() { return levitite?ResourceLocation.fromNamespaceAndPath(Alconautics.ID,"block/moonshine_flow"):ResourceLocation.withDefaultNamespace("block/water_flow"); }
                public int getTintColor() { return color; }
            },f.type.get());
        }
    }
}
