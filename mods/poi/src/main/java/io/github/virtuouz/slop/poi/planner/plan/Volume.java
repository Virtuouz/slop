package io.github.virtuouz.slop.poi.planner.plan;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * A part of the outer shape.
 *
 * @param kind such as a tower, a hall or a side building
 */
public record Volume(String kind, Box box) {
    static final Codec<Volume> CODEC =
            RecordCodecBuilder.create(instance ->
                    instance.group(
                                    Codec.STRING.fieldOf("kind").forGetter(Volume::kind),
                                    Box.CODEC.fieldOf("box").forGetter(Volume::box))
                            .apply(instance, Volume::new));
}
