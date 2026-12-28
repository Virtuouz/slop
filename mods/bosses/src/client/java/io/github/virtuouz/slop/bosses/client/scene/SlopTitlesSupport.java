package io.github.virtuouz.slop.bosses.client.scene;

import io.github.virtuouz.slop.core.api.scene.step.TitleStep;
import io.github.virtuouz.slop.core.client.scene.ClientScene;
import io.github.virtuouz.slop.core.client.scene.TitlePresenter;
import io.github.virtuouz.slop.titles.api.Importance;
import io.github.virtuouz.slop.titles.api.TitleCard;
import io.github.virtuouz.slop.titles.client.api.ClientTitles;
import java.util.Optional;

/** Titles of scenes as cards of Slop Titles. Only load this class if that mod is there. */
final class SlopTitlesSupport extends TitlePresenter {
    private static final double AGAIN_AFTER_SECONDS = 60;

    @Override
    public void present(ClientScene scene, TitleStep step, int late) {
        if (late < step.duration() && !show(step)) {
            super.present(scene, step, late);
        }
    }

    /** Whether it is taken care of, so that the game's own title isn't needed. */
    static boolean show(TitleStep step) {
        return step.style()
                .filter(ClientTitles::hasStyle)
                .filter(style ->
                        ClientTitles.show(
                                style,
                                new TitleCard(
                                        step.title(),
                                        step.subtitle(),
                                        style,
                                        Importance.GRAND,
                                        Optional.empty()),
                                AGAIN_AFTER_SECONDS))
                .isPresent();
    }

    @Override
    public void stop(ClientScene scene, TitleStep step, boolean completed) {
        if (!completed && step.style().isPresent()) {
            step.style().ifPresent(ClientTitles::hide);
        } else {
            super.stop(scene, step, completed);
        }
    }
}
