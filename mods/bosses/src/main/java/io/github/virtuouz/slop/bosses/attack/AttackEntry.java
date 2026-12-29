package io.github.virtuouz.slop.bosses.attack;

import io.github.virtuouz.slop.bosses.fight.Fight;
import java.util.List;
import java.util.Set;

/**
 * An attack as a boss's file has it. Times are in ticks, and phases count from 1.
 *
 * @param settings the kind's own numbers, as its codec read them
 * @param weight its chance against the others; 0 for one that is never drawn
 * @param fromPhase may be {@link #LAST}
 * @param nearest how near the target may be, and {@code farthest} how far
 * @param fewest how many players there must be, and {@code most} how many there may be
 * @param between how many others come before it does again, unless nothing else is left
 * @param atLatest after so many others it is due; 0 for never
 * @param cooldown how long it rests, from its end
 * @param restsFromStart the cooldown runs from its start instead
 * @param restsWith the attack whose cooldown it shares, or its own name
 * @param retry how long it isn't asked again after it found no way to begin
 * @param firstAfter from the start of the phase that is going on
 * @param first before all others, and without waiting for the pause
 * @param alone never beside another
 * @param pause after it, or -1 for the phase's
 * @param mustCome as {@code atLatest}, but only others count that came while it could have, too; 0
 *     for never
 * @param growsTo how many times its weight counts once it is nearly due. It gets there evenly
 * @param considers what speaks for it
 * @param off it never comes by itself, only by command
 * @param during the attack that has to be {@link Attack#open open} for it, or empty. What that one
 *     has of the boss is no obstacle, {@code firstAfter} counts from its opening, and this one ends
 *     with it
 * @param sorts what it is, such as "wide", for the {@link SortRule rules} of the choice
 * @param neverAfter those that it never follows, whatever else is left. Itself may be among them
 */
public record AttackEntry(
        String name,
        AttackKind<?> kind,
        Object settings,
        int weight,
        int fromPhase,
        int toPhase,
        double nearest,
        double farthest,
        int fewest,
        int most,
        Fight.Pick aim,
        int between,
        int atLatest,
        int cooldown,
        boolean restsFromStart,
        String restsWith,
        int retry,
        int firstAfter,
        boolean first,
        boolean alone,
        Set<String> neverWith,
        int pause,
        int mustCome,
        double growsTo,
        List<Consideration> considers,
        boolean off,
        String during,
        Set<String> sorts,
        Set<String> neverAfter) {
    /** The last phase, whatever its number. */
    public static final int LAST = 1000;

    boolean inPhase(int phase, int last) {
        return phase >= Math.min(fromPhase, last) && phase <= toPhase;
    }

    boolean isGuest() {
        return !during.isEmpty();
    }

    boolean forPlayers(int players) {
        return players >= fewest && players <= most;
    }

    /** Its weight isn't always the same. */
    boolean isWeighed() {
        return growsTo != 1 || !considers.isEmpty();
    }

    boolean excludes(AttackEntry other) {
        return alone
                || other.alone
                || neverWith.contains(other.name)
                || other.neverWith.contains(name);
    }
}
