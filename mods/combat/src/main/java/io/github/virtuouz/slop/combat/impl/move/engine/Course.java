package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Beat;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Field;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Room;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Swept;
import io.github.virtuouz.slop.combat.impl.move.hit.Sweep;
import io.github.virtuouz.slop.combat.impl.move.travel.Leap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Function;
import org.jetbrains.annotations.Nullable;

/**
 * One body's move from its start to its end, tick by tick, without a world: what the server runs
 * and what the test traces run.
 */
public final class Course {
    /** An action strikes so many different bodies at most. */
    private static final int MOST_VICTIMS = 16;

    /** Whoever does the move. */
    public interface Striker {
        boolean able(Run run);

        /** Returns whether it hurt. */
        boolean strike(Run run, Graph.Blow blow, Contact contact);

        /** The ways of all blades between two moments of a tick, after those they met. */
        default void swept(List<Swept> ways) {}

        /** See {@link io.github.virtuouz.slop.combat.impl.move.Fighter#beat}. */
        default void beat(Run run, Beat beat, String name) {}
    }

    private final int attacker;
    private Run run;
    @Nullable private End end;

    // A press that counted, and when.
    @Nullable private Graph.Input pressed;
    private double pressedAt;
    private Steering pressedHeld = Steering.NONE;
    private double rollAt = Double.POSITIVE_INFINITY;
    // A thrown weapon met a block: it hurts nobody any more.
    private boolean blocked;
    // Whether this node already looked if its loose weapon has room, or its leap.
    private boolean freed;
    private boolean looked;
    private boolean passed;
    private final Set<String> struck = new HashSet<>();
    private final Set<Integer> victims = new HashSet<>();

    public Course(int attacker, Run run) {
        this.attacker = attacker;
        this.run = run;
    }

    public Run run() {
        return run;
    }

    /** Why it is over, or null while it runs. */
    @Nullable
    public End end() {
        return end;
    }

    /** A press that counted and led nowhere by the end: it may begin a move anew. Or null. */
    @Nullable
    public Graph.Input unspent() {
        return end == End.DONE ? pressed : null;
    }

    /** Returns whether it counted. Only the first one does. */
    public boolean press(Graph.Input input, Steering held, double now) {
        if (end != null || pressed != null || now < Rules.open(run) - 1.0E-6) {
            return false;
        }
        pressed = input;
        pressedAt = now;
        pressedHeld = held;
        return true;
    }

    /** Forgets a press that counted: something else takes its place at the node's end. */
    public void unpress() {
        pressed = null;
    }

    /** Returns when the roll begins, or empty if there won't be one. */
    public OptionalDouble roll(double now) {
        OptionalDouble at = end == null ? Rules.roll(run, now) : OptionalDouble.empty();
        at.ifPresent(time -> rollAt = Math.min(rollAt, time));
        return at;
    }

    public void stop(End why) {
        if (end == null) {
            end = why;
        }
    }

    /**
     * Before the body moves in a tick: a leap that takes off in it looks where it can go.
     *
     * @param stand where the body stands, with the facing that its steps follow
     */
    public void look(Stand stand, Room room, long tick) {
        Graph.Flight flight = run.part().flight().orElse(null);
        if (end == null && !looked && flight != null && run.time(flight.launch()) < tick) {
            looked = true;
            run = run.reaching(Leap.reach(run, stand, room, Math.max(tick - 1, run.start())));
        }
    }

    /**
     * Before the body moves in a node with a pass for the first time: which way its step goes.
     *
     * @param finder looks at the world, see {@link
     *     io.github.virtuouz.slop.combat.impl.move.travel.Pass}
     */
    public void pass(Function<Run, Run.Passed> finder) {
        if (end == null && !passed && run.part().pass().isPresent()) {
            passed = true;
            run = run.passing(finder.apply(run));
        }
    }

    /** One tick, after the body has moved. Returns whom the blades met, in order. */
    public List<Contact> tick(Footing footing, Field field, Striker striker) {
        List<Contact> met = new ArrayList<>();
        double now = footing.tick();
        double at = Math.max(now - 1, run.start());
        while (end == null) {
            if (!striker.able(run)) {
                stop(End.STOPPED);
                break;
            }
            boolean flies = run.part().flight().isPresent();
            double until = Math.min(now, Math.min(rollAt, flies ? now : run.end()));
            if (until > at) {
                release(footing, field, until);
                beats(striker, at, until);
                if (end != null) {
                    break;
                }
                sweep(footing, field, striker, at, until, met);
                at = until;
            }
            if (end != null) {
                break;
            }
            if (rollAt <= at) {
                stop(End.ROLLED);
            } else if (flies) {
                switch (Rules.landing(run, footing)) {
                    case LANDED -> {
                        run = run.landed(run.part().flight().orElseThrow().to(), now);
                        blocked = false;
                        looked = false;
                        passed = false;
                        freed = false;
                        striker.beat(run, Beat.NODE, run.node());
                    }
                    case MISSED -> stop(End.FELL);
                    case FLYING -> {}
                }
                break;
            } else if (at >= run.end()) {
                follow(striker);
            } else {
                break;
            }
        }
        return met;
    }

