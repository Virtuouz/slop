package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class LimbTest {
    private static final Vector3f SOLE = new Vector3f(0, 12, 0);

    private static Limb leg(float turn, float knee) {
        return new Limb(
                new Vector3f(2, 12, 0),
                new Quaternionf().rotationX(turn),
                knee == 0 ? Bend.NONE : new Bend(knee, 6, 0));
    }

    private static Vector3f foot(Limb leg) {
        return leg.point(new Vector3f(SOLE));
    }

    @Test
    void aBentKneeDoesntStraightenOnItsWayToAnother() {
        Limb from = leg(-0.4F, 0.9F);
        assertEquals(0, foot(from).distance(foot(from.mix(leg(0.3F, 1.2F), 0))), 1.0E-4);
        assertEquals(0, foot(from).distance(foot(from.mix(from, 0.5F))), 1.0E-4);
        // At once it goes only as far as it is told to.
        assertEquals(0, foot(from).distance(foot(from.mix(leg(0.3F, 1.2F), 0.01F))), 0.1);
    }

    @Test
    void aStraightLegBendsAtTheOthersKnee() {
        Limb half = leg(0, 0).mix(leg(0, 1), 0.5F);
        assertEquals(6, half.bend().joint());
        assertEquals(0.5F, half.bend().angle(), 1.0E-6);
        assertEquals(6, leg(0, 1).mix(leg(0, 0), 0.5F).bend().joint());
    }

    /** Walking after an enemy during a move: the heel swings up behind a body that has sunk. */
    @Test
    void aKneeStaysUnderALowBodyWhenTheHeelIsHigh() {
        float worst = 0;
        for (float knee = 0.6F; knee <= 2.1F; knee += 0.1F) {
            for (float turn = 0; turn <= 0.9F; turn += 0.1F) {
                Limb walks = leg(turn, knee);
                Stance.Foot foot = Stance.foot(walks);
                Vector3f hip = new Vector3f(walks.at()).add(1.5F, 2, -2);
                Vector3f sole = new Vector3f(foot.sole()).add(-1.5F, 0, 0);
                Limb low = Limb.reach(hip, sole, 12, 6, false, foot.knee(), 0);
                float out = low.point(new Vector3f(0, 6, 0)).x - hip.x;
                worst = Math.max(worst, Math.abs(out));
            }
        }
        assertEquals(0, worst, 3);
    }
}
