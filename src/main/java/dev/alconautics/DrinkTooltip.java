package dev.alconautics;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;

public final class DrinkTooltip {
    private static final ResourceLocation QUALITY_FONT=ResourceLocation.fromNamespaceAndPath(Alconautics.ID,"moonshine_quality");

    private DrinkTooltip() {}

    public static Component quality(String key,int level) {
        var text=Component.translatable(key).withStyle(ChatFormatting.GOLD).append(" ");
        for (int i=0;i<3;i++) {
            text.append(Component.literal(i<level?"\uE000":"\uE001")
                .withStyle(style -> style.withFont(QUALITY_FONT).withColor(0xffffff)));
        }
        return text;
    }

    public static Component effect(MobEffectInstance effect,float tickRate) {
        Component name=Component.translatable(effect.getDescriptionId());
        if (effect.getAmplifier()>0) {
            name=Component.translatable("potion.withAmplifier",name,Component.translatable("potion.potency."+effect.getAmplifier()));
        }
        return Component.translatable("potion.withDuration",name,MobEffectUtil.formatDuration(effect,1,tickRate))
            .withStyle(effect.getEffect().value().getCategory().getTooltipFormatting());
    }

    public static void append(Drink drink,Consumer<Component> out,float tickRate) {
        out.accept(effect(new MobEffectInstance(Content.COURAGE,drink.variant().ticks()),tickRate));
    }
}
