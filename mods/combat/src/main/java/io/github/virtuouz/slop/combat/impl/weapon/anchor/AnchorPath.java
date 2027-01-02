package io.github.virtuouz.slop.combat.impl.weapon.anchor;

import net.minecraft.world.phys.Vec3;

/** One persistent world endpoint, including the intervals with no attack graph. */
public final class AnchorPath {
    private Vec3 head, velocity = Vec3.ZERO, start, incoming;
    private double last, wall, change;
    private String owner = "";
    private Vec3 normal = new Vec3(0, 1, 0);

    public Vec3 normal(Vec3 along) {
        Vec3 v = normal.subtract(along.scale(normal.dot(along)));
        if (v.lengthSqr() < .0001)
            v = along.cross(Math.abs(along.x) < .9 ? new Vec3(1, 0, 0) : new Vec3(0, 0, 1));
        return normal = v.normalize();
    }

    public Vec3 sample(double time, String next, Vec3 body, Vec3 target, boolean swinging) {
        return sample(time, time, next, body, target, swinging);
    }

    public Vec3 sample(
            double time, double real, String next, Vec3 body, Vec3 target, boolean swinging) {
        // Hit-stop may hold the drawing, but recovery cannot borrow that time.
        double dt = Math.min(time - last, real - wall);
        wall = real;
        if (head == null || dt > 7 || dt < -1 || head.distanceTo(body) > 20) {
            head = target;
            velocity = Vec3.ZERO;
            change = time - 7;
            owner = next;
        } else if (dt <= 0) {
            last = time;
            return head;
        } else {
            if (!owner.equals(next)) {
                start = head;
                incoming = velocity;
                change = last;
                owner = next;
            }
            double t = time - change;
            if (t < 5) {
                double u = t / 5;
                target = start.add(incoming.scale(t)).lerp(target, u * u * (3 - 2 * u));
            }
            // A returning line passes outside the nearer hip. Preserve the
            // tangent when a direct chord would cross the body.
            Vec3 radial = head.subtract(body).multiply(1, 0, 1);
            Vec3 delta = target.subtract(head);
            if (radial.lengthSqr() < 2.25 && head.y < body.y + 1.95 && radial.dot(delta) < 0) {
                Vec3 side = radial.normalize();
                double inward = delta.dot(side);
                if (radial.length() + inward < .95) {
                    Vec3 tangent = new Vec3(-side.z, 0, side.x);
                    if (tangent.dot(delta) < 0) tangent = tangent.scale(-1);
                    delta =
                            delta.add(side.scale(.95 - radial.length() - inward))
                                    .add(tangent.scale(.42));
                }
            }
            double speed = swinging ? .8998 : .4498;
            Vec3 wish = delta.scale(1 / Math.max(dt, delta.length() / speed));
            Vec3 dv = wish.subtract(velocity);
            velocity = velocity.add(dv.scale(Math.min(1, dt * .68 / Math.max(dv.length(), 1e-8))));
            if (velocity.length() > speed) velocity = velocity.normalize().scale(speed);
            head = head.add(velocity.scale(dt));
        }
        last = time;
        return head;
    }
}
