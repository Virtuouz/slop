package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class InertiaTest {
    private static OwnHold hand(float x) {
        return new OwnHold(
                new Vector3f(x, 0, 0),
                new Vector3f(0, 0, -1).rotateY(x),
                new Quaternionf().rotationY(x));
    }

    @Test
    void continueAcrossTheJoinAndThenFollowTheNewVelocity() {
        var history = new Inertia<OwnHold>(OwnHold::shifted);
        history.at(0, -0.5, 0, hand(-.5F), OwnHold::shifted);
        var last = hand(-.25F);
        last.weapon().set(-last.weapon().x, -last.weapon().y, -last.weapon().z, -last.weapon().w);
        history.at(0, -.25, 0, last, OwnHold::shifted);
        var entry = history.at(1, 0, 3, hand(2), OwnHold::shifted);
        assertEquals(0, entry.fist().x, 1e-6);
        assertSame(entry, history.at(1, 0, 3, hand(-2), OwnHold::shifted));
        var first = history.at(1, .001, 3, hand(1.999F), OwnHold::shifted);
        assertEquals(1, first.fist().x / .001, .01);
        assertEquals(1, first.blade().x / .001, .01);
        assertEquals(-1, first.forearm().x / .001, .01);
        var near = history.at(1, 2.999, 3, hand(-.999F), OwnHold::shifted);
        var target = hand(-1);
        assertSame(target, history.at(1, 3, 3, target, OwnHold::shifted));
        assertEquals(-1, (target.fist().x - near.fist().x) / .001, .01);
        assertEquals(0, near.blade().distance(hand(-.999F).blade()), .00001);
    }

    @Test
    void interruptionUsesWhatWasShownAndIdleClearsHistory() {
        var history = new Inertia<OwnHold>(OwnHold::shifted);
        history.at(0, 0, 0, hand(0), OwnHold::shifted);
        history.at(1, .2, 4, hand(1), OwnHold::shifted);
        var first = history.at(1, .4, 4, hand(1), OwnHold::shifted);
        var second = history.at(2, .5, 5, hand(-2), OwnHold::shifted);
        assertTrue(first.fist().x > 0);
        assertEquals(first.fist().x * 1.5, second.fist().x, 1e-6);
        var fresh = hand(3);
        assertSame(fresh, history.at(0, 1, 0, fresh, OwnHold::shifted));
        assertSame(fresh, history.at(1, 1.1, 2, hand(-1), OwnHold::shifted));
    }

    private static Stance body(Quaternionf q) {
        var direction = q.transform(new Vector3f(0, 0, 1));
        var arm = new Stance.Hand(new Vector3f(), direction, q);
        var leg = new Stance.Foot(new Vector3f(), direction);
        return new Stance(new Vector3f(), q, q, q, arm, arm, leg, leg);
    }

    @Test
    void theOldAxisSurvivesADifferentIncomingAxis() {
        var history = new Inertia<Stance>(Stance::mended);
        history.at(0, -.2, 0, body(new Quaternionf().rotationX(-.2F)), Stance::mended);
        history.at(0, -.1, 0, body(new Quaternionf().rotationX(-.1F)), Stance::mended);
        history.at(1, 0, 4, body(new Quaternionf().rotationY(2)), Stance::mended);
        var pose =
                history.at(
                        1,
                        .001,
                        4,
                        body(new Quaternionf().rotationZYX(.001F, 2, 0)),
                        Stance::mended);
        var expected = new Vector3f(0, 0, 1).rotateX(.001F);
        for (var q :
                new Quaternionf[] {
                    pose.pelvis(),
                    pose.chest(),
                    pose.head(),
                    pose.main().weapon(),
                    pose.other().weapon()
                }) {
            assertEquals(0, q.transform(new Vector3f(0, 0, 1)).distance(expected), 1e-5);
        }
        assertEquals(0, pose.mainFoot().knee().distance(expected), 1e-5);
        assertEquals(0, pose.other().elbow().distance(expected), 1e-5);
    }

    @Test
    void aNewFootAnchorDoesNotTeleportTheSolvedKnee() {
        var history = new Inertia<Stance.Solved>(Stance.Solved::shifted);
        Stance standing = body(new Quaternionf());
        var a = standing.solve(1, false, false);
        var b = standing.moved(0, 1, 0).solve(1, false, false);
        var loaded = standing.moved(0, 8, 0).solve(1, false, false, -2, 2);
        history.at(0, 1, 0, a, Stance.Solved::shifted);
        history.at(0, 2, 0, b, Stance.Solved::shifted);
        var pickup = history.at(1, 2.25, 6, loaded, Stance.Solved::shifted);
        assertEquals(b.mainLeg().at().y + .25, pickup.mainLeg().at().y, 1e-4);
        assertEquals(
                0, b.main().at().distance(new Vector3f(pickup.main().at()).sub(0, .25F, 0)), 1e-4);
        assertEquals(0, b.mainLeg().bend().angle() - pickup.mainLeg().bend().angle(), 1e-5);
        assertSame(loaded, history.at(1, 6, 6, loaded, Stance.Solved::shifted));
    }

    @Test
    void aBriefIncomingKinkDoesNotReverseTheOutgoingHand() {
        var history = new Inertia<OwnHold>(OwnHold::shifted);
        history.at(0, -.2, 0, hand(-.2F), OwnHold::shifted);
        history.at(0, -.1, 0, hand(-.1F), OwnHold::shifted);
        history.at(1, 0, 3, hand(0), OwnHold::shifted);
        var first = history.at(1, .1, 3, hand(.2F), OwnHold::shifted);
        var second = history.at(1, .2, 3, hand(0), OwnHold::shifted);
        assertTrue(second.fist().x > first.fist().x);
        assertTrue(second.blade().x > first.blade().x);
    }
}
