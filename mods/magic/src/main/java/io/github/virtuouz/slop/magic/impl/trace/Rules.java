package io.github.virtuouz.slop.magic.impl.trace;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;

/**
 * How strict the judge is. Distances are in halves of the sigil's square: 0.1 is a twentieth of its
 * width.
 *
 * @param tolerance multiplies all distances: 2 forgives twice as much
 * @param rough how far a trace may be from the sigil on average to pass at all
 * @param worst how many times as far it may be where it fits worst
 * @param flawlessPace the most seconds a flawless trace takes for each half of the square's width
 */
public record Rules(
        double tolerance,
        double rough,
        double clean,
        double flawless,
        double worst,
        double flawlessPace) {
    public static final Rules DEFAULT = new Rules(1, 0.16, 0.07, 0.032, 1.8, 0.7);

    public static final Codec<Rules> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    setting("tolerance", 0.1, 5, DEFAULT.tolerance)
                                            .forGetter(Rules::tolerance),
                                    setting("rough_distance", 0, 1, DEFAULT.rough)
                                            .forGetter(Rules::rough),
                                    setting("clean_distance", 0, 1, DEFAULT.clean)
                                            .forGetter(Rules::clean),
                                    setting("flawless_distance", 0, 1, DEFAULT.flawless)
                                            .forGetter(Rules::flawless),
                                    setting("worst_factor", 1, 10, DEFAULT.worst)
                                            .forGetter(Rules::worst),
                                    setting(
                                                    "flawless_seconds_per_length",
                                                    0.05,
                                                    60,
                                                    DEFAULT.flawlessPace)
                                            .forGetter(Rules::flawlessPace))
                            .apply(i, Rules::new));

    private static MapCodec<Double> setting(String name, double min, double max, double value) {
        return Settings.setting(name, DataCodecs.number(name, min, max), value);
    }

    /** The best grade for these distances. */
    Grade grade(double average, double farthest) {
        if (within(flawless, average, farthest)) {
            return Grade.FLAWLESS;
        }
        if (within(clean, average, farthest)) {
            return Grade.CLEAN;
        }
        return within(rough, average, farthest) ? Grade.ROUGH : Grade.FAILED;
    }

    private boolean within(double limit, double average, double farthest) {
        return average <= limit * tolerance && farthest <= limit * tolerance * worst;
    }

    /** How far off the sigil the pen may be before it does harm. */
    public double reach() {
        return rough * tolerance * worst;
    }
}
