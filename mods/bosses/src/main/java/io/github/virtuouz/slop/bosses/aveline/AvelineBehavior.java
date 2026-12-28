package io.github.virtuouz.slop.bosses.aveline;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossBehavior;
import io.github.virtuouz.slop.bosses.entity.Look;

/**
 * Aveline's attacks are moves of the combat engine and come from her file. Her hitboxes follow what
 * she does, and with each new phase of her fight she changes to her next stage.
 */
public class AvelineBehavior extends BossBehavior {
    /** Looks 0 and 1 are both her first stage, 2 the second and 3 the last. */
    private static final int LAST = 3;

    private final AvelineBoxes boxes = new AvelineBoxes();

    // The change she is in, or empty, and how many ticks it has gone on for.
    private String change = "";
    private int age;

    @Override
    public boolean hasFightFile() {
        return true;
    }

    @Override
    public boolean perform(Boss boss, String move) {
        return boss.attacks().castOver(move) == null;
    }

    @Override
    public void tick(Boss boss) {
        if (!change.isEmpty()) {
            age++;
            AvelineScenes.change(boss, change, age - Look.blendTicks(change));
            if (age >= Look.blendTicks(change) + AvelineBoxes.ticks(change)) {
                change = "";
            }
        }
        // After a weak state she stands up first.
        if (change.isEmpty() && isDue(boss) && boss.animation().isEmpty()) {
            begin(boss);
        }
        boxes.tick(boss);
    }

    /** One stage at a time: after a blow that skips one she goes through both changes. */
    private void begin(Boss boss) {
        int from = Math.max(1, boss.stage());
        change = "change_" + from + "_" + (from + 1);
        age = 0;
        boss.getNavigation().stop();
        boss.setStage(from + 1);
        boss.play(change, Look.blendTicks(change) + AvelineBoxes.ticks(change));
    }

    private static boolean isDue(Boss boss) {
        return boss.isAlive()
                && boss.phase() > 0
                && !boss.isWeak()
                && boss.stage() < Math.min(LAST, boss.phase() + 1);
    }

    @Override
    public void phaseChanged(Boss boss, int phase) {
        // She has no cry of her own for it, and it would hold up what comes now.
        boss.stopAnimation();
    }

    @Override
    public boolean changing(Boss boss) {
        return !boss.level().isClientSide && (!change.isEmpty() || isDue(boss));
    }

    @Override
    public void reset(Boss boss) {
        if (!change.isEmpty()) {
            change = "";
            boss.stopAnimation();
        }
    }

    @Override
    public void dying(Boss boss, int tick) {
        AvelineScenes.death(boss, tick - Look.blendTicks("death"));
    }
}
