package io.github.virtuouz.slop.combat.impl.clip;

import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Sections;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Adapt the two rotation-only pole sets to the measured-joint join. */
final class PoleJoin {
    private final Knee main = new Knee();
    private final Knee other = new Knee();

    static final class Knee {
        private Vector3f pole;
        private double last = Double.NEGATIVE_INFINITY;

        Limb at(Limb leg, double time) {
            // Transport the bend plane about the hip-to-sole chord. The sole
            // centre and both bone lengths are invariant under this turn.
            var axis = leg.point(new Vector3f(0, 12, 0)).sub(leg.at());
            if (axis.lengthSquared() < 1e-6f) return leg;
            axis.normalize();
            var target = leg.turn().transform(new Vector3f(0, 0, -1));
            target.fma(-target.dot(axis), axis).normalize();
            double dt = Math.max(0, time - last);
            last = time;
            if (pole == null || dt > 1.5) {
                pole = target;
                return leg;
            }
            var previous = new Vector3f(pole).fma(-axis.dot(pole), axis);
            if (previous.lengthSquared() < 1e-6f) {
                pole = target;
                return leg;
            }
            float angle = previous.normalize().angleSigned(target, axis);
            float limit = (float) (dt * Math.PI / 4);
            float correction = Math.clamp(angle, -limit, limit) - angle;
            if (correction == 0) {
                pole = target;
                return leg;
            }
            var twist = new Quaternionf().rotationAxis(correction, axis);
            pole = twist.transform(target);
            return new Limb(leg.at(), twist.mul(leg.turn()), leg.bend());
        }
    }

    Stance.Solved bend(Stance.Solved p, double time) {
        return new Stance.Solved(
                p.neck(),
                p.chest(),
                p.waist(),
                p.head(),
                p.main(),
                p.other(),
                main.at(p.mainLeg(), time),
                other.at(p.otherLeg(), time),
                p.hips(),
                p.followed());
    }

    // Use the same stations as JointTake. A wrist velocity belongs to the
    // palm in model space, not to a sequence of shoulder and elbow angles.
    static Stance.Solved stations(Stance.Solved p, boolean mirrored) {
        int side = mirrored ? -1 : 1;
        return new Stance.Solved(
                p.neck(),
                p.chest(),
                section(p.waist(), 8, 12, 0),
                p.head(),
                part(p.main(), 4, 9, -side),
                part(p.other(), 4, 9, side),
                part(p.mainLeg(), 6, 10.8f, 0),
                part(p.otherLeg(), 6, 10.8f, 0),
                p.hips(),
                p.followed());
    }

    private static Limb part(Limb limb, float joint, float end, float aside) {
        return new Limb(limb.at(), limb.turn(), section(limb.bend(), joint, end, aside));
    }

    private static Bend section(Bend bend, float joint, float end, float aside) {
        var lower = bend.rotation(joint);
        var last = bend.end(new Quaternionf());
        var middle =
                bend.move(new Vector3f(aside, joint, 0))
                        .sub(lower.transform(new Vector3f(aside, 0, 0)));
        var tip =
                bend.move(new Vector3f(aside, end, 0))
                        .sub(last.transform(new Vector3f(aside, 0, 0)));
        return new Bend(
                0, joint, 0, null, aside, null, new Sections(joint, end, middle, tip, lower, last));
    }
}
