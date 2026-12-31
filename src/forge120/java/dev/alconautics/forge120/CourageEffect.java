package dev.alconautics.forge120;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Alconautics.ID)
public final class CourageEffect extends MobEffect {
    CourageEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xe3b65d);
        addAttributeModifier(Attributes.ATTACK_DAMAGE, "6755804b-ee26-4823-9bda-6bf952585f72", 3,
            AttributeModifier.Operation.ADDITION);
    }

    @Override public void addAttributeModifiers(LivingEntity entity, AttributeMap attributes, int amplifier) {
        super.addAttributeModifiers(entity, attributes, amplifier);
        entity.setAbsorptionAmount(Math.max(entity.getAbsorptionAmount(), 4 * (amplifier + 1)));
    }

    @Override public void removeAttributeModifiers(LivingEntity entity, AttributeMap attributes, int amplifier) {
        super.removeAttributeModifiers(entity, attributes, amplifier);
        entity.setAbsorptionAmount(Math.max(0, entity.getAbsorptionAmount() - 4 * (amplifier + 1)));
    }

    @SubscribeEvent public static void mine(PlayerEvent.BreakSpeed event) {
        var effect = event.getEntity().getEffect(Alconautics.COURAGE.get());
        if (effect != null) event.setNewSpeed(event.getNewSpeed() * (1 + .2f * (effect.getAmplifier() + 1)));
    }
}
