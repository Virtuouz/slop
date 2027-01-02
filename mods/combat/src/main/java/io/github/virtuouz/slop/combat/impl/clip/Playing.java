package io.github.virtuouz.slop.combat.impl.clip;

import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.ToDoubleFunction;
import org.jetbrains.annotations.Nullable;

/**
 * What of a clip a body shows at any time: the running node, then its way to rest, or the first
 * frame of a move that is held back. Knows nothing of the game. Times are those of the runs.
 */
public final class Playing {
    /** Getting into a move takes this many ticks, unless its first blow comes sooner. */
    public static final double INTO = 3;

    /** Getting out of one that was broken off, or that has no way to rest. */
    static final double OUT = 4;

    private static final double RAISE = 5;
    // A blade is on its path this much before it strikes.
    private static final double READY = 0.5;
    // Up to so many ticks of a clip between two moments are the same movement going on.
    private static final double SAME = 0.75;

    public enum Kind {
        /** The blade is where the path has it in the world. */
        RUNS,
        /** Free again: only a picture. */
        RESTS,
        /** The attack key is down, and letting go would begin the move. */
        HELD
    }

    /**
     * One moment.
     *
     * @param tick the clip's
     * @param weight how much of the clip shows, the rest being what the body does otherwise
     * @param change counts the times at which the clip went on elsewhere than it was
     * @param mended how much of the difference at that time is made up for, 0 to 1
     */
    public record Now(Kind kind, Run run, double tick, double weight, int change, double mended) {
        /** Sample the weapon with the joints, but keep the stand on world time. */
        public double sample(double time) {
            double phase = tick - run.part().from();
            return kind == Kind.RUNS && Math.abs(run.tick(time) - phase) > 1e-9
                    ? run.time(phase)
                    : time;
        }

        /** A new cut can take the blade from the last catch until it needs the exact socket. */
        public boolean locksHands(double time) {
            // A correction between passes may blend again until the next pass takes over.
            if (kind == Kind.RUNS
                    && run.part().thrown().isEmpty()
                    && run.part().blows().size() > 1) {
                for (var blow : run.part().blows()) {
                    if (time < run.time(blow.at().end())
                            && time + READY >= run.time(blow.at().first())) return true;
                }
                return false;
            }
            if (change == 0) return weight >= 1;
            if (mended >= 1 || run.part().thrown().isPresent()) return true;
            for (var blow : run.part().blows()) {
                if (blow.at().end() <= run.tick(run.start())) continue;
                if (time + READY >= run.time(blow.at().first())) return true;
            }
            return run.part().blows().isEmpty();
        }
    }

    private final ToDoubleFunction<Run> blendLimit;
    private final java.util.function.Predicate<Run> measuredPackage;

    public Playing() {
        this(run -> Double.POSITIVE_INFINITY);
    }

    public Playing(ToDoubleFunction<Run> blendLimit) {
        this(blendLimit, run -> false);
    }

    public Playing(
            ToDoubleFunction<Run> blendLimit, java.util.function.Predicate<Run> measuredPackage) {
        this.blendLimit = blendLimit;
        this.measuredPackage = measuredPackage;
    }

    // Pay a clock correction in game time so authored changes of pace still happen in order.
    private record Playback(Run run, double from, double offset, double duration) {
        double sample(double time) {
            if (offset == 0 || time >= from + duration) return time;
            return time + offset * (1 - smooth(Math.max(0, (time - from) / duration)));
        }
    }

    private final Deque<Playback> runs = new ArrayDeque<>();
    private boolean running;
    // When the last run was broken off, or infinite.
    private double broken = Double.POSITIVE_INFINITY;
    @Nullable private Run held;
    // The same, but until its pose is gone.
    @Nullable private Run holds;
    private double heldFrom;
    private double heldUntil;

    @Nullable private Now last;
    private double lastTime = Double.NEGATIVE_INFINITY;
    // How far the clip has come in, before smoothing.
    private double weight;
    private double since;
    private double window = INTO;

    /**
     * A tick is over.
     *
     * @param run what the body does now, or null
     * @param busy whether it does something that takes the place of a way to rest: a roll, a guard
     */
    public void tick(long tick, @Nullable Run run, boolean busy) {
        if (run != null) {
            if (runs.isEmpty() || runs.getLast().run != run) {
                // What was to begin later never did. The same one again was only corrected.
                Playback next = follow(run, tick - 1);
                runs.removeIf(old -> old.run.start() >= run.start() || old.run.sameVisit(run));
                runs.add(next);
            }
            running = true;
            broken = Double.POSITIVE_INFINITY;
        } else if (running) {
            running = false;
            // Whoever does nothing any more before the node's end was stopped. Clocks may be a
            // tick or two apart.
            if (!runs.isEmpty() && runs.getLast().run.end() > tick + 1.5) {
                broken = tick;
            }
        }
        if (busy && run == null) {
            broken = Math.min(broken, tick);
        }
        while (runs.size() > 1 && second().start() < tick - 2) {
            runs.removeFirst();
        }
        if (run == null
                && !runs.isEmpty()
                && tick > Math.min(broken + OUT, over(runs.getLast().run)) + 2) {
            runs.clear();
        }
    }

