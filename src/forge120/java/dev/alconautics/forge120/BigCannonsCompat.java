package dev.alconautics.forge120;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import rbasamoyai.createbigcannons.munitions.big_cannon.fluid_shell.FluidBlobEffectRegistry;

final class BigCannonsCompat {
    private BigCannonsCompat() {}

    static void register(Alconautics.Liquid drink) {
        register(drink.source.get());
        register(drink.flowing.get());
    }

    private static void register(Fluid fluid) {
        FluidBlobEffectRegistry.registerHitEntity(fluid, hit -> {
            if (!hit.level().isClientSide && hit.result().getEntity() instanceof LivingEntity target) intoxicate(target);
        });
        FluidBlobEffectRegistry.registerFluidShellExplosionEffect(fluid, blast -> {
            if (blast.level().isClientSide) return;
            Vec3 center = new Vec3(blast.x(), blast.y(), blast.z());
            float radius = Math.max(1, Math.min(6, blast.radius()));
            var area = new AABB(center, center).inflate(radius);
            for (var target : blast.level().getEntitiesOfClass(LivingEntity.class, area,
                    entity -> entity.isAlive() && !entity.isSpectator() && entity.distanceToSqr(center) <= radius * radius)) {
                intoxicate(target);
            }
        });
    }

    private static void intoxicate(LivingEntity entity) {
        long now = entity.level().getGameTime();
        var data = entity.getPersistentData();
        if (data.contains("AlconauticsCannonAlcoholUntil") && now < data.getLong("AlconauticsCannonAlcoholUntil")) return;
        data.putLong("AlconauticsCannonAlcoholUntil", now + 20);
        Alcohol.addDose(entity, 1);
    }
}
