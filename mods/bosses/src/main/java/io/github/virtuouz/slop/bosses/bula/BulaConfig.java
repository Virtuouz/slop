package io.github.virtuouz.slop.bosses.bula;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * The numbers of Bula's fight. Distances are in blocks, speeds in blocks a second, and damage is
 * before armor.
 */
public record BulaConfig(Gaze gaze, Vortex vortex) {
    /**
     * The All-Seeing Gaze.
     *
     * @param warnSeconds the ray stands still for so long before it hunts
     * @param acceleration how fast it changes its way, in blocks a second each second. It is heavy:
     *     whoever runs through it leaves it behind
     * @param freeSeconds in the ray that cost nothing, so that running through it does not
     * @param damageGrowth added with each further hit in a row
     * @param switchSeconds until it goes after another player, from the second phase on
     */
    public record Gaze(
            double warnSeconds,
            double seconds,
            double speed,
            double acceleration,
            double radius,
            double freeSeconds,
            double hitSeconds,
            double damage,
            double damageGrowth,
            double switchSeconds) {
        static final Gaze DEFAULT = new Gaze(2, 6, 7.6, 11, 1.1, 0.25, 0.5, 10, 4, 2.5);

        static final Codec<Gaze> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        // The animation opens the eye in this time.
                                        number("warn_seconds", 1, 10, DEFAULT.warnSeconds)
                                                .forGetter(Gaze::warnSeconds),
                                        number("seconds", 1, 30, DEFAULT.seconds)
                                                .forGetter(Gaze::seconds),
                                        number("speed", 0, 40, DEFAULT.speed)
                                                .forGetter(Gaze::speed),
                                        number("acceleration", 0.1, 200, DEFAULT.acceleration)
                                                .forGetter(Gaze::acceleration),
                                        number("radius", 0.2, 6, DEFAULT.radius)
                                                .forGetter(Gaze::radius),
                                        number("free_seconds", 0, 5, DEFAULT.freeSeconds)
                                                .forGetter(Gaze::freeSeconds),
                                        number("hit_seconds", 0.05, 10, DEFAULT.hitSeconds)
                                                .forGetter(Gaze::hitSeconds),
                                        number("damage", 0, 1000, DEFAULT.damage)
                                                .forGetter(Gaze::damage),
                                        number("damage_growth", 0, 1000, DEFAULT.damageGrowth)
                                                .forGetter(Gaze::damageGrowth),
                                        number("switch_seconds", 0.5, 60, DEFAULT.switchSeconds)
                                                .forGetter(Gaze::switchSeconds))
                                .apply(i, Gaze::new));
    }

    /**
     * Vortex of Will.
     *
     * @param warnSeconds the spiral lies on the ground before it pulls
     * @param pullSeconds from the first pull to the burst
     * @param burstRadius who is within it when it bursts is hit
     * @param damage in the middle
     * @param edgeDamage at the edge of the burst
     * @param throwStrength of the knockback away from the middle
     */
    public record Vortex(
            double warnSeconds,
            double pullSeconds,
            double burstRadius,
            double damage,
            double edgeDamage,
            double throwStrength) {
        static final Vortex DEFAULT = new Vortex(1.5, 2.5, 6.5, 40, 18, 1.2);

        static final Codec<Vortex> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        number("warn_seconds", 0.5, 10, DEFAULT.warnSeconds)
                                                .forGetter(Vortex::warnSeconds),
                                        number("pull_seconds", 0.5, 20, DEFAULT.pullSeconds)
                                                .forGetter(Vortex::pullSeconds),
                                        number("burst_radius", 1, 20, DEFAULT.burstRadius)
                                                .forGetter(Vortex::burstRadius),
                                        number("damage", 0, 1000, DEFAULT.damage)
                                                .forGetter(Vortex::damage),
                                        number("edge_damage", 0, 1000, DEFAULT.edgeDamage)
                                                .forGetter(Vortex::edgeDamage),
                                        number("throw_strength", 0, 5, DEFAULT.throwStrength)
                                                .forGetter(Vortex::throwStrength))
                                .apply(i, Vortex::new));
    }

    public static final BulaConfig DEFAULT = new BulaConfig(Gaze.DEFAULT, Vortex.DEFAULT);

    public static final Codec<BulaConfig> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("all_seeing_gaze", Gaze.CODEC, DEFAULT.gaze)
                                            .forGetter(BulaConfig::gaze),
                                    Settings.setting("vortex_of_will", Vortex.CODEC, DEFAULT.vortex)
                                            .forGetter(BulaConfig::vortex))
                            .apply(i, BulaConfig::new));

    private static MapCodec<Double> number(String name, double min, double max, double usual) {
        return Settings.setting(name, Codec.doubleRange(min, max), usual);
    }
}
