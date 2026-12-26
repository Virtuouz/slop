package io.github.virtuouz.slop.bosses.lives;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossBehavior;
import net.minecraft.util.Mth;

/** Rises over its place and stays there: how the test boss moves in one of its forms. */
public final class HoverBehavior extends BossBehavior {
    private static final double HEIGHT = 2;
    private static final double SPEED = 0.1;

    @Override
    public boolean hovers() {
        return true;
    }

    @Override
    public void tick(Boss boss) {
        boss.setNoGravity(true);
        if (boss.home() != null) {
            double goal = boss.home().y + HEIGHT;
            double step = Mth.clamp(goal - boss.getY(), -SPEED, SPEED);
            boss.setPos(boss.getX(), boss.getY() + step, boss.getZ());
        }
    }
}
