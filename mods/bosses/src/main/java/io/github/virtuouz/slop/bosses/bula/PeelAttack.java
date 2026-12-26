package io.github.virtuouz.slop.bosses.bula;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bula;

/**
 * His surface breaks. It hurts nobody: he goes over into his second state, once, before he goes on
 * in the last phase.
 */
final class PeelAttack extends BulaAttack<PeelAttack.Numbers> {
    /** It has none of its own: how long it takes is the animation's. */
    record Numbers() {
        static final Codec<Numbers> CODEC = Codec.unit(new Numbers());
    }

    PeelAttack(Start<Numbers> start) {
        super(start);
    }

    static boolean isWhole(Boss boss) {
        return boss.wear() < 0.01;
    }

    @Override
    protected boolean begin() {
        if (!(boss.behavior() instanceof Bula bula)) {
            return false;
        }
        bula.peel(boss);
        at(Bula.PEEL_TICKS, this::finish);
        return true;
    }
}
