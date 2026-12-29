package io.github.virtuouz.slop.combat.impl.clip;

import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;

/** How near the next move is, for the game's own attack indicator. */
public final class Ready {
    private Ready() {}

    /**
     * What the game would count since an attack.
     *
     * @param full how many ticks it counts until its indicator is full
     */
    public static int ticks(Run run, double now, double full) {
        // In a leap no press counts, so there it is the end.
        double whole = Math.min(Rules.open(run), run.end()) - run.start();
        double part = whole <= 0 ? 1 : Math.clamp((now - run.start()) / whole, 0.0, 1.0);
        // Rounded down, it would never say that a click counts before it does.
        return part >= 1 ? (int) Math.ceil(full) : (int) Math.floor(part * full);
    }
}
