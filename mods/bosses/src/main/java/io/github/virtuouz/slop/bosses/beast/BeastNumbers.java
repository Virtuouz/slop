package io.github.virtuouz.slop.bosses.beast;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.config.Settings;

/**
 * What her file says of herself, under {@code boss}: how she moves between her attacks. Distances
 * are in blocks and speeds in blocks a second.
 *
 * @param preySeconds after so long on one player she turns to another at the next chance
 * @param runSpeed also how fast she circles
 * @param circleDistance how far from her prey she goes round it
 * @param circleSeconds how long one stretch of that takes, before she stops dead
 * @param stillSeconds how long she then stands
 * @param stuckSeconds after so long without a way to her prey she goes through a pool
 */
record BeastNumbers(
        double preySeconds,
        double runSpeed,
        double circleDistance,
        double circleSeconds,
        double stillSeconds,
        double stuckSeconds) {
    static final BeastNumbers USUAL = new BeastNumbers(8, 7.2, 5, 0.7, 0.35, 1.5);

    static final Codec<BeastNumbers> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    number("prey_seconds", 0.5, 600, USUAL.preySeconds)
                                            .forGetter(BeastNumbers::preySeconds),
                                    number("run_speed", 0.5, 20, USUAL.runSpeed)
                                            .forGetter(BeastNumbers::runSpeed),
                                    number("circle_distance", 2, 16, USUAL.circleDistance)
                                            .forGetter(BeastNumbers::circleDistance),
                                    number("circle_seconds", 0, 10, USUAL.circleSeconds)
                                            .forGetter(BeastNumbers::circleSeconds),
                                    number("still_seconds", 0, 10, USUAL.stillSeconds)
                                            .forGetter(BeastNumbers::stillSeconds),
                                    number("stuck_seconds", 0.5, 60, USUAL.stuckSeconds)
                                            .forGetter(BeastNumbers::stuckSeconds))
                            .apply(i, BeastNumbers::new));

    static BeastNumbers of(Boss boss) {
        BeastNumbers numbers = boss.attacks().numbers(BeastNumbers.class);
        return numbers == null ? USUAL : numbers;
    }

    static MapCodec<Double> number(String name, double min, double max, double usual) {
        return Settings.setting(name, Codec.doubleRange(min, max), usual);
    }

    static MapCodec<Integer> count(String name, int min, int max, int usual) {
        return Settings.setting(name, Codec.intRange(min, max), usual);
    }
}
