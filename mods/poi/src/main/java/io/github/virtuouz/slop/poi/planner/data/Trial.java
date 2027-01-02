package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/**
 * A {@code trial} file: who comes out of a trial spawner, and what it pays when they are all dead.
 *
 * @param mobs who comes, drawn anew each time
 * @param total how many for one player
 * @param more how many more for each further player
 * @param atOnce how many of them at the same time
 * @param rewards loot tables, one of which each player who fought gets
 * @param pause after how many minutes it can be fought again
 */
public record Trial(
        List<Weighted> mobs, int total, int more, int atOnce, List<Weighted> rewards, int pause) {
    /** The block that runs one. */
    public static final String SPAWNER = "minecraft:trial_spawner";

    public static final Codec<Trial> CODEC =
            Fields.strict(
                            RecordCodecBuilder.<Trial>mapCodec(instance ->
                                    instance.group(
                                                    Fields.required(
                                                                    Weighted.CODEC.listOf(1, 32),
                                                                    "mobs")
                                                            .forGetter(Trial::mobs),
                                                    Fields.optional(
                                                                    Codec.intRange(1, 64),
                                                                    "total",
                                                                    6)
                                                            .forGetter(Trial::total),
                                                    Fields.optional(
                                                                    Codec.intRange(0, 16),
                                                                    "more",
                                                                    2)
                                                            .forGetter(Trial::more),
                                                    Fields.optional(
                                                                    Codec.intRange(1, 16),
                                                                    "at_once",
                                                                    2)
                                                            .forGetter(Trial::atOnce),
                                                    Fields.required(
                                                                    Weighted.CODEC.listOf(1, 32),
                                                                    "rewards")
                                                            .forGetter(Trial::rewards),
                                                    Fields.optional(
                                                                    Codec.intRange(1, 1440),
                                                                    "pause",
                                                                    30)
                                                            .forGetter(Trial::pause))
                                            .apply(instance, Trial::new)))
                    .validate(trial ->
                            trial.atOnce > trial.total
                                    ? DataResult.error(() -> "at_once: more than total")
                                    : DataResult.success(trial));
}
