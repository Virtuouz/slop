package io.github.virtuouz.slop.testbed;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** One strip in model pixels. Keep world coordinates in doubles even on distant sets. */
final class Cloth {
    record Cut(
            String joint,
            double x,
            double y,
            double z,
            double plane,
            int links,
            double length,
            double width,
            double taper,
            double flare,
            double sweep,
            double stiffness,
            double drag,
            String face,
            String trim) {
        Cut {
            if (links < 1
                    || length <= 0
                    || width <= 0
                    || plane > z
                    || stiffness <= 0
                    || stiffness > 1
                    || drag < 0
                    || drag > 1) throw new IllegalArgumentException("Invalid cloth cut");
        }
    }

    record Joint(Vec3 origin, Quaternionf rotation) {
        Vec3 world(Vec3 local) {
            return origin.add(turn(rotation, local));
        }

        Vec3 local(Vec3 world) {
            return turn(new Quaternionf(rotation).conjugate(), world.subtract(origin));
        }

        Joint between(Joint next, double amount) {
            return new Joint(
                    origin.lerp(next.origin, amount),
                    new Quaternionf(rotation).slerp(next.rotation, (float) amount));
        }

        private static Vec3 turn(Quaternionf q, Vec3 v) {
            Vector3f p = q.transform(v.toVector3f());
            return new Vec3(p.x, p.y, p.z);
        }
    }

    private static final int STEPS = 6;
    final Cut cut;
    private final Vec3[] points;
    private final Vec3[] previous;
    private Joint last;
    private long step;

    Cloth(Cut cut) {
        this.cut = cut;
        points = new Vec3[cut.links + 1];
        previous = new Vec3[points.length];
    }

    Vec3 point(int index) {
        return last.local(points[index]);
    }

    void sample(double ticks, Joint joint) {
        long now = Math.round(ticks * STEPS);
        long count = now - step;
        if (last == null
                || count < 0
                || count > 4 * STEPS
                || last.origin.distanceTo(joint.origin) > 160) {
            advance(joint, true);
        } else {
            if (count == 0) return;
            for (int i = 1; i <= count; i++)
                advance(last.between(joint, (double) i / count), false);
        }
        step = now;
        last = joint;
    }

    private void advance(Joint joint, boolean reset) {
        Vec3 anchor = new Vec3(cut.x, cut.y, cut.z);
        Vec3 rest = new Vec3(cut.flare, 1, cut.sweep).normalize();
        double span = cut.length / cut.links;
        points[0] = joint.world(anchor);
        Vec3 parent = anchor;
        for (int i = 1; i < points.length; i++) {
            Vec3 target = parent.add(rest.scale(span));
            if (!reset) {
                Vec3 here = points[i];
                Vec3 inertia = here.subtract(previous[i]).scale(1 - cut.drag);
                Vec3 free = joint.local(here.add(inertia).add(0, -1.2 / (STEPS * STEPS), 0));
                previous[i] = here;
                Vec3 delta = free.lerp(target, cut.stiffness).subtract(parent);
                Vec3 link = (delta.lengthSqr() < 1e-9 ? rest : delta.normalize()).scale(span);
                // Resolve the back plane on the link sphere so impact cannot shorten a strip.
                double limit = cut.plane - parent.z;
                if (link.z < limit) {
                    double radius = Math.sqrt(Math.max(0, span * span - limit * limit));
                    Vec3 flat = new Vec3(link.x, link.y, 0);
                    if (flat.lengthSqr() < 1e-9) flat = new Vec3(0, 1, 0);
                    link = flat.normalize().scale(radius).add(0, 0, limit);
                }
                target = parent.add(link);
            }
            points[i] = joint.world(target);
            if (reset) previous[i] = points[i];
            parent = target;
        }
    }
}
