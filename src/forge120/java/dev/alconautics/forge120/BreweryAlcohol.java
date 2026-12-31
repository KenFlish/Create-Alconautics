package dev.alconautics.forge120;

import java.lang.reflect.Method;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.fml.ModList;
import org.slf4j.LoggerFactory;

/** Access the counter used by Brewery 2.0's breathalyzer without changing native alcohol or its timers. */
public final class BreweryAlcohol {
    private BreweryAlcohol() {}

    public static void withCombinedReading(LivingEntity entity, Runnable read) {
        int extra = Alcohol.ownLevel(entity) + Alcohol.foreignLevel(entity, Alcohol.TIPSY);
        Object counter = extra > 0 ? counter(entity) : null;
        if (counter == null || !Access.change(Access.drink, counter, extra)) {
            read.run();
            return;
        }
        try {
            read.run();
        } finally {
            Access.change(Access.sober, counter, extra);
        }
    }

    public static void clear(LivingEntity entity) {
        sober(entity, Integer.MAX_VALUE, false);
    }

    static void soberOne(LivingEntity entity) {
        sober(entity, 1, true);
    }

    private static void sober(LivingEntity entity, int amount, boolean adjustEffect) {
        Object counter = counter(entity);
        if (counter == null) return;
        try {
            int drinks = (int) Access.level.invoke(counter);
            int removed = Math.min(drinks, amount);
            if (removed <= 0 || !Access.change(Access.sober, counter, removed)) return;
            if (adjustEffect) {
                var type = net.minecraftforge.registries.ForgeRegistries.MOB_EFFECTS.getValue(Alcohol.BREWERY);
                var old = type == null ? null : entity.getEffect(type);
                if (old != null) {
                    entity.removeEffect(type);
                    if (drinks > removed) {
                        boolean visible = (boolean) Access.drunk.invoke(counter);
                        entity.addEffect(new net.minecraft.world.effect.MobEffectInstance(type, old.getDuration(),
                            drinks - removed - 1, old.isAmbient(), visible, visible));
                    }
                }
            }
            if (entity instanceof ServerPlayer player) Access.sync.invoke(null, player, counter);
        } catch (ReflectiveOperationException exception) {
            Access.warn(exception);
        }
    }

    private static Object counter(LivingEntity entity) {
        if (!ModList.get().isLoaded("brewery") || Access.get == null
            || !Access.get.getDeclaringClass().isInstance(entity)) return null;
        try {
            return Access.get.invoke(entity);
        } catch (ReflectiveOperationException exception) {
            Access.warn(exception);
            return null;
        }
    }

    private static final class Access {
        private static final Method get;
        private static final Method level;
        private static final Method sync;
        private static final Method drunk;
        private static final Method drink;
        private static final Method sober;
        private static boolean warned;

        static {
            Method getter = null;
            Method nativeLevel = null;
            Method send = null;
            Method isDrunk = null;
            Method add = null;
            Method subtract = null;
            try {
                Class<?> player = Class.forName("net.satisfy.brewery.core.effect.alcohol.AlcoholPlayer");
                Method method = player.getMethod("brewery$getAlcohol");
                Class<?> level = method.getReturnType();
                add = level.getMethod("drink", int.class);
                subtract = level.getMethod("sober", int.class);
                nativeLevel = level.getMethod("getDrunkenness");
                isDrunk = level.getMethod("isDrunk");
                Class<?> manager = Class.forName("net.satisfy.brewery.core.effect.alcohol.AlcoholManager");
                send = manager.getMethod("syncAlcohol", ServerPlayer.class, level);
                getter = method;
            } catch (ReflectiveOperationException | LinkageError exception) {
                warn(exception);
            }
            get = getter;
            level = nativeLevel;
            sync = send;
            drunk = isDrunk;
            drink = add;
            sober = subtract;
        }

        private static boolean change(Method method, Object counter, int amount) {
            try {
                method.invoke(counter, amount);
                return true;
            } catch (ReflectiveOperationException exception) {
                warn(exception);
                return false;
            }
        }

        private static void warn(Throwable error) {
            if (warned) return;
            warned = true;
            LoggerFactory.getLogger(BreweryAlcohol.class).warn("Brewery's alcohol counter is unavailable", error);
        }
    }
}
