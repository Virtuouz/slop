package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.api.FullCombo;
import java.util.BitSet;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** What a player has earned with full combos. Times are server ticks. */
final class Stacks {
    @Nullable private ResourceLocation weapon;
    @Nullable private FullCombo reward;
    private int count;
    private long until;

    /** One time through a light combo. */
    static final class Run {
        private final int attacks;
        private final BitSet hit = new BitSet();

        Run(int attacks) {
            this.attacks = attacks;
        }

        /** This attack hit an enemy. Returns whether that makes the combo full. */
        boolean hit(int step) {
            boolean before = hit.cardinality() == attacks;
            hit.set(step);
            return !before && hit.cardinality() == attacks;
        }
    }

    /** One more, up to the most, and all of them last from now. */
    void add(ResourceLocation of, FullCombo combo, long now) {
        count = Math.min(combo.stacks(), count(of, now) + 1);
        weapon = of;
        reward = combo;
        until = now + combo.ticks();
    }

    /** How many count for this moveset now. */
    int count(ResourceLocation of, long now) {
        return of.equals(weapon) && now < until ? count : 0;
    }

    /** The factor on the damage of this moveset's blows. */
    double factor(ResourceLocation of, long now) {
        int stacks = count(of, now);
        return stacks == 0 ? 1 : 1 + stacks * reward.damage();
    }

    /** Takes all away. Returns what they were, if there were any. */
    Optional<FullCombo> clear() {
        Optional<FullCombo> was = weapon == null ? Optional.empty() : Optional.of(reward);
        weapon = null;
        count = 0;
        return was;
    }
}
