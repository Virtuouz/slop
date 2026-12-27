package io.github.virtuouz.slop.bosses.aveline;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossBehavior;

/** Aveline has no attacks yet. Her hitboxes already follow what she does. */
public class AvelineBehavior extends BossBehavior {
    private final AvelineBoxes boxes = new AvelineBoxes();

    @Override
    public void tick(Boss boss) {
        boxes.tick(boss);
    }
}
