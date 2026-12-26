package io.github.virtuouz.slop.bosses.client.scene;

import io.github.virtuouz.slop.bosses.client.Shake;
import io.github.virtuouz.slop.bosses.scene.SceneDefinition;
import io.github.virtuouz.slop.bosses.scene.step.ShakeStep;
import io.github.virtuouz.slop.bosses.scene.step.SoundStep;
import io.github.virtuouz.slop.bosses.scene.step.TitleStep;
import net.fabricmc.loader.api.FabricLoader;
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

    private static final boolean CARDS = FabricLoader.getInstance().isModLoaded("slop_titles");

    private BuiltInPresenters() {}

    static void register() {
        ClientScenes.present(ShakeStep.class, BuiltInPresenters::shake);
        ClientScenes.present(SoundStep.class, BuiltInPresenters::sound);
        ClientScenes.present(
                TitleStep.class,
                new StepPresenter<TitleStep>() {
                    @Override
                    public void present(ClientScene scene, TitleStep step, int late) {
                        title(step, late);
                    }

                    @Override
                    public void stop(ClientScene scene, TitleStep step, boolean completed) {
                        if (!completed && CARDS && step.style().isPresent()) {
                            SlopTitlesSupport.hide(step);
                        } else if (!completed) {
                            Minecraft.getInstance().gui.clear();
                        }
                    }
                });
    }

    private static void shake(ClientScene scene, ShakeStep step, int late) {
        var player = Minecraft.getInstance().player;
        int left = step.duration() - late;
        if (player == null || left <= 0) {
            return;
        }
        float near = (float) (1 - player.position().distanceTo(scene.origin()) / scene.radius());
        if (near > 0) {
            Shake.start(step.strength() * near, left);
        }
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

    private static void title(TitleStep step, int late) {
        int left = step.duration() - late;
        if (left <= 0 || CARDS && SlopTitlesSupport.show(step)) {
            return;
        }
        int fade = Math.min(SceneDefinition.ticks(step.fade()), step.duration() / 2);
        int in = Math.max(0, fade - late);
        int out = Math.min(fade, left - in);
        var gui = Minecraft.getInstance().gui;
        gui.clear();
        gui.setTimes(in, Math.max(0, left - in - out), out);
        step.subtitle().ifPresent(gui::setSubtitle);
        gui.setTitle(step.title());
    }
}
