package io.github.virtuouz.slop.core.api.scene;

import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** What a {@code wait} step waits for. Register types with {@link SceneConditions}. */
public interface SceneCondition {
    /** The id it was registered with. */
    ResourceLocation type();

    /** Asked on the server, each tick while waiting. */
    boolean met(StepContext context);

    /** As {@link SceneStep#problem}. */
    default Optional<String> problem(Set<String> placed) {
        return Optional.empty();
    }
}
