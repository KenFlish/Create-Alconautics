package dev.alconautics.forge120;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.client.event.RenderHandEvent;

@EventBusSubscriber(modid = Alconautics.ID, value = Dist.CLIENT)
public final class ShotPourAnimation {
    private static final long LENGTH_MS = 400;
    private static long started = -LENGTH_MS;
    private static InteractionHand pouringHand;

    public static void start(Player actor, InteractionHand hand) {
        if (actor != Minecraft.getInstance().player) return;
        started = Util.getMillis();
        pouringHand = hand;
    }

    @SubscribeEvent public static void tilt(RenderHandEvent event) {
        if (event.getHand() != pouringHand) return;
        float progress = (Util.getMillis() - started) / (float) LENGTH_MS;
        if (progress < 0 || progress >= 1) return;
        float amount = (float) Math.sin(progress * Math.PI);
        event.getPoseStack().translate(-.04f * amount, -.035f * amount, 0);
        event.getPoseStack().mulPose(Axis.ZP.rotationDegrees(17 * amount));
    }
}
