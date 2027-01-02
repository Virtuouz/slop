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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Whom an edge meets on its way between two moments of a tick. It steps so far as nothing can have
 * been reached yet, by the distance left and the fastest the edge can go, so it misses nothing in
 * between and counts nobody further away than {@link #NEAR}.
 */
public final class Sweep {
    /** This near, in blocks, counts as touching. */
    static final double NEAR = 1.0 / 64;

    /** Boxes that only just touch don't count as meeting. */
    private static final double TINY = 1e-6;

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
        if (run.plan().profile().rules().isPresent())
            return trace(attacker, run, blow, footing, from, until, field, counts).contacts();
        var pieces = pieces(run, blow, footing, from, until, null, reach(run, blow));
        if (pieces.isEmpty()) return new ArrayList<>();
        return contacts(attacker, run, blow, footing, field, counts, pieces, bounds(pieces), until);
    }

    /** A world (or replay) with calibrated obstruction geometry. */
    public interface Collision extends Field {
        List<Vec3> solid(Run run, Graph.Blow blow);

        List<AABB> blocks(AABB bounds);

        default List<Surface> surfaces(AABB bounds) {
            return blocks(bounds).stream()
                    .map(box -> new Surface(BlockPos.containing(box.getCenter()), box))
                    .toList();
        }
    }

    public record Surface(BlockPos block, AABB box) {
        BlockTouch touch(double time, Vec3 point, double speed) {
            Vec3 place = nearest(box, point);
            Vec3 delta = point.subtract(place);
            Direction normal;
            if (delta.lengthSqr() > 0) {
                normal = Direction.getNearest(delta);
            } else {
                // The span may open with the edge already inside the block.
                double least = Double.POSITIVE_INFINITY;
                normal = Direction.UP;
                for (Direction face : Direction.values()) {
                    var axis = face.getAxis();
                    double plane =
                            face.getAxisDirection() == Direction.AxisDirection.POSITIVE
                                    ? box.max(axis)
                                    : box.min(axis);
                    double distance = Math.abs(point.get(axis) - plane);
                    if (distance < least) {
                        least = distance;
                        normal = face;
                    }
                }
                place = point.add(Vec3.atLowerCornerOf(normal.getNormal()).scale(least));
            }
            return new BlockTouch(time, place, normal, block, speed);
        }
    }

    public record BlockTouch(
            double time, Vec3 place, Direction normal, BlockPos block, double speed) {}

    public record Result(
            List<Contact> contacts,
            double stop,
            AABB bounds,
            @Nullable BlockTouch ground,
            @Nullable BoxSweep.Wave wave) {
        Result(List<Contact> contacts, double stop, AABB bounds, @Nullable BlockTouch ground) {
            this(contacts, stop, bounds, ground, null);
        }

        public boolean splashes() {
            return wave != null;
        }
    }

    public static Result trace(
            int attacker,
            Run run,
            Graph.Blow blow,
            Footing footing,
            double from,
            double until,
            Field field,
            IntPredicate counts) {
        return trace(attacker, run, blow, footing, from, until, field, counts, false);
    }

    // A ground shock starts at the drawn drum. It cannot cross a wall or hit
    // someone on another floor, even if the horizontal distance is small.
    private static Result ring(
            int attacker,
            Run run,
            Graph.Blow blow,
            Footing footing,
            double from,
            double until,
            Field field,
            IntPredicate counts) {
        double time = run.time(blow.contact().orElseThrow());
        Stand stand = footing.at(time);
        var edge = run.edge(blow, stand, time);
        Vec3 drum = edge.getFirst().lerp(edge.getLast(), .5);
        Vec3 center = new Vec3(drum.x, stand.feet().y + .15, drum.z);
        double radius = blow.impact().ring();
        AABB bounds = new AABB(center, center).inflate(radius, .65, radius);
        List<Contact> contacts = new ArrayList<>();
        Vec3 eye = stand.feet().add(0, field.eyes(), 0);
        // The fighter can lose the ground flag for a fractional step on impact.
        // In the world check for solid ground under the drum itself.
        if (time < from || time >= until) return new Result(contacts, until, bounds, null);
        boolean ground =
                field instanceof WorldField
                        ? !field.clear(center, center.add(0, -.55, 0))
                        : footing.ground();
        if (ground && field.clear(eye, center)) {
            for (Target target : field.near(bounds)) {
                var box = target.at(time - footing.tick() + 1);
                Vec3 at = nearest(box, center);
                if (counts.test(target.id())
                        && Math.abs(box.minY - center.y) < .7
                        && at.subtract(center).horizontalDistance() <= radius
                        && field.clear(center, at)
                        && field.clear(eye, at))
                    contacts.add(
                            new Contact(
                                    attacker,
                                    run.action(),
                                    blow.id(),
                                    Graph.Side.MAIN,
                                    time,
                                    target.id(),
                                    at));
            }
        }
        return new Result(contacts, until, bounds, null);
    }

    /** A stock cut can report a block but only calibrated steel can stop there. */
    public static Result trace(
            int attacker,
            Run run,
            Graph.Blow blow,
            Footing footing,
            double from,
            double until,
            Field field,
            IntPredicate counts,
            boolean ground) {
        if (blow.impact().ring() > 0)
            return ring(attacker, run, blow, footing, from, until, field, counts);
        var rules = run.plan().profile().rules();
        if (rules.isPresent()) {
            var stroke = rules.get().nodes().get(run.node()).blows().get(blow.id());
            if (!stroke.volumes().isEmpty() && from < until)
                return new BoxSweep(attacker, run, blow, footing, field, counts)
                        .trace(stroke.volumes(), from, until, ground);
        }
        double stop = until;
        List<Piece> pieces = pieces(run, blow, footing, from, until, null, reach(run, blow));
        if (pieces.isEmpty()) {
            return new Result(List.of(), stop, new AABB(Vec3.ZERO, Vec3.ZERO), null);
        }
        AABB all = bounds(pieces);
        boolean calibrated = run.plan().profile().rules().isPresent();
        BlockTouch hit = null;
        if ((calibrated || ground) && field instanceof Collision scene) {
            var points = calibrated ? scene.solid(run, blow) : null;
            var path = pieces;
            if (points != null) {
                double radius = points.stream().mapToDouble(Vec3::length).max().orElseThrow();
                path = pieces(run, blow, footing, from, until, points, radius);
            }
            Touch earliest = null;
            Surface surface = null;
            for (Surface candidate : scene.surfaces(calibrated ? bounds(path) : all)) {
                AABB box = candidate.box;
                Touch wall = first(run, blow, footing, path, new Target(0, box, box), points);
                if (wall != null && (earliest == null || wall.time < earliest.time)) {
                    earliest = wall;
                    surface = candidate;
                }
            }
            if (earliest != null) {
                if (calibrated) stop = earliest.time;
                if (ground) hit = contact(run, blow, footing, points, earliest, surface);
            }
        }
        if (stop == from) return new Result(List.of(), stop, all, hit);
        return new Result(
                contacts(attacker, run, blow, footing, field, counts, pieces, all, stop),
                stop,
                all,
                hit);
    }

    private static BlockTouch contact(
            Run run,
            Graph.Blow blow,
            Footing footing,
            @Nullable List<Vec3> section,
            Touch hit,
            Surface surface) {
        // Follow the same material point. The nearest point slides along the blade.
        List<Vec3> local = section == null ? run.edge(blow) : section;
        Vec3 point =
                local.size() == 1
                        ? local.getFirst()
                        : local.get(hit.segment).lerp(local.get(hit.segment + 1), hit.fraction);
        double other =
                hit.time > hit.begin
                        ? Math.max(hit.begin, hit.time - .001)
                        : Math.min(hit.end, hit.time + .001);
        Vec3 then = run.world(blow.track(), point, footing.at(other), other);
        double speed = then.distanceTo(hit.place) / Math.abs(other - hit.time);
        return surface.touch(hit.time, hit.place, speed);
    }

    private static List<Contact> contacts(
            int attacker,
            Run run,
            Graph.Blow blow,
            Footing footing,
            Field field,
            IntPredicate counts,
            List<Piece> pieces,
            AABB all,
            double stop) {
        var found = new java.util.LinkedHashMap<Integer, Contact>();
        for (Target target : field.near(all)) {
            if (!counts.test(target.id())) {
                continue;
            }
            Touch touch = first(run, blow, footing, pieces, target, null);
            if (touch == null || touch.time >= stop) {
                continue;
            }
            AABB box = target.at(touch.time - (footing.tick() - 1));
            Vec3 on = nearest(box, touch.place);
            boolean thrown = run.plan().flies(run.part(), blow.track());
            Vec3 eyes = footing.at(touch.time).feet().add(0, field.eyes(), 0);
            // A thrown weapon looks for blocks on its own way.
            if (thrown || field.clear(eyes, on)) {
                found.merge(
                        target.id(),
                        new Contact(
                                attacker,
                                run.action(),
                                blow.id(),
                                run.plan().side(run.part(), blow),
                                touch.time,
                                target.id(),
                                on,
                                run.plan().profile().rules().isPresent()
                                        ? touch.place.subtract(on).normalize()
                                        : Vec3.ZERO),
                        (a, b) -> a.time() <= b.time() ? a : b);
            }
        }
        return new ArrayList<>(found.values());
    }

    private static AABB bounds(List<Piece> pieces) {
        return pieces.stream().map(Piece::box).reduce(AABB::minmax).orElseThrow();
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

    record Touch(double time, Vec3 place, int segment, double fraction, double begin, double end) {}

    private record Closest(Vec3 place, int segment, double fraction) {}

    /**
     * A time in which every part of the movement is even.
     *
     * @param speed more than any point of the edge does, in blocks a tick
     * @param box where the edge can touch something in this time
     */
    record Piece(double from, double until, double speed, AABB box) {}

    /** A null section uses the graph edge directly, including for stock attacks. */
    private static List<Vec3> sample(
            Run run, Graph.Blow blow, Footing footing, double time, @Nullable List<Vec3> section) {
        Stand stand = footing.at(time);
        if (section == null) return run.edge(blow, stand, time);
        return section.stream().map(p -> run.world(blow.track(), p, stand, time)).toList();
    }

    static List<Piece> pieces(
            Run run,
            Graph.Blow blow,
            Footing footing,
            double from,
            double until,
            @Nullable List<Vec3> section,
            double radius) {
        Track track = run.track(blow.track());
        double clip = run.part().from();
        TreeSet<Double> corners = new TreeSet<>(List.of(until));
        for (double corner : run.timing().real()) {
            corners.add(run.start() + corner);
        }
        if (run.dodge() != null)
            for (var key : run.dodge().turn()) corners.add(run.time(key.at() * run.part().ticks()));
        int last = track.before(clip + run.tick(until));
        for (int i = track.before(clip + run.tick(from)); i <= last; i++) {
            corners.add(run.time(track.keys().get(i).tick() - clip));
        }
        List<Piece> pieces = new ArrayList<>();
        double at = from;
        for (double corner : corners) {
            if (corner <= at || corner > until) {
                continue;
            }
            double speed = fastest(run, radius, footing, track, at, corner);
            double middle = (at + corner) / 2;
            // No point gets further from where it is in the middle.
            double far = speed * (corner - at) / 2 + blow.radius() + NEAR + TINY;
            pieces.add(
                    new Piece(
                            at,
                            corner,
                            speed,
                            hull(sample(run, blow, footing, middle, section)).inflate(far)));
            at = corner;
        }
        return pieces;
    }

    private static AABB hull(List<Vec3> points) {
        AABB box = new AABB(points.getFirst(), points.getFirst());
        for (Vec3 point : points) {
            box = box.minmax(new AABB(point, point));
        }
        return box;
    }

    /** The first moment at which the edge touches the target, or null. */
    static Touch first(
            Run run, Graph.Blow blow, Footing footing, double from, double until, Target target) {
        return first(
                run,
                blow,
                footing,
                pieces(run, blow, footing, from, until, null, reach(run, blow)),
                target,
                null);
    }

    private static Touch first(
            Run run,
            Graph.Blow blow,
            Footing footing,
            List<Piece> pieces,
            Target target,
            @Nullable List<Vec3> section) {
        AABB everywhere = target.from().minmax(target.to());
        double shift = target.shift().length();
        for (Piece piece : pieces) {
            // Almost everybody in a crowd is out of reach most of the time.
            if (!piece.box.intersects(everywhere)) {
                continue;
            }
            double fastest = piece.speed + shift;
            double at = piece.from;
            while (at < piece.until) {
                List<Vec3> edge = sample(run, blow, footing, at, section);
                AABB box = target.at(at - (footing.tick() - 1));
                Closest near = locate(edge, box);
                Vec3 place = near.place;
                double left = Math.sqrt(box.distanceToSqr(place)) - blow.radius();
                if (left <= NEAR) {
                    return new Touch(
                            at, place, near.segment, near.fraction, piece.from, piece.until);
                }
                at = fastest > 0 ? Math.max(Math.nextUp(at), at + left / fastest) : piece.until;
            }
        }
        return null;
    }

    /** More than any point of the edge does, in blocks a tick. */
    private static double fastest(
            Run run, double radius, Footing footing, Track track, double from, double until) {
        double middle = run.part().from() + run.tick((from + until) / 2);
        int i = track.before(middle);
        double speed = 0;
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
        if (run.dodge() != null || run.plan().profile().rules().isPresent())
            around = Math.max(around, track.keys().get(i).place().length() + radius);
        if (run.dodge() != null) {
            speed +=
                    run.dodge().speed((middle - run.part().from()) / run.part().ticks())
                            * (around + .9);
            around += 1.8;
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

    /** The point of the edge that is nearest to the box. */
    static Vec3 closest(List<Vec3> edge, AABB box) {
        return locate(edge, box).place;
    }

    private static Closest locate(List<Vec3> edge, AABB box) {
        int segment = 0;
        double fraction = 0;
        Vec3 best = edge.getFirst();
        double least = Double.POSITIVE_INFINITY;
        for (int i = 1; i < edge.size(); i++) {
            Vec3 a = edge.get(i - 1);
            Vec3 b = edge.get(i);
            // The distance to a box has a single valley along a line: halve toward its bottom.
            double low = 0;
            double high = 1;
            for (int k = 0; k < 24; k++) {
                double middle = (low + high) / 2;
                if (rises(a, b, middle, box)) {
                    high = middle;
                } else {
                    low = middle;
                }
            }
            Vec3 place = a.lerp(b, (low + high) / 2);
            double distance = box.distanceToSqr(place);
            if (distance < least) {
                least = distance;
                segment = i - 1;
                fraction = (low + high) / 2;
                best = place;
            }
        }
        return new Closest(best, segment, fraction);
    }

    /** Whether the distance to the box doesn't get less any more further along the line. */
    private static boolean rises(Vec3 a, Vec3 b, double part, AABB box) {
        return slope(a.x, b.x, part, box.minX, box.maxX)
                        + slope(a.y, b.y, part, box.minY, box.maxY)
                        + slope(a.z, b.z, part, box.minZ, box.maxZ)
                >= 0;
    }

    private static double slope(double a, double b, double part, double min, double max) {
        double at = a + (b - a) * part;
        return (at - Math.clamp(at, min, max)) * (b - a);
    }

    static Vec3 nearest(AABB box, Vec3 to) {
        return new Vec3(
                Math.clamp(to.x, box.minX, box.maxX),
                Math.clamp(to.y, box.minY, box.maxY),
                Math.clamp(to.z, box.minZ, box.maxZ));
    }
}
