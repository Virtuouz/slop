package io.github.virtuouz.slop.core.client.scene;

import io.github.virtuouz.slop.core.api.scene.SceneStep;

/** What a player sees and hears of a step type. Register it with {@link ClientScenes}. */
@FunctionalInterface
public interface StepPresenter<S extends SceneStep> {
    /**
     * The clock has reached the step.
     *
     * @param late ticks since it happened, more than none for those who came after: show what is
     *     left of it, from there
     */
    void present(ClientScene scene, S step, int late);

    /**
     * The scene is over or left behind, or starts again from another time.
     *
     * @param completed it ran to its end
     */
    default void stop(ClientScene scene, S step, boolean completed) {}
}
