package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Room;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import java.util.OptionalDouble;
import net.minecraft.world.phys.Vec3;

/** Looks at the way of a leap before the body takes off. It goes by the step, as the leap will. */
public final class Leap {
    /** The way is looked at in parts of so many ticks. */
    private static final double PART = 0.5;

    /** A leap is shortened in so many parts. */
    private static final int SHORTER = 16;

    private Leap() {}

    /**
     * Whether a leap may begin here at all: from firm ground, and with air above all of its way. A
     * wall or a drop ahead is no reason against it, that only makes it shorter.
     *
     * @param stand as the node begins
     */
    public static boolean room(Run run, Stand stand, Room room) {
        if (room.ground(stand.feet(), 0.1).isEmpty() || !free(run.reaching(0), stand, room)) {
            return false;
        }
        Graph.Flight flight = run.part().flight().orElseThrow();
        for (double tick = flight.launch(); tick <= flight.land().first(); tick += PART) {
            Vec3 at = place(run, stand, tick);
            if (!room.fits(at)) {
                // Where even the ground is blocked there is a wall, and the leap ends before it.
                return !room.fits(new Vec3(at.x, stand.feet().y, at.z));
            }
        }
        return true;
    }

    /**
     * How much of its way a leap may go, from 0 to 1: as far as nothing is in the way and there is
     * ground to land on. If there is none anywhere, it goes up and down on the spot, where the body
     * just stood.
     *
     * @param now the moment at which the body stands there
     */
    public static double reach(Run run, Stand stand, Room room, double now) {
        for (int i = SHORTER; i > 0; i--) {
            double far = (double) i / SHORTER;
            Run shorter = run.reaching(far);
            Stand from = new Stand(origin(shorter, stand, now), stand.yaw(), stand.pitch());
            if (free(shorter, from, room) && lands(shorter, from, room)) {
                return far;
            }
        }
        return 0;
    }

    private static Vec3 origin(Run run, Stand stand, double now) {
        return stand.feet().subtract(Travel.level(run.stepped(now), stand.yaw()));
    }

    private static Vec3 place(Run run, Stand origin, double tick) {
        return origin.feet().add(Travel.level(run.stepped(run.time(tick)), origin.yaw()));
    }

    private static boolean free(Run run, Stand origin, Room room) {
        Graph.Flight flight = run.part().flight().orElseThrow();
        for (double tick = flight.launch(); tick <= flight.land().first(); tick += PART) {
            if (!room.fits(place(run, origin, tick))) {
                return false;
            }
        }
        return true;
    }

    private static boolean lands(Run run, Stand origin, Room room) {
        Graph.Span land = run.part().flight().orElseThrow().land();
        Vec3 above = place(run, origin, land.first() - PART);
        for (double tick = land.first(); tick <= land.end(); tick += PART) {
            Vec3 at = place(run, origin, tick);
            double from = Math.max(above.y, at.y);
            OptionalDouble ground = room.ground(new Vec3(at.x, from, at.z), from - at.y);
            if (ground.isPresent()) {
                return room.fits(new Vec3(at.x, ground.getAsDouble(), at.z));
            }
            above = at;
        }
        return false;
    }
}
