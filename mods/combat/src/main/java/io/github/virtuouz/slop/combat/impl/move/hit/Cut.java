package io.github.virtuouz.slop.combat.impl.move.hit;

import io.github.virtuouz.slop.combat.impl.Impacts;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Which way the blade goes where it meets somebody. */
final class Cut {
    /** So many ticks before and after the contact are looked at. */
    private static final double AROUND = 0.25;

    /** Below this, in blocks, the blade counts as still. */
    private static final double STILL = 1e-3;

    private Cut() {}

    /**
     * @param stand where the body stands and which way the move faces
     * @param time when they met
     * @param place where
     */
    static Impacts.Aim aim(
            Run run, Graph.Blow blow, Stand stand, double time, Vec3 place, boolean heavy) {
        if (blow.impact().pushDirection().isPresent()) {
            Vec3 local = blow.impact().pushDirection().get();
            double left = run.ask().mirrored() ? -local.x : local.x;
            Vec3 way = stand.at(Vec3.ZERO).world(new Vector3d(left, local.y, local.z), 0, 0);
            return Impacts.Aim.along(way, heavy);
        }
        double from = Math.max(time - AROUND, run.time(blow.at().first()));
        double to = Math.min(time + AROUND, run.time(blow.at().end()));
        List<Vec3> before = edge(run, blow, stand, time, from);
        List<Vec3> after = edge(run, blow, stand, time, to);
        List<Vec3> now = edge(run, blow, stand, time, time);
        Vec3 way = Vec3.ZERO;
        double least = Double.POSITIVE_INFINITY;
        for (int i = 1; i < now.size(); i++) {
            Vec3 a = now.get(i - 1);
            Vec3 along = now.get(i).subtract(a);
            double length = along.lengthSqr();
            double part =
                    length > 0 ? Math.clamp(place.subtract(a).dot(along) / length, 0.0, 1.0) : 0;
            double distance = a.add(along.scale(part)).distanceToSqr(place);
            if (distance < least) {
                least = distance;
                way =
                        after.get(i - 1)
                                .lerp(after.get(i), part)
                                .subtract(before.get(i - 1).lerp(before.get(i), part));
            }
        }
        if (way.length() < STILL) {
            way = Vec3.directionFromRotation(0, (float) stand.yaw());
        }
        return Impacts.Aim.along(way, heavy);
    }

    // Sample the centre of the moving head, including the authored root displacement.
    static Vec3 velocity(Run run, Graph.Blow blow, Stand stand, double time) {
        double from = Math.max(time - AROUND, run.time(blow.at().first()));
        double to = Math.min(time + AROUND, run.time(blow.at().end()));
        if (to <= from) return Vec3.ZERO;
        var a = edge(run, blow, stand, time, from);
        var b = edge(run, blow, stand, time, to);
        return b.getFirst()
                .add(b.getLast())
                .subtract(a.getFirst())
                .subtract(a.getLast())
                .scale(10 / (to - from));
    }

    /** The edge at a moment near the contact, with the body as far as its step had taken it. */
    private static List<Vec3> edge(
            Run run, Graph.Blow blow, Stand stand, double contact, double time) {
        Vec3 step = run.stepped(time).subtract(run.stepped(contact));
        Vec3 feet =
                new Stand(stand.feet(), stand.yaw(), 0)
                        .world(new Vector3d(step.x, step.y, step.z), 0, 0);
        return run.edge(blow, new Stand(feet, stand.yaw(), stand.pitch()), time);
    }
}
