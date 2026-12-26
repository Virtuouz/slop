package io.github.virtuouz.slop.biomes.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import net.minecraft.world.level.levelgen.GenerationStep;

/**
 * What grows and lies there: placed features, of the game or of a data pack, each with the step it
 * belongs to. Their order within a step isn't the file's to choose, see {@code GrowthOrder}. Trees
 * and rocks from parts (#382) will be a field of their own here, which becomes placed features too.
 *
 * @param caves which carvers of the game cut the land
 */
public record Growth(Map<String, GenerationStep.Decoration> features, Map<String, Boolean> caves) {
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
                                                    .forGetter(Growth::caves))
                                    .apply(instance, Growth::new)));
}
