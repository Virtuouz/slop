package io.github.virtuouz.slop.combat.impl.weapon;

import java.util.function.BiPredicate;
import net.minecraft.world.phys.Vec3;

/** One tick, blocks. Caller supplies a swept collision test and owns the eventual move. */
public final class Winch {
    public static final double SPEED = .95;
    public static final int TIME = 100;

    private Winch() {}

    /** Immutable per bite. Only the server picks the initial length and data value. */
    public record Line(double initial, double range, double extra) {
        public Line {
            if (!(initial > 0
                    && initial <= range
                    && Double.isFinite(range)
                    && extra >= .10
                    && extra <= .25)) throw new IllegalArgumentException("rope");
        }

        public double cap() {
            return initial + range * extra;
        }

        public boolean valid(double radius, double travel, int ticks) {
            return radius <= cap() + 1e-6 && travel <= SPEED + 1e-6 && ticks < TIME;
        }

        public record Step(Vec3 velocity, double length, boolean attached) {}

        public Step step(
                Vec3 offset,
                Vec3 speed,
                double length,
                int age,
                double yaw,
                double side,
                double forward,
                boolean release,
                BiPredicate<Vec3, Vec3> clear) {
            return step(offset, speed, length, age, yaw, side, forward, release, clear, true);
        }

        public Step step(
                Vec3 offset,
                Vec3 speed,
                double length,
                int age,
                double yaw,
                double side,
                double forward,
                boolean release,
                BiPredicate<Vec3, Vec3> clear,
                boolean powered) {
            double radius = offset.length();
            if (release || age >= TIME || radius > cap() + 1e-6 || radius < .65)
                return new Step(speed, length, false);
            Vec3 steer = new Vec3(side, 0, forward).yRot((float) -yaw);
            if (steer.lengthSqr() > 1) steer = steer.normalize();
            double feed = !powered ? 0 : forward < 0 ? .24 : side != 0 && forward == 0 ? 0 : -.48;
            double rope = Math.clamp(length + feed, Math.min(.6, cap()), cap());
            Vec3 v = speed.add(steer.scale(.065)).add(0, -.08, 0).scale(.98);
            Vec3 normal = offset.normalize();
            if (feed < 0) {
                double pull = Math.clamp(v.dot(normal) + .66, 0, .19);
                v = v.subtract(normal.scale(pull));
            }
            // Brake only the outward component over the last three ticks of payout.
            double outward = v.dot(normal);
            double room = cap() - radius;
            if (outward > 0 && room < 3 * outward) {
                // Constant deceleration, measured in blocks/tick², without slowing a tangent.
                double allowed = Math.sqrt(Math.max(0, .16 * room + .0016)) - .04;
                if (allowed < outward) v = v.subtract(normal.scale(outward - allowed));
            }
            if (v.length() > SPEED) v = v.normalize().scale(SPEED);
            // Take up only what the body can follow. Remove outward motion, never add a push.
            Vec3 next = offset.add(v);
            if (next.length() > rope) {
                double target =
                        feed < 0 ? Math.max(rope, radius - Math.max(0, -v.dot(normal))) : rope;
                next = next.normalize().scale(Math.min(target - 1e-10, next.length()));
                v = next.subtract(offset);
                if (v.length() > SPEED) v = v.normalize().scale(SPEED);
                rope = Math.max(rope, offset.add(v).length());
            }
            if (rope > cap() + 1e-8 || !clear.test(offset, offset.add(v)))
                return new Step(Vec3.ZERO, Math.min(length, cap()), false);
            return new Step(v, Math.min(rope, cap()), true);
        }
    }
}
