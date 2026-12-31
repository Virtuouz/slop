package io.github.virtuouz.slop.combat.impl.pose;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class HaftTest {
    private static Stance pose(Quaternionf turn) {
        var hand = new Stance.Hand(new Vector3f(), new Vector3f(0, 1, 0), turn);
        var foot = new Stance.Foot(new Vector3f(), new Vector3f(0, 0, -1));
        return new Stance(
                new Vector3f(),
                new Quaternionf(),
                new Quaternionf(),
                new Quaternionf(),
                hand,
                hand,
                foot,
                foot);
    }

    @Test
    void matchingFacesStayTogetherAcrossTheEntirePickup() {
        var start = new Quaternionf().rotateX(1.5F);
        var other = new Quaternionf(start).mul(0, 0, 1, 0);
        var at = new Quaternionf(start).rotateZ(1.7F);
        for (boolean planted : new boolean[] {true, false}) {
            var caught = pose(at).catchHaft(pose(other), pose(start), .5F, planted);
            assertEquals(1, Math.abs(caught.main().weapon().dot(at)), 1e-5);
        }
        var own = new OwnHold(new Vector3f(), new Vector3f(0, 0, -1), start);
        var from = new OwnHold(own.fist(), own.forearm(), other);
        assertEquals(1, Math.abs(own.catchHaft(from, own, .5F).weapon().dot(start)), 1e-5);
        assertEquals(
                0,
                Math.abs(
                        pose(start)
                                .caught(pose(other), pose(start), .5F)
                                .main()
                                .flat()
                                .dot(pose(start).main().flat())),
                1e-5);
    }
}
