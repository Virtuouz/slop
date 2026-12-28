package io.github.virtuouz.slop.core.api.scene.step;

import io.github.virtuouz.slop.core.api.scene.SceneConditions;

/** The condition types of this mod. */
public final class BuiltInConditions {
    private BuiltInConditions() {}

    public static void register() {
        SceneConditions.register(PlayerNear.TYPE, PlayerNear.CODEC);
        SceneConditions.register(EntityGone.TYPE, EntityGone.CODEC);
    }
}
