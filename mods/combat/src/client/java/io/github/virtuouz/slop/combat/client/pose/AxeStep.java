package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.combat.impl.pose.Bend;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Sections;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import org.joml.Vector3f;

/** Keep the exported ankle and foot axes while the wound lowers the belt during a step. */
final class AxeStep {
    private AxeStep() {}

    static Stance.Solved lower(Stance.Solved step, Stance.Solved pose) {
        return new Stance.Solved(
                pose.neck(),
                pose.chest(),
                pose.waist(),
                pose.head(),
                pose.main(),
                pose.other(),
                lower(step.mainLeg(), pose.mainLeg()),
                lower(step.otherLeg(), pose.otherLeg()),
                pose.hips(),
                pose.followed());
    }

    private static Limb lower(Limb step, Limb wounded) {
        var b = step.bend();
        var s = b.sections();
        if (s == null) return wounded;
        var delta = new Vector3f(wounded.at()).sub(step.at());
        if (delta.lengthSquared() < 1e-8f) return wounded;
        // Carry the knee halfway down. The ankle remains on the original path even in the air.
        step.turn().transformInverse(delta);
        var adjusted =
                new Sections(
                        s.joint(),
                        s.end(),
                        new Vector3f(s.middle()).fma(-.5f, delta),
                        new Vector3f(s.tip()).sub(delta),
                        s.lower(),
                        s.last());
        return new Limb(
                wounded.at(),
                step.turn(),
                new Bend(
                        b.angle(), b.joint(), b.twist(), b.wrist(), b.aside(), b.spine(),
                        adjusted));
    }
}
