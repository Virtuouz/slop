package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Field;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.hit.Sweep;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;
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
                    }
                    case MISSED -> stop(End.FELL);
                    case FLYING -> {}
                }
                break;
            } else if (at >= run.end()) {
                follow();
            } else {
                break;
            }
        }
        return met;
    }

    private void follow() {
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
        struck.clear();
        victims.clear();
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
        if (node.thrown().isPresent()) {
            Graph.Throw thrown = node.thrown().get();
            if (run.lock() == null && run.time(thrown.lock()) <= until) {
                run = run.locked(footing.at(run.time(thrown.lock())));
            }
            if (!blocked) {
                flying = Sweep.stopped(run, thrown, footing, from, until, field);
                blocked = flying < until;
            } else {
                flying = from;
            }
        }
        List<Contact> found = new ArrayList<>();
        for (Graph.Blow blow : node.blows()) {
            double begin = Math.max(from, run.time(blow.at().first()));
            boolean thrown = node.thrown().filter(t -> t.track().equals(blow.track())).isPresent();
            double stop = Math.min(thrown ? flying : until, run.time(blow.at().end()));
            if (begin < stop) {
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
    }
}
