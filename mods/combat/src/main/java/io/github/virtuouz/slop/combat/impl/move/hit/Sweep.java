package io.github.virtuouz.slop.combat.impl.move.hit;

import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Field;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.Target;
import io.github.virtuouz.slop.combat.impl.move.Track;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.function.IntPredicate;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Whom an edge meets on its way between two moments of a tick. It steps so far as nothing can have
 * been reached yet, by the distance left and the fastest the edge can go, so it misses nothing in
 * between and counts nobody further away than {@link #NEAR}.
 */
public final class Sweep {
    /** This near, in blocks, counts as touching. */
    static final double NEAR = 1.0 / 64;

    private Sweep() {}

    /** The first touch of everybody near, one each. Whoever is behind a solid block isn't met. */
    public static List<Contact> find(
            int attacker,
            Run run,
            Graph.Blow blow,
            Footing footing,
            double from,
            double until,
            Field field,
            IntPredicate counts) {
        List<Contact> found = new ArrayList<>();
        for (Target target : field.near(around(run, blow, footing, from, until))) {
            if (!counts.test(target.id())) {
                continue;
            }
            Touch touch = first(run, blow, footing, from, until, target);
            if (touch == null) {
                continue;
            }
            AABB box = target.at(touch.time - (footing.tick() - 1));
            Vec3 on = nearest(box, touch.place);
            boolean thrown = run.plan().flies(run.part(), blow.track());
            Vec3 eyes = footing.at(touch.time).feet().add(0, field.eyes(), 0);
            // A thrown weapon looks for blocks on its own way.
            if (thrown || field.clear(eyes, on)) {
                found.add(
                        new Contact(
                                attacker,
                                run.action(),
                                blow.id(),
                                run.plan().side(run.part(), blow),
                                touch.time,
                                target.id(),
                                on));
            }
        }
        return found;
    }

    /** When a thrown weapon meets a solid block, or {@code until}. */
    public static double stopped(
            Run run, Graph.Throw thrown, Footing footing, double from, double until, Field field) {
        double begin = Math.max(from, run.time(thrown.leave()));
        double end = Math.min(until, run.time(thrown.back()));
        int parts = 4;
        for (int i = 0; begin < end && i < parts; i++) {
            double a = begin + (end - begin) * i / parts;
            double b = begin + (end - begin) * (i + 1) / parts;
            if (!field.clear(grip(run, thrown, footing, a), grip(run, thrown, footing, b))) {
                return a;
            }
        }
        return until;
    }

    /**
     * Whether a weapon that leaves the hand but goes with the body has room for its whole way.
     * Asked once, as it leaves.
     */
    public static boolean free(Run run, Graph.Throw thrown, Footing footing, Field field) {
        double begin = run.time(thrown.leave());
        double end = run.time(thrown.back());
        Stand stand = footing.at(begin);
        int parts = (int) Math.ceil((end - begin) * 4);
        Vec3 last = run.world(thrown.track(), Vec3.ZERO, stand, begin);
        for (int i = 0; i <= parts; i++) {
            double time = begin + (end - begin) * i / parts;
            Vec3 grip = run.world(thrown.track(), Vec3.ZERO, stand, time);
            if (!field.clear(last, grip)) {
                return false;
            }
            for (Graph.Blow blow : run.part().blows()) {
                if (blow.track().equals(thrown.track())
                        && !run.edge(blow, stand, time).stream()
                                .allMatch(point -> field.clear(grip, point))) {
                    return false;
                }
            }
            last = grip;
        }
        return true;
    }

    private static Vec3 grip(Run run, Graph.Throw thrown, Footing footing, double time) {
        return run.world(thrown.track(), Vec3.ZERO, footing.at(time), time);
    }

    record Touch(double time, Vec3 place) {}

    /** The first moment at which the edge touches the target, or null. */
    static Touch first(
            Run run, Graph.Blow blow, Footing footing, double from, double until, Target target) {
        Track track = run.track(blow.track());
        double clip = run.part().from();
        // Between two of these moments every part of the movement is even.
        TreeSet<Double> corners = new TreeSet<>(List.of(from, until));
        for (double corner : run.timing().real()) {
            corners.add(run.start() + corner);
        }
        int last = track.before(clip + run.tick(until));
        for (int i = track.before(clip + run.tick(from)); i <= last; i++) {
            corners.add(run.time(track.keys().get(i).tick() - clip));
        }
        double at = from;
        for (double corner : corners) {
            if (corner <= at || corner > until) {
                continue;
            }
            double fastest = fastest(run, blow, footing, track, at, corner, target);
            while (at < corner) {
                List<Vec3> edge = run.edge(blow, footing.at(at), at);
                AABB box = target.at(at - (footing.tick() - 1));
                Vec3 place = closest(edge, box);
                double left = Math.sqrt(box.distanceToSqr(place)) - blow.radius();
                if (left <= NEAR) {
                    return new Touch(at, place);
                }
                at = fastest > 0 ? at + left / fastest : corner;
            }
            at = corner;
        }
        return null;
    }

    /** More than any point of the edge can near the target, in blocks a tick. */
    private static double fastest(
            Run run,
            Graph.Blow blow,
            Footing footing,
            Track track,
            double from,
            double until,
            Target target) {
        double middle = run.part().from() + run.tick((from + until) / 2);
        int i = track.before(middle);
        double radius = reach(run, blow);
        double speed = target.shift().length();
        double around = 0;
        if (i + 1 < track.keys().size()) {
            Track.Key a = track.keys().get(i);
            Track.Key b = track.keys().get(i + 1);
            // The node's own ticks in one of the game's.
            double rate = (run.tick(until) - run.tick(from)) / (until - from);
            double ticks = (double) b.tick() - a.tick();
            speed += rate / ticks * (a.place().distance(b.place()) + Track.angle(a, b) * radius);
            around = Math.max(a.place().length(), b.place().length()) + radius;
        }
        Vec3 walked = footing.to().feet().subtract(footing.from().feet());
        double turned =
                Math.toRadians(
                        Math.abs(Mth.wrapDegrees(footing.to().yaw() - footing.from().yaw()))
                                + Math.abs(footing.to().pitch() - footing.from().pitch()));
        return speed + walked.length() + turned * (around + run.plan().graph().shoulders());
    }

    /** From the grip to the furthest point of the edge. */
    private static double reach(Run run, Graph.Blow blow) {
        double length = Math.max(1, run.ask().length(run.plan().side(run.part(), blow)));
        return run.plan().edge(blow).stream().mapToDouble(Vec3::length).max().orElse(0) * length;
    }

    /** A box that the edge can't leave. */
    private static AABB around(
            Run run, Graph.Blow blow, Footing footing, double from, double until) {
        Track track = run.track(blow.track());
        double clip = run.part().from();
        double far = 0;
        int last = Math.min(track.keys().size() - 1, track.before(clip + run.tick(until)) + 1);
        for (int i = track.before(clip + run.tick(from)); i <= last; i++) {
            far = Math.max(far, track.keys().get(i).place().length());
        }
        // The tilt turns around the shoulders, which adds at most twice their height.
        far += reach(run, blow) + blow.radius() + 2 * run.plan().graph().shoulders();
        AABB feet = new AABB(footing.from().feet(), footing.to().feet());
        if (run.lock() != null) {
            feet = feet.minmax(new AABB(run.lock().feet(), run.lock().feet()));
        }
        return feet.inflate(far);
    }

    /** The point of the edge that is nearest to the box. */
    static Vec3 closest(List<Vec3> edge, AABB box) {
        Vec3 best = edge.getFirst();
        double least = Double.POSITIVE_INFINITY;
        for (int i = 1; i < edge.size(); i++) {
            Vec3 a = edge.get(i - 1);
            Vec3 b = edge.get(i);
            // The distance to a box has a single valley along a line.
            double low = 0;
            double high = 1;
            for (int k = 0; k < 24; k++) {
                double left = (2 * low + high) / 3;
                double right = (low + 2 * high) / 3;
                if (box.distanceToSqr(a.lerp(b, left)) <= box.distanceToSqr(a.lerp(b, right))) {
                    high = right;
                } else {
                    low = left;
                }
            }
            Vec3 place = a.lerp(b, (low + high) / 2);
            double distance = box.distanceToSqr(place);
            if (distance < least) {
                least = distance;
                best = place;
            }
        }
        return best;
    }

    private static Vec3 nearest(AABB box, Vec3 to) {
        return new Vec3(
                Math.clamp(to.x, box.minX, box.maxX),
                Math.clamp(to.y, box.minY, box.maxY),
                Math.clamp(to.z, box.minZ, box.maxZ));
    }
}
