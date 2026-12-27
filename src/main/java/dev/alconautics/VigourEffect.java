package dev.alconautics;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

@EventBusSubscriber(modid=Alconautics.ID)
public final class VigourEffect extends MobEffect {
    public VigourEffect() {
        super(MobEffectCategory.BENEFICIAL,0xb5d879);
        addAttributeModifier(Attributes.MOVEMENT_SPEED,ResourceLocation.fromNamespaceAndPath(Alconautics.ID,"vigour_movement"),
            AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL,amplifier -> .10);
    }

    @SubscribeEvent
    public static void reduceDamage(LivingDamageEvent.Pre event) {
        var effect=event.getEntity().getEffect(Content.VIGOUR);
        if (effect==null) return;
        float retained=switch (effect.getAmplifier()) {
            case 0 -> .90f;
            case 1 -> .85f;
            default -> .82f;
        };
        event.setNewDamage(event.getNewDamage()*retained);
    }
}
