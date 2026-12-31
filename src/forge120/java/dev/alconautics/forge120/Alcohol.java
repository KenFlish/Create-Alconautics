package dev.alconautics.forge120;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Alconautics.ID)
public final class Alcohol {
    private static final String DOSE = "AlconauticsDose";
    private static final String FRACTION = "AlconauticsDoseFraction";
    private static final String NEXT = "AlconauticsDoseNext";
    private static final String NEXT_NAUSEA = "AlconauticsNextOwnNausea";
    private static final String PEAK = "AlconauticsDosePeak";
    private static final String COMBINED = "AlconauticsCombinedAlcohol";
    static final ResourceLocation BREWERY = new ResourceLocation("brewery", "drunk");
    static final ResourceLocation TIPSY = new ResourceLocation("brewinandchewin", "tipsy");
    private static final ResourceLocation MILK_BOTTLE = new ResourceLocation("farmersdelight", "milk_bottle");
    private static final TagKey<net.minecraft.world.item.Item> TAVERN =
        TagKey.create(Registries.ITEM, Alconautics.id("tavern_alcohol"));
    private static final int STEP_TIME = 1200;
    private static final int HEAVY_LEVEL = 6;
    private static final int MAX_LEVEL = 10;

    private Alcohol() {}

    static void spray(net.minecraft.world.level.Level level, net.minecraft.world.phys.AABB area) {
        spray(level, area, 1);
    }

