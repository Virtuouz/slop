package io.github.virtuouz.slop.core.client.scene;

import io.github.virtuouz.slop.core.api.scene.step.SoundStep;
import io.github.virtuouz.slop.core.api.scene.step.TitleStep;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** The steps of this mod that are only seen or heard. */
final class BuiltInPresenters {
    // A sound can't be started in its middle: later than this it isn't played at all.
    private static final int SOUND_LATE = 10;

    private BuiltInPresenters() {}

    static void register() {
        ClientScenes.present(SoundStep.class, BuiltInPresenters::sound);
        ClientScenes.present(TitleStep.class, new TitlePresenter());
    }

    private static void sound(ClientScene scene, SoundStep step, int late) {
        if (late > SOUND_LATE) {
            return;
        }
        SoundEvent event = SoundEvent.createVariableRangeEvent(step.sound());
        SoundInstance sound =
                step.everywhere()
                        ? SimpleSoundInstance.forUI(event, step.pitch(), step.volume())
                        : new SimpleSoundInstance(
                                event,
                                SoundSource.HOSTILE,
                                step.volume(),
                                step.pitch(),
                                RandomSource.create(),
                                scene.origin().x,
                                scene.origin().y,
                                scene.origin().z);
        Minecraft.getInstance().getSoundManager().play(sound);
    }
}
