package dev.alconautics.client;

import dev.alconautics.Alconautics;
import dev.alconautics.Content;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid=Alconautics.ID,value=Dist.CLIENT)
public final class AlcoholCamera {
    private static float strength;
    private static double previousTime;
    private static net.minecraft.client.player.LocalPlayer previousPlayer;

    @SubscribeEvent public static void camera(ViewportEvent.ComputeCameraAngles event) {
        var minecraft=Minecraft.getInstance();
        var player=minecraft.player;
        if (player == null || event.getCamera().getEntity() != player) {
            previousPlayer = null;
            return;
        }
        var drunkenness=player.getEffect(Content.DRUNK);
        double time=player.tickCount+event.getPartialTick();
        if (player != previousPlayer) {
            previousPlayer = player;
            previousTime = time;
            strength = 0;
        }
        float target = drunkenness == null ? 0 : Math.min(1, (drunkenness.getAmplifier() + 1) / 7f);
        // Native nausea can distort the same view. Blend down the sway while it is active.
        if (player.hasEffect(MobEffects.CONFUSION)) target *= .58f;
        double elapsed=Mth.clamp(time-previousTime,0,1);
        previousTime=time;
        strength+=(target-strength)*(float)(1-Math.exp(-elapsed*.075));
        float scale=strength*minecraft.options.screenEffectScale().get().floatValue();
        event.setRoll(event.getRoll()+(float)Math.sin(time*.085)*5*scale);
        event.setPitch(event.getPitch()+(float)Math.sin(time*.115+.8)*1.8f*scale);
        event.setYaw(event.getYaw()+(float)Math.sin(time*.071)*2.3f*scale);
    }
}
