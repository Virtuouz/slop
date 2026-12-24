package io.github.virtuouz.slop.poi.planner.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Random;

/** A choice among several, with how often it wins. */
public record Weighted(String id, int weight) {
    public static final Codec<Weighted> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.required(Fields.ID, "id")
                                                    .forGetter(Weighted::id),
                                            Fields.optional(
                                                            Codec.intRange(1, 1_000_000),
                                                            "weight",
                                                            1)
                                                    .forGetter(Weighted::weight))
                                    .apply(instance, Weighted::new)));

    /** One of them, or an exception if there is none. */
    public static String pick(List<Weighted> choices, Random random) {
        int left = random.nextInt(choices.stream().mapToInt(Weighted::weight).sum());
        for (Weighted choice : choices) {
            left -= choice.weight;
            if (left < 0) {
                return choice.id;
            }
        }
        throw new IllegalStateException("The weights don't add up");
    }
}
