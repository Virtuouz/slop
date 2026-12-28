package io.github.virtuouz.slop.bosses.scene.step;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.core.api.scene.SceneDefinition;
import io.github.virtuouz.slop.core.api.scene.SceneStep;
import net.minecraft.resources.ResourceLocation;

/** Shakes the view, most at the origin and not at all at the scene's radius. */
public record ShakeStep(float strength, double seconds) implements SceneStep {
    public static final ResourceLocation TYPE = SlopBosses.id("shake");
    static final MapCodec<ShakeStep> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    Codec.floatRange(0, 1)
                                            .fieldOf("strength")
                                            .forGetter(ShakeStep::strength),
                                    Codec.doubleRange(0, 60)
                                            .fieldOf("seconds")
                                            .forGetter(ShakeStep::seconds))
                            .apply(i, ShakeStep::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public int duration() {
        return SceneDefinition.ticks(seconds);
    }
}
