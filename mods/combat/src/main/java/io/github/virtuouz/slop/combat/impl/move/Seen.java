package io.github.virtuouz.slop.combat.impl.move;

import io.github.virtuouz.slop.core.api.combat.MoveView;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One body's move as a player's game sees it, with a short past: a trail also needs to know where
 * the blade was between two frames. Times are on that game's clock.
 */
public final class Seen implements MoveView.Shown {
    /** So many ticks of the past are kept. */
    static final int KEPT = 10;

    private record Stood(double tick, Stand stand) {}

    /** From this moment on the body faces elsewhere. */
    private record Cut(double time, double yaw, double pitch) {}

    // The newest is last in both.
    private final Deque<Run> runs = new ArrayDeque<>();
    private final Deque<Stood> stood = new ArrayDeque<>();
    @Nullable private Cut cut;

    /**
     * @param stand where the body stands and which way its blows go at the end of the tick
     */
    public Seen(Run run, Stand stand, long tick) {
        runs.add(run);
        stood.add(new Stood(tick, stand));
    }

    public Run run() {
        return runs.getLast();
    }

    public Stand stand() {
        return stood.getLast().stand;
    }

    /** What the server says now: the next node, or the same one again, corrected or locked. */
    public void follow(Run run) {
        // What was to begin later never did.
        runs.removeIf(old -> old.start() >= run.start() || same(old, run));
        runs.add(run);
    }

    private static boolean same(Run a, Run b) {
        return a.action() == b.action() && a.node().equals(b.node());
    }

    /**
     * A creature's new move goes another way than its last one, from one moment to the next. A
     * trail must not swing round with it: what was before stays where it was.
     */
    public void faces(double time, Stand next) {
        cut = new Cut(time, next.yaw(), next.pitch());
        turnAt();
    }

    private void turnAt() {
        if (cut == null || cut.time > stood.getLast().tick) {
            return;
        }
        List<Stood> old = List.copyOf(stood);
        stood.clear();
        for (int i = 0; i < old.size(); i++) {
            Stood one = old.get(i);
            Stood last = i == 0 ? null : old.get(i - 1);
            if (one.tick >= cut.time) {
                if (last != null && last.tick < cut.time) {
                    double part = (cut.time - last.tick) / (one.tick - last.tick);
                    Vec3 feet = last.stand.feet().lerp(one.stand.feet(), part);
                    stood.add(new Stood(cut.time, last.stand.at(feet)));
                    stood.add(new Stood(cut.time, new Stand(feet, cut.yaw, cut.pitch)));
                }
                stood.add(new Stood(one.tick, new Stand(one.stand.feet(), cut.yaw, cut.pitch)));
            } else {
                stood.add(one);
            }
        }
        cut = null;
    }

    /** A tick is over. */
    public void moved(Stand stand, long tick) {
        stood.add(new Stood(tick, stand));
        turnAt();
        while (stood.getFirst().tick < tick - KEPT) {
            stood.removeFirst();
        }
        // A run is over as the next one begins.
        while (runs.size() > 1) {
            Iterator<Run> oldest = runs.iterator();
            oldest.next();
            if (oldest.next().start() >= tick - KEPT) {
                break;
            }
            runs.removeFirst();
        }
    }

    /** The body was put somewhere else. No trail leads there. */
    public void leapt(Stand stand, long tick) {
        stood.clear();
        cut = null;
        stood.add(new Stood(tick, stand));
    }

    @Nullable
    private Run run(double time) {
        Run found = null;
        for (Run run : runs) {
            if (run.start() <= time) {
                found = run;
            }
        }
        return found;
    }

    /** Null if that is too long ago. */
    @Nullable
    public Stand stand(double time) {
        Stood before = null;
        for (Stood next : stood) {
            if (next.tick > time) {
                if (before == null) {
                    return null;
                }
                double part = (time - before.tick) / (next.tick - before.tick);
                return before.stand.toward(next.stand, part);
            }
            before = next;
        }
        return stand();
    }

    @Override
    public ResourceLocation move() {
        return run().plan().id();
    }

    @Override
    public int action() {
        return run().action();
    }

    @Override
    public String node() {
        return run().node();
    }

    /** Between the last two ticks, as the game draws every body. */
    @Override
    public double now(float partialTick) {
        return stood.getLast().tick - 1 + partialTick;
    }

    @Override
    public double tick(double time) {
        return run().tick(time);
    }

    @Override
    public double passage(double time) {
        Run run = run(time);
        return run == null ? 1 : run.entry().share(time - run.start());
    }

    @Override
    public List<MoveView.Blow> blows() {
        Run run = run();
        return run.part().blows().stream()
                .filter(b -> b.at().end() > run.tick(run.start()))
                .map(blow ->
                        new MoveView.Blow(
                                blow.id(), run.time(blow.at().first()), run.time(blow.at().end())))
                .toList();
    }

    /** Empty too if a wall kept the weapon in the hand. */
    @Override
    public Optional<MoveView.Throw> thrown() {
        Run run = run();
        return run.part()
                .thrown()
                .filter(thrown -> !run.held())
                .map(thrown ->
                        new MoveView.Throw(
                                thrown.track(),
                                thrown.lock().isEmpty()
                                        ? OptionalDouble.empty()
                                        : OptionalDouble.of(run.time(thrown.lock().get())),
                                run.time(thrown.leave()),
                                run.time(thrown.back())));
    }

    @Override
    @Nullable
    public Vec3 at(String track, Vec3 fixed, double time) {
        return at(run(time), track, fixed, time);
    }

    /** A packet can change the latest run between frames. Keep the hand on the clip being drawn. */
    @Nullable
    public Vec3 at(@Nullable Run run, String track, Vec3 fixed, double time) {
        return at(run, track, fixed, time, time);
    }

    /** Clock corrections move the grip along its path without moving the feet in time. */
    @Nullable
    public Vec3 at(@Nullable Run run, String track, Vec3 fixed, double time, double sample) {
        Stand stand = stand(time);
        return run == null || stand == null || run.track(track) == null
                ? null
                : run.world(track, fixed, stand, sample);
    }
}
