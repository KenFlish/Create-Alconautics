package dev.alconautics.test.client;

import dev.alconautics.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = Alconautics.ID, value = Dist.CLIENT)
public final class ShotClientCheck {
    private static final int FLOOR = -60;
    private static final int SHOT_ROW = -5;
    private static final int BOTTLE_ROW = 0;
    private static boolean requested, started;
    private static int ticks;

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("alconautics.shotCheck")) return;
        var mc = Minecraft.getInstance();
        if (!requested && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            requested = true;
            String name = "alconautics-shots-check";
            var flows = mc.createWorldOpenFlows();
            if (new java.io.File(mc.gameDirectory, "saves/" + name + "/level.dat").exists()) flows.openWorld(name, () -> {});
            else flows.createFreshLevel(name, new LevelSettings(name, GameType.CREATIVE, false, Difficulty.PEACEFUL,
                true, new GameRules(), WorldDataConfiguration.DEFAULT), new WorldOptions(42, false, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(),
                new TitleScreen());
            return;
        }
        if (mc.level == null || mc.player == null || mc.getOverlay() != null || mc.getSingleplayerServer() == null) return;
        if (!started) {
            started = true;
            mc.setScreen(null);
            mc.getWindow().setWindowed(1280, 720);
            mc.options.bobView().set(false);
            var server = mc.getSingleplayerServer();
            server.execute(() -> {
                var level = server.overworld();
                level.setDayTime(6000);
                level.setWeatherParameters(10000, 0, false, false);
                var normal = Content.DRINKS.get(Drink.of(Drink.Kind.GRAIN, Drink.Variant.NORMAL)).get().getDefaultInstance();
                var berry = Content.TINCTURE_ITEMS.get(Tincture.BERRY).get().getDefaultInstance();
                var herbal = Content.TINCTURE_ITEMS.get(Tincture.HERBAL).get().getDefaultInstance();
                var gold = Content.TINCTURE_ITEMS.get(Tincture.DANDELION).get().getDefaultInstance();
                var contents = new ItemStack[]{normal, berry, gold, herbal};
                for (int x = 4; x < 8; x++) {
                    int count = x - 3;
                    var shotPos = new BlockPos(x, FLOOR + 1, SHOT_ROW);
                    level.setBlockAndUpdate(shotPos.below(), Blocks.SMOOTH_STONE.defaultBlockState());
                    level.setBlockAndUpdate(shotPos, Content.SHOT_GLASSES.get().defaultBlockState());
                    var shots = (ShotGlassBE) level.getBlockEntity(shotPos);
                    for (int slot = 0; slot < count; slot++)
                        shots.setGlass(slot, count == 1 ? Content.SHOT_GLASS.get().getDefaultInstance() : PouredDrinks.filledGlass(contents[slot]));
                    var bottlePos = new BlockPos(x, FLOOR + 1, BOTTLE_ROW);
                    level.setBlockAndUpdate(bottlePos.below(), Blocks.SMOOTH_STONE.defaultBlockState());
                    level.setBlockAndUpdate(bottlePos, Content.TINCTURE_BOTTLES.get().defaultBlockState());
                    ((BottleBE) level.getBlockEntity(bottlePos)).placeFirst(count == 1 ? berry : PouredDrinks.openedBottle(berry, 5 - count));
                }
                for (var player : server.getPlayerList().getPlayers()) {
                    player.getAbilities().flying = true;
                    player.onUpdateAbilities();
                    player.teleportTo(6, FLOOR + .8, SHOT_ROW + 3);
                    player.getInventory().setItem(0, Content.SHOT_GLASS.get().getDefaultInstance());
                    for (int i = 0; i < contents.length; i++) player.getInventory().setItem(i + 1, PouredDrinks.filledGlass(contents[i]));
                    player.getInventory().setItem(5, berry);
                    for (int i = 1; i <= 3; i++) player.getInventory().setItem(5 + i, PouredDrinks.openedBottle(berry, 4 - i));
                    player.setItemSlot(EquipmentSlot.HEAD, com.simibubi.create.AllItems.GOGGLES.asStack());
                }
            });
        }
        ticks++;
        if (ticks < 100)
            mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(6, FLOOR + 1.1, SHOT_ROW + .5));
        if (ticks == 72) screenshot("shot-layouts");
        if (ticks == 100) {
            var server = mc.getSingleplayerServer();
            server.execute(() -> server.getPlayerList().getPlayers().forEach(p -> p.teleportTo(6, FLOOR + .45, BOTTLE_ROW + 3.2)));
        }
        if (ticks >= 100 && ticks < 152)
            mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(6, FLOOR + 1.25, BOTTLE_ROW + .5));
        if (ticks == 145) screenshot("bottle-fill");
        if (ticks == 152) {
            var server = mc.getSingleplayerServer();
            server.execute(() -> server.getPlayerList().getPlayers().forEach(p -> p.teleportTo(7.31, FLOOR + .25, SHOT_ROW + 2.1)));
        }
        if (ticks >= 152)
            mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, new Vec3(7.31, FLOOR + 1.14, SHOT_ROW + .69));
        if (ticks == 194) screenshot("shot-tooltip");
        if (ticks == 205) mc.stop();
    }

    private static void screenshot(String name) {
        var mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, "alconautics-" + name + ".png", mc.getMainRenderTarget(),
            message -> System.out.println("ALCONAUTICS_SHOT_CHECK: " + message.getString()));
    }
}
