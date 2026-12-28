package io.github.virtuouz.slop.bosses.attack;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.config.Settings;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/** Every {@link Measure} there is. Ours are here; mods add their own with {@link #register}. */
public final class Measures {
    private static final Map<ResourceLocation, Measure<?>> ALL = new ConcurrentHashMap<>();
    private static final double USUAL_RADIUS = 6;
    private static final double USUAL_SECONDS = 3;
    // Chunks this near to a boss that ticks are always there.
    private static final double MOST_REACH = 32;

    static {
        // Where the target is
        simple("distance", around -> target(around, around.boss()::distanceTo));
        simple("angle", around -> target(around, one -> angle(around.boss(), one)));
        simple("health", around -> target(around, Measures::health));
        // The players who stand
        simple("players", around -> around.standing().size());
        with("near", "radius", 0.5, 128, USUAL_RADIUS, Measures::near);
        with("together", "radius", 0.5, 128, USUAL_RADIUS, Measures::together);
        simple(
                "weakest",
                around ->
                        around.standing().stream()
                                .mapToDouble(Measures::health)
                                .min()
                                .orElse(Double.NaN));
        simple("hiding", around -> count(around, player -> !around.sees(player)));
        with(
                        "healing",
                        "seconds",
                        0,
                        60,
                        USUAL_SECONDS,
                        (around, seconds) -> count(around, one -> around.healed(one, seconds)))
                .watches();
        with(
                        "shooting",
                        "seconds",
                        0,
                        60,
                        USUAL_SECONDS,
                        (around, seconds) -> count(around, one -> around.shot(one, seconds)))
                .watches();
        with("crowded", "radius", 0.5, 128, 3, Measures::crowded);
        with("spread", "radius", 0.5, 128, 9, Measures::spread);
        // And those who don't
        simple("down", around -> around.down().size());
        // The boss itself
        simple("own_health", around -> health(around.boss()));
        simple(
                "followers_lost",
                around -> around.boss().followers().count() - around.boss().followers().up());
        register(
                new Measure<>(
                        SlopBosses.id("after"),
                        Settings.setting("attacks", Codec.STRING.listOf(), List.<String>of())
                                .codec(),
                        (around, attacks) -> attacks.contains(around.last()) ? 1 : 0));
        register(
                new Measure<>(
                        SlopBosses.id("held_back"),
                        Settings.setting("sort", Codec.STRING, "").codec(),
                        (around, sort) -> around.heldBack(sort) ? 1 : 0));
        with("space", "reach", 1, MOST_REACH, 12, Surroundings::space);
    }

    private Measures() {}

    /** While the mod starts, before any file is read. */
    public static <S> Measure<S> register(Measure<S> measure) {
        if (ALL.putIfAbsent(measure.id(), measure) != null) {
            throw new IllegalStateException(measure.id() + " is registered twice");
        }
        return measure;
    }

    @Nullable
    public static Measure<?> get(ResourceLocation id) {
        return ALL.get(id);
    }

    private static void simple(String name, ToDoubleFunction<Surroundings> reading) {
        register(
                new Measure<>(
                        SlopBosses.id(name),
                        Codec.unit(Unit.INSTANCE),
                        (around, none) -> reading.applyAsDouble(around)));
    }

    private static Measure<Double> with(
            String name,
            String setting,
            double least,
            double most,
            double usual,
            Measure.Reading<Double> reading) {
        return register(
                new Measure<>(
                        SlopBosses.id(name),
                        Settings.setting(setting, Codec.doubleRange(least, most), usual).codec(),
                        reading));
    }

    private static double target(Surroundings around, ToDoubleFunction<LivingEntity> reading) {
        LivingEntity target = around.target();
        return target == null ? Double.NaN : reading.applyAsDouble(target);
    }

    private static double count(Surroundings around, Predicate<ServerPlayer> which) {
        return around.standing().stream().filter(which).count();
    }

    private static double health(LivingEntity one) {
        return one.getHealth() / one.getMaxHealth();
    }

    /** From 0 before its face to 180 behind its back. */
    private static double angle(Boss boss, LivingEntity target) {
        double x = target.getX() - boss.getX();
        double z = target.getZ() - boss.getZ();
        float way = (float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90;
        return Math.abs(Mth.wrapDegrees(way - boss.getYRot()));
    }

    private static double near(Surroundings around, double radius) {
        return count(around, one -> around.boss().distanceToSqr(one) <= radius * radius);
    }

    /** The share of those who stand that is so near. */
    private static double crowded(Surroundings around, double radius) {
        int all = around.standing().size();
        return all == 0 ? Double.NaN : near(around, radius) / all;
    }

    /** How many degrees round the boss those within the radius take up: 0 for one alone. */
    private static double spread(Surroundings around, double radius) {
        Boss boss = around.boss();
        return spread(
                around.standing().stream()
                        .filter(one -> boss.distanceToSqr(one) <= radius * radius)
                        .mapToDouble(one ->
                                Mth.atan2(one.getZ() - boss.getZ(), one.getX() - boss.getX())
                                        * Mth.RAD_TO_DEG)
                        .toArray());
    }

    /** The whole circle without its widest gap, or NaN without any. */
    static double spread(double[] degrees) {
        if (degrees.length == 0) {
            return Double.NaN;
        }
        double[] sorted = degrees.clone();
        Arrays.sort(sorted);
        double gap = sorted[0] + 360 - sorted[sorted.length - 1];
        for (int i = 1; i < sorted.length; i++) {
            gap = Math.max(gap, sorted[i] - sorted[i - 1]);
        }
        return 360 - gap;
    }

    /** How many the largest group has: of all players, the one with the most others about them. */
    private static double together(Surroundings around, double radius) {
        long most = 0;
        for (ServerPlayer middle : around.standing()) {
            long group =
                    around.standing().stream()
                            .filter(one -> middle.distanceToSqr(one) <= radius * radius)
                            .count();
            most = Math.max(most, group);
        }
        return most;
    }
}
