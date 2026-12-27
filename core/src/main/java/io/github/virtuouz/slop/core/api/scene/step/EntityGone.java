package io.github.virtuouz.slop.core.api.scene.step;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.scene.SceneCondition;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import io.github.virtuouz.slop.core.api.scene.StepContext;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * What an earlier step placed has died or was removed. The scene must say {@code "when_removed":
 * "continue"}, or it ends then.
 */
public record EntityGone(String target) implements SceneCondition {
    static final ResourceLocation TYPE = Scenes.id("entity_gone");
    static final MapCodec<EntityGone> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(Codec.STRING.fieldOf("target").forGetter(EntityGone::target))
                            .apply(i, EntityGone::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public boolean met(StepContext context) {
        return context.gone(target);
    }

    @Override
    public Optional<String> problem(Set<String> placed) {
        return placed.contains(target)
                ? Optional.empty()
                : Optional.of("no earlier step places \"" + target + "\"");
    }
}
