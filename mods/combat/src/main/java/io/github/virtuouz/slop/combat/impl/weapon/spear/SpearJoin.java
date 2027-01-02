package io.github.virtuouz.slop.combat.impl.weapon.spear;

import io.github.virtuouz.slop.combat.impl.clip.Playing;
import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Sections;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Keep the butt turning through a delayed confirmation of the finishing thrust. */
public final class SpearJoin {
    private double end = Double.NEGATIVE_INFINITY;
    private int visit;
    private final Wrist main = new Wrist();
    private final Wrist other = new Wrist();

    public Playing.Now carry(Playing.Now now, double time) {
        if (now.run().node().equals("follow_3") && now.kind() == Playing.Kind.RUNS) {
            end = time + 26 - now.tick();
            visit = now.change();
        }
        double elapsed = time - end;
        if (elapsed > 0
                && elapsed < 3.5
                && (now.kind() == Playing.Kind.HELD
                        || now.kind() == Playing.Kind.RESTS
                                && now.run().node().equals("follow_3"))) {
            // Both nodes share a take. Continue its authored turn while the key is down.
            return new Playing.Now(
                    now.kind(), now.run(), 26 + elapsed * (1 - elapsed / 7), 1, visit, 1);
        }
        return now;
    }

    public Limb arm(Limb arm, boolean primary, double time, boolean hit) {
        return (primary ? main : other).draw(arm, time, hit);
    }

    private static final class Wrist {
        private Quaternionf last;
        private double at;

        Limb draw(Limb arm, double time, boolean hit) {
            var bend = arm.bend();
            var shape = bend.sections();
            var target = arm.end();
            double dt = time - at;
            at = time;
            if (last == null || dt < 0 || dt > 1.5 || shape == null) {
                last = target;
                return arm;
            }
            double turn = 2 * Math.acos(Math.min(1, Math.abs(last.dot(target))));
            // Leave room for the body turn from knockback in the world-space wrist speed.
            double limit = Math.toRadians(hit ? 21 : 32) * dt;
            if (turn <= limit) {
                last = target;
                return arm;
            }
            last.slerp(target, (float) (limit / turn)).normalize();
            var local = new Quaternionf(arm.turn()).conjugate().mul(last);
            if (local.dot(shape.lower()) < 0) local.mul(-1f);
            // Rotate around the palm centre, leaving the measured grip fixed.
            var offset = new Vector3f(bend.aside(), 0, 0);
            var tip =
                    new Vector3f(shape.tip())
                            .add(shape.last().transform(new Vector3f(offset)))
                            .sub(local.transform(offset));
            var adjusted =
                    new Sections(
                            shape.joint(), shape.end(), shape.middle(), tip, shape.lower(), local);
            return new Limb(
                    arm.at(),
                    arm.turn(),
                    new Bend(0, shape.joint(), 0, null, bend.aside(), null, adjusted));
        }
    }
}
