package io.github.virtuouz.slop.bosses.attack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * Something that belongs to a moment of the fight.
 *
 * @param at the share of its health at which it comes
 * @param every ticks from one time to the next; 0 for only once
 * @param until the share of health from which on it isn't repeated any more; 0 for never
 * @param attack the attack it begins, or null if it calls something else
 * @param call what it calls, or null for an attack
 * @param settings the call's own, as its codec read them
 */
record Landmark(
        String name,
        double at,
        int every,
        double until,
        @Nullable String attack,
        @Nullable LandmarkCall<?> call,
        @Nullable Object settings) {
    /** A little slack, as health is a float. */
    private static final double SLACK = 1.0E-4;

    boolean isPassed(double health) {
        return health <= at + SLACK;
    }

    boolean repeats(double health) {
        return every > 0 && isPassed(health) && (until == 0 || health > until + SLACK);
    }

    String what() {
        return attack != null ? attack : call.id().toString();
    }

    /**
     * Those whose turn it is, the next one first. What hasn't come yet goes before what comes
     * again, and more health before less, so that a great blow doesn't mix them up.
     */
    static List<Landmark> due(FightTable table, AttackMemory memory, double health) {
        List<Landmark> due = new ArrayList<>();
        for (Landmark one : table.landmarks()) {
            AttackMemory.Mark mark = memory.mark(one.name());
            if (mark.passed && mark.wait == 0 && (!mark.came || one.repeats(health))) {
                due.add(one);
            }
        }
        due.sort(
                Comparator.<Landmark, Boolean>comparing(one -> memory.mark(one.name()).came)
                        .thenComparing(one -> -one.at()));
        return due;
    }
}
