package io.github.virtuouz.slop.combat.impl.effect;

import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * What one hand's weapon does in a body's runs, at any moment of the last two: which path it is on
 * and how much light it leaves there.
 */
public final class Strokes {
    // How far before and after a blow its light reaches, in ticks, and how fast it comes and goes.
    // Before it there is only the end of the wind-up, which isn't the blow.
    private static final double EARLY = 0.9;
    private static final double REACH = 2.1;
    private static final double FADES = 1.4;
    // A weapon on its way without hurting anybody still leaves this much.
    private static final double LOOSE = 0.45;
    private static final double LETS_GO = 0.7;

    private record Times(double from, double end) {
        /** How much light its place in time gives a blow. */
        double lights(double time) {
            return Math.min(EARLY + time - from, REACH + end - time) * FADES;
        }

        /** How far inside, or below 0 how far outside. */
        double inside(double time) {
            return Math.min(time - from, end - time);
        }
    }

    private record Part(Run run, List<Times> blows, @Nullable Times loose) {}

    private final Graph.Side side;
    @Nullable private Part before;
    @Nullable private Part now;

    public Strokes(Graph.Side side) {
        this.side = side;
    }

    /** What the body does now. */
    public void follow(Run run) {
        if (now != null && now.run == run) {
            return;
        }
        if (now != null && !same(now.run, run) && now.run.start() < run.start()) {
            before = now;
        }
        now = part(run);
    }

    /** It does nothing any more. */
    public void end() {
        before = null;
        now = null;
    }

    /** When the first of the runs known here began. */
    public double start() {
        return before != null ? before.run.start() : now != null ? now.run.start() : 0;
    }

    private static boolean same(Run a, Run b) {
        return a.action() == b.action() && a.node().equals(b.node());
    }

    private Part part(Run run) {
        Graph.Node node = run.part();
        List<Times> blows =
                node.blows().stream()
                        .filter(blow -> run.plan().side(node, blow) == side)
                        .map(blow -> times(run, blow.at().first(), blow.at().end()))
                        .toList();
        Times loose =
                node.thrown()
                        .filter(thrown -> thrown.hand() == side && !run.held())
                        .map(thrown -> times(run, thrown.leave(), thrown.back()))
                        .orElse(null);
        return new Part(run, blows, loose);
    }

    private static Times times(Run run, double first, double end) {
        return new Times(run.time(first), run.time(end));
    }

    @Nullable
    private Part at(double time) {
        return before != null && now != null && time < now.run.start() ? before : now;
    }

    /** Whether the weapon is out of the hand. */
    public boolean loose(double time) {
        return loose(at(time), time);
    }

    private static boolean loose(@Nullable Part part, double time) {
        return part != null && part.loose != null && part.loose.inside(time) >= 0;
    }

    /** The name of the path that the weapon is on. */
    public String track(double time) {
        Part part = at(time);
        return part != null && loose(part, time)
                ? part.run.part().thrown().orElseThrow().track()
                : side.track();
    }

    /** From 0 to 1. */
    public double glow(double time) {
        double over = now == null ? 0 : now.run.start();
        return Math.max(glow(before, time, over), glow(now, time, Double.POSITIVE_INFINITY));
    }

    /**
     * @param over when the run was over. A blow that hadn't begun by then never came
     */
    private static double glow(@Nullable Part part, double time, double over) {
        if (part == null) {
            return 0;
        }
        double most =
                part.loose == null || time > over
                        ? 0
                        : Math.clamp(part.loose.inside(time) * LETS_GO, 0, 1) * LOOSE;
        for (Times blow : part.blows) {
            if (blow.from < over) {
                most = Math.max(most, Math.clamp(blow.lights(time), 0, 1));
            }
        }
        return most;
    }
}
