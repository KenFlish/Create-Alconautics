package dev.alconautics;

import java.util.List;

public record Drink(Kind kind, Variant variant) {
    public static final long BARREL_AGING_TICKS = 24000;
    public enum Kind { SUGAR, FRUIT, VEGETABLE, GRAIN;
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    }
    public enum Variant { NORMAL, LONG, STRONG, AGED;
        public int quality() { return this == NORMAL ? 1 : this == AGED ? 3 : 2; }
        public String suffix() { return this == NORMAL ? "" : "_" + name().toLowerCase(java.util.Locale.ROOT); }
        public int ticks() { return 3600+1200*(quality()-1); }
    }
    private static final Drink[][] BY_KIND = new Drink[Kind.values().length][Variant.values().length];

    public static Drink of(Kind kind, Variant variant) {
        return BY_KIND[kind.ordinal()][variant.ordinal()];
    }

    public String id() { return kind.id() + "_moonshine" + variant.suffix(); }
    public Drink matured() {
        // Legacy spirits in existing saves still mature into the current unified moonshine.
        return switch (variant) {
            case NORMAL -> of(Kind.GRAIN, Variant.STRONG);
            case LONG -> of(Kind.GRAIN, Variant.AGED);
            default -> null;
        };
    }
    public static final List<Drink> ALL = List.of(
        new Drink(Kind.SUGAR, Variant.NORMAL), new Drink(Kind.SUGAR, Variant.LONG), new Drink(Kind.SUGAR, Variant.STRONG),
        new Drink(Kind.FRUIT, Variant.NORMAL), new Drink(Kind.FRUIT, Variant.LONG), new Drink(Kind.FRUIT, Variant.STRONG),
        new Drink(Kind.VEGETABLE, Variant.NORMAL),
        new Drink(Kind.GRAIN, Variant.NORMAL),new Drink(Kind.GRAIN, Variant.LONG),new Drink(Kind.GRAIN, Variant.STRONG), new Drink(Kind.GRAIN, Variant.AGED));
    static {
        for (Drink drink:ALL) BY_KIND[drink.kind().ordinal()][drink.variant().ordinal()]=drink;
    }
}