    private Playback follow(Run run, double boundary) {
        Playback old = runs.peekLast();
        double offset = 0;
        if (old != null
                && same(old.run, run)
                && old.run.before() == run.before()
                && old.run.part().clip().equals(run.part().clip())) {
            Run prior = old.run;
            // The last interval already joins the held pose to the feet. Easing a
            // clock correction across it would leave the drawing airborne.
            var air = run.airPhase();
            if (air != null && !air.waiting(run) && air.waiting(prior))
                return new Playback(run, boundary, 0, 0);
            // A lock or a duplicate snapshot must not restart the easing.
            if (prior.start() == run.start()
                    && prior.timing().equals(run.timing())
                    && prior.part().from() == run.part().from()) {
                return new Playback(run, old.from, old.offset, old.duration);
            }
            double phase = prior.part().from() + prior.tick(old.sample(boundary));
            offset = run.time(phase - run.part().from()) - boundary;
        } else if (old != null || holds != null) {
            // A fractional exit inside this frame is already exact. Only recover missed time.
            offset = Math.min(0, run.start() - boundary);
        }
        if (offset == 0) return new Playback(run, boundary, 0, 0);
        double remaining = into(run, Math.max(0, boundary - run.start()));
        if (old != null && same(old.run, run) && blendEnd() > boundary) {
            remaining = Math.min(remaining, blendEnd() - boundary);
        }
        // A held opener can arrive a tick late. Catch up by its authored blend end
        // so the first step lands on time. A negative offset only speeds playback up.
        if (holds != null
                && old == null
                && offset < 0
                && Double.isFinite(blendLimit.applyAsDouble(run))) {
            return new Playback(run, boundary, offset, remaining);
        }
        // Smoothstep has peak slope 1.5. Leave room to slow down without ever rewinding.
        return new Playback(run, boundary, offset, Math.max(remaining, 2 * Math.abs(offset)));
    }

    private Run second() {
        var each = runs.iterator();
        each.next();
        return each.next().run;
    }

    private static boolean same(Run a, Run b) {
        return a.action() == b.action()
                && a.node().equals(b.node())
                && a.plan().id().equals(b.plan().id());
    }

    /** The move that letting go of the attack key would begin, or null once it isn't down. */
    public void hold(long tick, @Nullable Run first) {
        if (first != null && held == null) {
            heldFrom = tick;
        }
        if (first == null && held != null) {
            heldUntil = tick;
        }
        held = first;
        if (first != null) {
            holds = first;
            heldUntil = Double.POSITIVE_INFINITY;
        }
    }

    /** Forgets everything: the body is somewhere else, or dead. */
    public void clear() {
        runs.clear();
        running = false;
        held = null;
        holds = null;
        last = null;
        lastTime = Double.NEGATIVE_INFINITY;
        broken = Double.POSITIVE_INFINITY;
    }

    public boolean idle() {
        return runs.isEmpty() && holds == null;
    }

    /** When nothing of a run shows any more if nothing follows. */
    private double over(Run run) {
        if (measuredPackage.test(run)) return run.end() + OUT;
        return run.end() + run.part().rest().map(rest -> length(run, rest)).orElse(OUT);
    }

    // A slow weapon takes its time to recover, too.
    private static double length(Run run, Graph.Span rest) {
        double slower = Math.clamp(run.timing().length() / run.part().ticks(), 1, 2);
        return (rest.end() - rest.first()) * slower;
    }

    /** What shows at a time, or null for nothing. Ask for later and later times. */
    @Nullable
    public Now at(double time) {
        if (time <= lastTime && last != null) {
            // A second picture of the same moment, such as in the inventory.
            return last;
        }
        last = find(time);
        lastTime = time;
        return last;
    }

