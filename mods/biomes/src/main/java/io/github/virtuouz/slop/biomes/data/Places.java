package io.github.virtuouz.slop.biomes.data;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import java.util.Optional;

/** An explicit chance of one also opts in to laying the biome's ground around a place. */
public record Places(
        Optional<Double> chance, Map<String, Double> kinds, Map<String, Double> styles) {
    public static final Places NONE = new Places(Optional.empty(), Map.of(), Map.of());

    public Places {
        kinds = Map.copyOf(kinds);
        styles = Map.copyOf(styles);
    }

    private static final Codec<Map<String, Double>> WEIGHTS =
            Codec.unboundedMap(Fields.ID, Codec.doubleRange(0, 100));

    private static final Codec<Places> RULES =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.optional(Codec.doubleRange(0, 1), "chance")
                                                    .forGetter(Places::chance),
                                            Fields.optional(WEIGHTS, "kinds", Map.of())
                                                    .forGetter(Places::kinds),
                                            Fields.optional(WEIGHTS, "styles", Map.of())
                                                    .forGetter(Places::styles))
                                    .apply(instance, Places::new)));

    // Before places had rules, files could list ids with true. Those lists still do nothing.
    static final Codec<Places> CODEC =
            Codec.either(RULES, Codec.unboundedMap(Fields.ID, Codec.BOOL))
                    .xmap(choice -> choice.map(rules -> rules, old -> NONE), Either::left);
}
