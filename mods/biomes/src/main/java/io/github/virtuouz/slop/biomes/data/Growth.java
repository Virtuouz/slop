package io.github.virtuouz.slop.biomes.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import net.minecraft.world.level.levelgen.GenerationStep;

/**
 * What grows and lies there: placed features, of the game or of a data pack, each with the step it
 * belongs to. Their order within a step isn't the file's to choose, see {@code GrowthOrder}. Trees
 * and rocks from parts are {@link Thing}s, which the game knows nothing of.
 *
 * @param caves which carvers of the game cut the land
 * @param things trees, rocks and more from parts, by the id of their file, and where they stand
 */
public record Growth(
        Map<String, GenerationStep.Decoration> features,
        Map<String, Boolean> caves,
        Map<String, Stand> things) {
    static final Codec<Growth> CODEC =
            Fields.strict(
                    RecordCodecBuilder.mapCodec(instance ->
                            instance.group(
                                            Fields.optional(
                                                            Codec.unboundedMap(
                                                                    Fields.ID,
                                                                    GenerationStep.Decoration
                                                                            .CODEC),
                                                            "features",
                                                            Map.of())
                                                    .forGetter(Growth::features),
                                            Fields.optional(
                                                            Codec.unboundedMap(
                                                                    Fields.ID, Codec.BOOL),
                                                            "caves",
                                                            Map.of())
                                                    .forGetter(Growth::caves),
                                            Fields.optional(
                                                            Codec.unboundedMap(
                                                                    Fields.ID, Stand.CODEC),
                                                            "things",
                                                            Map.of())
                                                    .forGetter(Growth::things))
                                    .apply(instance, Growth::new)));
}
