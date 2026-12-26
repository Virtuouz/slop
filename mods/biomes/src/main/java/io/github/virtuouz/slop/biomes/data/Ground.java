package io.github.virtuouz.slop.biomes.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import java.util.Optional;

/**
 * The blocks of the land, each written as in commands, such as {@code minecraft:basalt[axis=y]}.
 * Where nothing is given, the ground is what the dimension has.
 *
 * @param depth how many blocks of {@code below} are under the top one
 * @param cliff on steep land, instead of top and below
 * @param underWater under any fluid, instead of top and below
 * @param patches other blocks for the top, the first that fits
 */
public record Ground(
        Optional<String> top,
        Optional<String> below,
        int depth,
        Optional<String> cliff,
        Optional<String> underWater,
        Map<String, Patch> patches) {
    /** Deeper than this the ground is never ours, which the rule in the world relies on. */
    public static final int DEEPEST = 15;

    /**
     * Where a noise of the game lies between two values.
     *
     * @param noise an id in {@code worldgen/noise}
     */
    public record Patch(String noise, double min, double max) {
        private static final Codec<Patch> CODEC =
                Fields.strict(
                        RecordCodecBuilder.mapCodec(instance ->
                                instance.group(
                                                Fields.optional(
                                                                Fields.ID,
                                                                "noise",
                                                                "minecraft:surface")
                                                        .forGetter(Patch::noise),
                                                Fields.optional(
                                                                Codec.DOUBLE,
                                                                "min",
                                                                -Double.MAX_VALUE)
                                                        .forGetter(Patch::min),
                                                Fields.optional(
                                                                Codec.DOUBLE,
                                                                "max",
                                                                Double.MAX_VALUE)
                                                        .forGetter(Patch::max))
                                        .apply(instance, Patch::new)));
    }

    static final Codec<Ground> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.optional(Codec.STRING, "top")
                                                    .forGetter(Ground::top),
                                            Fields.optional(Codec.STRING, "below")
                                                    .forGetter(Ground::below),
                                            Fields.optional(Codec.intRange(0, DEEPEST), "depth", 3)
                                                    .forGetter(Ground::depth),
                                            Fields.optional(Codec.STRING, "cliff")
                                                    .forGetter(Ground::cliff),
                                            Fields.optional(Codec.STRING, "under_water")
                                                    .forGetter(Ground::underWater),
                                            Fields.optional(
                                                            Codec.unboundedMap(
                                                                    Codec.STRING, Patch.CODEC),
                                                            "patches",
                                                            Map.of())
                                                    .forGetter(Ground::patches))
                                    .apply(instance, Ground::new)));
}
