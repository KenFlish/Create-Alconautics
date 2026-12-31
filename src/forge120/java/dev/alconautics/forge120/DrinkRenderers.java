package dev.alconautics.forge120;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Alconautics.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class DrinkRenderers implements BlockEntityRenderer<ShotGlassBE> {
    private static final String[] BOTTLES = {
        "moonshine_display_bottle", "dandelion_tincture_bottle", "berry_tincture_bottle", "herbal_tincture_bottle"
    };
    private static final String[] FILLS = {"shot_moonshine", "shot_dandelion_tincture", "shot_berry_tincture", "shot_herbal_tincture"};
    private static final String[] ICONS = {"moonshine", "dandelion_tincture", "berry_tincture", "herbal_tincture"};

    public DrinkRenderers(BlockEntityRendererProvider.Context context) {}

    @SubscribeEvent
    public static void setup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            new TowerConnectedTextures();
            net.createmod.ponder.foundation.PonderIndex.addPlugin(new AlconauticsPonder());
        });
    }

    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Alconautics.SHOT_GLASS_BE.get(), DrinkRenderers::new);
        event.registerBlockEntityRenderer(Alconautics.MACHINE.get(), TowerRenderer::new);
    }

    @SubscribeEvent public static void connectTowerModels(ModelEvent.ModifyBakingResult event) {
        var textures = new TowerConnectedTextures();
        var id = Alconautics.TOWER.getId();
        for (var state : Alconautics.TOWER.get().getStateDefinition().getPossibleStates()) {
            var key = net.minecraft.client.renderer.block.BlockModelShaper.stateToModelLocation(id, state);
            event.getModels().computeIfPresent(key, (location, model) ->
                new com.simibubi.create.foundation.block.connected.CTModel(model, textures));
        }
    }

    @SubscribeEvent public static void models(ModelEvent.RegisterAdditional event) {
        for (String fill : FILLS) event.register(block(fill));
        event.register(block("shot_glass"));
        event.register(item("shot_glass_empty"));
        event.register(item("shot_glass_liquid_icon"));
        for (int index = 0; index < BOTTLES.length; index++) {
            event.register(block(BOTTLES[index]));
            for (int portions = 1; portions < 4; portions++) {
                event.register(block(partial(BOTTLES[index], portions)));
                event.register(item(partial(ICONS[index], portions)));
            }
        }
    }

    private static ResourceLocation block(String name) { return Alconautics.id("block/" + name); }
    private static ResourceLocation item(String name) { return Alconautics.id("item/" + name); }
    private static String partial(String name, int portions) { return name + "_partial_" + portions; }
    private static int index(ItemStack drink) {
        return drink.getItem() instanceof TinctureBottle tincture ? 1 + tincture.kind.ordinal() : 0;
    }

    @Override public void render(ShotGlassBE glasses, float partialTick, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
        boolean bottle = glasses.getBlockState().getBlock() instanceof BottleDisplayBlock;
        for (int slot = 0; slot < 4; slot++) {
            var stack = glasses.glass(slot);
            if (stack.isEmpty()) continue;
            pose.pushPose();
            var center = ShotGlassBlock.center(glasses, slot);
            pose.translate(center[0], .003, center[1]);
            if (glasses.wobbleStart(slot) != Long.MIN_VALUE && glasses.getLevel() != null) {
                float age = glasses.getLevel().getGameTime() - glasses.wobbleStart(slot) + partialTick;
                if (age >= 0 && age < 12)
                    pose.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(age * 1.1) * (1 - age / 12) * 11));
            }
            pose.translate(-.5, 0, -.5);
            if (bottle) {
                boolean open = stack.is(Alconautics.OPENED_DRINK.get());
                var source = open ? PouredDrinks.source(stack) : stack;
                String name = BOTTLES[index(source)];
                renderModel(block(open ? partial(name, PouredDrinks.remaining(stack)) : name),
                    RenderType.translucent(), 0xffffff, pose, buffers, light, overlay);
            } else {
                renderGlass(stack, pose, buffers, light, overlay);
            }
            pose.popPose();
        }
    }

    public static void renderShelfBottle(net.minecraft.world.level.block.entity.BlockEntity storage, ItemStack bottle,
                                         PoseStack pose, MultiBufferSource buffers) {
        if (storage.getLevel() == null || !(bottle.getItem() instanceof TinctureBottle || bottle.getItem() instanceof MoonshineBottle)) return;
        int light = net.minecraft.client.renderer.LevelRenderer.getLightColor(storage.getLevel(), storage.getBlockPos());
        renderModel(block(BOTTLES[index(bottle)]), RenderType.translucent(), 0xffffff, pose, buffers, light,
            net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
    }

    private static void renderGlass(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var drink = PouredDrinks.source(stack);
        if (!drink.isEmpty()) {
            int color = drink.getItem() instanceof TinctureBottle || drink.getItem() instanceof MoonshineBottle
                ? 0xffffff : PouredDrinks.liquidColor(drink);
            renderModel(block(FILLS[index(drink)]), RenderType.cutout(), color, pose, buffers, light, overlay);
        }
        renderModel(block("shot_glass"), RenderType.translucent(), 0xffffff, pose, buffers, light, overlay);
    }

    private static void renderModel(ResourceLocation resource, RenderType layer, int rgb, PoseStack pose,
                                    MultiBufferSource buffers, int light, int overlay) {
        var game = Minecraft.getInstance();
        var model = game.getModelManager().getModel(resource);
        game.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(layer),
            Alconautics.SHOT_GLASSES.get().defaultBlockState(), model,
            (rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, light, overlay);
    }

    static IClientItemExtensions itemExtension() {
        return new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    var game = Minecraft.getInstance();
                    renderer = new BlockEntityWithoutLevelRenderer(game.getBlockEntityRenderDispatcher(), game.getEntityModels()) {
                        @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                                                           MultiBufferSource buffers, int light, int overlay) {
                            renderPortion(stack, context, pose, buffers, light, overlay);
                        }
                    };
                }
                return renderer;
            }
        };
    }

    private static void renderPortion(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                                      MultiBufferSource buffers, int light, int overlay) {
        var source = PouredDrinks.source(stack);
        if (stack.is(Alconautics.SHOT_GLASS.get())) {
            if (context == ItemDisplayContext.GUI) {
                if (!source.isEmpty()) renderModel(item("shot_glass_liquid_icon"), RenderType.translucent(),
                    PouredDrinks.liquidColor(source), pose, buffers, light, overlay);
                renderModel(item("shot_glass_empty"), RenderType.translucent(), 0xffffff, pose, buffers, light, overlay);
            } else renderGlass(stack, pose, buffers, light, overlay);
        } else if (!source.isEmpty()) {
            var game = Minecraft.getInstance();
            pose.pushPose();
            pose.translate(.5, .5, .5);
            if (source.getItem() instanceof TinctureBottle || source.getItem() instanceof MoonshineBottle) {
                var model = game.getModelManager().getModel(item(partial(ICONS[index(source)], PouredDrinks.remaining(stack))));
                game.getItemRenderer().render(source, context, false, pose, buffers, light, overlay, model);
            } else {
                game.getItemRenderer().renderStatic(source, context, light, overlay, pose, buffers, game.level, 0);
            }
            pose.popPose();
        }
    }

    @Mod.EventBusSubscriber(modid = Alconautics.ID, value = Dist.CLIENT)
    public static final class LivingScale {
        @SubscribeEvent
        public static void drinkLabel(net.minecraftforge.client.event.RenderGuiOverlayEvent.Post event) {
            if (!event.getOverlay().id().equals(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.CROSSHAIR.id())) return;
            var game = Minecraft.getInstance();
            if (game.screen != null || game.options.hideGui || game.level == null
                || !(game.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)
                || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK
                || !(game.level.getBlockEntity(hit.getBlockPos()) instanceof ShotGlassBE glasses)) return;
            int slot = ShotGlassBlock.selected(glasses, hit.getBlockPos(), hit.getLocation());
            if (slot < 0) return;
            var stack = glasses.glass(slot);
            var name = stack.getHoverName().copy();
            var source = PouredDrinks.source(stack);
            var icon = source.isEmpty() ? stack : source;
            var gui = event.getGuiGraphics();
            int x = gui.guiWidth() / 2 + 13;
            int y = gui.guiHeight() / 2 - 9;
            int width = game.font.width(name) + 26;
            gui.fill(x - 3, y - 2, x + width, y + 19, 0xe91c1024);
            gui.renderItem(icon, x, y);
            gui.drawString(game.font, name, x + 20, y + 4, 0xffebcb76, true);
        }

        @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
        public static void before(RenderLivingEvent.Pre<?, ?> event) {
            event.getPoseStack().pushPose();
            float scale = Tincture.scale(event.getEntity());
            event.getPoseStack().scale(scale, scale, scale);
        }
        @SubscribeEvent public static void after(RenderLivingEvent.Post<?, ?> event) { event.getPoseStack().popPose(); }
    }
}
