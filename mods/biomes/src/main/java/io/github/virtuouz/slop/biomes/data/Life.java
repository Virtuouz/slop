package io.github.virtuouz.slop.biomes.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import java.util.Optional;

/**
 * A missing table falls back to mobs, then to the dimension. An empty table stays empty.
 *
 * @param animals the chance of new land to have animals from the start
 */
public record Life(
        Optional<Map<String, Mob>> mobs,
        Optional<Map<String, Mob>> day,
        Optional<Map<String, Mob>> night,
        Optional<Map<String, Mob>> nether,
        Optional<Map<String, Mob>> end,
        float animals,
        double elites,
        Map<String, Double> families,
        Optional<String> boss) {
    /**
     * @param weight its share among the mobs of its kind
     * @param limit how many of this type a chunk may have before natural spawns stop
     * @param cost keeps its numbers down, as in the game's soul sand valley
     */
    public record Mob(int weight, Group group, Optional<Integer> limit, Optional<Cost> cost) {
        private static final Codec<Mob> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.optional(whole(0, 10_000), "weight", 10)
                                                        .forGetter(Mob::weight),
                                                Fields.optional(
                                                                Group.CODEC,
                                                                "group",
                                                                new Group(1, 4))
                                                        .forGetter(Mob::group),
                                                Fields.optional(whole(1, 10_000), "limit")
                                                        .forGetter(Mob::limit),
                                                Fields.optional(Cost.CODEC, "cost")
                                                        .forGetter(Mob::cost))
                                        .apply(instance, Mob::new)));
    }

    public record Group(int min, int max) {
        private static final Codec<Group> CODEC =
                Fields.strict(
                                RecordCodecBuilder.<Group>mapCodec(instance ->
                                        instance.group(
                                                        Fields.optional(whole(1, 64), "min", 1)
                                                                .forGetter(Group::min),
                                                        Fields.optional(whole(1, 64), "max", 4)
                                                                .forGetter(Group::max))
                                                .apply(instance, Group::new)))
                        .validate(group ->
                                group.min > group.max
                                        ? DataResult.error(() -> "min is more than max")
                                        : DataResult.success(group));
    }

    public record Cost(double budget, double charge) {
        private static final Codec<Cost> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Codec.doubleRange(0, Double.MAX_VALUE)
                                                        .fieldOf("budget")
                                                        .forGetter(Cost::budget),
                                                Codec.doubleRange(0, Double.MAX_VALUE)
                                                        .fieldOf("charge")
                                                        .forGetter(Cost::charge))
                                        .apply(instance, Cost::new)));
    }

    private static Codec<Integer> whole(int min, int max) {
        return Codec.doubleRange(min, max)
                .comapFlatMap(
                        value ->
                                value == Math.rint(value)
                                        ? DataResult.success(value.intValue())
                                        : DataResult.error(() -> "not a whole number: " + value),
                        Integer::doubleValue);
    }

    private static final Codec<Map<String, Mob>> TABLE = Codec.unboundedMap(Fields.ID, Mob.CODEC);
    private static final Codec<Double> FACTOR = Codec.doubleRange(0, 100);

    static final Codec<Life> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.optional(TABLE, "mobs").forGetter(Life::mobs),
                                            Fields.optional(TABLE, "day").forGetter(Life::day),
                                            Fields.optional(TABLE, "night").forGetter(Life::night),
                                            Fields.optional(TABLE, "nether")
                                                    .forGetter(Life::nether),
                                            Fields.optional(TABLE, "end").forGetter(Life::end),
                                            Fields.optional(
                                                            Codec.floatRange(0, 0.99F),
                                                            "animals",
                                                            0.1F)
                                                    .forGetter(Life::animals),
                                            Fields.optional(FACTOR, "elites", 1.0)
                                                    .forGetter(Life::elites),
                                            Fields.optional(
                                                            Codec.unboundedMap(Fields.ID, FACTOR),
                                                            "families",
                                                            Map.of())
                                                    .forGetter(Life::families),
                                            Fields.optional(Fields.ID, "boss")
                                                    .forGetter(Life::boss))
                                    .apply(instance, Life::new)));
}