    @Nullable
    private Now find(double time) {
        Playback playing = null;
        for (Playback one : runs) {
            if (one.run.start() <= time || one.offset > 0 && one.from <= time) {
                playing = one;
            }
        }
        Run run = playing == null ? null : playing.run;
        // Whoever holds on in the middle of a node still finishes it first.
        if (holds != null && (run == null || run.start() < heldFrom && time > run.end())) {
            return holding(time);
        }
        if (run == null) {
            return null;
        }
        if (holds != null && held == null) {
            holds = null;
        }
        Graph.Node part = run.part();
        double cut = playing.sample(Math.min(broken, time));
        double end = run.end();
        Kind kind = cut <= end && broken > time ? Kind.RUNS : Kind.RESTS;
        double tick = part.from() + run.tick(Math.min(cut, end));
        double out = 1;
        if (broken <= time) {
            out = 1 - (time - broken) / OUT;
        }
        if (cut > end) {
            if (part.rest().isPresent()) {
                Graph.Span rest = part.rest().get();
                double length = length(run, rest);
                double done = (cut - end) / length;
                tick = rest.first() + Math.min(1, done) * (rest.end() - rest.first());
                // Short rests can run out before the three-tick joint and item joins.
                // Leave authored time alone. Pay the return on the presentation clock.
                out =
                        Math.min(
                                out,
                                measuredPackage.test(run)
                                        ? 1 - (time - end) / OUT
                                        : (1 - done) / 0.6);
            } else {
                out = Math.min(out, 1 - (cut - end) / OUT);
            }
        }
        if (out <= 0) {
            return null;
        }
        return joined(kind, run, tick, out, time, run.start());
    }

    @Nullable
    private Now holding(double time) {
        double out = time < heldUntil ? 1 : 1 - (time - heldUntil) / OUT;
        if (out <= 0) {
            holds = null;
            return null;
        }
        return joined(Kind.HELD, holds, holds.part().from(), out, time, heldFrom);
    }

    /** Goes on from what showed last. */
    private Now joined(Kind kind, Run run, double tick, double out, double time, double start) {
        boolean fresh = last == null;
        int change = fresh ? 0 : last.change;
        if (fresh) {
            // Nothing showed: all of it comes in over the first ticks.
            since = start;
            window = kind == Kind.HELD ? RAISE : into(run, 0);
            weight = 0;
        } else if (last.run != run || last.kind != kind) {
            boolean goesOn =
                    last.run.part().clip().equals(run.part().clip())
                            && Math.abs(tick - last.tick)
                                    <= SAME + 2 * Math.max(0, time - lastTime) * pace(run, time);
            // A contact stop can coincide with a late node change within one take.
            // Do not treat skipped quarter samples as continuous playback.
            if (goesOn && measuredPackage.test(run) && !last.run.sameVisit(run)) {
                double step = Math.max(0, time - lastTime) * pace(run, time);
                goesOn = tick >= last.tick && tick - last.tick <= step + .25;
            }
            // A corrected visit can stay in the same clip while its free joints jump back.
            boolean lap =
                    run.charge() != null && same(last.run, run) && run.before() > last.run.before();
            if (!lap && (!goesOn || run.plan().profile().version() == 2 && tick < last.tick)) {
                change++;
                since = time;
                // A late first frame must not push a link past the socket lock.
                window = into(run, kind == Kind.RUNS ? time - start : 0);
            } else if (last.weight < 1 && kind == Kind.RUNS) {
                window = into(run, 0);
            }
        }
        weight = Math.min(1, weight + Math.max(0, time - (fresh ? start : lastTime)) / window);
        double shows = Math.min(weight, Math.max(0, out));
        if (out < 1) {
            // Whatever follows begins from what is still to be seen.
            weight = shows;
        }
        double mended = change == 0 ? 1 : Math.clamp((time - since) / window, 0.0, 1.0);
        return new Now(kind, run, tick, smooth(shows), change, smooth(mended));
    }

    /** Both views finish the correction together, even when sampled at different rates. */
    public double blendEnd() {
        return since + window;
    }

    // How many of the clip's ticks go by in one of the game's.
    private static double pace(Run run, double time) {
        return Math.max(1, run.tick(time + 0.5) - run.tick(time - 0.5));
    }

    /** How long there is until the first blow, after which the blade has to be on its path. */
    private double into(Run run, double elapsed) {
        double first =
                run.part().blows().stream()
                        .filter(b -> b.at().end() > run.tick(run.start()))
                        .mapToDouble(blow -> run.time(blow.at().first()) - run.start())
                        .min()
                        .orElse(Double.POSITIVE_INFINITY);
        double limit = blendLimit.applyAsDouble(run);
        if (!Double.isFinite(limit))
            return Math.clamp(first - READY - elapsed, elapsed > 0 ? 1e-6 : 1, INTO);
        // Scalar bindings keep the old one-tick minimum even with a marker.
        // Contextual corrections can already be in danger when they arrive.
        var rules = run.plan().profile().rules();
        boolean scalar =
                (run.dodge() == null || !run.dodge().drawn())
                        && rules.isPresent()
                        && rules.get().binding().stance().rows().isEmpty();
        return Math.max(
                scalar && elapsed == 0 ? 1 : 1e-6, Math.min(first - READY, limit) - elapsed);
    }

    private static double smooth(double x) {
        return x * x * (3 - 2 * x);
    }
}
