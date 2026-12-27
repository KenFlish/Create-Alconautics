package dev.alconautics;

import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;

public enum Tincture {
    DANDELION(() -> Content.GROW,400,0xfff2ae33),
    BERRY(() -> Content.SHRINK,1200,0xffd74a77),
    HERBAL(() -> Content.VIGOUR,1800,0xffbbdf83);

    private final Supplier<Holder<MobEffect>> effect;
    private final int baseDuration;
    private final int tint;

    Tincture(Supplier<Holder<MobEffect>> effect,int baseDuration,int tint) {
        this.effect=effect;
        this.baseDuration=baseDuration;
        this.tint=tint;
    }

    public String id() { return name().toLowerCase(Locale.ROOT)+"_tincture"; }
    public Holder<MobEffect> effect() { return effect.get(); }
    public int baseDuration() { return baseDuration; }
    public int tint() { return tint; }
}
