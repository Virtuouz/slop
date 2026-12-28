package io.github.virtuouz.slop.core.api.scene.step;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.scene.SceneDefinition;
import io.github.virtuouz.slop.core.api.scene.SceneStep;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;

/**
 * A title across the screen.
 *
 * @param seconds how long in all, of which {@code fade} coming and the same going
 * @param style with Slop Titles it is a card in this style, which has times of its own, and the
 *     boss bar with a file of the same ID waits for it
 */
public record TitleStep(
        Component title,
        Optional<Component> subtitle,
        double seconds,
        double fade,
        Optional<ResourceLocation> style)
        implements SceneStep {
    static final ResourceLocation TYPE = Scenes.id("title");
    static final MapCodec<TitleStep> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    ComponentSerialization.CODEC
                                            .fieldOf("title")
                                            .forGetter(TitleStep::title),
                                    ComponentSerialization.CODEC
                                            .optionalFieldOf("subtitle")
                                            .forGetter(TitleStep::subtitle),
                                    Codec.doubleRange(0, 60)
                                            .optionalFieldOf("seconds", 3.5)
                                            .forGetter(TitleStep::seconds),
                                    Codec.doubleRange(0, 10)
                                            .optionalFieldOf("fade", 0.5)
                                            .forGetter(TitleStep::fade),
                                    ResourceLocation.CODEC
                                            .optionalFieldOf("style")
                                            .forGetter(TitleStep::style))
                            .apply(i, TitleStep::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public int duration() {
        return SceneDefinition.ticks(seconds);
    }
}
