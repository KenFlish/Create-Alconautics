package dev.alconautics;

import com.simibubi.create.api.effect.OpenPipeEffectHandler;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

public final class DrinkSpray {
    private static final String NEXT_DOSE = "AlconauticsNextSprayDose";

    private DrinkSpray() {}

    static void register() {
        Content.SPIRITS.forEach((drink, fluid) -> OpenPipeEffectHandler.REGISTRY.register(fluid.source.get(),
            (level, area, stack) -> apply(level, area, new MobEffectInstance(Content.COURAGE, drink.variant().ticks(), 0), 2)));
        Content.TINCTURE_FLUIDS.forEach((fluid, tincture) -> {
            int quality = fluid.id.endsWith("_quality_3") ? 3 : fluid.id.endsWith("_quality_2") ? 2 : 1;
            OpenPipeEffectHandler.REGISTRY.register(fluid.source.get(), (level, area, stack) -> applyTincture(level, area, tincture, quality));
        });
    }

    private static List<LivingEntity> exposed(Level level, AABB area) {
        if (!(level instanceof ServerLevel)) return List.of();
        return level.getEntitiesOfClass(LivingEntity.class, area, entity -> entity.isAlive() && !entity.isSpectator());
    }

    private static boolean takeDose(LivingEntity entity, Level level) {
        var data = entity.getPersistentData();
        long time = level.getServer().overworld().getGameTime();
        if (time < data.getLong(NEXT_DOSE)) return false;
        data.putLong(NEXT_DOSE, time + 200);
        return true;
    }

    private static void apply(Level level, AABB area, MobEffectInstance effect, int dose) {
        for (var entity : exposed(level, area)) {
            if (!takeDose(entity, level)) continue;
            entity.addEffect(new MobEffectInstance(effect));
            if (BreweryCompat.allowsDrunkenness(entity)) Alcohol.add(entity, dose);
        }
    }

    private static void applyTincture(Level level, AABB area, Tincture tincture, int quality) {
        for (var entity : exposed(level, area)) {
            if (!takeDose(entity, level)) continue;
            if (tincture == Tincture.DANDELION) entity.removeEffect(Content.SHRINK);
            if (tincture == Tincture.BERRY) entity.removeEffect(Content.GROW);
            entity.addEffect(new MobEffectInstance(tincture.effect(), tincture.baseDuration(), quality - 1));
            if (BreweryCompat.allowsDrunkenness(entity)) Alcohol.add(entity, tincture == Tincture.HERBAL ? 3 : 1);
        }
    }
}
