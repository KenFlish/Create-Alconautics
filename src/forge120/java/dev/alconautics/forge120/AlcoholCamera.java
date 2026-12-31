package dev.alconautics.forge120;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid = Alconautics.ID, value = Dist.CLIENT)
public final class AlcoholCamera {
    private static final ResourceLocation TIPSY = new ResourceLocation("brewinandchewin", "tipsy");
    private static final float SPRINT_FORWARD = .8f;
    private static LocalPlayer cameraPlayer;
    private static double previousTime;
    private static float sway;

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || player.isSpectator() || event.getCamera().getEntity() != player) {
            cameraPlayer = null;
            return;
        }

        double time = player.tickCount + event.getPartialTick();
        if (player != cameraPlayer) {
            cameraPlayer = player;
            previousTime = time;
            sway = 0;
        }

        float target = Math.max(drunkLevel(player) / 10f, player.hasEffect(Alconautics.HANGOVER.get()) ? .16f : 0);
        if (player.hasEffect(MobEffects.CONFUSION)) {
            target *= .55f;
        }
        double elapsed = Mth.clamp(time - previousTime, 0, 1);
        previousTime = time;
        sway += (target - sway) * (float) (1 - Math.exp(-elapsed * .12));
        float scale = minecraft.options.screenEffectScale().get().floatValue();
        float roll = (float) (7 * drift(time) + 1.5 * Math.sin(time * .21));
        event.setRoll(event.getRoll() + roll * sway * scale);
    }

    @SubscribeEvent
    public static void stagger(MovementInputUpdateEvent event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || event.getEntity() != player || minecraft.screen != null
                || player.isSpectator() || player.isPassenger() || !player.onGround()
                || player.isInWater() || player.onClimbable() || player.getAbilities().flying
                || player.isFallFlying()) {
            return;
        }
        var input = event.getInput();
        float forward = input.forwardImpulse;
        float left = input.leftImpulse;
        int level = drunkLevel(player);
        float hangoverAngle = player.hasEffect(Alconautics.HANGOVER.get()) ? 6 : 0;
        var brewery = ForgeRegistries.MOB_EFFECTS.getValue(Alcohol.BREWERY);
        var nativeDrunk = brewery == null ? null : player.getEffect(brewery);
        if (nativeDrunk != null && nativeDrunk.showIcon()) return;
        float maxAngle = Math.max(hangoverAngle, Math.max(0, level - 3) * 5f);
        if (maxAngle == 0 || (forward == 0 && left == 0)) {
            return;
        }

        float brace = input.shiftKeyDown ? .25f : 1f;
        float angle = (float) (maxAngle * brace * drift(player.tickCount) * Mth.DEG_TO_RAD);
        angle = preserveSprintInput(forward, left, angle);
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        // Rotate the input vector without scaling its length.
        input.forwardImpulse = forward * cos - left * sin;
        input.leftImpulse = left * cos + forward * sin;

        if (level >= 6 && minecraft.options.getCameraType().isFirstPerson() && !hasNativeTipsyAim(player)) {
            float screenScale = minecraft.options.screenEffectScale().get().floatValue();
            double yawDelta = drift(player.tickCount) - drift(player.tickCount - 1);
            player.turn(yawDelta * (level - 5) * brace * screenScale / .15, 0);
        }
    }

    private static float preserveSprintInput(float forward, float left, float angle) {
        if (forward < SPRINT_FORWARD) {
            return angle;
        }
        // Vanilla starts and maintains sprinting only above a forward-input threshold.
        double heading = Math.atan2(left, forward);
        double limit = Math.acos(SPRINT_FORWARD / Math.hypot(forward, left));
        double maxHeading = Math.max(Math.abs(heading), limit - .0001);
        return (float) (Mth.clamp(heading + angle, -maxHeading, maxHeading) - heading);
    }

    private static int drunkLevel(LocalPlayer player) {
        var effect = player.getEffect(Alconautics.DRUNK.get());
        return effect == null ? 0 : Math.min(10, effect.getAmplifier() + 1);
    }

    private static double drift(double time) {
        return .78 * Math.sin(time * .117) + .22 * Math.sin(time * .239 + .7);
    }

    private static boolean hasNativeTipsyAim(LocalPlayer player) {
        var tipsy = ForgeRegistries.MOB_EFFECTS.getValue(TIPSY);
        return tipsy != null && player.hasEffect(tipsy);
    }
}
