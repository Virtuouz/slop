package io.github.virtuouz.slop.bosses.morwenna;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossProp;
import org.jetbrains.annotations.Nullable;

/**
 * The pool she stands in. It is part of her model, at full size. Where that wouldn't fit, it is
 * left out and a smaller one lies under her.
 */
final class OwnPool {
    // How large it is drawn: smaller on uneven ground.
    private float share = 1;
    @Nullable private BossProp under;

    float share() {
        return share;
    }

    void setShare(float size) {
        share = size;
    }

    void tick(Boss boss) {
        boss.hideBone("pool", share < 1);
        if (share < 1 && !boss.isGone() && (under == null || under.isRemoved())) {
            under = boss.addProp("pool", boss.position(), boss.getYRot());
            if (under != null) {
                under.shrink(share);
            }
        }
    }

    /** She left it, and it is no longer hers. */
    void leave() {
        share = 1;
        if (under != null) {
            under.discard();
            under = null;
        }
    }

    /** She gave up, and is back where it fits at full size. */
    void reset(Boss boss) {
        leave();
        boss.hideBone("pool", false);
    }
}
