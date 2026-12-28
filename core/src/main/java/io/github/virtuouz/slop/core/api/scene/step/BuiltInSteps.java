package io.github.virtuouz.slop.core.api.scene.step;

import io.github.virtuouz.slop.core.api.scene.SceneSteps;

/** The step types that need nothing but this mod. */
public final class BuiltInSteps {
    private BuiltInSteps() {}

    public static void register() {
        SceneSteps.register(PlaceEntityStep.TYPE, PlaceEntityStep.CODEC);
        SceneSteps.register(SkyStep.TYPE, SkyStep.CODEC);
        SceneSteps.register(TitleStep.TYPE, TitleStep.CODEC);
        SceneSteps.register(SoundStep.TYPE, SoundStep.CODEC);
        SceneSteps.register(WaitStep.TYPE, WaitStep.CODEC);
    }
}
