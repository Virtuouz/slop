package io.github.virtuouz.slop.combat.impl.effect;

import io.github.virtuouz.slop.combat.impl.clip.Halt;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The server says twice that a move's blow hurt somebody: where and when for each blow, and how
 * hard once a tick for each victim. This puts both together, in whichever order they come, so that
 * everything is shown once.
 */
public final class Meetings {
    /** So many ticks later the two don't belong together any more. */
    private static final int KEPT = 5;

    // What is drawn is slimmer than the box that counts. So much later the blade is seen in it.
    private static final double INSIDE = 0.4;

    /** Nothing waits longer than this, whatever the clocks say. */
    static final double LONGEST = 2.5;

    /** Whether an impact belongs to a move, and where its sparks go. */
    public enum Kind {
        /** No blow of a move is known for it: a swing, or its contact got lost. */
        ALONE,
        /** The first word of how hard a blow was. */
        MET,
        /** Its sparks were already shown without it. */
        LATE
    }

    /**
     * @param at the moment given to {@link #hurt}
     */
    public record Answer(Kind kind, @Nullable Vec3 place, double at) {}

    /** A blow of which nobody said how hard it was. */
    public record Plain(Contact contact, double at) {}

    private static final class Met {
        final Contact contact;
        final int blow;
        final long tick;
        final double at;
        boolean shown;

        Met(Contact contact, int blow, long tick, double at) {
            this.contact = contact;
            this.blow = blow;
            this.tick = tick;
            this.at = at;
        }
    }

    private final List<Met> met = new ArrayList<>();
    private int action = -1;
    private final Set<String> held = new HashSet<>();

    public void clear() {
        met.clear();
        action = -1;
        held.clear();
    }

    /**
     * A blow of somebody's move hurt.
     *
     * @param blow its place among the blows of its node
     * @param at when the picture gets there, on any clock
     */
    public void hurt(Contact contact, int blow, long tick, double at) {
        met.add(new Met(contact, blow, tick, at));
    }

    /**
     * How hard it was. Both hands in one tick are one impact, named by the later blow, so it takes
     * all contacts up to that.
     */
    public Answer impact(int attacker, int number, int blow, int victim) {
        Kind kind = Kind.ALONE;
        Vec3 place = null;
        double at = 0;
        for (Met one : met) {
            Contact contact = one.contact;
            if (contact.attacker() != attacker
                    || contact.action() != number
                    || contact.victim() != victim
                    || one.blow > blow) {
                continue;
            }
            if (!one.shown) {
                one.shown = true;
                kind = Kind.MET;
                place = contact.place();
                at = one.at;
            } else if (kind == Kind.ALONE) {
                kind = Kind.LATE;
            }
        }
        return new Answer(kind, place, at);
    }

    /**
     * At the end of a tick: blows of which nobody said how hard they were. Several on the same
     * victim are one.
     */
    public List<Plain> unanswered(long tick) {
        List<Plain> left = new ArrayList<>();
        for (Met one : met) {
            if (!one.shown) {
                one.shown = true;
                Contact contact = one.contact;
                left.removeIf(other ->
                        other.contact.attacker() == contact.attacker()
                                && other.contact.victim() == contact.victim());
                left.add(new Plain(contact, one.at));
            }
        }
        met.removeIf(one -> tick - one.tick >= KEPT);
        return left;
    }

    /**
     * How many ticks the picture still needs until the blade is where it hit. The server is ahead
     * of it, so without the wait the sparks would fly first and the blade come after them.
     *
     * @param run what the attacker does now
     * @param now the moment of the run that the picture shows
     */
    public static double wait(Contact contact, @Nullable Run run, double now) {
        if (run == null || run.action() != contact.action() || blow(contact, run) == null) {
            return 0;
        }
        return Math.clamp(run.start() + contact.time() + INSIDE - now, 0, LONGEST);
    }

    /**
     * Where sparks are seen: where the way from whoever struck to the contact goes into the body.
     * The contact itself may be deep inside a big one.
     */
    public static Vec3 surface(AABB body, Vec3 from, Vec3 contact) {
        return body.contains(from) ? contact : body.clip(from, contact).orElse(contact);
    }

    @Nullable
    private static Graph.Blow blow(Contact contact, Run run) {
        return run.part().blows().stream()
                .filter(one -> one.id().equals(contact.blow()))
                .findFirst()
                .orElse(null);
    }

    /** Where a blow is among those of its node, or 0. */
    public static int place(@Nullable Run run, String blow) {
        if (run != null) {
            for (Graph.Node node : run.plan().graph().nodes().values()) {
                for (int i = 0; i < node.blows().size(); i++) {
                    if (node.blows().get(i).id().equals(blow)) {
                        return i;
                    }
                }
            }
        }
        return 0;
    }

    /**
     * How long to hold the weapon on the first victim of this blow. Without an explicit duration
     * only the first damaging blow and those that interrupt hold the weapon.
     *
     * @param run what the player does now
     */
    public OptionalDouble hold(Contact contact, @Nullable Run run) {
        if (run == null || run.action() != contact.action()) {
            return OptionalDouble.empty();
        }
        Graph.Blow blow = blow(contact, run);
        if (blow == null) {
            return OptionalDouble.empty();
        }
        if (action != run.action()) {
            action = run.action();
            held.clear();
        }
        boolean first = held.isEmpty();
        if (!held.add(blow.id())) return OptionalDouble.empty();
        if (blow.impact().hitStop().isPresent())
            return OptionalDouble.of(blow.impact().hitStop().get());
        return first || blow.interrupts() ? OptionalDouble.of(Halt.STANDS) : OptionalDouble.empty();
    }
}
