package io.github.virtuouz.slop.bosses.scene.step;

import io.github.virtuouz.slop.core.api.scene.SceneSteps;

public final class BossSteps {
    private BossSteps() {}

    public static void register() {
        SceneSteps.register(AnimationStep.TYPE, AnimationStep.CODEC);
        SceneSteps.register(ShakeStep.TYPE, ShakeStep.CODEC);
    }
}
