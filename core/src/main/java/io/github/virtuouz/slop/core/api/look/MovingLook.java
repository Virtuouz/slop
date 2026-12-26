package io.github.virtuouz.slop.core.api.look;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;

/**
 * What moves or shines in a model, from {@code assets/<namespace>/moving/<model>.json}. An item has
 * loops, a block has faces that shine; its flames move by the game's own {@code .mcmeta} files, as
 * a block's model is built into the world.
 *
 * @param still the picture of what stands still
 * @param shines the textures of the faces that are as bright at night as by day
 */
public record MovingLook(
        Optional<ResourceLocation> still, List<Loop> loops, List<ResourceLocation> shines) {
    public static final Codec<MovingLook> CODEC =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("still")
                                            .forGetter(MovingLook::still),
                                    Loop.CODEC
                                            .listOf()
                                            .optionalFieldOf("loops", List.of())
                                            .forGetter(MovingLook::loops),
                                    ResourceLocation.CODEC
                                            .listOf()
                                            .optionalFieldOf("shines", List.of())
                                            .forGetter(MovingLook::shines))
                            .apply(i, MovingLook::new));

    /**
     * @param frames a texture with the frames one under another. A pixel that is not quite solid,
     *     with an alpha from 128 to 254, shines in the dark
     * @param millis how long each frame shows
     */
    public record Loop(ResourceLocation frames, int millis) {
        static final Codec<Loop> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        ResourceLocation.CODEC
                                                .fieldOf("frames")
                                                .forGetter(Loop::frames),
                                        ExtraCodecs.POSITIVE_INT
                                                .fieldOf("millis")
                                                .forGetter(Loop::millis))
                                .apply(i, Loop::new));
    }
}
