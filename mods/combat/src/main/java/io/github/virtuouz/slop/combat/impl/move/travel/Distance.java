package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Track;
import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * How near a step comes to whoever stands ahead. Right before their face there is no room for the
 * blade, and in first person nothing of it is seen.
 */
final class Distance {
    /** So much of the blade's reach is left between the body and them, if the file says nothing. */
    static final double PART = 0.7;

    /** A blow is looked at in parts of so many ticks. */
    private static final double TICKS = 0.25;

    private Distance() {}

    /** From the middle of the body to their edge, or 0 to stop only right before them. */
    static double of(Run run) {
        Graph.Node node = run.part();
        if (node.flight().isPresent()) {
            return 0;
        }
        return node.distance()
                .orElseGet(() ->
                        PART
                                * node.blows().stream()
                                        .filter(blow -> !thrown(node, blow))
                                        .mapToDouble(blow -> reach(run, blow))
                                        // So near that each of them reaches.
                                        .min()
                                        .orElse(0));
    }

    private static boolean thrown(Graph.Node node, Graph.Blow blow) {
        return node.thrown().filter(thrown -> thrown.track().equals(blow.track())).isPresent();
    }

    /** How far ahead of the feet the edge comes in a blow. */
    private static double reach(Run run, Graph.Blow blow) {
        Track track = run.track(blow.track());
        double length = run.ask().length(run.plan().side(run.part(), blow));
        double first = blow.at().first();
        double end = blow.at().end();
        int parts = Math.max(1, (int) Math.ceil((end - first) / TICKS));
        double most = 0;
        for (int i = 0; i <= parts; i++) {
            Track.Pose pose = track.at(run.part().from() + first + (end - first) * i / parts);
            for (Vec3 point : run.plan().edge(blow)) {
                Vec3 longer = new Vec3(point.x, point.y, point.z * length);
                most = Math.max(most, pose.point(longer).z);
            }
        }
        return most;
    }

    /** How much of a movement brings the body that near to the first of them, from 0 to 1. */
    static double part(AABB own, Vec3 from, Vec3 move, double distance, List<AABB> others) {
        double length = move.horizontalDistance();
        double part = 1;
        for (AABB other : others) {
            if (ahead(own, from, move, distance, other)
                    && away(from, move, part, other) < distance) {
                double free = 0;
                double near = part;
                for (int i = 0; i < 24 && (near - free) * length > 1.0E-6; i++) {
                    double middle = (free + near) / 2;
                    if (away(from, move, middle, other) < distance) {
                        near = middle;
                    } else {
                        free = middle;
                    }
                }
                part = free;
            }
        }
        return part;
    }

    /** Whether the body would run into them if it went on like this. */
    private static boolean ahead(AABB own, Vec3 from, Vec3 move, double distance, AABB other) {
        double wide = own.getXsize() / 2;
        AABB taken =
                new AABB(other.minX, from.y - 1, other.minZ, other.maxX, from.y + 1, other.maxZ)
                        .inflate(wide, 0, wide);
        Vec3 far =
                new Vec3(move.x, 0, move.z)
                        .normalize()
                        .scale(move.horizontalDistance() + distance + 1);
        // Whoever stands in it already is dealt with where a step stops right before others.
        return !taken.contains(from) && taken.clip(from, from.add(far)).isPresent();
    }

    private static double away(Vec3 from, Vec3 move, double part, AABB other) {
        double x = from.x + move.x * part;
        double z = from.z + move.z * part;
        return Math.hypot(
                Math.max(0, Math.max(other.minX - x, x - other.maxX)),
                Math.max(0, Math.max(other.minZ - z, z - other.maxZ)));
    }
}
