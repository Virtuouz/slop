package io.github.virtuouz.slop.core.client.scene;

import io.github.virtuouz.slop.core.api.scene.SceneDefinition;
import io.github.virtuouz.slop.core.api.scene.step.TitleStep;
import net.minecraft.client.Minecraft;

/** The game's own title, also the fallback for mods that give titles a style. */
public class TitlePresenter implements StepPresenter<TitleStep> {
    @Override
    public void stop(ClientScene scene, TitleStep step, boolean completed) {
        if (!completed) {
            Minecraft.getInstance().gui.clear();
        }
    }

    @Override
    public void present(ClientScene scene, TitleStep step, int late) {
        int left = step.duration() - late;
        if (left <= 0) {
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
