package io.github.virtuouz.slop.bosses.scene.step;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.scene.SceneDefinition;
import io.github.virtuouz.slop.bosses.scene.SceneStep;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;

/**
 * A title across the screen.
 *
 * @param seconds how long in all, of which {@code fade} coming and the same going
 */
public record TitleStep(Component title, Optional<Component> subtitle, double seconds, double fade)
        implements SceneStep {
    static final ResourceLocation TYPE = SlopBosses.id("title");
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
                                            .forGetter(TitleStep::fade))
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
