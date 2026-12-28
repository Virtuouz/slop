package io.github.virtuouz.slop.combat.impl.effect;

import java.util.ArrayList;
import java.util.List;

/**
 * Red flashes and cries of pain that wait until a move's blade is seen to arrive. The server sends
 * them as soon as its own blade, which is ahead of the picture, meets the body's box. Times are in
 * ticks, on any clock.
 */
public final class Flinches {
    /** So long the server's word of where the blade is may take. Without it nothing waits on. */
    static final double PATIENCE = 1;

    private static final class Held {
        final int attacker;
        final int victim;
        final double since;
        final List<Runnable> shows = new ArrayList<>();
        double at = Double.NaN;

        Held(int attacker, int victim, double since, Runnable show) {
            this.attacker = attacker;
            this.victim = victim;
            this.since = since;
            shows.add(show);
        }

        boolean due(double now) {
            return now >= (Double.isNaN(at) ? since + PATIENCE : at);
        }
    }

    private final List<Held> held = new ArrayList<>();

    /** Somebody was hurt by somebody who is in the middle of a move. */
    public void hold(int attacker, int victim, double now, Runnable show) {
        held.add(new Held(attacker, victim, now, show));
    }

    /** What goes with the last pain of somebody. False if nobody waits, and it should go on now. */
    public boolean with(int victim, Runnable show) {
        for (int i = held.size() - 1; i >= 0; i--) {
            if (held.get(i).victim == victim) {
                held.get(i).shows.add(show);
                return true;
            }
        }
        return false;
    }

    /** The blade is seen to arrive then. */
    public void met(int attacker, int victim, double at) {
        for (Held one : held) {
            if (one.attacker == attacker && one.victim == victim && Double.isNaN(one.at)) {
                one.at = at;
                return;
            }
        }
    }

    public boolean waits(int victim) {
        return held.stream().anyMatch(one -> one.victim == victim);
    }

    /** Shows what is due. False if nothing was. */
    public boolean show(double now) {
        if (held.isEmpty()) {
            return false;
        }
        List<Held> due = held.stream().filter(one -> one.due(now)).toList();
        // First, because showing it may ask whether it still waits.
        held.removeAll(due);
        due.forEach(one -> one.shows.forEach(Runnable::run));
        return !due.isEmpty();
    }

    public void clear() {
        held.clear();
    }
}