    private void follow(Striker striker) {
        Run next =
                pressed == null
                        ? null
                        : Rules.link(run, pressed, pressedHeld, pressedAt).orElse(null);
        if (next == null) {
            stop(End.DONE);
            return;
        }
        pressed = null;
        run = next;
        blocked = false;
        looked = false;
        passed = false;
        freed = false;
        struck.clear();
        victims.clear();
        striker.beat(run, Beat.NODE, run.node());
    }

    /** Before a weapon leaves the hand: from where, or whether it can at all. */
    private void release(Footing footing, Field field, double until) {
        Graph.Throw thrown = run.part().thrown().orElse(null);
        if (thrown == null) {
            return;
        }
        if (thrown.lock().isPresent()) {
            double lock = run.time(thrown.lock().get());
            if (run.lock() == null && lock <= until) {
                run = run.locked(footing.at(lock));
            }
        } else if (!freed && run.time(thrown.leave()) <= until) {
            freed = true;
            if (!Sweep.free(run, thrown, footing, field)) {
                run = run.kept();
            }
        }
    }

    private void beats(Striker striker, double from, double until) {
        record Due(double time, Beat beat, String name) {}
        List<Due> due = new ArrayList<>();
        run.part()
                .thrown()
                .filter(thrown -> !run.held())
                .ifPresent(thrown -> {
                    due.add(new Due(run.time(thrown.leave()), Beat.LEAVE, thrown.track()));
                    due.add(new Due(run.time(thrown.back()), Beat.BACK, thrown.track()));
                });
        for (Graph.Blow blow : run.part().blows()) {
            due.add(new Due(run.time(blow.at().first()), Beat.STRIKE, blow.id()));
        }
        due.sort(Comparator.comparingDouble(Due::time));
        for (Due next : due) {
            // A weapon may come back at the very end of its node, everything else begins something.
            boolean now =
                    next.beat == Beat.BACK
                            ? next.time > from && next.time <= until
                            : next.time >= from && next.time < until;
            if (now && end == null) {
                striker.beat(run, next.beat, next.name);
            }
        }
    }

    private void sweep(
            Footing footing,
            Field field,
            Striker striker,
            double from,
            double until,
            List<Contact> met) {
        Graph.Node node = run.part();
        double flying = until;
        if (node.thrown().isPresent() && node.thrown().get().lock().isPresent()) {
            Graph.Throw thrown = node.thrown().get();
            if (!blocked) {
                flying = Sweep.stopped(run, thrown, footing, from, until, field);
                blocked = flying < until;
            } else {
                flying = from;
            }
        }
        List<Contact> found = new ArrayList<>();
        List<Swept> ways = new ArrayList<>();
        for (Graph.Blow blow : node.blows()) {
            double begin = Math.max(from, run.time(blow.at().first()));
            boolean flies = run.plan().flies(node, blow.track());
            double stop = Math.min(flies ? flying : until, run.time(blow.at().end()));
            if (begin < stop) {
                ways.add(new Swept(run, blow, footing, begin, stop));
                found.addAll(
                        Sweep.find(
                                attacker,
                                run,
                                blow,
                                footing,
                                begin,
                                stop,
                                field,
                                id -> !struck.contains(blow.id() + "/" + id)));
            }
        }
        found.sort(Comparator.comparingDouble(Contact::time).thenComparingInt(Contact::victim));
        for (Contact contact : found) {
            if (!victims.contains(contact.victim()) && victims.size() >= MOST_VICTIMS) {
                continue;
            }
            if (!striker.able(run)) {
                stop(End.STOPPED);
                return;
            }
            // Noted before anything else happens: what the hit sets off may ask again.
            victims.add(contact.victim());
            struck.add(contact.blow() + "/" + contact.victim());
            met.add(contact);
            Graph.Blow blow =
                    node.blows().stream()
                            .filter(b -> b.id().equals(contact.blow()))
                            .findFirst()
                            .orElseThrow();
            if (striker.strike(run, blow, contact)) {
                run = run.struck();
            }
            if (end != null) {
                return;
            }
        }
        if (!ways.isEmpty()) {
            striker.swept(ways);
        }
    }
}
