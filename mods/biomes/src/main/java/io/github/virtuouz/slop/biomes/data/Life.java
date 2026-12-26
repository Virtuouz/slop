package io.github.virtuouz.slop.biomes.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import java.util.Optional;

/**
 * Who lives there. Whether a mob comes at night, in water or as an animal is the mob's own matter.
 *
 * @param animals the chance of new land to have animals from the start
 */
public record Life(Map<String, Mob> mobs, float animals) {
    /**
     * @param weight its share among the mobs of its kind
     * @param cost keeps its numbers down, as in the game's soul sand valley
     */
    public record Mob(int weight, Group group, Optional<Cost> cost) {
        private static final Codec<Mob> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.optional(
                                                                Codec.intRange(0, 10_000),
                                                                "weight",
                                                                10)
                                                        .forGetter(Mob::weight),
                                                Fields.optional(
                                                                Group.CODEC,
                                                                "group",
                                                                new Group(1, 4))
                                                        .forGetter(Mob::group),
                                                Fields.optional(Cost.CODEC, "cost")
                                                        .forGetter(Mob::cost))
                                        .apply(instance, Mob::new)));
    }

    public record Group(int min, int max) {
        private static final Codec<Group> CODEC =
                Fields.strict(
                                RecordCodecBuilder.<Group>mapCodec(instance ->
                                        instance.group(
                                                        Fields.optional(
                                                                        Codec.intRange(1, 64),
                                                                        "min",
                                                                        1)
                                                                .forGetter(Group::min),
                                                        Fields.optional(
                                                                        Codec.intRange(1, 64),
                                                                        "max",
                                                                        4)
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
                                                Codec.DOUBLE
                                                        .fieldOf("budget")
                                                        .forGetter(Cost::budget),
                                                Codec.DOUBLE
                                                        .fieldOf("charge")
                                                        .forGetter(Cost::charge))
                                        .apply(instance, Cost::new)));
    }

    static final Codec<Life> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.optional(
                                                            Codec.unboundedMap(
                                                                    Fields.ID, Mob.CODEC),
                                                            "mobs",
                                                            Map.of())
                                                    .forGetter(Life::mobs),
                                            Fields.optional(
                                                            Codec.floatRange(0, 0.99F),
                                                            "animals",
                                                            0.1F)
                                                    .forGetter(Life::animals))
                                    .apply(instance, Life::new)));
}
