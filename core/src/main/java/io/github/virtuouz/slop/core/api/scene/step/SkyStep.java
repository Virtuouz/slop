package io.github.virtuouz.slop.core.api.scene.step;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.scene.SceneStep;
import net.minecraft.resources.ResourceLocation;

/** A temporary sky, with an optional stage for each phase of a longer scene. */
public record SkyStep(ResourceLocation sky, int stage, int duration, boolean sunrise)
        implements SceneStep {
    static final ResourceLocation TYPE = ResourceLocation.fromNamespaceAndPath("slop_core", "sky");
    static final MapCodec<SkyStep> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    ResourceLocation.CODEC.fieldOf("sky").forGetter(SkyStep::sky),
                                    Codec.intRange(0, 10000)
                                            .optionalFieldOf("stage", 0)
                                            .forGetter(SkyStep::stage),
                                    Codec.intRange(1, 10000000)
                                            .fieldOf("ticks")
                                            .forGetter(SkyStep::duration),
                                    Codec.BOOL
                                            .optionalFieldOf("sunrise", false)
                                            .forGetter(SkyStep::sunrise))
                            .apply(i, SkyStep::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }
}
