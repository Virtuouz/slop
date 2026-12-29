package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import java.util.Comparator;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * When a press, a roll and a landing count. Asked the same way by the server and players' games.
 */
public final class Rules {
    /** A press counts in the last ticks of a node, so many at most. */
    private static final double OPEN = 4;

    /** So shortly before a blade lands, a roll waits until it has. */
    private static final double COMMITTED = 2;

    private static final double EPSILON = 1.0E-6;

    private Rules() {}

    /** From when on a press counts. An earlier one does nothing, and in a leap none counts. */
    public static double open(Run run) {
        if (run.part().flight().isPresent()) {
            // It would be kept until after the landing, and lead nowhere from there.
            return Double.POSITIVE_INFINITY;
        }
        double struck =
                run.part().blows().stream()
                        .mapToDouble(blow -> run.time(blow.at().end()))
                        .max()
                        .orElse(run.start());
        return run.end() - Math.min(OPEN, (run.end() - struck) / 2);
    }

    /**
     * What a press that counts leads to, or empty if the move has nothing for it.
     *
     * @param held the movement keys at the press
     */
    public static Optional<Run> link(Run run, Graph.Input input, Steering held, double pressed) {
        if (pressed < open(run) - EPSILON || pressed > run.end() + run.plan().graph().keep()) {
            return Optional.empty();
        }
        return run.part().links().stream()
                .filter(link -> link.on() == input && (link.when().isEmpty() || run.hurt()))
                .findFirst()
                .map(link -> run.linked(link.to(), held, Math.max(run.end(), pressed)));
    }

    /**
     * The node that an ability came out of, as if it had ended only when the ability did. A press
     * goes on from its links, so the combo goes on with the node that would have come next.
     *
     * @param left the run of that node, as it ended
     * @param ability the ability's run, as it ended
     */
    public static Run handedBack(Run left, Run ability) {
        return new Run(
                ability.action(),
                left.plan(),
                left.ask(),
                left.node(),
                left.way(),
                left.steered(),
                ability.end() - left.timing().length(),
                left.before(),
                left.behind(),
                left.timing(),
                left.lock(),
                left.held(),
                left.far(),
                left.hurt() || ability.hurt());
    }

    /** When a roll asked for now may begin, or empty if the move doesn't allow one any more. */
    public static OptionalDouble roll(Run run, double now) {
        double at = now;
        for (Graph.Blow blow :
                run.part().blows().stream()
                        .sorted(Comparator.comparingDouble(blow -> blow.at().first()))
                        .toList()) {
            double end = run.time(blow.at().end());
            if (end > at + EPSILON && run.time(blow.at().first()) - at < COMMITTED - EPSILON) {
                at = end;
            }
        }
        double until = run.part().rollUntil().map(run::time).orElse(run.end());
        return at <= until + EPSILON ? OptionalDouble.of(at) : OptionalDouble.empty();
    }

    /** What a leap comes to by the end of a tick. */
    public enum Landing {
        FLYING,
        LANDED,
        MISSED
    }

    public static Landing landing(Run run, Footing footing) {
        Graph.Flight flight = run.part().flight().orElseThrow();
        double at = footing.tick() - run.start();
        boolean down = footing.ground() && footing.to().feet().y <= footing.from().feet().y;
        if (at <= flight.launch() || (!down && at < flight.land().end())) {
            return Landing.FLYING;
        }
        return down && at >= flight.land().first() && at < flight.land().end() + 1
                ? Landing.LANDED
                : Landing.MISSED;
    }
}
