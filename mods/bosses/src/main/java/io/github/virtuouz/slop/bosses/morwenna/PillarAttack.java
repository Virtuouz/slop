package io.github.virtuouz.slop.bosses.morwenna;

import io.github.virtuouz.slop.bosses.attack.Attack;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.pillar.Pillar;
import io.github.virtuouz.slop.bosses.pillar.PillarSpec;
import io.github.virtuouz.slop.bosses.pillar.Pillars;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * She calls pillars with her hands. While she does, her nuns don't cast, and if she is broken off
 * the pillars go too.
 */
abstract class PillarAttack<S> extends Attack<S> {
    // The last wave of both hands, and when they are up in it.
    static final int END_TICKS = 24;
    static final int RING_TICK = 7;

    final MorwennaBehavior hers;
    private final List<Pillar> pillars = new ArrayList<>();
    private boolean dancing;

    PillarAttack(Start<S> start) {
        super(start);
        hers = MorwennaAttacks.of(boss);
    }

    /** What her pillars are like. Their warning is always the beat. */
    abstract PillarSpec pillar();

    final void startDancing() {
        dancing = true;
        hers.setDancing(true);
        own(() -> hers.setDancing(false));
        boss.followers().hold(2);
    }

    final void stopDancing() {
        dancing = false;
        hers.setDancing(false);
    }

    final boolean isDancing() {
        return dancing;
    }

    final void call(Vec3 at) {
        Pillar pillar = Pillars.call(boss, at, pillar().warned(hers.beat() / 20.0));
        if (pillar != null) {
            pillars.removeIf(Pillar::isRemoved);
            pillars.add(pillar);
        }
    }

    final void circle(double radius, int count) {
        for (int i = 0; i < count; i++) {
            double angle = i * Mth.TWO_PI / count;
            call(boss.position().add(radius * Math.cos(angle), 0, radius * Math.sin(angle)));
        }
    }

    // Once her hands are down, the pillars burn out by themselves.
    @Override
    protected void ended(Ending ending) {
        if (ending != Ending.WHOLE && dancing) {
            boss.stopAnimation();
            pillars.forEach(Pillar::discard);
        }
    }
}
