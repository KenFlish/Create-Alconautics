package dev.alconautics.forge120;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = Alconautics.ID)
public enum Tincture {
    DANDELION("dandelion_tincture", "growth", 400, 0xffefc63d, 1),
    BERRY("berry_tincture", "shrinking", 1200, 0xffd74a77, 1),
    HERBAL("herbal_tincture", "vigour", 1800, 0xff86bd54, 2);

    private static final String SIZE = "AlconauticsDrinkScale";
    private static final Map<Tincture, Map<Integer, Variant>> RECIPES = new HashMap<>();
    private record Variant(Alconautics.Liquid fluid, RegistryObject<Item> bottle) {}
    final String id;
    final String effectId;
    final int duration;
    final int tint;
    final int minQuality;
    private RegistryObject<MobEffect> effect;

    Tincture(String id, String effectId, int duration, int tint, int minQuality) {
        this.id = id;
        this.effectId = effectId;
        this.duration = duration;
        this.tint = tint;
        this.minQuality = minQuality;
    }

    static void register() {
        for (var kind : values()) {
            kind.effect = Alconautics.EFFECTS.register(kind.effectId, () -> new DrinkEffect(kind));
            var variants = new HashMap<Integer, Variant>();
            for (int q = kind.minQuality; q <= 3; q++) {
                int quality = q;
                String path = kind.id + (q == kind.minQuality ? "" : "_quality_" + q);
                variants.put(q, new Variant(new Alconautics.Liquid(path, "moonshine", false, false, 0xff000000 | kind.tint),
                    Alconautics.ITEMS.register(path, () -> new TinctureBottle(new Item.Properties().stacksTo(16), kind, quality))));
            }
            RECIPES.put(kind, variants);
        }
    }

    static Item bottle(Tincture kind, int quality) { return RECIPES.get(kind).get(quality).bottle().get(); }

    static java.util.List<net.minecraftforge.fluids.FluidStack> internalFluids() {
        var fluids = new java.util.ArrayList<net.minecraftforge.fluids.FluidStack>();
        RECIPES.forEach((kind, variants) -> variants.forEach((quality, variant) -> {
            if (quality != kind.minQuality) {
                fluids.add(new net.minecraftforge.fluids.FluidStack(variant.fluid().source.get(), 1000));
            }
        }));
        return fluids;
    }

    static void registerCannonFluids() {
        for (var variants : RECIPES.values()) {
            for (var variant : variants.values()) BigCannonsCompat.register(variant.fluid());
        }
    }

    static void registerSprays() {
        var registry = com.simibubi.create.api.effect.OpenPipeEffectHandler.REGISTRY;
        RECIPES.forEach((kind, variants) -> variants.forEach((quality, variant) ->
            registry.register(variant.fluid().source.get(), (level, area, stack) -> {
                if (level.isClientSide) return;
                long time = level.getGameTime();
                for (var entity : level.getEntitiesOfClass(LivingEntity.class, area, e -> e.isAlive() && !e.isSpectator())) {
                    var data = entity.getPersistentData();
                    if (time < data.getLong("AlconauticsNextSprayDose")) continue;
                    data.putLong("AlconauticsNextSprayDose", time + 200);
                    kind.apply(entity, quality, kind.duration / 2);
                }
            })));
    }

    void apply(LivingEntity entity, int quality, int ticks) {
        if (this == DANDELION) entity.removeEffect(BERRY.effect.get());
        if (this == BERRY) entity.removeEffect(DANDELION.effect.get());
        entity.addEffect(new MobEffectInstance(effect.get(), ticks, quality - 1));
        Alcohol.addDose(entity, this == HERBAL ? 3 : 1);
    }

    MobEffectInstance effect(int quality, int ticks) { return new MobEffectInstance(effect.get(), ticks, quality - 1); }

    public static float scale(LivingEntity entity) {
        if (!DANDELION.effect.isPresent() || !BERRY.effect.isPresent()) return 1;
        var growth = entity.getEffect(DANDELION.effect.get());
        if (growth != null) return 1.25f + .15f * growth.getAmplifier();
        var shrink = entity.getEffect(BERRY.effect.get());
        return shrink == null ? 1 : .75f - .1f * shrink.getAmplifier();
    }

    @SubscribeEvent public static void refreshSize(LivingEvent.LivingTickEvent event) {
        var entity = event.getEntity();
        float scale = scale(entity);
        var data = entity.getPersistentData();
        if (data.contains(SIZE) ? data.getFloat(SIZE) != scale : scale != 1) {
            if (scale == 1) data.remove(SIZE);
            else data.putFloat(SIZE, scale);
            entity.refreshDimensions();
        }
    }

    @SubscribeEvent public static void resize(EntityEvent.Size event) {
        if (!(event.getEntity() instanceof LivingEntity entity) || !entity.getPersistentData().contains(SIZE)) return;
        float scale = entity.getPersistentData().getFloat(SIZE);
        event.setNewSize(event.getNewSize().scale(scale));
        event.setNewEyeHeight(event.getNewEyeHeight() * scale);
    }

    @SubscribeEvent public static void vigour(LivingHurtEvent event) {
        var active = event.getEntity().getEffect(HERBAL.effect.get());
        if (active != null) event.setAmount(event.getAmount() * switch (active.getAmplifier()) {
            case 0 -> .9f;
            case 1 -> .85f;
            default -> .82f;
        });
    }

    private static final class DrinkEffect extends MobEffect {
        DrinkEffect(Tincture kind) {
            super(MobEffectCategory.BENEFICIAL, kind.tint);
            if (kind == HERBAL) addAttributeModifier(Attributes.MOVEMENT_SPEED,
                "dbf0acc5-0720-40df-8596-beaa7ea41b07", .10, AttributeModifier.Operation.MULTIPLY_TOTAL);
        }

        @Override public double getAttributeModifierValue(int amplifier, AttributeModifier modifier) {
            return modifier.getAmount();
        }
    }
}
