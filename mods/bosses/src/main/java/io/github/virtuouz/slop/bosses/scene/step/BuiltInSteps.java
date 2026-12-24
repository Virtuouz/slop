package io.github.virtuouz.slop.bosses.scene.step;

import io.github.virtuouz.slop.bosses.scene.SceneSteps;

/** The step types that need nothing but this mod. */
public final class BuiltInSteps {
    private BuiltInSteps() {}

    public static void register() {
        SceneSteps.register(AnimationStep.TYPE, AnimationStep.CODEC);
        SceneSteps.register(PlaceEntityStep.TYPE, PlaceEntityStep.CODEC);
        SceneSteps.register(ShakeStep.TYPE, ShakeStep.CODEC);
        SceneSteps.register(TitleStep.TYPE, TitleStep.CODEC);
        SceneSteps.register(SoundStep.TYPE, SoundStep.CODEC);
        SceneSteps.register(WaitStep.TYPE, WaitStep.CODEC);
    }
}