    static void spray(net.minecraft.world.level.Level level, net.minecraft.world.phys.AABB area, int quality) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel)) return;
        long now = level.getServer().overworld().getGameTime();
        for (var entity : level.getEntitiesOfClass(LivingEntity.class, area, e -> e.isAlive() && !e.isSpectator())) {
            var data = entity.getPersistentData();
            if (now < data.getLong("AlconauticsNextSprayDose")) continue;
            data.putLong("AlconauticsNextSprayDose", now + 200);
            entity.addEffect(new MobEffectInstance(Alconautics.COURAGE.get(), moonshineDuration(quality) / 2));
            addMoonshine(entity);
        }
    }

    static int moonshineDuration(int quality) {
        return 3600 + 1200 * (quality - 1);
    }

    static void addMoonshine(LivingEntity entity) {
        addDose(entity, 2);
    }

    static int ownLevel(LivingEntity entity) {
        var data = entity.getPersistentData();
        return data.getInt(DOSE) + (data.getInt(FRACTION) > 0 ? 1 : 0);
    }

    static int foreignLevel(LivingEntity entity, ResourceLocation id) {
        var type = ForgeRegistries.MOB_EFFECTS.getValue(id);
        if (type == null) return 0;
        var active = entity.getEffect(type);
        return active == null ? 0 : Math.min(MAX_LEVEL, active.getAmplifier() + 1);
    }

    static void addDose(LivingEntity entity, int dose) {
        if (entity.level().isClientSide || dose <= 0) return;
        var data = entity.getPersistentData();
        int points = Math.min(MAX_LEVEL * 4, data.getInt(DOSE) * 4
            + data.getInt(FRACTION) + dose * PouredDrinks.pointsPerDose(entity));
        data.putInt(DOSE, points / 4);
        data.putInt(FRACTION, points % 4);
        data.putLong(NEXT, entity.level().getGameTime() + STEP_TIME);
        refresh(entity);
    }

    @SubscribeEvent
    public static void tick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (!entity.level().isClientSide) tick(entity);
    }

    static void tick(LivingEntity entity) {
        var data = entity.getPersistentData();
        long now = entity.level().getGameTime();
        int current = data.getInt(DOSE);
        int fraction = data.getInt(FRACTION);
        if ((current != 0 || fraction != 0) && now >= data.getLong(NEXT)) {
            int remaining = Math.max(0, current * 4 + fraction - 4);
            if (remaining == 0) {
                data.remove(DOSE);
                data.remove(FRACTION);
                data.remove(NEXT);
            } else {
                data.putInt(DOSE, remaining / 4);
                data.putInt(FRACTION, remaining % 4);
                data.putLong(NEXT, now + STEP_TIME);
            }
        }
        if (current != 0 || fraction != 0 || data.contains(COMBINED) || !entity.getActiveEffects().isEmpty())
            refresh(entity);
    }

    private static void refresh(LivingEntity entity) {
        var data = entity.getPersistentData();
        int before = data.getInt(COMBINED);
        int current = Math.min(MAX_LEVEL, ownLevel(entity) + foreignLevel(entity, BREWERY) + foreignLevel(entity, TIPSY));
        if (current >= HEAVY_LEVEL) {
            data.putInt(PEAK, Math.max(current, data.getInt(PEAK)));
            if (before < HEAVY_LEVEL) entity.removeEffect(Alconautics.HANGOVER.get());
        } else if (before >= HEAVY_LEVEL) {
            int peak = Math.max(before, data.getInt(PEAK));
            entity.addEffect(new MobEffectInstance(Alconautics.HANGOVER.get(), 3600 + 600 * (peak - HEAVY_LEVEL)));
            data.remove(PEAK);
        }
        if (current == 0) {
            data.remove(COMBINED);
            data.remove(NEXT_NAUSEA);
            if (before != 0 || entity.hasEffect(Alconautics.DRUNK.get())) entity.removeEffect(Alconautics.DRUNK.get());
            return;
        }
        data.putInt(COMBINED, current);
        updateDrunkenness(entity, current);
        long now = entity.level().getGameTime();
        if (current >= 7 && now >= data.getLong(NEXT_NAUSEA) && !entity.hasEffect(MobEffects.CONFUSION)) {
            int severity = current - 7;
            entity.addEffect(new MobEffectInstance(MobEffects.CONFUSION,
                240 + severity * 90, severity >= 2 ? 1 : 0, false, false));
            data.putLong(NEXT_NAUSEA, now + 780 - severity * 70);
        }
    }

    private static void updateDrunkenness(LivingEntity entity, int level) {
        var type = Alconautics.DRUNK.get();
        var effect = entity.getEffect(type);
        if (effect != null && effect.getAmplifier() == level - 1 && effect.getDuration() >= 30) {
            return;
        }
        if (effect != null && effect.getAmplifier() > level - 1) {
            entity.removeEffect(type);
        }
        entity.addEffect(new MobEffectInstance(type, 100, level - 1, false, false, true));
    }

    @SubscribeEvent
    public static void drinkFinished(LivingEntityUseItemEvent.Finish event) {
        drinkFinished(event.getEntity(), event.getItem());
    }

    static void drinkFinished(LivingEntity entity, ItemStack used) {
        if (entity.level().isClientSide) return;
        if (used.is(TAVERN)) addDose(entity, 1);
        if (used.is(Items.SEA_PICKLE)) {
            var data = entity.getPersistentData();
            int points = Math.max(0, data.getInt(DOSE) * 4 + data.getInt(FRACTION) - 4);
            data.putInt(DOSE, points / 4);
            data.putInt(FRACTION, points % 4);
            if (points == 0) data.remove(NEXT);
            BreweryAlcohol.soberOne(entity);
            refresh(entity);
        }
        if (used.is(Items.MILK_BUCKET)) {
            BreweryAlcohol.clear(entity);
            clear(entity);
        } else if (MILK_BOTTLE.equals(ForgeRegistries.ITEMS.getKey(used.getItem()))
                && foreignLevel(entity, TIPSY) == 0) {
            clear(entity);
        }
    }

    static void clear(LivingEntity entity) {
        var data = entity.getPersistentData();
        data.remove(DOSE);
        data.remove(FRACTION);
        data.remove(NEXT);
        data.remove(PEAK);
        data.remove(COMBINED);
        data.remove(NEXT_NAUSEA);
        entity.removeEffect(Alconautics.DRUNK.get());
        entity.removeEffect(Alconautics.HANGOVER.get());
    }
}
