package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.combat.impl.clip.JointTake;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Sections;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import org.joml.Vector3f;

final class AxeGrip {
    private static final float PIXEL = .9375F / 16;

    private static Limb offset(Limb part, Vector3f delta, boolean middle) {
        var b = part.bend();
        var s = b.sections();
        if (s == null) {
            if (middle) return part;
            s =
                    new Sections(
                            4,
                            9,
                            b.move(new Vector3f(0, 4, 0)),
                            b.move(new Vector3f(0, 9, 0)),
                            b.rotation(4),
                            b.rotation(9));
        }
        part.turn().transformInverse(delta);
        var fixed =
                new Sections(
                        s.joint(),
                        s.end(),
                        middle ? new Vector3f(s.middle()).add(delta) : s.middle(),
                        middle ? s.tip() : new Vector3f(s.tip()).add(delta),
                        s.lower(),
                        s.last());
        return new Limb(
                part.at(),
                part.turn(),
                new Bend(b.angle(), b.joint(), b.twist(), b.wrist(), b.aside(), b.spine(), fixed));
    }

    // Smooth the orbit's catch in clip time. The sole and contact frames stay planted.
    private static Vector3f arc(
            JointTake take, int joint, double t, boolean mirror, double centre) {
        float w = (float) Math.max(0, 1 - Math.abs(t - centre) / 2.5);
        if (w == 0) return new Vector3f();
        var delta = new Vector3f();
        for (int i = -6; i <= 6; i++)
            delta.fma((7 - Math.abs(i)) / 49f, take.position(joint, t + i * .25, mirror));
        return delta.sub(take.position(joint, t, mirror))
                .mul(w * w * (3 - 2 * w) / PIXEL)
                .mul(1, -1, -1);
    }

    static Limb lead(Limb arm, JointTake take, double t, boolean mirror) {
        var shift = arc(take, 4, t, mirror, 26.75);
        if (shift.lengthSquared() == 0) return arm;
        // Ease the shoulder across the fractional link without displacing the palm.
        var moved = new Limb(new Vector3f(arm.at()).add(shift), arm.turn(), arm.bend());
        return offset(moved, shift.negate(), false);
    }

    static Stance.Solved orbit(Stance.Solved pose, JointTake take, double t, boolean mirror) {
        var support = pose.other();
        var shoulder = arc(take, 11, t, mirror, 36.75);
        support =
                new Limb(new Vector3f(support.at()).add(shoulder), support.turn(), support.bend());
        var catchUp = arc(take, 6, t, mirror, 51);
        for (double centre : new double[] {12, 16, 19})
            catchUp.add(arc(take, 6, t, mirror, centre));
        return new Stance.Solved(
                pose.neck(),
                pose.chest(),
                pose.waist(),
                pose.head(),
                offset(pose.main(), catchUp, false),
                support,
                offset(pose.mainLeg(), arc(take, 8, t, mirror, 55.7), true),
                pose.otherLeg(),
                pose.hips(),
                pose.followed());
    }

    static Limb grip(Limb main, Limb other, Vector3f shaft, Vector3f pivot, int side) {
        var palm = Skeleton.fist(main, -side).fma(16, pivot);
        var diff = palm.sub(Skeleton.fist(other, side));
        shaft.normalize();
        diff.fma(-shaft.dot(diff), shaft);
        return offset(other, diff, false);
    }
}
