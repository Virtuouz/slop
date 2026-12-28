package io.github.virtuouz.slop.core.api.scene.step;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.scene.SceneStep;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/**
 * Plays a sound that the game or a mod has.
 *
 * @param volume above 1 it carries farther
 * @param everywhere heard the same wherever one stands, rather than from the origin
 */
public record SoundStep(ResourceLocation sound, float volume, float pitch, boolean everywhere)
        implements SceneStep {
    static final ResourceLocation TYPE = Scenes.id("sound");
    static final MapCodec<SoundStep> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    ResourceLocation.CODEC
                                            .validate(name ->
                                                    BuiltInRegistries.SOUND_EVENT.containsKey(name)
                                                            ? DataResult.success(name)
                                                            : DataResult.error(() ->
                                                                    "no sound called " + name))
                                            .fieldOf("sound")
                                            .forGetter(SoundStep::sound),
                                    Codec.floatRange(0, 16)
                                            .optionalFieldOf("volume", 1F)
                                            .forGetter(SoundStep::volume),
                                    Codec.floatRange(0.5F, 2)
                                            .optionalFieldOf("pitch", 1F)
                                            .forGetter(SoundStep::pitch),
                                    Codec.BOOL
                                            .optionalFieldOf("everywhere", false)
                                            .forGetter(SoundStep::everywhere))
                            .apply(i, SoundStep::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }
}
