package io.github.virtuouz.slop.biomes.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;

/** What the player's game can add to the ordinary biome. Negative fog clears the air. */
public record Atmosphere(float fog, Optional<Integer> fogTop, float darken, float pulse) {
    public static final Atmosphere NONE = new Atmosphere(0, Optional.empty(), 0, 0);
    private static final Codec<Float> STRENGTH = Codec.floatRange(0, 1);

    public static final Codec<Atmosphere> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(i ->
                            i.group(
                                            Fields.optional(Codec.floatRange(-1, 1), "fog", 0F)
                                                    .forGetter(Atmosphere::fog),
                                            Fields.optional(Codec.INT, "fog_top")
                                                    .forGetter(Atmosphere::fogTop),
                                            Fields.optional(STRENGTH, "darken", 0F)
                                                    .forGetter(Atmosphere::darken),
                                            Fields.optional(STRENGTH, "pulse", 0F)
                                                    .forGetter(Atmosphere::pulse))
                                    .apply(i, Atmosphere::new)));

    /** Low fog loses its strength over the last sixteen blocks below its top. */
    public float fogAt(double y) {
        return fogTop.isEmpty() ? fog : fog * (float) Math.clamp((fogTop.get() - y) / 16, 0, 1);
    }
}
