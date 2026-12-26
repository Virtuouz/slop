package io.github.virtuouz.slop.bosses.celophane;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossBehavior;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.projectile.Projectile;

/**
 * Her fight: each of her moves has its own class, and this one says whose turn it is. Doom goes
 * first: while she casts it nothing else happens, and the lightning fills the time between. Doom
 * waits until the lightning has brought her hands down, so that she can raise them.
 */
public final class CelophaneFight extends BossBehavior {
    /** How long her cry at a change of phase takes. */
    static final int PHASE_TICKS = 90;

    private final DoomFight doom = new DoomFight();
    private final LightningStrikes lightning = new LightningStrikes();

    public DoomFight doom() {
        return doom;
    }

    public LightningStrikes lightning() {
        return lightning;
    }

    @Override
    public void tick(Boss boss) {
        doom.handsFree(lightning.handsFree());
        doom.tick(boss);
        if (doom.casting() || boss.isArriving() || boss.isWeak() || !boss.isAlive()) {
            lightning.stop(boss);
        } else {
            lightning.tick(boss, doom.waitsForHands());
        }
    }

    @Override
    public void arrived(Boss boss) {
        doom.arrived(boss);
    }

    @Override
    public void phaseChanged(Boss boss, int phase) {
        if (boss.isWeak()) {
            // She stays in her bow.
            boss.stopAnimation();
        } else {
            boss.play("phase", PHASE_TICKS);
        }
        doom.phaseChanged(boss, phase);
    }

    @Override
    public void staggered(Boss boss) {
        doom.staggered(boss);
    }

    @Override
    public void weakStarted(Boss boss) {
        lightning.stop(boss);
        // The rest of her cry would keep her from bowing.
        if (boss.animation().equals("phase")) {
            boss.stopAnimation();
        }
        doom.weakStarted(boss);
    }

    @Override
    public void weakEnded(Boss boss) {
        doom.weakEnded(boss);
    }

    @Override
    public void projectileHit(Boss boss, String part, Projectile projectile) {
        doom.projectileHit(boss, part, projectile);
    }

    @Override
    public void died(Boss boss) {
        lightning.stop(boss);
        doom.died(boss);
    }

    @Override
    public void reset(Boss boss) {
        lightning.stop(boss);
        doom.reset(boss);
    }

    @Override
    public void removed(Boss boss) {
        lightning.stop(boss);
        doom.removed(boss);
    }

    @Override
    public void save(CompoundTag tag) {
        doom.save(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        doom.load(tag);
    }
}
