package io.github.virtuouz.slop.core.api.scene;

import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * One thing that happens in a scene. A type is a record with a codec, registered with {@link
 * SceneSteps} in the common initializer: servers and players' games both read it.
 *
 * <p>What it does in the world goes in {@link #run}, which the server calls when its clock reaches
 * the step. What players see or hear of it goes in a presenter, registered on the client, which
 * works out from the clock alone how far along it is.
 */
public interface SceneStep {
    /** The id it was registered with. */
    ResourceLocation type();

    /** How long it shows for, in ticks. The scene lasts at least until then. */
    default int duration() {
        return 0;
    }

    /** Whether {@link #run} may return false. Players' games then don't run ahead of it. */
    default boolean mayHold() {
        return false;
    }

    /**
     * Does its part in the world. While it returns false the clock stands at this step, and it is
     * called again each tick, {@link StepContext#held} counting up. Once it has returned true it is
     * never called again in this run, not after a restart either.
     */
    default boolean run(StepContext context) {
        return true;
    }

    /**
     * A gate that has to be open for its scene to start, so that a closed one doesn't leave half an
     * entrance behind.
     */
    default Optional<ResourceLocation> gate() {
        return Optional.empty();
    }

    /** The scene is over, however it ended. Only for steps the run has reached. */
    default void ended(StepContext context, EndReason reason) {}

    /**
     * What is wrong with it, if anything, seen as part of its scene.
     *
     * @param placed the names of what earlier steps place; a step that places adds its own
     */
    default Optional<String> problem(Set<String> placed) {
        return Optional.empty();
    }
}
