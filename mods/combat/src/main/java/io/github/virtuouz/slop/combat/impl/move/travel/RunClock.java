package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import org.jetbrains.annotations.Nullable;

/**
 * When a run that the server tells of began, on this game's own clock. Messages come unevenly, and
 * a blade must not jump for it: where the last run says when the next one is due, that counts, and
 * what is off goes a little with each node.
 */
public final class RunClock {
    /** Further off than this is no uneven line any more. */
    private static final double ASTRAY = 3;

    private static final double PART = 0.25;
    private static final double MOST = 0.5;

    private RunClock() {}

    /**
     * @param last what this game shows of the same body now
     * @param now this game's time
     */
    public static double start(@Nullable Run last, RunMessage message, double now) {
        double told = now - message.age();
        if (last == null) {
            return told;
        }
        boolean known = last.ask().move().equals(message.move());
        boolean same =
                known && message.action() == last.action() && message.node().equals(last.node());
        double due;
        if (same) {
            due = last.start();
        } else if (known && message.action() == last.action()) {
            due = last.start() + message.before() - last.before();
        } else if (message.joined() || known && message.action() == last.action() + 1) {
            due = last.end();
        } else {
            return told;
        }
        double off = told - due;
        if (Math.abs(off) > ASTRAY) {
            return told;
        }
        return same ? due : due + Math.clamp(off * PART, -MOST, MOST);
    }
}
