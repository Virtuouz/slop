package io.github.virtuouz.slop.combat.impl.effect;

import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The server says twice that a move's blow hurt somebody: where and when for each blow, and how
 * hard once a tick for each victim. This puts both together, in whichever order they come, so that
 * everything is shown once.
 */
public final class Meetings {
    /** For an impact that doesn't say which blow it was. */
    public static final int ANY = Integer.MAX_VALUE;

    /** So many ticks later the two don't belong together any more. */
    private static final int KEPT = 5;

    /** Whether an impact belongs to a move, and where its sparks go. */
    public enum Kind {
        /** No blow of a move is known for it: a swing, or its contact got lost. */
        ALONE,
        /** The first word of how hard a blow was. */
        MET,
        /** Its sparks were already shown without it. */
        LATE
    }

    public record Answer(Kind kind, @Nullable Vec3 place) {}

    private static final class Met {
        final Contact contact;
        final int blow;
        final long tick;
        boolean shown;

        Met(Contact contact, int blow, long tick) {
            this.contact = contact;
            this.blow = blow;
            this.tick = tick;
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
     */
    public void hurt(Contact contact, int blow, long tick) {
        met.add(new Met(contact, blow, tick));
    }

    /**
     * How hard it was. Both hands in one tick are one impact, named by the later blow, so it takes
     * all contacts up to that.
     */
    public Answer impact(int attacker, int number, int blow, int victim) {
        Kind kind = Kind.ALONE;
        Vec3 place = null;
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
            } else if (kind == Kind.ALONE) {
                kind = Kind.LATE;
            }
        }
        return new Answer(kind, place);
    }

    /**
     * At the end of a tick: blows of which nobody said how hard they were. Several on the same
     * victim are one.
     */
    public List<Contact> unanswered(long tick) {
        List<Contact> left = new ArrayList<>();
        for (Met one : met) {
            if (!one.shown) {
                one.shown = true;
                Contact contact = one.contact;
                left.removeIf(other ->
                        other.attacker() == contact.attacker()
                                && other.victim() == contact.victim());
                left.add(contact);
            }
        }
        met.removeIf(one -> tick - one.tick >= KEPT);
        return left;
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
     * Whether the own weapon is held for a moment: at the first blow of an action that hurts, and
     * at each that interrupts. Not if the picture has gone on to something else meanwhile.
     *
     * @param run what the player does now
     */
    public boolean holds(Contact contact, @Nullable Run run) {
        if (run == null || run.action() != contact.action()) {
            return false;
        }
        Graph.Blow blow =
                run.part().blows().stream()
                        .filter(one -> one.id().equals(contact.blow()))
                        .findFirst()
                        .orElse(null);
        if (blow == null) {
            return false;
        }
        if (action != run.action()) {
            action = run.action();
            held.clear();
        }
        boolean first = held.isEmpty();
        return held.add(blow.id()) && (first || blow.interrupts());
    }
}
