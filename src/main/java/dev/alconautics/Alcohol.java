package dev.alconautics;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

@EventBusSubscriber(modid=Alconautics.ID)
public final class Alcohol {
    public static final ResourceLocation BREWERY=ResourceLocation.parse("brewery:drunk");
    public static final ResourceLocation TIPSY=ResourceLocation.parse("brewinandchewin:tipsy");
    private static final TagKey<Item> TAVERN_DRINKS=TagKey.create(Registries.ITEM,
        ResourceLocation.fromNamespaceAndPath(Alconautics.ID,"tavern_alcohol"));
    private static final String DOSE="AlconauticsDose", NEXT="AlconauticsDoseNext";
    private static final String PEAK="AlconauticsDosePeak", HAD_TIPSY="AlconauticsHadTipsy";
    private static final String NEXT_NAUSEA = "AlconauticsNextOwnNausea";
    private static final int STEP_TIME=1200, MAX=10, HEAVY_LEVEL=6;
    private static final int NAUSEA_LEVEL = 7, NAUSEA_INTERVAL = 900, NAUSEA_DURATION = 140;

    public static int level(LivingEntity entity) {
        return entity.getPersistentData().getInt(DOSE);
    }

    public static boolean hasForeignEffect(LivingEntity entity,ResourceLocation key) {
        return entity.getActiveEffects().stream().anyMatch(effect -> effect.getEffect().is(key));
    }

    public static void add(LivingEntity entity,int dose) {
        if (entity.level().isClientSide || dose<=0) return;
        var data=entity.getPersistentData();
        int before=level(entity);
        int after=Math.min(MAX,before+dose);
        data.putInt(DOSE,after);
        data.putLong(NEXT,entity.level().getGameTime()+STEP_TIME);
        if (after >= HEAVY_LEVEL) {
            data.putInt(PEAK, Math.max(after, data.getInt(PEAK)));
            if (before < HEAVY_LEVEL) {
                entity.removeEffect(Content.HANGOVER);
                if (!entity.hasEffect(MobEffects.BLINDNESS))
                    entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,65,0,false,false));
            }
        }
        updateEffect(entity, after);
    }

    public static void sober(LivingEntity entity,int amount) {
        if (entity.level().isClientSide) return;
        var data=entity.getPersistentData();
        int before=level(entity);
        int after=Math.max(0,before-amount);
        if (before >= HEAVY_LEVEL && after < HEAVY_LEVEL && after > 0) {
            int peak = Math.max(before, data.getInt(PEAK));
            int duration = 3600 + 600 * (peak - HEAVY_LEVEL);
            entity.addEffect(new MobEffectInstance(Content.HANGOVER, duration, 0));
            data.remove(PEAK);
        }
        data.putInt(DOSE,after);
        updateEffect(entity, after);
        if (after > 0) return;
        data.remove(DOSE);
        data.remove(NEXT);
        data.remove(PEAK);
        data.remove(NEXT_NAUSEA);
    }

    public static void tick(LivingEntity entity) {
        int before=level(entity);
        if (before==0) return;
        var data=entity.getPersistentData();
        long now=entity.level().getGameTime();
        if (now>=data.getLong(NEXT)) {
            sober(entity,1);
            if (before>1) data.putLong(NEXT,now+STEP_TIME);
        }
        int current = level(entity);
        updateEffect(entity, current);
        if (current >= NAUSEA_LEVEL && now >= data.getLong(NEXT_NAUSEA)
                && !entity.hasEffect(MobEffects.CONFUSION)) {
            entity.addEffect(new MobEffectInstance(MobEffects.CONFUSION, NAUSEA_DURATION, 0, false, false));
            data.putLong(NEXT_NAUSEA, now + NAUSEA_INTERVAL);
        }
    }

    private static void updateEffect(LivingEntity entity, int current) {
        var effect=entity.getEffect(Content.DRUNK);
        if (current == 0) {
            entity.removeEffect(Content.DRUNK);
            return;
        }
        if (effect != null && effect.getAmplifier() == current - 1 && effect.getDuration() >= 30) return;
        if (effect != null && effect.getAmplifier() > current - 1) entity.removeEffect(Content.DRUNK);
        entity.addEffect(new MobEffectInstance(Content.DRUNK,100,current-1,false,false,true));
    }

    @SubscribeEvent public static void importedDose(MobEffectEvent.Added event) {
        var effect=event.getEffectInstance();
        if (effect.is(Content.DRUNK) && event.getEffectSource() instanceof net.minecraft.world.entity.AreaEffectCloud cloud
                && VapourCloud.isOurs(cloud)) {
            add(event.getEntity(),1);
            return;
        }
        boolean brewery=effect.getEffect().is(BREWERY);
        boolean tipsy=effect.getEffect().is(TIPSY);
        if (!brewery && !tipsy) return;
        if (brewery && event.getEntity().getPersistentData().getBoolean(BreweryCompat.UPDATING)) return;
        var old=event.getOldEffectInstance();
        int current=effect.getAmplifier()+1;
        int previous=old==null?0:old.getAmplifier()+1;
        if (current>previous) add(event.getEntity(),current-previous);
        else if (current==previous && old!=null && effect.getDuration()>old.getDuration())
            add(event.getEntity(),1);
    }

    @SubscribeEvent public static void drinkingStart(LivingEntityUseItemEvent.Start event) {
        var entity=event.getEntity();
        if (entity.level().isClientSide || !isMilkBottle(event.getItem().getItem())) return;
        entity.getPersistentData().putBoolean(HAD_TIPSY,hasForeignEffect(entity,TIPSY));
    }

    @SubscribeEvent public static void drinkingFinish(LivingEntityUseItemEvent.Finish event) {
        var entity=event.getEntity();
        if (entity.level().isClientSide) return;
        var used=event.getItem();
        if (used.is(TAVERN_DRINKS)) add(entity,1);
        boolean curedTipsy = isMilkBottle(used.getItem()) && entity.getPersistentData().getBoolean(HAD_TIPSY)
            && !hasForeignEffect(entity,TIPSY);
        if (used.is(Items.MILK_BUCKET) || curedTipsy) {
            sober(entity,MAX);
            entity.removeEffect(Content.HANGOVER);
        }
        entity.getPersistentData().remove(HAD_TIPSY);
    }

    private static boolean isMilkBottle(Item item) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item)
            .equals(ResourceLocation.parse("farmersdelight:milk_bottle"));
    }
}
