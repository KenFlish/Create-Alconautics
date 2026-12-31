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

    public static void appendShot(net.minecraft.world.item.ItemStack source, java.util.List<Component> out, float tickRate) {
        if (source.getItem() instanceof MoonshineItem moonshine) {
            int level = moonshine.drink.variant().quality();
            out.add(quality("tooltip.alconautics.moonshine_quality", level));
            out.add(effect(new MobEffectInstance(Content.COURAGE, moonshine.drink.variant().ticks() / 2), tickRate));
            if (level == 1)
                out.add(effect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.CONFUSION, 50), tickRate));
        } else if (source.getItem() instanceof TinctureItem tincture) {
            out.add(quality("tooltip.alconautics.tincture_quality", TinctureAge.quality(source)));
            out.add(effect(new MobEffectInstance(tincture.kind.effect(), TinctureAge.duration(source, tincture.kind) / 2,
                TinctureAge.amplifier(source)), tickRate));
        } else if (source.has(net.minecraft.core.component.DataComponents.POTION_CONTENTS)) {
            var potion = source.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
            for (var value : potion.getAllEffects()) {
                int ticks = value.isInfiniteDuration() ? -1 : Math.max(1, value.getDuration() / 2);
                out.add(effect(new MobEffectInstance(value.getEffect(), ticks, value.getAmplifier()), tickRate));
            }
        }
    }

    public static void append(Drink drink,Consumer<Component> out,float tickRate) {
        out.accept(effect(new MobEffectInstance(Content.COURAGE,drink.variant().ticks()),tickRate));
    }
}
