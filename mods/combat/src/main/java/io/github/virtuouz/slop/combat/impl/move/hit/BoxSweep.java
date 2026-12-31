package io.github.virtuouz.slop.combat.impl.move.hit;

import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Field;
import io.github.virtuouz.slop.combat.impl.move.Footing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Target;
import io.github.virtuouz.slop.combat.impl.move.Volume;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Continuous collision of the grip's boxes with moving targets and stationary terrain. */
record BoxSweep(
        int attacker, Run run, Graph.Blow blow, Footing feet, Field field, IntPredicate counts) {
    private static final List<Vec3> AXES =
            List.of(new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1));
    private static final double EPSILON = 1e-6;

    private record Path(Sweep.Piece piece, @Nullable Vec3 velocity) {}

    private record Part(Volume volume, Vec3 center, Vec3 half, List<Path> paths) {}

    // With translation alone the endpoint hull is exact on the world axes. A fast
    // thrust should search a narrow corridor, even when it crosses many blocks.
    private Path path(Sweep.Piece piece, List<Vec3> corners) {
        double a = piece.from();
        double b = piece.until();
        if (run.dodge() != null
                || run.lock() != null
                || feet.from().yaw() != feet.to().yaw()
                || feet.from().pitch() != feet.to().pitch()
                || !run.pose(blow.track(), a).turn().equals(run.pose(blow.track(), b).turn()))
            return new Path(piece, null);
        Vec3 start = world(corners.getFirst(), a);
        Vec3 travel = world(corners.getFirst(), b).subtract(start);
        AABB box = new AABB(start, start);
        for (Vec3 corner : corners) {
            Vec3 point = world(corner, a);
            box = box.minmax(new AABB(point, point));
        }
        return new Path(
                new Sweep.Piece(
                        a, b, piece.speed(), box.expandTowards(travel).inflate(2 * EPSILON)),
                travel.scale(1 / (b - a)));
    }

    private Part part(Volume volume, double from, double until) {
        double scale = run.ask().length(run.plan().side(run.part(), blow));
        Vec3 a = volume.min().scale(scale);
        Vec3 b = volume.max().scale(scale);
        List<Vec3> corners = new ArrayList<>(8);
        for (int i = 0; i < 8; i++)
            corners.add(
                    new Vec3(
                            (i & 1) == 0 ? a.x : b.x,
                            (i & 2) == 0 ? a.y : b.y,
                            (i & 4) == 0 ? a.z : b.z));
        double reach = corners.stream().mapToDouble(Vec3::length).max().orElseThrow();
        return new Part(
                volume,
                a.lerp(b, .5),
                b.subtract(a).scale(.5),
                Sweep.pieces(run, blow, feet, from, until, corners, reach).stream()
                        .map(piece -> path(piece, corners))
                        .toList());
    }

    Sweep.Result trace(List<Volume> volumes, double from, double until, boolean ground) {
        var parts = volumes.stream().map(v -> part(v, from, until)).toList();
        AABB bounds =
                parts.stream()
                        .flatMap(p -> p.paths.stream())
                        .map(p -> p.piece.box())
                        .reduce(AABB::minmax)
                        .orElseThrow();
        double stop = until;
        Sweep.BlockTouch hit = null;
        Wave wave = null;
        if (field instanceof Sweep.Collision scene) {
            for (var surface : scene.surfaces(bounds)) {
                Touch touch = first(parts, new Target(0, surface.box(), surface.box()), stop);
                if (touch == null) continue;
                stop = touch.time;
                var face = Direction.getNearest(touch.normal);
                Vec3 on = touch.place;
                if (face == Direction.UP) on = new Vec3(on.x, surface.box().maxY, on.z);
                var p = touch.piece;
                double other =
                        stop > p.from()
                                ? Math.max(p.from(), stop - .001)
                                : Math.min(p.until(), stop + .001);
                Vec3 then = world(touch.local, other);
                Vec3 now = world(touch.local, stop);
                Vec3 velocity = now.subtract(then).scale(1 / (stop - other));
                hit = new Sweep.BlockTouch(stop, on, face, surface.block(), velocity.length());
                wave =
                        face == Direction.UP && velocity.y < 0 && touch.volume.slam().isPresent()
                                ? new Wave(hit, touch.volume.slam().get())
                                : null;
            }
        }
        List<Contact> contacts = new ArrayList<>();
        if (wave != null) bounds = bounds.minmax(wave.bounds());
        for (Target target : field.near(bounds)) {
            if (!counts.test(target.id())) continue;
            Touch touch = first(parts, target, stop);
            if (touch != null
                    && (run.plan().flies(run.part(), blow.track())
                            || clear(touch.time, touch.place)))
                contacts.add(
                        contact(
                                target,
                                touch.time,
                                touch.place,
                                touch.normal,
                                touch.volume.power()));
            else if (wave != null) splash(wave, target, contacts);
        }
        return new Sweep.Result(contacts, stop, bounds, ground ? hit : null, wave);
    }

    record Wave(Sweep.BlockTouch hit, Volume.Slam slam) {
        AABB bounds() {
            Vec3 point = hit.place();
            return new AABB(point, point.add(0, slam.height(), 0))
                    .inflate(slam.radius(), 0, slam.radius())
                    .inflate(EPSILON);
        }
    }

    void splash(Wave wave, Target target, List<Contact> contacts) {
        Vec3 center = wave.hit.place();
        double time = wave.hit.time();
        AABB box = target.at(time - (feet.tick() - 1));
        if (box.maxY <= center.y || box.minY > center.y + wave.slam.height()) return;
        Vec3 source = center.add(0, EPSILON, 0);
        Vec3 on = Sweep.nearest(box, source);
        Vec3 delta = on.subtract(center);
        if (delta.horizontalDistanceSqr() <= wave.slam.radius() * wave.slam.radius()
                && clear(time, on)
                && field.clear(source, on))
            contacts.add(contact(target, time, on, delta.normalize(), wave.slam.power()));
    }

    private boolean clear(double time, Vec3 on) {
        return field.clear(feet.at(time).feet().add(0, field.eyes(), 0), on);
    }

    private Contact contact(Target target, double time, Vec3 place, Vec3 normal, double power) {
        return new Contact(
                attacker,
                run.action(),
                blow.id(),
                run.plan().side(run.part(), blow),
                time,
                target.id(),
                place,
                normal,
                power);
    }

    private Vec3 world(Vec3 point, double time) {
        return run.world(blow.track(), point, feet.at(time), time);
    }

    private record Touch(
            double time, Vec3 place, Vec3 normal, Vec3 local, Volume volume, Sweep.Piece piece) {}

    private @Nullable Touch first(List<Part> parts, Target target, double stop) {
        AABB path = target.from().minmax(target.to());
        double shift = target.shift().length();
        Touch best = null;
        for (Part part : parts) {
            for (var segment : part.paths) {
                var piece = segment.piece;
                if (piece.from() >= stop) break;
                if (!piece.box().intersects(path)) continue;
                double speed = piece.speed() + shift;
                double at = piece.from();
                while (at < Math.min(stop, piece.until())) {
                    AABB box = target.at(at - (feet.tick() - 1));
                    Vec3 center = world(part.center, at);
                    Vec3[] axes = new Vec3[3];
                    for (int i = 0; i < 3; i++)
                        axes[i] =
                                world(part.center.add(AXES.get(i)), at)
                                        .subtract(center)
                                        .normalize();
                    var gap = separation(center, axes, part.half, box);
                    if (gap.distance <= EPSILON) {
                        Vec3 local = nearest(part, axes, center, box, gap.normal);
                        best =
                                new Touch(
                                        at,
                                        Sweep.nearest(box, world(local, at)),
                                        gap.normal,
                                        local,
                                        part.volume,
                                        piece);
                        stop = at;
                        break;
                    }
                    if (segment.velocity != null)
                        speed = target.shift().subtract(segment.velocity).dot(gap.normal);
                    if (speed <= 0) break;
                    // No material point can cross this separating plane any sooner.
                    at = Math.max(Math.nextUp(at), at + gap.distance / speed);
                }
            }
        }
        return best;
    }

    // On the supporting face choose the point nearest the target centre.
    private static Vec3 nearest(Part part, Vec3[] axes, Vec3 center, AABB box, Vec3 normal) {
        Vec3 delta = box.getCenter().subtract(center);
        double[] half = {part.half.x, part.half.y, part.half.z};
        double[] local = new double[3];
        for (int i = 0; i < 3; i++) {
            double side = axes[i].dot(normal);
            local[i] =
                    Math.abs(side) < EPSILON
                            ? Math.clamp(delta.dot(axes[i]), -half[i], half[i])
                            : -Math.copySign(half[i], side);
        }
        return part.center.add(local[0], local[1], local[2]);
    }

    private record Gap(double distance, Vec3 normal) {}

    /** Three world axes, three box axes and nine edge cross products. */
    private static Gap separation(Vec3 center, Vec3[] axes, Vec3 half, AABB box) {
        Vec3 delta = center.subtract(box.getCenter());
        double best = Double.NEGATIVE_INFINITY;
        Vec3 normal = Vec3.ZERO;
        for (int i = 0; i < 15; i++) {
            Vec3 n;
            if (i < 3) n = AXES.get(i);
            else if (i < 6) n = axes[i - 3];
            else {
                n = axes[i / 3 - 2].cross(AXES.get(i % 3));
                double length = n.length();
                if (length < 1e-12) continue;
                n = n.scale(1 / length);
            }
            double d = delta.dot(n);
            double gap =
                    Math.abs(d)
                            - half.x * Math.abs(axes[0].dot(n))
                            - half.y * Math.abs(axes[1].dot(n))
                            - half.z * Math.abs(axes[2].dot(n))
                            - .5
                                    * (box.getXsize() * Math.abs(n.x)
                                            + box.getYsize() * Math.abs(n.y)
                                            + box.getZsize() * Math.abs(n.z));
            if (gap > best) {
                best = gap;
                normal = d < 0 ? n.scale(-1) : n;
            }
        }
        return new Gap(best, normal);
    }
}
